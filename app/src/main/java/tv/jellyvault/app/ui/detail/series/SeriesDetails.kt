package tv.jellyvault.app.ui.detail.series

import android.content.res.Resources
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.extensions.ticks
import org.jellyfin.sdk.model.serializer.toUUID
import tv.jellyvault.app.R
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.data.ChosenStreams
import tv.jellyvault.app.data.ExtrasItem
import tv.jellyvault.app.data.model.BaseItem
import tv.jellyvault.app.data.model.Person
import tv.jellyvault.app.data.model.Trailer
import tv.jellyvault.app.preferences.UserPreferences
import tv.jellyvault.app.services.TrailerService
import tv.jellyvault.app.ui.Cards
import tv.jellyvault.app.ui.RequestOrRestoreFocus
import tv.jellyvault.app.ui.cards.ExtrasRow
import tv.jellyvault.app.ui.cards.ItemRow
import tv.jellyvault.app.ui.cards.SeasonCard
import tv.jellyvault.app.ui.components.ButtonStyle
import tv.jellyvault.app.ui.components.ConfirmDialog
import tv.jellyvault.app.ui.components.ContextMenu
import tv.jellyvault.app.ui.components.ContextMenuActions
import tv.jellyvault.app.ui.components.ContextMenuDialog
import tv.jellyvault.app.ui.components.DeleteButton
import tv.jellyvault.app.ui.components.DialogItem
import tv.jellyvault.app.ui.components.DialogParams
import tv.jellyvault.app.ui.components.ErrorMessage
import tv.jellyvault.app.ui.components.ExpandablePlayButton
import tv.jellyvault.app.ui.components.HeaderUtils
import tv.jellyvault.app.ui.components.LoadingPage
import tv.jellyvault.app.ui.components.LoadingSkeleton
import tv.jellyvault.app.ui.components.MoreButton
import tv.jellyvault.app.ui.components.Optional
import tv.jellyvault.app.ui.components.OverviewText
import tv.jellyvault.app.ui.components.QuickDetails
import tv.jellyvault.app.ui.components.TitleOrLogo
import tv.jellyvault.app.ui.components.TrailerButton
import tv.jellyvault.app.ui.components.VideoStreamDetails
import tv.jellyvault.app.ui.components.rememberBackAction
import tv.jellyvault.app.ui.data.AddPlaylistViewModel
import tv.jellyvault.app.ui.data.ItemDetailsDialog
import tv.jellyvault.app.ui.data.ItemDetailsDialogInfo
import tv.jellyvault.app.ui.detail.CastDialog
import tv.jellyvault.app.ui.detail.DETAIL_OVERVIEW_LINES
import tv.jellyvault.app.ui.detail.ExternalRatingsFor
import tv.jellyvault.app.ui.detail.PlaylistDialog
import tv.jellyvault.app.ui.detail.movie.ResumeMeter
import tv.jellyvault.app.ui.detail.rate.RateButton
import tv.jellyvault.app.ui.dot
import tv.jellyvault.app.ui.letNotEmpty
import tv.jellyvault.app.ui.nav.BackdropGeometry
import tv.jellyvault.app.ui.nav.Destination
import tv.jellyvault.app.ui.nav.DimBackdrop
import tv.jellyvault.app.ui.nav.isScrolledToRows
import tv.jellyvault.app.ui.rememberInt
import tv.jellyvault.app.ui.seriesProductionYears
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.util.DataLoadingState
import tv.jellyvault.app.util.ExceptionHandler
import java.util.UUID
import kotlin.time.Duration

