package tv.jellyvault.app.ui.cards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import tv.jellyvault.app.ui.PreviewTvSpec
import tv.jellyvault.app.ui.theme.JellyVaultTheme
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.ui.theme.jv.JvIcons
import tv.jellyvault.app.ui.theme.jv.JvShapes

/** Minuit design: a 21 dp square with 5 dp corners, 5 dp from the card's top right corner */
val WatchedIconSize = 21.dp
val WatchedIconInset = 5.dp

private val GlassTopEdge = Brush.verticalGradient(listOf(JvColors.GlassEdge, Color.Transparent))

/**
 * "Watched" badge of the cards: a small dark glass square with an accent check.
 * The dark ground keeps the check readable on a light poster, where the old accent disc washed out.
 */
@Composable
fun WatchedIcon(modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(WatchedIconSize)
                .background(JvColors.Chip, JvShapes.Chip)
                .border(BorderStroke(1.dp, GlassTopEdge), JvShapes.Chip),
    ) {
        Icon(
            imageVector = JvIcons.Check,
            contentDescription = null,
            tint = JvColors.Accent,
            modifier = Modifier.size(12.dp),
        )
    }
}

@PreviewTvSpec
@Composable
private fun WatchedIconPreview() {
    JellyVaultTheme {
        WatchedIcon()
    }
}
