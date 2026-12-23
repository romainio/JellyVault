package tv.jellyvault.app.ui.detail.series

import android.content.Context
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.common.cache.CacheBuilder
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.tvShowsApi
import org.jellyfin.sdk.api.client.extensions.userLibraryApi
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.SortOrder
import org.jellyfin.sdk.model.api.request.GetEpisodesRequest
import org.jellyfin.sdk.model.api.request.GetItemsRequest
import org.jellyfin.sdk.model.api.request.GetSimilarItemsRequest
import timber.log.Timber
import tv.jellyvault.app.R
import tv.jellyvault.app.catalog.RecommendedTitles
import tv.jellyvault.app.catalog.TmdbTitleExtras
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.catalog.withTmdbExtras
import tv.jellyvault.app.data.ChosenStreams
import tv.jellyvault.app.data.ExtrasItem
import tv.jellyvault.app.data.ItemPlaybackRepository
import tv.jellyvault.app.data.ServerRepository
import tv.jellyvault.app.data.model.BaseItem
import tv.jellyvault.app.data.model.ItemPlayback
import tv.jellyvault.app.data.model.Person
import tv.jellyvault.app.data.model.Trailer
import tv.jellyvault.app.preferences.AppPreferences
import tv.jellyvault.app.services.BackdropService
import tv.jellyvault.app.services.ExtrasService
import tv.jellyvault.app.services.FavoriteWatchManager
import tv.jellyvault.app.services.MediaManagementService
import tv.jellyvault.app.services.NavigationManager
import tv.jellyvault.app.services.PeopleFavorites
import tv.jellyvault.app.services.ServerReportService
import tv.jellyvault.app.services.StreamChoiceService
import tv.jellyvault.app.services.ThemeSongPlayer
import tv.jellyvault.app.services.TrailerService
import tv.jellyvault.app.services.UserPreferencesService
import tv.jellyvault.app.services.deleteItem
import tv.jellyvault.app.ui.ItemRowFields
import tv.jellyvault.app.ui.equalsNotNull
import tv.jellyvault.app.ui.gt
import tv.jellyvault.app.ui.launchDefault
import tv.jellyvault.app.ui.launchIO
import tv.jellyvault.app.ui.lt
import tv.jellyvault.app.ui.nav.Destination
import tv.jellyvault.app.ui.showToast
import tv.jellyvault.app.util.ApiRequestPager
import tv.jellyvault.app.util.BlockingList
import tv.jellyvault.app.util.DataLoadingState
import tv.jellyvault.app.util.ExceptionHandler
import tv.jellyvault.app.util.GetEpisodesRequestHandler
import tv.jellyvault.app.util.GetItemsRequestHandler
import tv.jellyvault.app.util.JvDispatchers
import tv.jellyvault.app.util.successValue
import java.util.UUID