@Composable
fun SeriesDetails(
    preferences: UserPreferences,
    destination: Destination.MediaItem,
    modifier: Modifier = Modifier,
    viewModel: SeriesViewModel =
        hiltViewModel<SeriesViewModel, SeriesViewModel.Factory>(
            creationCallback = {
                it.create(destination.itemId, null, SeriesPageType.DETAILS)
            },
        ),
    playlistViewModel: AddPlaylistViewModel = hiltViewModel(),
) {
    val context = LocalContext.current

    val state by viewModel.state.collectAsState()
    val playlistState by playlistViewModel.playlistState.collectAsState()

    var overviewDialog by remember { mutableStateOf<ItemDetailsDialogInfo?>(null) }
    var showContextMenu by remember { mutableStateOf<ContextMenu?>(null) }
    var showCast by remember { mutableStateOf(false) }

    var showWatchConfirmation by remember { mutableStateOf(false) }
    var showPlaylistDialog by remember { mutableStateOf<Optional<UUID>>(Optional.absent()) }

    val contextActions =
        remember {
            ContextMenuActions(
                navigateTo = viewModel::navigateTo,
                onClickWatch = { itemId, watched ->
                    if (itemId == destination.itemId) {
                        // Confirm if marking whole series
                        showWatchConfirmation = true
                    } else {
                        viewModel.setWatched(itemId, watched, null)
                    }
                },
                onClickFavorite = { itemId, favorite ->
                    viewModel.setFavorite(itemId, favorite, null)
                },
                onClickAddPlaylist = { itemId ->
                    playlistViewModel.loadPlaylists()
                    showPlaylistDialog = Optional.present(itemId)
                },
                onSendMediaInfo = viewModel.serverReportService::sendMediaReportFor,
                onDeleteItem = viewModel::deleteItem,
                onChooseVersion = { item, source ->
                    viewModel.savePlayVersion(
                        item,
                        source.id!!.toUUID(),
                    )
                },
                onChooseTracks = { result ->
                    viewModel.saveTrackSelection(
                        result.item,
                        result.itemPlayback,
                        result.trackIndex,
                        result.streamType,
                    )
                },
                onShowOverview = { overviewDialog = ItemDetailsDialogInfo(it) },
                onClearChosenStreams = {},
                onShowCast = { showCast = true },
                castForItemId = destination.itemId,
            )
        }

    LifecycleResumeEffect(destination.itemId) {
        viewModel.refresh()

        onPauseOrDispose {
            viewModel.release()
        }
    }

    when (val st = state.series) {
        is DataLoadingState.Error -> {
            ErrorMessage(st, modifier, onBack = rememberBackAction())
        }

        DataLoadingState.Loading,
        DataLoadingState.Pending,
        -> {
            LoadingPage(modifier, skeleton = LoadingSkeleton.TITLE)
        }

        is DataLoadingState.Success<BaseItem> -> {
            LifecycleResumeEffect(destination.itemId) {
                viewModel.onResumePage()

                onPauseOrDispose {}
            }
            val series = st.data
            val played = series.data.userData?.played ?: false
            // Only a season change redraws the page; the focused episode is read when the row is (re)built
            val seasonIndex by remember { viewModel.position.map { it.seasonTabIndex }.distinctUntilChanged() }
                .collectAsState(viewModel.position.value.seasonTabIndex)
            SeriesDetailsContent(
                preferences = preferences,
                series = series,
                seasons = state.seasons,
                episodes = remember(state.episodes) { state.episodes.toRowState() },
                selectedSeasonIndex = seasonIndex,
                episodeIndex = viewModel.position.value.episodeRowIndex,
                trailers = state.trailers,
                extras = state.extras,
                people = state.people,
                similar = state.similar,
                canDelete = state.canDeleteSeries,
                nextUp = state.nextUp,
                formatEpisode = state.formatEpisode,
                chosenStreams = state.chosenStreams?.takeIf { it.itemId == state.formatEpisode?.id },
                modifier = modifier,
                onClickItem = { index, item ->
                    viewModel.navigateTo(item.destination())
                },
                // A season's menu: play, shuffle, mark watched, and "Go To" its full episode page (SeriesOverview)
                onLongClickItem = { index, season ->
                    showContextMenu =
                        ContextMenu.ForBaseItem(
                            fromLongClick = true,
                            item = season,
                            chosenStreams = null,
                            showGoTo = true,
                            showStreamChoices = false,
                            canDelete = viewModel.canDelete(season, preferences.appPreferences),
                            canRemoveContinueWatching = false,
                            canRemoveNextUp = false,
                            actions = contextActions,
                        )
                },
                onSelectSeason = viewModel::selectSeason,
                onFocusEpisode = { index ->
                    viewModel.position.update { it.copy(episodeRowIndex = index) }
                },
                // Same as on the episode page: plays from where the episode stopped
                onClickEpisode = { _, episode ->
                    viewModel.navigateTo(Destination.Playback(episode.id, episode.resumeMs))
                },
                onLongClickEpisode = { _, episode ->
                    showContextMenu =
                        ContextMenu.ForBaseItem(
                            fromLongClick = true,
                            item = episode,
                            chosenStreams = state.chosenStreams?.takeIf { it.itemId == episode.id },
                            showGoTo = false,
                            showStreamChoices = true,
                            canDelete = viewModel.canDelete(episode, preferences.appPreferences),
                            canRemoveContinueWatching = false,
                            canRemoveNextUp = false,
                            actions = contextActions,
                        )
                },
                overviewOnClick = {
                    overviewDialog = ItemDetailsDialogInfo(series)
                },
                playOnClick = viewModel::playNextUp,
                trailerOnClick = {
                    TrailerService.onClick(context, it, viewModel::navigateTo)
                },
                onClickExtra = { _, extra ->
                    viewModel.navigateTo(extra.destination)
                },
                onShowContextMenu = {
                    showContextMenu = it
                },
                actions = contextActions,
            )
            if (showWatchConfirmation) {
                ConfirmDialog(
                    title = series.name ?: "",
                    body =
                        stringResource(if (played) R.string.mark_entire_series_as_unplayed else R.string.mark_entire_series_as_played),
                    onCancel = {
                        showWatchConfirmation = false
                    },
                    onConfirm = {
                        viewModel.setWatchedSeries(!played)
                        showWatchConfirmation = false
                    },
                )
            }
        }
    }
    showContextMenu?.let { contextMenu ->
        ContextMenuDialog(
            onDismissRequest = { showContextMenu = null },
            getMediaSource = viewModel.streamChoiceService::chooseSource,
            contextMenu = contextMenu,
            preferredSubtitleLanguage = null,
        )
    }
    if (showCast && state.people.isNotEmpty()) {
        CastDialog(
            people = state.people,
            onClickPerson = {
                showCast = false
                viewModel.navigateTo(Destination.MediaItem(it.id, BaseItemKind.PERSON))
            },
            onDismiss = { showCast = false },
        )
    }
    overviewDialog?.let { info ->
        ItemDetailsDialog(
            info = info,
            showFilePath = false,
            onDismissRequest = { overviewDialog = null },
        )
    }
    showPlaylistDialog.compose { itemId ->
        PlaylistDialog(
            title = stringResource(R.string.add_to_playlist),
            state = playlistState,
            onDismissRequest = { showPlaylistDialog.makeAbsent() },
            onClick = {
                playlistViewModel.addToPlaylist(it.id, itemId)
                showPlaylistDialog.makeAbsent()
            },
            createEnabled = true,
            onCreatePlaylist = {
                playlistViewModel.createPlaylistAndAddItem(it, itemId)
                showPlaylistDialog.makeAbsent()
            },
            onSearch = playlistViewModel::loadPlaylists,
            elevation = 3.dp,
        )
    }
}

