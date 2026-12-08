package tv.jellyvault.app.ui.theme.jv

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import tv.jellyvault.app.R

/** Bundled with the app (SIL Open Font License, see assets/licenses) */
val Figtree =
    FontFamily(
        Font(R.font.figtree_regular, FontWeight.Normal),
        Font(R.font.figtree_italic, FontWeight.Normal, FontStyle.Italic),
        Font(R.font.figtree_medium, FontWeight.Medium),
        Font(R.font.figtree_semibold, FontWeight.SemiBold),
        Font(R.font.figtree_bold, FontWeight.Bold),
        Font(R.font.figtree_extrabold, FontWeight.ExtraBold),
    )

/**
 * The five sizes of the Minuit design, in sp on a 960 x 540 dp TV screen:
 * display 44, title 22, heading 16, body 14, caption 12. Every role below is one of them.
 */
object JvTypeScale {
    const val DISPLAY = 44
    const val TITLE = 22
    const val HEADING = 16
    const val BODY = 14
    const val CAPTION = 12
}

private fun style(
    size: Int,
    weight: FontWeight,
    lineHeight: Double? = null,
    tracking: Double? = null,
) = TextStyle(
    fontFamily = Figtree,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight?.let { (size * it).sp } ?: TextUnit.Unspecified,
    letterSpacing = tracking?.em ?: TextUnit.Unspecified,
)

private val tvDefaults = androidx.tv.material3.Typography()

private val display = style(JvTypeScale.DISPLAY, FontWeight.Bold, lineHeight = 1.05, tracking = -0.03)

/**
 * The scale put on the roles the screens already read (title: headlineMedium, rows: titleLarge, info: titleSmall)
 */
val JvTypography =
    androidx.tv.material3.Typography(
        displayLarge = tvDefaults.displayLarge.copy(fontFamily = Figtree, fontWeight = FontWeight.Bold),
        displayMedium = tvDefaults.displayMedium.copy(fontFamily = Figtree, fontWeight = FontWeight.Bold),
        displaySmall = display,
        headlineLarge = display,
        headlineMedium = display,
        headlineSmall = style(JvTypeScale.TITLE, FontWeight.Bold, lineHeight = 1.2, tracking = -0.01),
        titleLarge = style(JvTypeScale.HEADING, FontWeight.SemiBold, lineHeight = 1.25, tracking = -0.01),
        titleMedium = style(JvTypeScale.BODY, FontWeight.SemiBold, lineHeight = 1.4),
        titleSmall = style(JvTypeScale.CAPTION, FontWeight.SemiBold, lineHeight = 1.4),
        bodyLarge = style(JvTypeScale.BODY, FontWeight.Medium, lineHeight = 1.5),
        bodyMedium = style(JvTypeScale.BODY, FontWeight.Medium, lineHeight = 1.5),
        bodySmall = style(JvTypeScale.CAPTION, FontWeight.Medium, lineHeight = 1.4),
        labelLarge = style(JvTypeScale.BODY, FontWeight.SemiBold),
        labelMedium = style(JvTypeScale.CAPTION, FontWeight.SemiBold),
        labelSmall = style(JvTypeScale.CAPTION, FontWeight.SemiBold),
    )

/** Same scale for dialogs and settings drawn with material3 */
val JvMaterialTypography =
    androidx.compose.material3.Typography(
        displayLarge = JvTypography.displayLarge,
        displayMedium = JvTypography.displayMedium,
        displaySmall = JvTypography.displaySmall,
        headlineLarge = JvTypography.headlineLarge,
        headlineMedium = JvTypography.headlineMedium,
        headlineSmall = JvTypography.headlineSmall,
        titleLarge = JvTypography.titleLarge,
        titleMedium = JvTypography.titleMedium,
        titleSmall = JvTypography.titleSmall,
        bodyLarge = JvTypography.bodyLarge,
        bodyMedium = JvTypography.bodyMedium,
        bodySmall = JvTypography.bodySmall,
        labelLarge = JvTypography.labelLarge,
        labelMedium = JvTypography.labelMedium,
        labelSmall = JvTypography.labelSmall,
    )
