package tv.jellyvault.app.ui.theme.jv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.cos
import kotlin.math.sin

/**
 * The one clock behind every loading shimmer on screen (a lighter glass band sweeping across in 1.6 s).
 * It only ticks while at least one shimmer is attached, so a page whose pictures are all loaded costs nothing;
 * and with the system's "remove animations" setting it never ticks: shimmers are then a still glass fill.
 */
@Stable
class ShimmerClock(
    val animates: Boolean,
) {
    private var users = 0
    private val active = MutableStateFlow(false)

    /** 0..1 position of the band; read it only while drawing, so a tick redraws the shimmers and recomposes nothing */
    var phase by mutableFloatStateOf(0f)
        private set

    internal fun acquire() {
        users++
        active.value = true
    }

    internal fun release() {
        users = (users - 1).coerceAtLeast(0)
        if (users == 0) active.value = false
    }

    /** Runs for as long as the composition that provides the clock; needs a frame clock (a LaunchedEffect gives one) */
    suspend fun run() {
        if (!animates) return
        active.collectLatest { on ->
            if (!on) return@collectLatest
            val start = withFrameMillis { it } - (phase * SHIMMER_PERIOD_MS).toLong()
            while (true) {
                withFrameMillis { now -> phase = ((now - start) % SHIMMER_PERIOD_MS) / SHIMMER_PERIOD_MS.toFloat() }
            }
        }
    }
}

/** No clock (a preview, a test without the theme): shimmers are a still glass fill */
val LocalShimmerClock = staticCompositionLocalOf<ShimmerClock?> { null }

/** Provides the shared shimmer clock to [content]; [JellyVaultTheme][tv.jellyvault.app.ui.theme.JellyVaultTheme] does it */
@Composable
fun ProvideShimmerClock(content: @Composable () -> Unit) {
    // "Remove animations" (accessibility) sets the animator scale to 0
    val animatorScale = rememberAnimatorScale()
    val clock = remember(animatorScale) { ShimmerClock(animates = animatorScale > 0f) }
    LaunchedEffect(clock) { clock.run() }
    CompositionLocalProvider(LocalShimmerClock provides clock, content = content)
}

/**
 * A loading placeholder in [shape]: a glass fill with a lighter band sweeping across, drawn behind the content.
 * Remove the modifier (pass `active = false`) once the picture is shown: the shimmer then stops costing anything.
 * It draws in its own layer, so each tick re-records this little box only, never the row or the page around it.
 */
fun Modifier.shimmer(
    active: Boolean = true,
    shape: Shape = RectangleShape,
): Modifier = if (active) this.graphicsLayer().then(ShimmerElement(shape)) else this

private data class ShimmerElement(
    val shape: Shape,
) : ModifierNodeElement<ShimmerNode>() {
    override fun create() = ShimmerNode(shape)

    override fun update(node: ShimmerNode) {
        node.update(shape)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "shimmer"
        properties["shape"] = shape
    }
}

private class ShimmerNode(
    private var shape: Shape,
) : Modifier.Node(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {
    private var clock: ShimmerClock? = null

    // Built once per size and reused on every frame: a tick only moves the gradient's matrix
    private val paint = Paint()
    private val matrix = android.graphics.Matrix()
    private var shader: Shader? = null
    private var shaderWidth = -1f
    private var outline: Outline? = null
    private var outlineSize = Size.Unspecified

    override val shouldAutoInvalidate: Boolean get() = false

    fun update(shape: Shape) {
        if (shape != this.shape) {
            this.shape = shape
            outline = null
            invalidateDraw()
        }
    }

    override fun onAttach() {
        clock = currentValueOf(LocalShimmerClock)?.also { it.acquire() }
    }

    override fun onDetach() {
        clock?.release()
        clock = null
    }

    override fun ContentDrawScope.draw() {
        if (size.width > 0f && size.height > 0f) {
            val outline =
                outline?.takeIf { outlineSize == size }
                    ?: shape.createOutline(size, layoutDirection, this).also {
                        outline = it
                        outlineSize = size
                    }
            val clock = clock
            if (clock == null || !clock.animates) {
                drawOutline(outline, JvColors.Glass)
            } else {
                val w = size.width
                val band = w * BAND
                val shader =
                    shader?.takeIf { shaderWidth == w }
                        ?: LinearGradientShader(
                            from = Offset.Zero,
                            // Mostly left to right, tilted 10 degrees, so the sweep reads as light rather than a wipe
                            to = Offset(band * cos(TILT), band * sin(TILT)),
                            colors = listOf(JvColors.Glass, JvColors.GlassStrong, JvColors.Glass),
                        ).also {
                            shader = it
                            shaderWidth = w
                            paint.shader = it
                        }
                // The band's middle runs from -0.5 w to 2.5 w, so it is on the card one third of the time and the card
                // rests in plain glass in between
                val middle = (-0.5f + 3f * clock.phase) * w
                matrix.setTranslate(middle - band / 2f, 0f)
                shader.setLocalMatrix(matrix)
                drawIntoCanvas { it.drawOutline(outline, paint) }
            }
        }
        drawContent()
    }
}

private const val SHIMMER_PERIOD_MS = 1600L

/** Width of the light band (30 % to 70 % of a 300 % background = 1.2 card widths) */
private const val BAND = 1.2f
private const val TILT = (10.0 * Math.PI / 180.0).toFloat()