private const val HEADER_ROW = 0
private const val SEASONS_ROW = HEADER_ROW + 1
private const val EPISODES_ROW = SEASONS_ROW + 1
private const val SIMILAR_ROW = EPISODES_ROW + 1
private const val EXTRAS_ROW = SIMILAR_ROW + 1

/**
 * The series title page, top to bottom: the header and its buttons, the season switcher and the
 * shown season's episodes, titles in the same genre, then the facts panel (who made it, cast, languages)
 */
@Composable
fun SeriesDetailsContent(
    preferences: UserPreferences,
    series: BaseItem,
    seasons: List<BaseItem?>,
    episodes: EpisodeRowState,
    selectedSeasonIndex: Int,
    episodeIndex: Int,
    similar: List<BaseItem>,
    trailers: List<Trailer>,
    extras: List<ExtrasItem>,
    people: List<Person>,
    canDelete: Boolean,
    onClickItem: (Int, BaseItem) -> Unit,
    onLongClickItem: (Int, BaseItem) -> Unit,
    onSelectSeason: (Int) -> Unit,
    onFocusEpisode: (Int) -> Unit,
    onClickEpisode: (Int, BaseItem) -> Unit,
    onLongClickEpisode: (Int, BaseItem) -> Unit,
    overviewOnClick: () -> Unit,
    playOnClick: () -> Unit,
    trailerOnClick: (Trailer) -> Unit,
    onClickExtra: (Int, ExtrasItem) -> Unit,
    onShowContextMenu: (ContextMenu) -> Unit,
    actions: ContextMenuActions,
    modifier: Modifier = Modifier,
    nextUp: BaseItem? = null,
    formatEpisode: BaseItem? = null,
    chosenStreams: ChosenStreams? = null,
) {
    // Rows scrolled over the image: darken it so the posters and their titles stay readable
    val listState = rememberLazyListState()
    // (the backdrop service is not there in previews and tests)
    if (!LocalInspectionMode.current) {
        val scrolledToRows by remember { derivedStateOf { listState.isScrolledToRows() } }
        DimBackdrop(if (scrolledToRows) BackdropGeometry.DIM_ROWS else 0f)
    }
    val scope = rememberCoroutineScope()
    val bringIntoViewRequester = remember { BringIntoViewRequester() }

    var position by rememberInt()
    val focusRequesters = remember { List(EXTRAS_ROW + 1) { FocusRequester() } }
    val playFocusRequester = remember { FocusRequester() }
    RequestOrRestoreFocus(focusRequesters.getOrNull(position))
    val headerOnFocus: (FocusState) -> Unit = {
        if (it.isFocused) {
            scope.launch(ExceptionHandler()) {
                bringIntoViewRequester.bringIntoView()
            }
        }
    }
    val facts = rememberSeriesFacts(people, formatEpisode)

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            SeriesDetailsHeader(
                series = series,
                seasonCount = seasons.size,
                chosenStreams = chosenStreams,
                numberOfVersions = formatEpisode?.data?.mediaSourceCount ?: 0,
                showLogo = preferences.appPreferences.interfacePreferences.showLogos,
                overviewOnClick = overviewOnClick,
                bringIntoViewRequester = bringIntoViewRequester,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(bringIntoViewRequester)
                        .padding(top = HeaderUtils.topPadding, bottom = 16.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier =
                    Modifier
                        .padding(start = HeaderUtils.startPadding)
                        .focusRequester(focusRequesters[HEADER_ROW])
                        .focusRestorer(playFocusRequester)
                        .focusGroup()
                        .padding(bottom = 16.dp),
            ) {
                // "Resume S1 E4" / "Play S1 E1": the button names the episode it plays
                val episodeTag =
                    nextUp?.let {
                        listOfNotNull(
                            it.data.parentIndexNumber?.let { n ->
                                "S$n"
                            },
                            it.data.indexNumber?.let { n -> "É$n" },
                        ).joinToString(" ")
                    }
                ExpandablePlayButton(
                    title =
                        when {
                            episodeTag.isNullOrBlank() -> {
                                stringResource(R.string.play)
                            }

                            (nextUp?.playbackPosition ?: Duration.ZERO) > Duration.ZERO -> {
                                stringResource(
                                    R.string.jv_resume_episode,
                                    episodeTag,
                                )
                            }

                            else -> {
                                stringResource(R.string.jv_play_episode, episodeTag)
                            }
                        },
                    icon = { Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(28.dp)) },
                    style = ButtonStyle.Primary,
                    onClick = {
                        position = HEADER_ROW
                        playOnClick.invoke()
                    },
                    modifier =
                        Modifier
                            .focusRequester(playFocusRequester)
                            .onFocusChanged(headerOnFocus)
                            .testTag("series_play"),
                )
                // Shuffle is in the More menu (the series' own menu has it), keeping the button row short
                if (trailers.isNotEmpty()) {
                    TrailerButton(
                        trailers = trailers,
                        trailerOnClick = trailerOnClick,
                        modifier = Modifier.onFocusChanged(headerOnFocus),
                    )
                }
                series.data.providerIds?.get("Tmdb")?.toIntOrNull()?.let { tmdbId ->
                    RateButton(
                        TmdbMediaType.TV,
                        tmdbId,
                        Modifier.onFocusChanged(headerOnFocus),
                    )
                }
                // Watched, favorite, shuffle and delete are in the More menu, like on a movie
                MoreButton(
                    onClick = {
                        onShowContextMenu(
                            ContextMenu.ForBaseItem(
                                fromLongClick = false,
                                item = series,
                                chosenStreams = null,
                                showGoTo = false,
                                showStreamChoices = false,
                                canDelete = canDelete,
                                canRemoveContinueWatching = false,
                                canRemoveNextUp = false,
                                actions = actions,
                                asOptionsSheet = true,
                            ),
                        )
                    },
                    modifier = Modifier.onFocusChanged(headerOnFocus),
                )
            }
            // Where the next episode stopped, under the buttons
            val runtime = nextUp?.data?.runTimeTicks?.ticks
            val resumePosition = nextUp?.playbackPosition ?: Duration.ZERO
            if (runtime != null && resumePosition > Duration.ZERO && runtime > resumePosition) {
                ResumeMeter(position = resumePosition, runtime = runtime, modifier = Modifier.padding(start = 16.dp, bottom = 16.dp))
            }
        }
        if (seasons.isNotEmpty()) {
            item {
                // On the TV the focused season or episode scrolls to a third of the screen (the platform's pivot):
                // the switcher and the episodes then show together, and the facts under the similar titles
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SeasonSwitcher(
                        seasons = seasons,
                        selectedIndex = selectedSeasonIndex,
                        onSelect = {
                            position = SEASONS_ROW
                            onSelectSeason(it)
                        },
                        onLongClick = { index, season ->
                            position = SEASONS_ROW
                            onLongClickItem(index, season)
                        },
                        modifier =
                            Modifier
                                .padding(start = 16.dp)
                                .focusRequester(focusRequesters[SEASONS_ROW]),
                    )
                    EpisodeRow(
                        episodes = episodes,
                        startIndex = episodeIndex,
                        onFocus = onFocusEpisode,
                        onClick = { index, episode ->
                            position = EPISODES_ROW
                            onClickEpisode(index, episode)
                        },
                        onLongClick = { index, episode ->
                            position = EPISODES_ROW
                            onLongClickEpisode(index, episode)
                        },
                        modifier = Modifier.focusRequester(focusRequesters[EPISODES_ROW]),
                    )
                }
            }
        }
        if (similar.isNotEmpty()) {
            item {
                ItemRow(
                    title = stringResource(R.string.more_like_this),
                    items = similar,
                    onClickItem = { index, item ->
                        position = SIMILAR_ROW
                        onClickItem.invoke(index, item)
                    },
                    onLongClickItem = { index, item ->
                        position = SIMILAR_ROW
                        if (!item.isRemote) {
                            onShowContextMenu.invoke(
                                ContextMenu.ForBaseItem(
                                    fromLongClick = true,
                                    item = item,
                                    chosenStreams = null,
                                    showGoTo = true,
                                    showStreamChoices = false,
                                    canDelete = false,
                                    canRemoveContinueWatching = false,
                                    canRemoveNextUp = false,
                                    actions = actions,
                                ),
                            )
                        }
                    },
                    cardContent = { index, item, mod, onClick, onLongClick ->
                        SeasonCard(
                            item = item,
                            onClick = onClick,
                            onLongClick = onLongClick,
                            modifier = mod,
                            showImageOverlay = true,
                            imageHeight = Cards.height2x3,
                            imageWidth = Dp.Unspecified,
                        )
                    },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequesters[SIMILAR_ROW]),
                )
            }
        }
        // Rare on a series (making-of, interviews): kept under the similar titles rather than dropped
        if (extras.isNotEmpty()) {
            item {
                ExtrasRow(
                    extras = extras,
                    onClickItem = { index, item ->
                        position = EXTRAS_ROW
                        onClickExtra.invoke(index, item)
                    },
                    onLongClickItem = { _, _ -> },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequesters[EXTRAS_ROW]),
                )
            }
        }
        if (facts.isNotEmpty()) {
            item {
                FactsPanel(
                    facts = facts,
                    modifier = Modifier.padding(start = 16.dp, top = 8.dp),
                )
            }
        }
    }
}

