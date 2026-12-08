package tv.jellyvault.app.ui.setup

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.ui.theme.jv.JvMotion
import tv.jellyvault.app.ui.theme.jv.jvMillis
import tv.jellyvault.app.ui.theme.jv.lightGlow
import tv.jellyvault.app.ui.theme.jv.profileBrush
import tv.jellyvault.app.ui.theme.jv.rememberAnimatorScale

/** The "Who's watching?" tiles of the Minuit design: large rounded squares, well apart */
object ProfileTileDefaults {
    val Size = 115.dp
    val Shape = RoundedCornerShape(16.dp)
    val Gap = 24.dp
    val Ring = 2.5.dp
    const val FOCUSED_SCALE = 1.1f

    /** Room light behind the add tile: a neutral grey-blue, as it has no profile colour */
    val AddLight = JvColors.RuleStrong

    /** Long enough to feel like the room changing light, not a flash */
    const val LIGHT_MILLIS = 420
}

/**
 * Where the room light sits and which colour it takes: the focused tile reports itself here
 */
@Stable
class RoomLightState {
    var color by mutableStateOf(Color.Transparent)
        private set

    /** Window coordinates, so tiles inside a scrolling row and the full-screen light agree */
    var center by mutableStateOf(Offset.Unspecified)
        private set

    fun focus(
        color: Color,
        center: Offset,
    ) {
        this.color = color
        this.center = center
    }
}

@Composable
fun rememberRoomLightState() = remember { RoomLightState() }

/**
 * The whole room lit in the focused profile's colour: one big soft radial gradient centred under the focused tile.
 * A plain gradient brush, no blur: GPU blur does not work on the TV, and a shader costs nothing to redraw.
 * Colour and position are animated in the draw phase only, so moving between tiles never recomposes the screen.
 */
@Composable
fun BoxScope.RoomLight(state: RoomLightState) {
    val millis = jvMillis(ProfileTileDefaults.LIGHT_MILLIS, rememberAnimatorScale())
    val color by animateColorAsState(state.color, tween(millis, easing = JvMotion.Easing), label = "room_light_color")
    val center = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var placed by remember { mutableStateOf(false) }
    LaunchedEffect(state.center) {
        val target = state.center
        if (!target.isSpecified) return@LaunchedEffect
        if (!placed) {
            center.snapTo(target)
            placed = true
        } else {
            center.animateTo(target, tween(millis, easing = JvMotion.Easing))
        }
    }
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(
        Modifier
            .matchParentSize()
            .onGloballyPositioned { origin = it.positionInWindow() }
            .drawBehind {
                if (!placed) return@drawBehind
                // Half a tile under the tile's centre, so the light pools below the tiles
                val c = center.value - origin + Offset(0f, ProfileTileDefaults.Size.toPx() * 0.5f)
                // An ellipse wider than tall, to fit the 16:9 screen
                val rx = size.width * 0.40f
                val ry = size.height * 0.52f
                val brush =
                    Brush.radialGradient(
                        0f to color.copy(alpha = color.alpha * 0.55f),
                        0.3f to color.copy(alpha = color.alpha * 0.42f),
                        0.6f to color.copy(alpha = color.alpha * 0.2f),
                        0.85f to color.copy(alpha = color.alpha * 0.06f),
                        1f to Color.Transparent,
                        center = c,
                        radius = rx,
                    )
                scale(scaleX = 1f, scaleY = ry / rx, pivot = c) {
                    drawCircle(brush, radius = rx, center = c)
                }
            },
    )
}

/**
 * One tile of the profile (or server) picker: a rounded square, its name under it.
 * Focus: bigger, a white ring and a soft light in the tile's own colour; never moved (D-pad focus search reads its position).
 * The room light follows the focused tile through [onFocus] (the tile's centre, in window coordinates).
 */
