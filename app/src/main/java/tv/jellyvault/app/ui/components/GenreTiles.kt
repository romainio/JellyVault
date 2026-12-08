package tv.jellyvault.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import tv.jellyvault.app.R
import tv.jellyvault.app.catalog.CatalogGenre
import tv.jellyvault.app.catalog.GenreArt
import tv.jellyvault.app.catalog.GenreArtKey
import tv.jellyvault.app.catalog.browsableGenres
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.ui.cards.ItemRowTitle
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.ui.theme.jv.JvFocus
import tv.jellyvault.app.ui.theme.jv.JvShapes
import tv.jellyvault.app.ui.theme.jv.lightGlow
import tv.jellyvault.app.ui.theme.jv.shimmer
import javax.inject.Inject

/** Hands the genre tiles their pictures; the pictures outlive the screen (see [GenreArt]) */
@HiltViewModel
class GenreArtViewModel
    @Inject
    constructor(
        private val art: GenreArt,
    ) : ViewModel() {
        val pictures = art.pictures

        fun load(key: GenreArtKey) {
            viewModelScope.launch { art.load(key) }
        }
    }

/** Dark at the bottom so the name reads on any picture */
private val TileShade = JvColors.Night.copy(alpha = 0.84f)

/** The picture shows through a little dimmed and a bit more saturated, so the tiles look rich but the name stays readable */
private const val PICTURE_ALPHA = 0.72f
private const val PICTURE_SATURATION = 1.3f

/** Slow enough to read as the picture arriving, not as a flash */
private const val PICTURE_FADE_MILLIS = 400

private val PictureFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(PICTURE_SATURATION) })

private val BottomShade = Brush.verticalGradient(0.2f to Color.Transparent, 1f to TileShade)

/** Glass: a brighter top edge fading down, like light on a pane */
private val GlassEdgeBorder =
    Border(BorderStroke(1.dp, Brush.verticalGradient(listOf(JvColors.GlassEdge, Color.Transparent))), shape = JvShapes.Landscape)

private val FocusRing = Border(BorderStroke(JvFocus.BORDER, JvColors.Text), shape = JvShapes.Landscape)

/**
 * A tile naming a genre over a picture of one of its titles. Without a picture (still loading, offline, no TMDB token)
 * it is a plain glass tile. Focused: bigger, a white ring and a soft light around it; it never moves.
 */
@Composable
fun GenreTile(
    genre: CatalogGenre,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val density = LocalDensity.current
    val nameShadow = remember(density) { with(density) { Shadow(TileShade, Offset(0f, 1.dp.toPx()), blurRadius = 8.dp.toPx()) } }
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = ClickableSurfaceDefaults.shape(JvShapes.Landscape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = JvFocus.BUTTON_SCALE),
        // The soft light is lightGlow's real blur, not an elevation shadow
        glow = ClickableSurfaceDefaults.glow(),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = JvColors.Glass,
                contentColor = JvColors.Text,
                focusedContainerColor = JvColors.Glass,
                focusedContentColor = JvColors.Text,
                pressedContainerColor = JvColors.GlassStrong,
                pressedContentColor = JvColors.Text,
            ),
        border =
            ClickableSurfaceDefaults.border(
                border = GlassEdgeBorder,
                focusedBorder = FocusRing,
                pressedBorder = FocusRing,
            ),
        modifier = modifier.lightGlow(focused, corner = 12.dp, hollowScale = JvFocus.BUTTON_SCALE),
    ) {
        var imageLoaded by remember(imageUrl) { mutableStateOf(false) }
        // The shimmer shows while the picture is on its way
        Box(modifier = Modifier.fillMaxSize().shimmer(active = imageUrl != null && !imageLoaded)) {
            if (imageUrl != null) {
                val context = LocalContext.current
                // Previews have no clock to run the fade: they show the picture at once
                val fade = !LocalInspectionMode.current
                AsyncImage(
                    model =
                        remember(imageUrl, fade) {
                            ImageRequest
                                .Builder(context)
                                .data(imageUrl)
                                .crossfade(if (fade) PICTURE_FADE_MILLIS else 0)
                                .build()
                        },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = PICTURE_ALPHA,
                    colorFilter = PictureFilter,
                    onSuccess = { imageLoaded = true },
                    onError = { imageLoaded = true },
                    modifier = Modifier.fillMaxSize(),
                )
                Box(Modifier.fillMaxSize().background(BottomShade))
            }
            Text(
                text = stringResource(genre.titleRes),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, shadow = nameShadow),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
            )
        }
    }
}

/** Asks for the picture of a tile once it is composed (on screen), so off-screen genres cost nothing */
@Composable
fun RequestGenreArt(
    key: GenreArtKey,
    onRequest: (GenreArtKey) -> Unit,
) {
    LaunchedEffect(key) { onRequest(key) }
}

/**
 * Last row of the movie and series libraries: every genre of that kind, each opening its own endless page
 */
@Composable
fun GenreTilesRow(
    mediaType: TmdbMediaType,
    onClickGenre: (CatalogGenre) -> Unit,
    modifier: Modifier = Modifier,
    art: GenreArtViewModel = hiltViewModel(),
) {
    val pictures by art.pictures.collectAsState()
    GenreTilesRow(
        mediaType = mediaType,
        pictures = pictures,
        onRequestPicture = art::load,
        onClickGenre = onClickGenre,
        modifier = modifier,
    )
}

@Composable
fun GenreTilesRow(
    mediaType: TmdbMediaType,
    pictures: Map<GenreArtKey, String>,
    onRequestPicture: (GenreArtKey) -> Unit,
    onClickGenre: (CatalogGenre) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        ItemRowTitle(stringResource(R.string.jv_browse_by_genre), Modifier.padding(start = 8.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
            modifier = Modifier.fillMaxWidth().focusRestorer(),
        ) {
            items(browsableGenres(mediaType)) { genre ->
                val key = GenreArtKey(genre, mediaType)
                RequestGenreArt(key, onRequestPicture)
                GenreTile(
                    genre = genre,
                    imageUrl = pictures[key],
                    onClick = { onClickGenre(genre) },
                    modifier = Modifier.size(GENRE_TILE_WIDTH, GENRE_TILE_HEIGHT),
                )
            }
        }
    }
}

/** 16:9 tiles */
private val GENRE_TILE_WIDTH = 200.dp
private val GENRE_TILE_HEIGHT = 112.dp
