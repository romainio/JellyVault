@file:OptIn(ExperimentalCoilApi::class)

package tv.jellyvault.app.ui.nav

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.AsyncImage
import coil3.compose.useExistingImageAsPlaceholder
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.request.transitionFactory
import tv.jellyvault.app.preferences.BackdropStyle
import tv.jellyvault.app.services.BackdropResult
import tv.jellyvault.app.ui.CrossFadeFactory
import tv.jellyvault.app.ui.theme.jv.JvFx
import tv.jellyvault.app.ui.theme.jv.MeltTransformation
import tv.jellyvault.app.ui.theme.jv.SoftGlowTransformation
import tv.jellyvault.app.ui.theme.jv.tinyImageUrl
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Shows the current backdrop images provided by [tv.jellyvault.app.services.BackdropService]
 */
@Composable
fun Backdrop(
    drawerIsOpen: Boolean,
    backdropStyle: BackdropStyle,
    viewModel: ApplicationContentViewModel = hiltViewModel(),
    modifier: Modifier = Modifier,
    enableTopScrim: Boolean = true,
    useExistingImageAsPlaceholder: Boolean = false,
    crossfadeDuration: Duration = 800.milliseconds,
) {
    val backdrop by viewModel.backdropService.backdropFlow.collectAsStateWithLifecycle()
    val dim by viewModel.backdropService.dimFlow.collectAsStateWithLifecycle()
    Backdrop(
        backdrop = backdrop,
        dim = dim.level,
        drawerIsOpen = drawerIsOpen,
        backdropStyle = backdropStyle,
        modifier = modifier,
        enableTopScrim = enableTopScrim,
        useExistingImageAsPlaceholder = useExistingImageAsPlaceholder,
        crossfadeDuration = crossfadeDuration,
    )
}

/**
 * Shows the current backdrop images provided by the [BackdropResult]
 */
