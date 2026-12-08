package tv.jellyvault.app.ui.theme.jv

import android.graphics.BlurMaskFilter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.transformations

/**
 * The halo under a focused card: its own picture, blurred and a bit bigger, so the light takes the poster's colours
 * (the Minuit glow). Drawn behind the card, never moves the card itself.
 */
@Composable
fun BoxScope.ArtGlow(
    imageUrl: String?,
    visible: Boolean,
    @Suppress("UNUSED_PARAMETER") shape: androidx.compose.ui.graphics.Shape = JvShapes.Poster,
) {
    if (imageUrl == null || !JvFx.cardHalo) return
    val alpha = animateFloatAsState(if (visible) ART_GLOW_ALPHA else 0f, tween(JvMotion.FOCUS_MILLIS), label = "art_glow")
    // Only whether the halo shows is read here: the fade itself is read while drawing, so its frames recompose nothing
    val shown by remember { derivedStateOf { alpha.value > 0f } }
    if (!shown) return
    val context = LocalContext.current
    val request =
        remember(imageUrl) {
            ImageRequest
                .Builder(context)
                .data(tinyImageUrl(imageUrl, GLOW_W * 2))
                .size(GLOW_W, GLOW_H)
                .transformations(SoftGlowTransformation(padding = GLOW_PAD, radius = GLOW_RADIUS, saturation = 2.2f, brightness = 1.3f))
                .build()
        }
    // The padded, blurred bitmap is drawn over the card's box and scaled so its inner part matches the card:
    // the light spills GLOW_PAD pixels' worth around it
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier =
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    this.alpha = alpha.value
                    // A single picture: its alpha applies directly, without an offscreen buffer on each frame of the fade
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    scaleX = (GLOW_W + 2f * GLOW_PAD) / GLOW_W
                    scaleY = (GLOW_H + 2f * GLOW_PAD) / GLOW_H
                    translationY = 8.dp.toPx()
                },
    )
}

private const val GLOW_W = 20
private const val GLOW_H = 30
private const val GLOW_PAD = 10
private const val GLOW_RADIUS = 3

private const val ART_GLOW_ALPHA = 1f

/**
 * A soft light around a focused control: a blurred rounded rectangle drawn behind it, outside its bounds.
 * A see-through control (a genre tile's glass and dimmed picture) passes its focused scale as [hollowScale]: the light is
 * then cut out under the control, as a CSS box-shadow is, instead of fogging it from behind.
 */
fun Modifier.lightGlow(
    visible: Boolean,
    color: Color = JvColors.Text.copy(alpha = 0.32f),
    radius: Dp = 14.dp,
    corner: Dp = 8.dp,
    hollowScale: Float? = null,
): Modifier =
    if (!visible || !JvFx.buttonGlow) {
        this
    } else {
        // Paint, blur filter and cut-out built once per size, not on every frame of the focus animation
        drawWithCache {
            val paint = Paint()
            paint.asFrameworkPaint().apply {
                isAntiAlias = true
                this.color = color.toArgb()
                maskFilter = BlurMaskFilter(radius.toPx(), BlurMaskFilter.Blur.NORMAL)
            }
            val c = corner.toPx()
            val drop = 4.dp.toPx()
            val hole =
                hollowScale?.let { scale ->
                    // The control as drawn on screen: scaled around its centre by the focus
                    val w = size.width * scale
                    val h = size.height * scale
                    val left = (size.width - w) / 2f
                    val top = (size.height - h) / 2f
                    Path().apply { addRoundRect(RoundRect(left, top, left + w, top + h, CornerRadius(c * scale))) }
                }
            onDrawBehind {
                drawIntoCanvas { canvas ->
                    if (hole != null) {
                        canvas.save()
                        canvas.clipPath(hole, ClipOp.Difference)
                    }
                    canvas.drawRoundRect(0f, drop, size.width, size.height + drop, c, c, paint)
                    if (hole != null) canvas.restore()
                }
            }
        }
    }
