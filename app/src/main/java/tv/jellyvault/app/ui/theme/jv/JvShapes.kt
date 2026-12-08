package tv.jellyvault.app.ui.theme.jv

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Rounded rectangles of the Minuit design (never pills): bigger surfaces get bigger corners */
object JvShapes {
    val Poster = RoundedCornerShape(8.dp)
    val Landscape = RoundedCornerShape(12.dp)
    val Button = RoundedCornerShape(8.dp)
    val Chip = RoundedCornerShape(5.dp)
    val Dialog = RoundedCornerShape(16.dp)

    /** Glass panels: settings, sheets, the player controls */
    val Panel = RoundedCornerShape(16.dp)
}