@Composable
fun Backdrop(
    backdrop: BackdropResult,
    drawerIsOpen: Boolean,
    backdropStyle: BackdropStyle,
    modifier: Modifier = Modifier,
    dim: Float = 0f,
    enableTopScrim: Boolean = true,
    useExistingImageAsPlaceholder: Boolean = false,
    crossfadeDuration: Duration = 800.milliseconds,
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val baseBackgroundColor = MaterialTheme.colorScheme.background
    val dimAlpha by animateFloatAsState(dim, tween(BackdropGeometry.DIM_MILLIS), label = "backdrop_dim")
    // Dynamic colors (4 full-screen radial gradients) were removed: too expensive for TV GPUs.
    // The image is drawn plainly, with gradient scrims painted on top (no offscreen layer, no blend modes).
    if (backdropStyle != BackdropStyle.BACKDROP_NONE) {
        Box(
            modifier = modifier.fillMaxSize(),
        ) {
            // Ambient light: the same picture decoded tiny and stretched over the whole screen, so its colours spill
            // behind the page like an ambilight. Costs one small bitmap, no blur pass.
            if (backdrop.imageUrl != null && JvFx.ambient) {
                // A small decode blurred on the CPU, then stretched over the screen: the picture's colours as a soft
                // light, on every TV (the GPU blur is not reliable on all of them).
                // Remembered: a request built again on each recomposition (a dim change) is never equal to the last one
                // (the transformation has no equals), so Coil would restart it
                val context = LocalContext.current
                val ambientRequest =
                    remember(context, backdrop.imageUrl) {
                        ImageRequest
                            .Builder(context)
                            .data(tinyImageUrl(backdrop.imageUrl, BackdropGeometry.AMBIENT_WIDTH))
                            .size(BackdropGeometry.AMBIENT_WIDTH, BackdropGeometry.AMBIENT_HEIGHT)
                            .transformations(
                                SoftGlowTransformation(
                                    padding = 0,
                                    radius = BackdropGeometry.AMBIENT_BLUR,
                                    saturation = 1.6f,
                                    brightness = 0.8f,
                                ),
                            )
                            // Swapped at once: a cross-fade would draw two full-screen pictures on every frame of it
                            .build()
                    }
                AsyncImage(
                    model = ambientRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    // Opaque, colours prepared once in the transformation: the cheapest full-screen draw
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .fillMaxWidth()
                        // The fade into the ambient light is baked into the picture (MeltTransformation), not drawn live
                        .aspectRatio(BackdropGeometry.ASPECT),
            ) {
                val context = LocalContext.current
                val request =
                    remember(context, backdrop.imageUrl, useExistingImageAsPlaceholder, crossfadeDuration, isRtl) {
                        ImageRequest
                            .Builder(context)
                            .data(backdrop.imageUrl)
                            .useExistingImageAsPlaceholder(useExistingImageAsPlaceholder)
                            .apply {
                                // The picture melts into the ambient light on the text side and at the bottom
                                if (JvFx.melt) {
                                    transformations(
                                        MeltTransformation(
                                            leftFadeEnd = BackdropGeometry.LEFT_FADE_END,
                                            leftAlpha = 0.25f,
                                            bottomFadeStart = BackdropGeometry.BOTTOM_FADE_START,
                                            rtl = isRtl,
                                        ),
                                    )
                                }
                            }.transitionFactory(CrossFadeFactory(minOf(crossfadeDuration, MAX_CROSSFADE)))
                            .build()
                    }
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // Text-side scrim, outside the faded picture so the fade does not wipe it out
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .fillMaxWidth()
                        .aspectRatio(BackdropGeometry.ASPECT)
                        .drawBehind {
                            val fadeEnd = size.width * BackdropGeometry.LEFT_FADE_END
                            // The image fills the screen: darken the text side (not a full fade) and fade out the bottom
                            drawRect(
                                brush =
                                    Brush.horizontalGradient(
                                        colorStops =
                                            arrayOf(
                                                // Text scrim: 88 % at the edge, 70 % a third in, gone past the middle
                                                0f to baseBackgroundColor.copy(alpha = 0.88f),
                                                0.48f to baseBackgroundColor.copy(alpha = 0.7f),
                                                1f to Color.Transparent,
                                            ),
                                        startX = if (isRtl) size.width else 0f,
                                        endX = if (isRtl) size.width - fadeEnd else fadeEnd,
                                    ),
                                // Only where the scrim shows: each full-screen pass costs a weak TV GPU several ms
                                topLeft = Offset(if (isRtl) size.width - fadeEnd else 0f, 0f),
                                size = Size(fadeEnd, size.height),
                            )
                        },
            )
            // Screen-wide scrims: no visible edge where the image box starts
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .drawBehind {
                            if (enableTopScrim) {
                                val scrimHeight = size.height * TOP_SCRIM_END_FRACTION
                                drawRect(
                                    brush =
                                        Brush.verticalGradient(
                                            colors = listOf(Color.Black.copy(alpha = TOP_SCRIM_ALPHA), Color.Transparent),
                                            startY = 0f,
                                            endY = scrimHeight,
                                        ),
                                    size = Size(size.width, scrimHeight),
                                )
                            }
                            if (dimAlpha > 0f) {
                                drawRect(color = baseBackgroundColor, alpha = dimAlpha)
                            }
                            if (drawerIsOpen) {
                                drawRect(color = Color.Black, alpha = .75f)
                            }
                        },
            )
        }
    }
}

/** Backdrop image: 16:9 across the whole screen, darkened on the text side */
object BackdropGeometry {
    const val ASPECT = 16f / 9f
    const val LEFT_FADE_END = 0.65f
    const val BOTTOM_FADE_START = 0.6f
    const val DIM_MILLIS = 300

    /** Grids of posters over the image */
    const val DIM_GRID = 0.7f

    /** A title page scrolled down to its rows */
    const val DIM_ROWS = 0.6f

    /** Ambient light: decoded this small, stretched, it reads as a soft blur of the picture's colours */
    const val AMBIENT_WIDTH = 64
    const val AMBIENT_HEIGHT = 36
    const val AMBIENT_BLUR = 4
}

/**
 * Darkens the app backdrop while this page shows [level] (0 = as is). Cleared when the page leaves
 */
@Composable
fun DimBackdrop(level: Float) {
    // The backdrop service is not there in previews and tests: title pages draw there without it
    if (!LocalInspectionMode.current) DimBackdrop(level, hiltViewModel())
}

@Composable
private fun DimBackdrop(
    level: Float,
    viewModel: ApplicationContentViewModel,
) {
    val service = viewModel.backdropService
    val owner = remember { Any() }
    LaunchedEffect(level) { service.requestDim(owner, level) }
    DisposableEffect(Unit) { onDispose { service.releaseDim(owner) } }
}

private val MAX_CROSSFADE = 300.milliseconds

/** The header of a title page has mostly scrolled away: its rows now sit over the backdrop */
fun LazyListState.isScrolledToRows(): Boolean = firstVisibleItemIndex > 0 || firstVisibleItemScrollOffset > SCROLLED_TO_ROWS_PX

private const val SCROLLED_TO_ROWS_PX = 24
