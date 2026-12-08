package tv.jellyvault.app.ui.theme.jv

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import java.util.UUID

/**
 * Profile colours: cool, saturated tones that read well on Night.
 * A small fixed palette rather than any hue from a hash, so no profile ends up dull brown or pink.
 */
object JvProfileColors {
    val Azure = JvColors.Avatar
    val Teal = Color(0xFF00736F)
    val Violet = Color(0xFF585493)
    val Blue = Color(0xFF3963A1)
    val Green = Color(0xFF1F744F)

    val All = listOf(Azure, Teal, Violet, Blue, Green)
}

/**
 * The colour of a profile (or a server): always the same for the same id, so the picker tile and the top bar avatar match
 */
fun profileColor(id: UUID?): Color =
    id?.let { JvProfileColors.All[Math.floorMod(it.hashCode(), JvProfileColors.All.size)] } ?: JvColors.Avatar

/**
 * The tile fill: the colour at the top left, darkening a little towards Night at the bottom right (a gentle diagonal)
 */
fun profileBrush(color: Color): Brush = Brush.linearGradient(listOf(color, lerp(color, JvColors.Night, 0.3f)))
