package tv.jellyvault.app.ui.theme.jv

import androidx.compose.ui.graphics.Color
import tv.jellyvault.app.ui.theme.ThemeColors
import tv.jellyvault.app.ui.theme.colors.PurpleThemeColors

/** Minuit palette: a midnight-blue ground, cool white ink, one azure accent */
object JvColors {
    val Night = Color(0xFF02071D)
    val Surface = Color(0xFF071129)
    val SurfaceHigh = Color(0xFF0F1C37)
    val Text = Color(0xFFE7F0F9)

    /** Meta lines and values: still readable over a picture */
    val TextSecondary = Color(0xFFBDDCF7)

    /** Captions and hints */
    val TextMuted = Color(0xFF98A9C1)
    val Rule = Color(0xFF1C2A48)
    val RuleStrong = Color(0xFF364868)
    val Accent = Color(0xFF6BCBF7)
    val AccentDeep = Color(0xFF3483AD)
    val OnAccent = Color(0xFF040C22)

    /** Glass: a light wash over whatever is behind, with a brighter top edge */
    val Glass = Text.copy(alpha = 0.10f)
    val GlassStrong = Text.copy(alpha = 0.17f)
    val GlassEdge = Text.copy(alpha = 0.24f)

    /** Dark ground under chips and text that sit on pictures */
    val Chip = Night.copy(alpha = 0.72f)
    val Error = Color(0xFFF47C70)
    val ErrorContainer = Color(0xFF4A1620)

    /** Favorite heart */
    val Heart = Color(0xFFFF5A6E)

    /** Delete, recording, destructive actions: readable on the dark page and on a focused (white) button */
    val Danger = Color(0xFFE5484D)

    /** Profile avatar */
    val Avatar = Color(0xFF00739D)
}

/**
 * The default Minuit theme: dark schemes from the JellyVault palette, light schemes kept from the old purple theme
 */
val JvThemeColors: ThemeColors =
    object : ThemeColors {
        override val lightSchemeMaterial = PurpleThemeColors.lightSchemeMaterial
        override val lightScheme = PurpleThemeColors.lightScheme

        override val darkSchemeMaterial =
            androidx.compose.material3.darkColorScheme(
                primary = JvColors.Accent,
                onPrimary = JvColors.OnAccent,
                primaryContainer = JvColors.SurfaceHigh,
                onPrimaryContainer = JvColors.Text,
                secondary = JvColors.TextSecondary,
                onSecondary = JvColors.Night,
                secondaryContainer = JvColors.Surface,
                onSecondaryContainer = JvColors.Text,
                tertiary = JvColors.Accent,
                onTertiary = JvColors.OnAccent,
                background = JvColors.Night,
                onBackground = JvColors.Text,
                surface = JvColors.Night,
                onSurface = JvColors.Text,
                surfaceVariant = JvColors.SurfaceHigh,
                onSurfaceVariant = JvColors.TextSecondary,
                surfaceTint = JvColors.Accent,
                inverseSurface = JvColors.Text,
                inverseOnSurface = JvColors.Night,
                inversePrimary = JvColors.Accent,
                error = JvColors.Error,
                onError = JvColors.Night,
                errorContainer = JvColors.ErrorContainer,
                onErrorContainer = JvColors.Text,
                scrim = Color.Black,
                surfaceContainerLowest = JvColors.Night,
                surfaceContainerLow = JvColors.Surface,
                surfaceContainer = JvColors.Surface,
                surfaceContainerHigh = JvColors.SurfaceHigh,
                surfaceContainerHighest = JvColors.SurfaceHigh,
            )

        override val darkScheme =
            androidx.tv.material3.darkColorScheme(
                primary = JvColors.Accent,
                onPrimary = JvColors.OnAccent,
                primaryContainer = JvColors.SurfaceHigh,
                onPrimaryContainer = JvColors.Text,
                secondary = JvColors.TextSecondary,
                onSecondary = JvColors.Night,
                secondaryContainer = JvColors.Surface,
                onSecondaryContainer = JvColors.Text,
                tertiary = JvColors.Accent,
                onTertiary = JvColors.OnAccent,
                background = JvColors.Night,
                onBackground = JvColors.Text,
                surface = JvColors.Night,
                onSurface = JvColors.Text,
                surfaceVariant = JvColors.SurfaceHigh,
                onSurfaceVariant = JvColors.TextSecondary,
                surfaceTint = JvColors.Accent,
                inverseSurface = JvColors.Text,
                inverseOnSurface = JvColors.Night,
                inversePrimary = JvColors.Accent,
                error = JvColors.Error,
                onError = JvColors.Night,
                errorContainer = JvColors.ErrorContainer,
                onErrorContainer = JvColors.Text,
                scrim = Color.Black,
                border = JvColors.Text,
                borderVariant = JvColors.RuleStrong,
            )
    }