/** One line of details: the years, the number of seasons, then the rating chips */
@Composable
fun SeriesDetailsHeader(
    series: BaseItem,
    seasonCount: Int,
    chosenStreams: ChosenStreams?,
    numberOfVersions: Int,
    showLogo: Boolean,
    overviewOnClick: () -> Unit,
    bringIntoViewRequester: BringIntoViewRequester,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val dto = series.data
    val details =
        remember(series, seasonCount, resources) {
            series.ui.quickDetails.copy(
                basic =
                    buildAnnotatedString {
                        val parts =
                            listOfNotNull(
                                dto.seriesProductionYears?.takeIf { it.isNotBlank() },
                                seasonCount.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.jv_season_count, it, it) },
                            )
                        parts.forEachIndexed { index, part ->
                            append(part)
                            if (index != parts.lastIndex) dot()
                        }
                    },
            )
        }
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier,
    ) {
        TitleOrLogo(
            item = series,
            showLogo = showLogo,
            modifier =
                Modifier
                    .fillMaxWidth(.75f)
                    .padding(start = HeaderUtils.startPadding),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth(.60f),
        ) {
            // Same line as a movie's: details and rating chips, then the genres in a softer colour
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(start = HeaderUtils.startPadding, top = 10.dp, bottom = 6.dp),
            ) {
                QuickDetails(
                    details,
                    null,
                    textStyle = MaterialTheme.typography.bodyLarge,
                )
                ExternalRatingsFor(series, TmdbMediaType.TV, MaterialTheme.typography.bodyLarge)
                dto.genres?.letNotEmpty {
                    Text(
                        text = it.take(3).joinToString(", "),
                        style = MaterialTheme.typography.bodyLarge,
                        color = JvColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
            dto.overview?.let { overview ->
                OverviewText(
                    overview = overview,
                    maxLines = DETAIL_OVERVIEW_LINES,
                    onClick = overviewOnClick,
                    textBoxHeight = Dp.Unspecified,
                    modifier =
                        Modifier.onFocusChanged {
                            if (it.isFocused) {
                                scope.launch(ExceptionHandler()) {
                                    bringIntoViewRequester.bringIntoView()
                                }
                            }
                        },
                )
            }
            // Format chips of the episode the play button names (4K, Dolby Vision, Atmos, languages)
            if (chosenStreams != null) {
                VideoStreamDetails(
                    chosenStreams = chosenStreams,
                    numberOfVersions = numberOfVersions,
                    modifier = Modifier.padding(start = HeaderUtils.startPadding, top = 8.dp),
                )
            }
        }
    }
}

fun buildDialogForSeason(
    resources: Resources,
    s: BaseItem,
    canDelete: Boolean,
    onClickItem: (BaseItem) -> Unit,
    markPlayed: (Boolean) -> Unit,
    onClickPlay: (Boolean) -> Unit,
    onClickDelete: (BaseItem) -> Unit,
): DialogParams {
    val items =
        buildList {
            add(
                DialogItem(resources.getString(R.string.go_to), Icons.Default.PlayArrow) {
                    onClickItem.invoke(s)
                },
            )
            if (s.data.userData?.played == true) {
                add(
                    DialogItem(resources.getString(R.string.mark_unwatched), R.string.fa_eye) {
                        markPlayed.invoke(false)
                    },
                )
            } else {
                add(
                    DialogItem(resources.getString(R.string.mark_watched), R.string.fa_eye_slash) {
                        markPlayed.invoke(true)
                    },
                )
            }
            add(
                DialogItem(
                    resources.getString(R.string.play),
                    Icons.Default.PlayArrow,
                ) {
                    onClickPlay.invoke(false)
                },
            )
            add(
                DialogItem(
                    resources.getString(R.string.shuffle),
                    R.string.fa_shuffle,
                ) {
                    onClickPlay.invoke(true)
                },
            )
            if (canDelete) {
                add(
                    DialogItem(
                        resources.getString(R.string.delete),
                        Icons.Default.Delete,
                        iconColor = JvColors.Danger,
                    ) {
                        onClickDelete.invoke(s)
                    },
                )
            }
        }
    return DialogParams(
        title = s.name ?: resources.getString(R.string.tv_season),
        fromLongClick = true,
        items = items,
    )
}
