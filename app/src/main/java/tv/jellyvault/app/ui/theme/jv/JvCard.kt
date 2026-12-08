package tv.jellyvault.app.ui.theme.jv

import android.view.KeyEvent.ACTION_DOWN
import android.view.KeyEvent.ACTION_UP
import android.view.KeyEvent.KEYCODE_DPAD_CENTER
import android.view.KeyEvent.KEYCODE_ENTER
import android.view.KeyEvent.KEYCODE_NUMPAD_ENTER
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyInputModifierNode
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.tv.material3.Glow
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.contentColorFor
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The home cards' clickable surface: the same look and remote handling as a TV Material Card set up with
 * [JvCardDefaults] (focused scale 1.10 with the same timings, fine light edge, rounded corners, picture clipped), but
 * its scale is animated while drawing.
 *
 * The TV Material Card reads its scale and z-order animations during composition: each card that gains or loses the
 * focus recomposed its whole surface on every frame of a half-second animation (about 27 composables a frame for
 * each of the two cards, measured in HomeRecompositionTest), on the main thread of a weak TV CPU while the row
 * scrolls. Here a focus change recomposes the card once and the animation frames only update its layer.
 */
@Composable
fun JvCard(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    interactionSource: MutableInteractionSource,
    modifier: Modifier = Modifier,
    shape: Shape = JvShapes.Poster,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    focusedScale: Float = JvFocus.CARD_SCALE,
    /** The edge of the focused (or pressed) card, centred on its outline */
    focusedBorder: BorderStroke = DefaultFocusEdge,
    /** A shadow under the focused card (none while it is pressed, as with the TV Material card's glow) */
    focusedGlow: Glow = Glow.None,
    content: @Composable ColumnScope.() -> Unit,
) {
    val focused by interactionSource.collectIsFocusedAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    Box(
        modifier =
            modifier
                .then(JvClickableElement(interactionSource, onClick, onLongClick))
                .focusable(interactionSource = interactionSource)
                .semantics(mergeDescendants = true) {
                    onClick {
                        onClick()
                        true
                    }
                    if (onLongClick != null) {
                        onLongClick {
                            onLongClick()
                            true
                        }
                    }
                }.then(JvCardScaleElement(interactionSource, focusedScale))
                .then(if (focused && !pressed && focusedGlow != Glow.None) Modifier.focusGlow(shape, focusedGlow) else Modifier)
                .then(if (focused || pressed) Modifier.focusEdge(shape, focusedBorder) else Modifier)
                .background(containerColor, shape)
                .graphicsLayer {
                    this.shape = shape
                    clip = true
                },
    ) {
        // The content laid out as in the TV Material Card: a column with loose constraints, from the top start corner
        CompositionLocalProvider(LocalContentColor provides contentColorFor(containerColor)) {
            Column(content = content)
        }
    }
}

/** The fine light edge of a focused card, drawn over its picture like the TV Material border (centred on the edge) */
private fun Modifier.focusEdge(
    shape: Shape,
    border: BorderStroke,
): Modifier =
    drawWithContent {
        drawContent()
        drawOutline(
            outline = shape.createOutline(size, layoutDirection, this),
            brush = border.brush,
            style = Stroke(border.width.toPx()),
        )
    }

/** The TV Material glow: the card's outline drawn transparent with a shadow layer, behind the card */
private fun Modifier.focusGlow(
    shape: Shape,
    glow: Glow,
): Modifier =
    drawWithCache {
        val paint = Paint()
        paint.asFrameworkPaint().apply {
            color = glow.elevationColor.copy(alpha = 0f).toArgb()
            setShadowLayer(glow.elevation.toPx(), 0f, 0f, glow.elevationColor.toArgb())
        }
        val outline = shape.createOutline(size, layoutDirection, this)
        onDrawWithContent {
            drawIntoCanvas { canvas ->
                when (outline) {
                    is Outline.Rectangle -> {
                        canvas.drawRect(outline.rect, paint)
                    }

                    is Outline.Rounded -> {
                        val r = outline.roundRect.topLeftCornerRadius
                        canvas.drawRoundRect(0f, 0f, size.width, size.height, r.x, r.y, paint)
                    }

                    is Outline.Generic -> {
                        canvas.drawPath(outline.path, paint)
                    }
                }
            }
            drawContent()
        }
    }

private val DefaultFocusEdge = BorderStroke(JvFocus.BORDER, JvColors.Text.copy(alpha = 0.55f))

/**
 * OK / Enter on the remote: press on key down, click on key up, long click when the key repeats (held), as the TV
 * Material surfaces do
 */
private data class JvClickableElement(
    val interactionSource: MutableInteractionSource,
    val onClick: () -> Unit,
    val onLongClick: (() -> Unit)?,
) : ModifierNodeElement<JvClickableNode>() {
    override fun create() = JvClickableNode(interactionSource, onClick, onLongClick)

    override fun update(node: JvClickableNode) {
        node.interactionSource = interactionSource
        node.onClick = onClick
        node.onLongClick = onLongClick
    }
}