@HiltViewModel(assistedFactory = SeriesViewModel.Factory::class)
class SeriesViewModel
    @AssistedInject
    constructor(
        private val api: ApiClient,
        @param:ApplicationContext val context: Context,
        val serverRepository: ServerRepository,
        private val navigationManager: NavigationManager,
        private val itemPlaybackRepository: ItemPlaybackRepository,
        private val themeSongPlayer: ThemeSongPlayer,
        private val favoriteWatchManager: FavoriteWatchManager,
        private val peopleFavorites: PeopleFavorites,
        private val trailerService: TrailerService,
        private val extrasService: ExtrasService,
        val streamChoiceService: StreamChoiceService,
        val serverReportService: ServerReportService,
        private val userPreferencesService: UserPreferencesService,
        private val backdropService: BackdropService,
        private val mediaManagementService: MediaManagementService,
        private val recommendedTitles: RecommendedTitles,
        @Assisted val seriesId: UUID,
        @Assisted val seasonEpisodeIds: SeasonEpisodeIds?,
        @Assisted val seriesPageType: SeriesPageType,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(
                seriesId: UUID,
                seasonEpisodeIds: SeasonEpisodeIds?,
                seriesPageType: SeriesPageType,
            ): SeriesViewModel
        }

        private val _state = MutableStateFlow(SeriesState())
        val state: StateFlow<SeriesState> = _state

        val position = MutableStateFlow(SeriesOverviewPosition(0, 0))

        init {
            viewModelScope.launchIO {
                Timber.v("Start")
                addCloseable { themeSongPlayer.stop() }
                val series =
                    api.userLibraryApi
                        .getItem(seriesId)
                        .content
                        .let { BaseItem(it) }
                viewModelScope.launchDefault {
                    mediaManagementService.collectCanDelete(flowOf(series)) { canDelete ->
                        _state.update { it.copy(canDeleteSeries = canDelete) }
                    }
                }
                backdropService.submit(series)

                val seasonsDeferred = getSeasons(series, seasonEpisodeIds?.seasonNumber)

                val episodeListDeferred =
                    if (seriesPageType == SeriesPageType.OVERVIEW) {
                        viewModelScope.async(JvDispatchers.IO) {
                            if (seasonEpisodeIds != null) {
                                loadEpisodesInternal(
                                    seasonEpisodeIds.seasonId,
                                    seasonEpisodeIds.seasonNumber,
                                    seasonEpisodeIds.episodeId,
                                    seasonEpisodeIds.episodeNumber,
                                )
                            } else {
                                seasonsDeferred.await().firstOrNull()?.let {
                                    loadEpisodesInternal(
                                        it.id,
                                        it.indexNumber,
                                        null,
                                        null,
                                    )
                                } ?: EpisodeList.Error(message = "Could not determine season")
                            }
                        }
                    } else {
                        CompletableDeferred(value = EpisodeList.Loading)
                    }
                val (seasons, episodes) =
                    try {
                        val seasons = seasonsDeferred.await()
                        val episodes = episodeListDeferred.await()
                        seasons to episodes
                    } catch (ex: CancellationException) {
                        throw ex
                    } catch (ex: Exception) {
                        Timber.e(ex, "Exception fetching seasons/episodes for series %s", seriesId)
                        _state.update { it.copy(series = DataLoadingState.Error(ex)) }
                        return@launchIO
                    }
                Timber.v("Done")

                if (seriesPageType == SeriesPageType.OVERVIEW && seasonEpisodeIds != null) {
                    viewModelScope.launchIO {
                        val index =
                            (seasons as? ApiRequestPager<*>)?.let {
                                findIndexByNumberOrIdFast(
                                    targetNum = seasonEpisodeIds.seasonNumber,
                                    targetId = seasonEpisodeIds.seasonId,
                                    list = it,
                                    parentId = null,
                                    parentIndex = null,
                                )
                            } ?: 0
                        Timber.v("Got initial season index: $index")
                        position.update {
                            it.copy(seasonTabIndex = index.coerceAtLeast(0))
                        }
                    }
                    viewModelScope.launchIO {
                        val extras = extrasService.getExtras(seasonEpisodeIds.seasonId)
                        _state.update { it.copy(extras = extras) }
                    }
                }
                val remoteTrailers = trailerService.getRemoteTrailers(series)
                this@SeriesViewModel.position.update {
                    it.copy(
                        episodeRowIndex =
                            (episodes as? EpisodeList.Success)?.initialEpisodeIndex ?: 0,
                    )
                }
                _state.update {
                    it.copy(
                        series = DataLoadingState.Success(series),
                        seasons = seasons,
                        episodes = episodes,
                        trailers = remoteTrailers,
                    )
                }

                if (seriesPageType == SeriesPageType.DETAILS) {
                    viewModelScope.launchIO {
                        // Jellyfin rarely has a trailer for a series: TMDB's then, so the Trailer button is there
                        // whenever a trailer exists somewhere. It appears once found, without touching the focus
                        val trailers = trailerService.getTrailersWithFallback(series, remoteTrailers)
                        if (trailers != remoteTrailers) _state.update { it.copy(trailers = trailers) }
                    }
                    viewModelScope.launchIO {
                        val people = peopleFavorites.getPeopleFor(series)
                        _state.update { it.copy(people = people) }
                    }
                    viewModelScope.launchIO {
                        val extras = extrasService.getExtras(series.id)
                        _state.update { it.copy(extras = extras) }
                    }
                    if (state.value.similar.isEmpty()) {
                        viewModelScope.launchIO {
                            // The TMDB details the recommendations need also fill in a missing summary or backdrop
                            val tmdbDetails = recommendedTitles.details(TmdbMediaType.TV, series.data.providerIds)
                            if (tmdbDetails != null) applyTmdbExtras(TmdbTitleExtras.of(tmdbDetails))
                            val similar =
                                tmdbDetails
                                    ?.let { recommendedTitles.forDetails(it) }
                                    .orEmpty()
                                    .ifEmpty {
                                        api.libraryApi
                                            .getSimilarItems(
                                                GetSimilarItemsRequest(
                                                    userId = serverRepository.currentUser?.id,
                                                    itemId = seriesId,
                                                    fields = ItemRowFields,
                                                    limit = 25,
                                                ),
                                            ).content.items
                                            .map { BaseItem(it, true) }
                                    }
                            _state.update { it.copy(similar = similar) }
                        }
                    }
                    // The episode the play button resumes, named on it ("Resume S1 E4").
                    // The episode row then opens on its season, scrolled to it
                    viewModelScope.launchIO {
                        val next = fetchNextUp()
                        _state.update { it.copy(nextUp = next) }
                        val seasonIndex = next?.let { seasonIndexOf(it, seasons) } ?: 0
                        loadSeasonEpisodes(seasonIndex, next?.id, next?.indexNumber, describeFormat = true)
                    }
                }
                mediaManagementService.deletedItemFlow
                    .onEach { deletedItem ->
                        if (deletedItem.item.data.seriesId == seriesId) {
                            Timber.d(
                                "Item %s deleted from series %s",
                                deletedItem.item.id,
                                seriesId,
                            )
                            val seasons = getSeasons(series, seasonEpisodeIds?.seasonNumber).await()
                            _state.update { it.copy(seasons = seasons) }
                        }
                    }.catch { ex ->
                        Timber.e(ex, "Error refreshing after deleted item")
                    }.launchIn(viewModelScope)
            }
        }

        /** Summary and backdrop borrowed from TMDB, kept so a reload of the series keeps them */
        @Volatile
        private var tmdbExtras: TmdbTitleExtras? = null

        private suspend fun applyTmdbExtras(extras: TmdbTitleExtras) {
            tmdbExtras = extras
            val series = state.value.series.successValue ?: return
            val richer = series.withTmdbExtras(extras)
            if (richer === series) return
            _state.update { it.copy(series = DataLoadingState.Success(richer)) }
            if (richer.backdropUrlOverride != series.backdropUrlOverride) backdropService.submit(richer)
        }

        fun onResumePage() {
            state.value.series.successValue?.let { item ->
                viewModelScope.launchDefault { backdropService.submit(item) }
                viewModelScope.launchDefault {
                    themeSongPlayer.playThemeFor(seriesId)
                }
            }
        }

        fun refresh() {
            state.value.series.successValue?.let { item ->
                viewModelScope.launchIO {
                    (state.value.seasons as? ApiRequestPager<*>)?.refresh()
                }
                if (seriesPageType == SeriesPageType.DETAILS) {
                    // Back from the player: progress, checks and the episode to resume have changed
                    refreshEpisodesAndNextUp()
                }
            }
        }

        private suspend fun fetchNextUp(): BaseItem? =
            try {
                api.tvShowsApi
                    .getNextUp(seriesId = seriesId, fields = ItemRowFields)
                    .content.items
                    .firstOrNull()
                    ?.let { BaseItem(it) }
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: Exception) {
                Timber.w(ex, "Could not get next up for %s", seriesId)
                null
            }

        /** Position of [episode]'s season in [seasons], or 0 if it is not there */
        private suspend fun seasonIndexOf(
            episode: BaseItem,
            seasons: List<BaseItem?>,
        ): Int {
            val seasonId = episode.data.seasonId
            val seasonNumber = episode.data.parentIndexNumber
            val index =
                try {
                    (seasons as? BlockingList<BaseItem?>)
                        ?.indexOfBlocking { it != null && (it.id == seasonId || (seasonId == null && it.indexNumber == seasonNumber)) }
                        ?: seasons.indexOfFirst { it?.id == seasonId }
                } catch (ex: CancellationException) {
                    throw ex
                } catch (ex: Exception) {
                    Timber.w(ex, "Could not find season of %s", episode.id)
                    0
                }
            return index.coerceAtLeast(0)
        }

        private var seasonEpisodesJob: Job? = null

        /**
         * Title page: show the episodes of the season at [index] in the season switcher
         */
        fun selectSeason(index: Int) {
            if (index == position.value.seasonTabIndex && state.value.episodes !is EpisodeList.Error) return
            loadSeasonEpisodes(index, null, null)
        }

        /**
         * Title page: load the episodes of the season at [index], scrolled to [episodeId] / [episodeNumber] if given.
         * The season's extras are not loaded: the title page shows the series' own.
         * With [describeFormat], the starting episode also gives the format chips and the audio and subtitle languages
         */
        private fun loadSeasonEpisodes(
            index: Int,
            episodeId: UUID?,
            episodeNumber: Int?,
            describeFormat: Boolean = false,
        ) {
            position.update { SeriesOverviewPosition(index, 0) }
            _state.update { it.copy(episodes = EpisodeList.Loading) }
            seasonEpisodesJob?.cancel()
            seasonEpisodesJob =
                viewModelScope.launchIO {
                    val seasons = state.value.seasons
                    val season =
                        try {
                            (seasons as? BlockingList<BaseItem?>)?.getBlocking(index) ?: seasons.getOrNull(index)
                        } catch (ex: IndexOutOfBoundsException) {
                            null
                        }
                    if (season == null) {
                        _state.update { it.copy(episodes = EpisodeList.Error(message = "No season $index")) }
                        return@launchIO
                    }
                    val episodes =
                        try {
                            loadEpisodesInternal(season.id, season.indexNumber, episodeId, episodeNumber)
                        } catch (ex: CancellationException) {
                            throw ex
                        } catch (ex: Exception) {
                            Timber.e(ex, "Error loading episodes for $seriesId for season ${season.id}")
                            EpisodeList.Error(ex)
                        }
                    position.update { it.copy(episodeRowIndex = (episodes as? EpisodeList.Success)?.initialEpisodeIndex ?: 0) }
                    _state.update { it.copy(episodes = episodes) }
                    if (describeFormat && episodes is EpisodeList.Success) {
                        episodes.episodes.getBlocking(episodes.initialEpisodeIndex)?.let { episode ->
                            _state.update { it.copy(formatEpisode = episode) }
                            lookUpChosenTracks(episode.id, episode)
                        }
                    }
                }
        }

        /** Title page: reload the shown episodes (progress, checks) and the episode the play button names */
        private fun refreshEpisodesAndNextUp() {
            viewModelScope.launchIO {
                (state.value.episodes as? EpisodeList.Success)?.episodes?.refresh()
                val next = fetchNextUp()
                _state.update { it.copy(nextUp = next) }
            }
        }

        fun release() {
            themeSongPlayer.stop()
        }

        private fun getSeasons(
            series: BaseItem,
            seasonNum: Int?,
        ): Deferred<List<BaseItem?>> =
            viewModelScope.async(JvDispatchers.IO) {
                Timber.v("getSeasons for %s", series.id)
                val request =
                    GetItemsRequest(
                        parentId = series.id,
                        recursive = false,
                        includeItemTypes = listOf(BaseItemKind.SEASON),
                        sortBy = listOf(ItemSortBy.INDEX_NUMBER),
                        sortOrder = listOf(SortOrder.ASCENDING),
                        enableUserData = seriesPageType == SeriesPageType.DETAILS,
                        fields =
                            if (seriesPageType == SeriesPageType.DETAILS) {
                                listOf(
                                    ItemFields.PRIMARY_IMAGE_ASPECT_RATIO,
                                    ItemFields.CAN_DELETE,
                                )
                            } else {
                                listOf(
                                    ItemFields.CAN_DELETE,
                                )
                            },
                    )
                val pager =
                    ApiRequestPager(
                        api,
                        request,
                        GetItemsRequestHandler,
                        viewModelScope,
                        pageSize = 20,
                    ).init(seasonNum ?: 0)
                pager
            }

        private suspend fun loadEpisodesInternal(
            seasonId: UUID,
            seasonNum: Int?,
            episodeId: UUID?,
            episodeNumber: Int?,
        ): EpisodeList {
            val request =
                GetEpisodesRequest(
                    seriesId = seriesId,
                    seasonId = seasonId,
                    sortBy = ItemSortBy.INDEX_NUMBER,
                    fields =
                        listOf(
                            ItemFields.MEDIA_SOURCES,
                            ItemFields.MEDIA_SOURCE_COUNT,
                            ItemFields.OVERVIEW,
                            ItemFields.CUSTOM_RATING,
                            ItemFields.PRIMARY_IMAGE_ASPECT_RATIO,
                            ItemFields.CAN_DELETE,
                            ItemFields.PARENT_ID,
                        ),
                )
            Timber.v(
                "loadEpisodesInternal: episodeId=%s, episodeNumber=%s",
                episodeId,
                episodeNumber,
            )
            val pager = ApiRequestPager(api, request, GetEpisodesRequestHandler, viewModelScope)
            pager.init(episodeNumber ?: 0)
            val initialIndex =
                if (episodeId != null || episodeNumber != null) {
                    findIndexByNumberOrIdFast(
                        targetNum = episodeNumber,
                        targetId = episodeId,
                        list = pager,
                        parentId = seasonId,
                        parentIndex = seasonNum,
                    ).coerceAtLeast(0)
                } else {
                    // Force the first page to be fetched
                    if (pager.isNotEmpty()) {
                        pager.getBlocking(0)
                    }
                    0
                }
            Timber.v("Loaded ${pager.size} episodes for season $seasonId, initialIndex=$initialIndex")
            return EpisodeList.Success(seasonId, pager, initialIndex)
        }

        fun loadEpisodes(
            seasonId: UUID,
            seasonNum: Int?,
        ) {
            val currentEpisodes = (state.value.episodes as? EpisodeList.Success)
            if (currentEpisodes == null || currentEpisodes.seasonId != seasonId) {
                _state.update {
                    it.copy(
                        peopleInEpisode = PeopleInItem(),
                        episodes = EpisodeList.Loading,
                        extras = emptyList(),
                    )
                }
            }
            viewModelScope.launchIO(ExceptionHandler(true)) {
                val episodes =
                    try {
                        loadEpisodesInternal(seasonId, seasonNum, null, null)
                    } catch (e: Exception) {
                        Timber.e(e, "Error loading episodes for $seriesId for season $seasonId")
                        EpisodeList.Error(e)
                    }
                _state.update { it.copy(episodes = episodes) }
            }
            viewModelScope.launchIO {
                val extras = extrasService.getExtras(seasonId)
                _state.update { it.copy(extras = extras) }
            }
        }

        fun setWatched(
            itemId: UUID,
            played: Boolean,
            listIndex: Int?,
        ) = viewModelScope.launch(JvDispatchers.IO + ExceptionHandler()) {
            favoriteWatchManager.setWatched(itemId, played)
            if (listIndex != null) {
                refreshEpisode(itemId, listIndex)
            } else if (seriesPageType == SeriesPageType.DETAILS) {
                // An episode or a season marked from the title page: its checks and the play button change
                refreshEpisodesAndNextUp()
            }
        }

        private fun updateSeries() {
            viewModelScope.launchIO {
                try {
                    val series =
                        api.userLibraryApi
                            .getItem(seriesId)
                            .content
                            .let(::BaseItem)
                            .withTmdbExtras(tmdbExtras)
                    _state.update { it.copy(series = DataLoadingState.Success(series)) }
                    viewModelScope.launchIO {
                        val people = peopleFavorites.getPeopleFor(series)
                        _state.update { it.copy(people = people) }
                    }
                    viewModelScope.launchIO {
                        val seasons = getSeasons(series, null).await()
                        _state.update { it.copy(seasons = seasons) }
                    }
                } catch (ex: Exception) {
                    Timber.e(ex, "Error updating series")
                    showToast(context, context.getString(R.string.jv_error_update_series))
                }
            }
        }

        fun setFavorite(
            itemId: UUID,
            favorite: Boolean,
            listIndex: Int?,
        ) = viewModelScope.launch(ExceptionHandler() + JvDispatchers.IO) {
            favoriteWatchManager.setFavorite(itemId, favorite)
            if (listIndex != null) {
                refreshEpisode(itemId, listIndex)
            } else {
                updateSeries()
            }
        }

        fun setSeasonWatched(
            seasonId: UUID,
            played: Boolean,
        ) = viewModelScope.launch(JvDispatchers.IO + ExceptionHandler()) {
            setWatched(seasonId, played, null)
            updateSeries()
        }

        fun setWatchedSeries(played: Boolean) =
            viewModelScope.launch(ExceptionHandler() + JvDispatchers.IO) {
                favoriteWatchManager.setWatched(seriesId, played)
                updateSeries()
                if (seriesPageType == SeriesPageType.DETAILS) refreshEpisodesAndNextUp()
            }

        fun refreshEpisode(
            itemId: UUID,
            listIndex: Int,
        ) = viewModelScope.launch(ExceptionHandler() + JvDispatchers.IO) {
            val eps = state.value.episodes
            if (eps is EpisodeList.Success) {
                eps.episodes.refreshItem(listIndex, itemId)
                _state.update { it.copy(episodes = eps) }
            }
            // Kind of hack to ensure the backdrop is reloaded if needed
            state.value.series.successValue
                ?.let { backdropService.submit(it) }
        }

        /**
         * Play whichever episode is next up for series or else the first episode
         */
        fun playNextUp() {
            viewModelScope.launch(ExceptionHandler() + JvDispatchers.IO) {
                val result by api.tvShowsApi.getNextUp(seriesId = seriesId)
                val nextUp =
                    result.items.firstOrNull() ?: api.tvShowsApi
                        .getEpisodes(
                            seriesId,
                            limit = 1,
                        ).content.items
                        .firstOrNull()
                if (nextUp != null) {
                    withContext(JvDispatchers.Main) {
                        navigateTo(Destination.Playback(BaseItem(nextUp)))
                    }
                } else {
                    showToast(
                        context,
                        context.getString(R.string.jv_error_no_episode_to_play),
                        Toast.LENGTH_SHORT,
                    )
                }
            }
        }

        fun navigateTo(destination: Destination) {
            release()
            navigationManager.navigateTo(destination)
        }

        private var chosenStreamsJob: Job? = null

        fun lookUpChosenTracks(
            itemId: UUID,
            item: BaseItem,
        ) {
            chosenStreamsJob?.cancel()
            chosenStreamsJob =
                viewModelScope.launchIO {
                    val result =
                        itemPlaybackRepository.getSelectedTracks(
                            itemId,
                            item,
                            userPreferencesService.getCurrent(),
                        )
                    _state.update { it.copy(chosenStreams = result) }
                }
        }

        fun savePlayVersion(
            item: BaseItem,
            sourceId: UUID,
        ) {
            viewModelScope.launchIO {
                val prefs = userPreferencesService.getCurrent()
                val plc = streamChoiceService.getPlaybackLanguageChoice(item.data)
                val result = itemPlaybackRepository.savePlayVersion(item.id, sourceId)
                val chosen =
                    result?.let {
                        itemPlaybackRepository.getChosenItemFromPlayback(item, result, plc, prefs)
                    }
                _state.update { it.copy(chosenStreams = chosen) }
            }
        }

        fun saveTrackSelection(
            item: BaseItem,
            itemPlayback: ItemPlayback?,
            trackIndex: Int,
            type: MediaStreamType,
        ) {
            viewModelScope.launchIO {
                val prefs = userPreferencesService.getCurrent()
                val plc = streamChoiceService.getPlaybackLanguageChoice(item.data)
                val result =
                    itemPlaybackRepository.saveTrackSelection(
                        item = item,
                        itemPlayback = itemPlayback,
                        trackIndex = trackIndex,
                        type = type,
                    )
                val chosen =
                    result?.let {
                        itemPlaybackRepository.getChosenItemFromPlayback(item, result, plc, prefs)
                    }
                _state.update { it.copy(chosenStreams = chosen) }
            }
        }

        private var peopleInEpisodeJob: Job? = null
        private val peopleInEpisodeCache =
            CacheBuilder
                .newBuilder()
                .maximumSize(25)
                .build<UUID, Deferred<PeopleInItem>>()

        suspend fun lookupPeopleInEpisode(item: BaseItem) {
            peopleInEpisodeJob?.cancel()
            if (state.value.peopleInEpisode.itemId != item.id) {
                _state.update { it.copy(peopleInEpisode = PeopleInItem()) }
                val result =
                    peopleInEpisodeCache
                        .get(item.id) {
                            viewModelScope.async(JvDispatchers.IO) {
                                val list =
                                    api.userLibraryApi
                                        .getItem(item.id)
                                        .content.people
                                        ?.map { Person.fromDto(context, it, api) }
                                        .orEmpty()

                                PeopleInItem(item.id, list)
                            }
                        }
                peopleInEpisodeJob =
                    viewModelScope.launch(ExceptionHandler()) {
                        delay(250)
                        val peopleInEpisode = result.await()
                        _state.update { it.copy(peopleInEpisode = peopleInEpisode) }
                    }
            }
        }

        fun clearChosenStreams(
            item: BaseItem,
            chosenStreams: ChosenStreams?,
        ) {
            viewModelScope.launchIO {
                itemPlaybackRepository.deleteChosenStreams(chosenStreams)
                lookUpChosenTracks(item.id, item)
            }
        }

        fun deleteItem(item: BaseItem) {
            deleteItem(context, mediaManagementService, item) {
                viewModelScope.launchDefault {
                    if (item.type == BaseItemKind.SERIES) {
                        navigationManager.goBack()
                    } else if (seriesPageType == SeriesPageType.DETAILS) {
                        state.value.series.successValue?.let { series ->
                            val seasons = getSeasons(series, null).await()
                            if (seasons.isEmpty()) {
                                navigationManager.goBack()
                            } else {
                                _state.update { it.copy(seasons = seasons) }
                                // The deleted item may have been one of the shown episodes, or their season
                                loadSeasonEpisodes(position.value.seasonTabIndex.coerceAtMost(seasons.lastIndex), null, null)
                            }
                        }
                    } else {
                        position.value.let { (_, episodeIndex) ->
                            val eps = state.value.episodes as? EpisodeList.Success
                            if (eps != null) {
                                val pager = eps.episodes
                                val lastIndex = pager.lastIndex
                                pager.refreshPagesAfter(episodeIndex)
                                if (pager.isEmpty()) {
                                    navigationManager.goBack()
                                } else {
                                    if (episodeIndex == lastIndex) {
                                        // Deleted last episode, so need to move left
                                        _state.update {
                                            it.copy(
                                                episodes =
                                                    EpisodeList.Success(
                                                        eps.seasonId,
                                                        pager,
                                                        episodeIndex - 1,
                                                    ),
                                            )
                                        }
                                        position.update { it.copy(episodeRowIndex = episodeIndex - 1) }
                                    } else {
                                        _state.update {
                                            it.copy(
                                                episodes =
                                                    EpisodeList.Success(
                                                        eps.seasonId,
                                                        pager,
                                                        episodeIndex,
                                                    ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        suspend fun canDelete(item: BaseItem): Boolean = mediaManagementService.canDelete(item)

        fun canDelete(
            item: BaseItem,
            appPreferences: AppPreferences,
        ): Boolean = mediaManagementService.canDelete(item, appPreferences)
    }

sealed interface EpisodeList {
    data object Loading : EpisodeList

    data class Error(
        val message: String? = null,
        val exception: Throwable? = null,
    ) : EpisodeList {
        constructor(exception: Throwable) : this(null, exception)
    }

    data class Success(
        val seasonId: UUID,
        val episodes: ApiRequestPager<GetEpisodesRequest>,
        val initialEpisodeIndex: Int,
    ) : EpisodeList
}

data class PeopleInItem(
    val itemId: UUID? = null,
    val people: List<Person> = listOf(),
)

enum class SeriesPageType {
    DETAILS,
    OVERVIEW,
}

private fun checkNumberOrId(
    targetNum: Int?,
    targetId: UUID?,
    indexNumber: Int?,
    id: UUID?,
): Boolean = equalsNotNull(targetId, id) || equalsNotNull(indexNumber, targetNum)

private fun checkParent(
    parentId: UUID?,
    parentIndex: Int?,
    item: BaseItem?,
) = if (parentId != null || parentIndex != null) {
    equalsNotNull(parentId, item?.data?.parentId) ||
        equalsNotNull(parentIndex, item?.data?.parentIndexNumber)
} else {
    true
}

/**
 * Find the index in the [list] where the item's `indexNumber`==[targetNum] or `id`==[targetId]
 *
 * If the list is smaller than its page size, then the entire dataset is cached and
 * [BlockingList.indexOfBlocking] is used, otherwise this function calls [findIndexByNumberOrId]
 */
suspend fun findIndexByNumberOrIdFast(
    targetNum: Int?,
    targetId: UUID?,
    list: ApiRequestPager<*>,
    parentId: UUID?,
    parentIndex: Int?,
): Int =
    if (list.size <= list.pageSize) {
        Timber.v("Using findIndexByNumberOrIdFast indexOfBlocking method")
        list.indexOfBlocking {
            checkNumberOrId(targetNum, targetId, it?.indexNumber, it?.id) &&
                checkParent(parentId, parentIndex, it)
        }
    } else {
        findIndexByNumberOrId(
            targetNum,
            targetId,
            list as BlockingList<BaseItem?>,
            parentId,
            parentIndex,
        )
    }

/**
 * Find the index in the [list] where the item's `indexNumber`==[targetNum] or `id`==[targetId]
 *
 * This is necessary in cases where items are missing. E.g. if looking for episode 4 but
 * episodes 2 & 3 is missing, then the index in the list for episode 4 will be `1`.
 *
 * @param targetNum the 1-index season or episode number
 * @param targetId the season or episode ID
 *
 * @return the index within [list] that matches, or zero if no match is found
 */
suspend fun findIndexByNumberOrId(
    targetNum: Int?,
    targetId: UUID?,
    list: BlockingList<BaseItem?>,
    parentId: UUID? = null,
    parentIndex: Int? = null,
): Int {
    Timber.v("Using findIndexByNumberOrId")
    // Adjust for 1-based numbers
    val listIndex = targetNum?.minus(1)?.coerceAtLeast(0)
    val index =
        if (targetId != null && (targetNum == null || listIndex !in list.indices)) {
            // No hint info, so have to check everything
            list
                .indexOfBlocking {
                    checkNumberOrId(targetNum, targetId, it?.indexNumber, it?.id)
                }.coerceAtLeast(0)
        } else if (listIndex != null && listIndex in list.indices) {
            searchList(listIndex, targetNum, targetId, list, parentId, parentIndex)
        } else {
            0
        }
    return index
}

private suspend fun searchList(
    listIndex: Int,
    targetNum: Int,
    targetId: UUID?,
    list: BlockingList<BaseItem?>,
    parentId: UUID?,
    parentIndex: Int?,
): Int {
    var index = listIndex
    var item = list.getBlocking(index)
    if ((parentId != null || parentIndex != null) && !checkParent(parentId, parentIndex, item)) {
        var leftIndex = listIndex - 1
        var rightIndex = listIndex + 1
        // Search before & after to find an episode with the right parent
        while (leftIndex in list.indices || rightIndex in list.indices) {
            if (leftIndex in list.indices) {
                val left = list.getBlocking(leftIndex)
                if (checkParent(parentId, parentIndex, left)) {
                    index = leftIndex
                    break
                }
            }
            if (rightIndex in list.indices) {
                val right = list.getBlocking(rightIndex)
                if (checkParent(parentId, parentIndex, right)) {
                    index = rightIndex
                    break
                }
            }
            leftIndex--
            rightIndex++
        }
        // Search for the right episode starting from this new one
        item = list.getBlocking(index)
    }
    val num = item?.indexNumber
    if (num.lt(targetNum)) {
        for (i in listIndex + 1 until list.size) {
            val item = list.getBlocking(i)
            if (checkNumberOrId(targetNum, targetId, item?.indexNumber, item?.id) &&
                checkParent(parentId, parentIndex, item)
            ) {
                return i
            }
        }
        return 0
    } else if (num.gt(targetNum)) {
        for (i in listIndex - 1 downTo 0) {
            val item = list.getBlocking(i)
            if (checkNumberOrId(targetNum, targetId, item?.indexNumber, item?.id) &&
                checkParent(parentId, parentIndex, item)
            ) {
                return i
            }
        }
        return 0
    } else if (checkNumberOrId(targetNum, targetId, item?.indexNumber, item?.id) &&
        checkParent(parentId, parentIndex, item)
    ) {
        return index
    } else {
        return list
            .indexOfBlocking {
                checkNumberOrId(targetNum, targetId, it?.indexNumber, it?.id) &&
                    checkParent(parentId, parentIndex, item)
            }.coerceAtLeast(0)
    }
}

data class SeriesState(
    val series: DataLoadingState<BaseItem> = DataLoadingState.Pending,
    val seasons: List<BaseItem?> = emptyList(),
    val episodes: EpisodeList = EpisodeList.Loading,
    val trailers: List<Trailer> = emptyList(),
    val extras: List<ExtrasItem> = emptyList(),
    val people: List<Person> = emptyList(),
    val similar: List<BaseItem> = emptyList(),
    val canDeleteSeries: Boolean = false,
    val peopleInEpisode: PeopleInItem = PeopleInItem(),
    val chosenStreams: ChosenStreams? = null,
    val nextUp: BaseItem? = null,
    /** Title page: the episode whose file gives the format chips and the audio and subtitle languages */
    val formatEpisode: BaseItem? = null,
)
