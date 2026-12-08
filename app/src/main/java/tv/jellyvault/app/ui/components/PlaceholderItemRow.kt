package tv.jellyvault.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tv.jellyvault.app.ui.AspectRatios
import tv.jellyvault.app.ui.Cards
import tv.jellyvault.app.ui.cards.ItemRowTitle
import tv.jellyvault.app.ui.ifElse
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.ui.theme.jv.JvShapes
import tv.jellyvault.app.ui.theme.jv.shimmer

/**
 * A home row still loading: its title over shimmering placeholders the size of the real cards.
 * The row stays focusable (like the text row it replaces) so D-pad navigation keeps a target while it loads
 */
@Composable
fun PlaceholderItemRow(
    title: String,
    modifier: Modifier = Modifier,
    cardHeight: Dp = Cards.height2x3,
    aspectRatio: Float = AspectRatios.TALL,
    spacing: Dp = 16.dp,
    count: Int = 8,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.focusable(interactionSource = interactionSource),
    ) {
        ItemRowTitle(title)
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clipToBounds()
                    .horizontalScroll(rememberScrollState(), enabled = false)
                    .padding(horizontal = spacing, vertical = 8.dp),
        ) {
            repeat(count) {
                Box(
                    Modifier
                        .height(cardHeight)
                        .width(cardHeight * aspectRatio)
                        // A focused loading row shows a touch brighter, so the D-pad focus stays visible
                        .ifElse(focused, Modifier.background(JvColors.Glass, JvShapes.Poster))
                        .shimmer(shape = JvShapes.Poster),
                )
            }
        }
    }
}