private class JvClickableNode(
    var interactionSource: MutableInteractionSource,
    var onClick: () -> Unit,
    var onLongClick: (() -> Unit)?,
) : Modifier.Node(),
    KeyInputModifierNode,
    FocusEventModifierNode {
    private val press = PressInteraction.Press(Offset.Zero)
    private var pressed = false
    private var isLongClick = false

    private fun release() {
        if (pressed) {
            pressed = false
            coroutineScope.launch { interactionSource.emit(PressInteraction.Release(press)) }
        }
    }

    override fun onFocusEvent(focusState: FocusState) {
        if (!focusState.isFocused) release()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val native = event.nativeKeyEvent
        if (native.keyCode !in ClickKeys) return false
        when (native.action) {
            ACTION_DOWN -> {
                when (native.repeatCount) {
                    0 -> {
                        pressed = true
                        coroutineScope.launch { interactionSource.emit(press) }
                    }

                    1 -> {
                        onLongClick?.let {
                            isLongClick = true
                            release()
                            it()
                        }
                    }
                }
            }

            ACTION_UP -> {
                if (!isLongClick) {
                    release()
                    onClick()
                } else {
                    isLongClick = false
                }
            }
        }
        return true
    }

    override fun onPreKeyEvent(event: KeyEvent) = false

    override fun onDetach() {
        pressed = false
        isLongClick = false
    }
}

private val ClickKeys = intArrayOf(KEYCODE_DPAD_CENTER, KEYCODE_ENTER, KEYCODE_NUMPAD_ENTER)

/**
 * Focused scale with the TV Material timings (300 ms in, 500 ms out, 120 ms press, 300 ms release), read in the
 * layer block: its frames redraw the card without recomposing or measuring it. A focused card is also drawn above
 * its neighbours, as the TV Material surface does.
 */
private data class JvCardScaleElement(
    val interactionSource: MutableInteractionSource,
    val focusedScale: Float,
) : ModifierNodeElement<JvCardScaleNode>() {
    override fun create() = JvCardScaleNode(interactionSource, focusedScale)

    override fun update(node: JvCardScaleNode) {
        node.focusedScale = focusedScale
        if (node.interactionSource !== interactionSource) {
            node.interactionSource = interactionSource
            node.restart()
        }
    }
}

private class JvCardScaleNode(
    var interactionSource: MutableInteractionSource,
    var focusedScale: Float,
) : Modifier.Node(),
    LayoutModifierNode {
    private val scale = Animatable(1f)
    private var focused = false

    /** Drawn above its neighbours: from the focus until the card has shrunk back */
    private var raised = false
    private var collector: Job? = null
    private var animation: Job? = null

    override fun onAttach() {
        restart()
    }

    fun restart() {
        if (!isAttached) return
        collector?.cancel()
        // Subscribed at once: a focus arriving right after the card appears must not be missed
        collector =
            coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                val presses = mutableListOf<PressInteraction.Press>()
                var focuses = 0
                interactionSource.interactions.collect { interaction ->
                    when (interaction) {
                        is FocusInteraction.Focus -> focuses++
                        is FocusInteraction.Unfocus -> focuses--
                        is PressInteraction.Press -> presses += interaction
                        is PressInteraction.Release -> presses -= interaction.press
                        is PressInteraction.Cancel -> presses -= interaction.press
                    }
                    val nowFocused = focuses > 0
                    focused = nowFocused
                    if (nowFocused && !raised) {
                        raised = true
                        invalidatePlacement()
                    }
                    val target =
                        if (presses.isNotEmpty()) {
                            1f
                        } else if (nowFocused) {
                            focusedScale
                        } else {
                            1f
                        }
                    animation?.cancel()
                    animation =
                        launch {
                            scale.animateTo(target, tween(durationFor(interaction), easing = ScaleEasing))
                            // Back to its neighbours' level once it has shrunk (the TV Material surface lowers it
                            // with a spring: the card stays above the title under it while it shrinks)
                            if (!focused && raised) {
                                raised = false
                                invalidatePlacement()
                            }
                        }
                }
            }
    }

    override fun onDetach() {
        collector = null
        animation = null
        focused = false
        raised = false
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0, zIndex = if (raised) FOCUSED_Z else 0f) {
                scaleX = scale.value
                scaleY = scale.value
            }
        }
    }

    private companion object {
        const val FOCUSED_Z = 0.5f
        val ScaleEasing = CubicBezierEasing(0f, 0f, 0.2f, 1f)

        fun durationFor(interaction: Interaction): Int =
            when (interaction) {
                is FocusInteraction.Focus -> 300
                is FocusInteraction.Unfocus -> 500
                is PressInteraction.Press -> 120
                else -> 300
            }
    }
}
