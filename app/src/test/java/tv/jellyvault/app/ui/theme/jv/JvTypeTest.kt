package tv.jellyvault.app.ui.theme.jv

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import tv.jellyvault.app.ui.theme.AppTypography

class JvTypeTest {
    @Test
    fun scale_matches_the_spec() {
        with(JvTypography) {
            assertEquals(44.sp, headlineMedium.fontSize)
            assertEquals(FontWeight.Bold, headlineMedium.fontWeight)
            assertEquals(22.sp, headlineSmall.fontSize)
            assertEquals(16.sp, titleLarge.fontSize)
            assertEquals(FontWeight.SemiBold, titleLarge.fontWeight)
            assertEquals(12.sp, titleSmall.fontSize)
            assertEquals(14.sp, bodyMedium.fontSize)
            assertEquals(14.sp, labelLarge.fontSize)
            assertEquals(FontWeight.SemiBold, labelLarge.fontWeight)
        }
    }

    @Test
    fun only_five_sizes_are_used() {
        with(JvTypography) {
            val sizes =
                listOf(
                    displaySmall,
                    headlineLarge,
                    headlineMedium,
                    headlineSmall,
                    titleLarge,
                    titleMedium,
                    titleSmall,
                    bodyLarge,
                    bodyMedium,
                    bodySmall,
                    labelLarge,
                    labelMedium,
                    labelSmall,
                ).map { it.fontSize.value.toInt() }.toSet()
            assertEquals(setOf(44, 22, 16, 14, 12), sizes)
        }
    }

    @Test
    fun every_role_uses_figtree_in_both_libraries() {
        listOf(JvTypography.headlineMedium, JvTypography.bodyMedium, JvTypography.labelSmall, JvTypography.displaySmall)
            .forEach { assertSame(Figtree, it.fontFamily) }
        listOf(JvMaterialTypography.bodyLarge, JvMaterialTypography.titleMedium, JvMaterialTypography.labelLarge)
            .forEach { assertSame(Figtree, it.fontFamily) }
        assertSame(JvTypography, AppTypography)
    }
}