@Composable
fun ProfileTile(
    label: String,
    glowColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tileModifier: Modifier = Modifier,
    fill: Brush? = null,
    onLongClick: (() -> Unit)? = null,
    onFocus: (Offset) -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    var tileCenter by remember { mutableStateOf(Offset.Unspecified) }
    LaunchedEffect(focused, tileCenter) {
        if (focused && tileCenter.isSpecified) onFocus(tileCenter)
    }
    val labelColor by animateColorAsState(
        if (focused) JvColors.Text else JvColors.TextMuted,
        tween(jvMillis(JvMotion.FOCUS_MILLIS, rememberAnimatorScale())),
        label = "profile_label",
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.width(ProfileTileDefaults.Size),
    ) {
        Surface(
            onClick = onClick,
            onLongClick = onLongClick,
            interactionSource = interactionSource,
            shape = ClickableSurfaceDefaults.shape(ProfileTileDefaults.Shape),
            scale = ClickableSurfaceDefaults.scale(focusedScale = ProfileTileDefaults.FOCUSED_SCALE),
            colors =
                ClickableSurfaceDefaults.colors(
                    // Profile tiles paint their own colour; the add tile is glass, a little brighter when focused
                    containerColor = if (fill == null) JvColors.Glass else Color.Transparent,
                    focusedContainerColor = if (fill == null) JvColors.GlassStrong else Color.Transparent,
                    pressedContainerColor = if (fill == null) JvColors.GlassStrong else Color.Transparent,
                ),
            border =
                ClickableSurfaceDefaults.border(
                    // Glass top edge: light catching the upper rim of the tile
                    border =
                        Border(
                            BorderStroke(1.dp, Brush.verticalGradient(listOf(JvColors.GlassEdge, Color.Transparent))),
                            shape = ProfileTileDefaults.Shape,
                        ),
                    focusedBorder = Border(BorderStroke(ProfileTileDefaults.Ring, JvColors.Text), shape = ProfileTileDefaults.Shape),
                ),
            modifier =
                tileModifier
                    .size(ProfileTileDefaults.Size)
                    .lightGlow(focused, color = glowColor.copy(alpha = 0.75f), radius = 22.dp, corner = 16.dp)
                    .onGloballyPositioned { tileCenter = it.boundsInWindow().center },
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .then(if (fill != null) Modifier.background(fill).then(SheenModifier) else Modifier),
                content = content,
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = labelColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A profile tile filled with its colour */
@Composable
fun ColorProfileTile(
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tileModifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    lightState: RoomLightState? = null,
    content: @Composable BoxScope.() -> Unit,
) = ProfileTile(
    label = label,
    glowColor = color,
    fill = remember(color) { profileBrush(color) },
    onClick = onClick,
    onLongClick = onLongClick,
    onFocus = { lightState?.focus(color, it) },
    modifier = modifier,
    tileModifier = tileModifier,
    content = content,
)

/** The glass "Add" tile with a + */
@Composable
fun AddProfileTile(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tileModifier: Modifier = Modifier,
    lightState: RoomLightState? = null,
) = ProfileTile(
    label = label,
    glowColor = JvColors.Text.copy(alpha = 0.4f),
    onClick = onClick,
    onFocus = { lightState?.focus(ProfileTileDefaults.AddLight, it) },
    modifier = modifier,
    tileModifier = tileModifier,
) {
    Icon(
        imageVector = Icons.Default.Add,
        contentDescription = label,
        tint = JvColors.TextMuted,
        modifier = Modifier.size(40.dp),
    )
}

/** The initial of a profile or server, big and bold in the middle of its tile */
@Composable
fun TileInitial(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold),
        color = JvColors.Text,
        textAlign = TextAlign.Center,
    )
}

/** "Who's watching?", "Which server?": display size, bold, tight */
@Composable
fun PickerTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.displaySmall,
        color = JvColors.Text,
        textAlign = TextAlign.Center,
    )
}

/** A brighter wash from the top left fading out by the middle (a glass sheen on the coloured tiles) */
private val SheenModifier =
    Modifier.drawBehind {
        drawRect(
            Brush.linearGradient(
                0f to JvColors.Text.copy(alpha = 0.17f),
                0.6f to Color.Transparent,
                // 160 degrees: from the top, slightly left, down to the bottom, slightly right
                start = Offset(size.width * 0.33f, 0f),
                end = Offset(size.width * 0.67f, size.height),
            ),
        )
    }
