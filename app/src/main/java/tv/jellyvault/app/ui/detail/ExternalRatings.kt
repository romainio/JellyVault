package tv.jellyvault.app.ui.detail

import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.internal.GeneratedComponentManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import tv.jellyvault.app.catalog.library.TmdbKey
import tv.jellyvault.app.catalog.mdblist.MdbListRatings
import tv.jellyvault.app.catalog.mdblist.TitleRatings
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.data.model.BaseItem
import tv.jellyvault.app.ui.components.ExternalRatingChips
import tv.jellyvault.app.ui.findActivity
import tv.jellyvault.app.util.JvDispatchers
import javax.inject.Inject

/**
 * The outside ratings of the opened title page: one MDBList lookup per title, cached a week; nothing without a key
 */
@HiltViewModel
class ExternalRatingsViewModel
    @Inject
    constructor(
        private val ratings: MdbListRatings,
    ) : ViewModel() {
        private val _state = MutableStateFlow<TitleRatings?>(null)
        val state: StateFlow<TitleRatings?> = _state.asStateFlow()

        private var loaded: TmdbKey? = null

        fun load(
            key: TmdbKey,
            imdbId: String?,
        ) {
            if (key == loaded || !ratings.isEnabled) return
            loaded = key
            viewModelScope.launch(JvDispatchers.IO) {
                // What is already on the device shows at once, then the lookup replaces it if the cache was old
                _state.value = ratings.cached(key)
                _state.value = ratings.ratings(key, imdbId)
            }
        }
    }

/**
 * IMDb, Rotten Tomatoes, Metacritic and Letterboxd chips of a title page, after its TMDB rating chip. Shows nothing
 * until an MDBList key is set, or when no site rates the title.
 */
@Composable
fun ExternalRatingsFor(
    mediaType: TmdbMediaType,
    tmdbId: Int?,
    imdbId: String?,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
    skipTomatoes: Boolean = false,
) {
    // Outside the app's Hilt activity (a page drawn alone in a test or preview) there is nothing to ask
    if (LocalContext.current.findActivity() !is GeneratedComponentManager<*>) return
    if (tmdbId == null && imdbId == null) return
    // Keyed by title: a page opened from another keeps its own ratings
    val viewModel: ExternalRatingsViewModel = hiltViewModel(key = "external-ratings-${mediaType.path}-$tmdbId-$imdbId")
    // A library title without a TMDB id is looked up by its IMDb id; the cache needs a key, the IMDb number is one
    val key = TmdbKey(mediaType, tmdbId ?: imdbId?.filter(Char::isDigit)?.toIntOrNull()?.let { -it } ?: return)
    LaunchedEffect(key, imdbId) { viewModel.load(key, imdbId) }
    val ratings by viewModel.state.collectAsState()
    // Capped so the chips after them ("To request") and the genres keep room; chips beyond it are left out whole
    ExternalRatingChips(ratings, modifier.widthIn(max = CHIPS_MAX_WIDTH), textStyle, skipTomatoes)
}

/** About three chips: with the year, runtime and TMDB chips, the line stays within the header column */
private val CHIPS_MAX_WIDTH = 240.dp

/** [ExternalRatingsFor] a Jellyfin movie or series, by the TMDB and IMDb ids of its metadata */
@Composable
fun ExternalRatingsFor(
    item: BaseItem,
    mediaType: TmdbMediaType,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
) {
    val ids = item.data.providerIds
    ExternalRatingsFor(
        mediaType = mediaType,
        tmdbId = ids?.get("Tmdb")?.toIntOrNull(),
        imdbId = ids?.get("Imdb")?.takeIf { it.startsWith("tt") },
        textStyle = textStyle,
        modifier = modifier,
        // Jellyfin's own Rotten Tomatoes chip is already on the line
        skipTomatoes = item.data.criticRating != null,
    )
}
