package tv.jellyvault.app.ui.search

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import tv.jellyvault.app.R
import tv.jellyvault.app.catalog.CatalogGenre
import tv.jellyvault.app.catalog.GenreArt
import tv.jellyvault.app.catalog.GenreArtKey
import tv.jellyvault.app.catalog.genresByTaste
import tv.jellyvault.app.catalog.taste.TasteAffinityStore
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.data.ServerRepository
import tv.jellyvault.app.ui.components.GenreTile
import tv.jellyvault.app.ui.components.RequestGenreArt
import tv.jellyvault.app.ui.components.SegmentedSwitch
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.util.JvDispatchers
import javax.inject.Inject
import javax.inject.Singleton

/** Movies or Series on the search page's genres: kept while the app runs, so coming back to search shows the same kind */
@Singleton
class SearchGenreKind
    @Inject
    constructor() {
        val kind = MutableStateFlow(TmdbMediaType.MOVIE)
    }

/** The genres of the empty search page: the chosen kind, the user's favourite genres first, and their pictures */
@HiltViewModel
class SearchGenresViewModel
    @Inject
    constructor(
        private val art: GenreArt,
        private val memory: SearchGenreKind,
        private val affinityStore: TasteAffinityStore,
        private val serverRepository: ServerRepository,
    ) : ViewModel() {
        val pictures = art.pictures
        val kind: StateFlow<TmdbMediaType> = memory.kind.asStateFlow()

        /** Null until the saved taste is read (a few milliseconds), so the tiles never reorder under the user's eyes */
        private val affinity = MutableStateFlow<Map<Int, Double>?>(null)

        val genres: StateFlow<List<CatalogGenre>?> =
            combine(memory.kind, affinity) { kind, affinity -> affinity?.let { genresByTaste(kind, it) } }
                .stateIn(viewModelScope, SharingStarted.Eagerly, null)

        init {
            viewModelScope.launch {
                affinity.value =
                    try {
                        withContext(JvDispatchers.IO) { serverRepository.currentUser?.id?.let { affinityStore.load(it) } }.orEmpty()
                    } catch (e: Exception) {
                        Timber.w(e, "No taste for the search genres")
                        emptyMap()
                    }
            }
        }

        fun setKind(kind: TmdbMediaType) {
            memory.kind.value = kind
        }

        fun load(key: GenreArtKey) {
            viewModelScope.launch { art.load(key) }
        }
    }

/** The two kinds the switch offers, in its order */
private val KINDS = listOf(TmdbMediaType.MOVIE, TmdbMediaType.TV)

/** Three tiles a line beside the keyboard: as wide as about four posters of the results grid that replaces them */
internal const val SEARCH_GENRE_COLUMNS = 3

/** Room around the tiles, inside the grid, so a focused tile can grow and glow without being cut */
private val GridPaddingVertical = 12.dp
private val GridPaddingHorizontal = 8.dp

@Composable
fun SearchGenreGrid(
    onClickGenre: (CatalogGenre, TmdbMediaType) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    viewModel: SearchGenresViewModel = hiltViewModel(),
) {
    val pictures by viewModel.pictures.collectAsState()
    val kind by viewModel.kind.collectAsState()
    val genres by viewModel.genres.collectAsState()
    SearchGenreGrid(
        kind = kind,
        genres = genres,
        pictures = pictures,
        onRequestPicture = viewModel::load,
        onKindChange = viewModel::setKind,
        onClickGenre = onClickGenre,
        focusRequester = focusRequester,
        modifier = modifier,
    )
}

/**
 * "Browse by genre" with a Movies / Series switch beside it, then every genre of that kind as picture tiles. The
 * grid scrolls; Up from its first line goes to the switch, whatever sits above the page.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SearchGenreGrid(
    kind: TmdbMediaType,
    genres: List<CatalogGenre>?,
    pictures: Map<GenreArtKey, String>,
    onRequestPicture: (GenreArtKey) -> Unit,
    onKindChange: (TmdbMediaType) -> Unit,
    onClickGenre: (CatalogGenre, TmdbMediaType) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    switchFocusRequesters: List<FocusRequester> = remember { List(KINDS.size) { FocusRequester() } },
) {
    val switchFocusRequester = switchFocusRequesters[KINDS.indexOf(kind)]
    Column(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 4.dp),
        ) {
            Text(
                text = stringResource(R.string.jv_browse_by_genre),
                style = MaterialTheme.typography.titleLarge,
                color = JvColors.Text,
                modifier = Modifier.weight(1f),
            )
            SegmentedSwitch(
                options = listOf(stringResource(R.string.jv_genres_movies), stringResource(R.string.jv_genres_series)),
                selectedIndex = KINDS.indexOf(kind),
                onSelect = { onKindChange(KINDS[it]) },
                focusRequesters = switchFocusRequesters,
            )
        }
        val marginPx = with(LocalDensity.current) { GridPaddingVertical.toPx() }
        val bringIntoView = remember(marginPx) { MarginBringIntoViewSpec(marginPx) }
        CompositionLocalProvider(LocalBringIntoViewSpec provides bringIntoView) {
            // A new grid per kind: it starts at the top, and the focus restorer never points at a tile of the other kind
            key(kind) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(SEARCH_GENRE_COLUMNS),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(horizontal = GridPaddingHorizontal, vertical = GridPaddingVertical),
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).focusRestorer(),
                ) {
                    itemsIndexed(genres.orEmpty(), key = { _, genre -> genre.name }) { index, genre ->
                        val artKey = GenreArtKey(genre, kind)
                        RequestGenreArt(artKey, onRequestPicture)
                        GenreTile(
                            genre = genre,
                            imageUrl = pictures[artKey],
                            onClick = { onClickGenre(genre, kind) },
                            modifier =
                                Modifier
                                    .height(75.dp)
                                    .then(
                                        if (index < SEARCH_GENRE_COLUMNS) {
                                            Modifier.focusProperties { up = switchFocusRequester }
                                        } else {
                                            Modifier
                                        },
                                    ),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Scrolls the grid only when the focused tile would touch an edge, and then keeps [margin] between them: the default
 * brought the tile flush with the edge, where its focus ring and light were cut off
 */
internal class MarginBringIntoViewSpec(
    private val margin: Float,
) : BringIntoViewSpec {
    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float,
    ): Float {
        val start = offset - margin
        val end = offset + size + margin
        return when {
            start < 0f -> start
            end > containerSize -> minOf(end - containerSize, start)
            else -> 0f
        }
    }
}
