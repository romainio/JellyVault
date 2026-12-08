package tv.jellyvault.app.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import tv.jellyvault.app.ui.nav.LocalTopBarHeight

object HeaderUtils {
    val topPadding = 48.dp
    val bottomPadding = 16.dp
    val startPadding = 8.dp

    /** Under the top bar the header starts right away: the bar already holds the space above */
    private val topPaddingUnderBar = 8.dp

    val padding: PaddingValues
        @Composable get() =
            PaddingValues(
                top = if (LocalTopBarHeight.current > 0.dp) topPaddingUnderBar else topPadding,
                bottom = bottomPadding,
                start = startPadding,
            )

    /** Logo, details, genres and a 4-line summary (200 dp); rows move down only 8 dp thanks to the smaller bottom padding */
    val height = 204.dp

    val logoHeight = 70.dp

    val modifier: Modifier
        @Composable get() =
            Modifier
                .padding(padding)
                .height(height)
}
