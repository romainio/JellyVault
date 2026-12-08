package tv.jellyvault.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.ui.theme.jv.JvShapes
import tv.jellyvault.app.ui.tryRequestFocus

/** Glass group around the segments: rounder than the segments, a brighter top edge like the other glass */
private val GroupShape = RoundedCornerShape(12.dp)
private val GlassTopEdge = Brush.verticalGradient(listOf(JvColors.GlassEdge, Color.Transparent))

/**
 * A few choices side by side in a glass group (e.g. All | Movies | Series): the current choice in a brighter
 * glass, the focused one white. OK picks a choice; moving across them only moves focus. Coming into the group lands on
 * the current choice. [focusRequesters] (one per choice) let the screen send focus straight to the current choice.
 */
@Composable
fun SegmentedSwitch(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    focusRequesters: List<FocusRequester> = remember(options.size) { List(options.size) { FocusRequester() } },
) {
    val currentSelected by rememberUpdatedState(selectedIndex)
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .background(JvColors.Glass, GroupShape)
                .border(BorderStroke(1.dp, GlassTopEdge), GroupShape)
                .padding(4.dp)
                .focusGroup()
                .focusProperties { onEnter = { focusRequesters.getOrNull(currentSelected)?.tryRequestFocus() } },
    ) {
        options.forEachIndexed { index, label ->
            Segment(
                label = label,
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
                modifier =
                    Modifier
                        .testTag("segment_$index")
                        .focusRequester(focusRequesters[index]),
            )
        }
    }
}

@Composable
private fun Segment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(JvShapes.Button),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = if (selected) JvColors.GlassStrong else Color.Transparent,
                contentColor = if (selected) JvColors.Text else JvColors.TextSecondary,
                focusedContainerColor = JvColors.Text,
                focusedContentColor = JvColors.Night,
                pressedContainerColor = JvColors.Text,
                pressedContentColor = JvColors.Night,
            ),
        // A segment changes colour only: it sits inside the glass group and must not spill out of it
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
        modifier = modifier.height(28.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxHeight().padding(horizontal = 14.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}
