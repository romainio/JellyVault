package tv.jellyvault.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The intro's logo is drawn through a hue rotation that turns the violet artwork into the Minuit azure */
class LogoHueShiftTest {
    private val matrix = logoHueShift(degrees = -65f, saturation = 0.9f).values

    private fun shift(rgb: FloatArray): FloatArray =
        FloatArray(3) { row -> (0..2).sumOf { (matrix[row * 5 + it] * rgb[it]).toDouble() }.toFloat().coerceIn(0f, 1f) }

    private fun hue(rgb: FloatArray): Float {
        val hsb = java.awt.Color.RGBtoHSB((rgb[0] * 255).toInt(), (rgb[1] * 255).toInt(), (rgb[2] * 255).toInt(), null)
        return hsb[0] * 360f
    }

    @Test
    fun logo_violet_becomes_azure() {
        // The artwork's main violet and its pink highlight
        val violet = floatArrayOf(0x6E / 255f, 0x3C / 255f, 1f)
        val pink = floatArrayOf(0xE0 / 255f, 0x9C / 255f, 1f)
        assertTrue(hue(violet) > 250f)
        val shifted = hue(shift(violet))
        assertTrue("violet went to $shifted", shifted in 185f..215f)
        assertTrue("pink highlight went to ${hue(shift(pink))}", hue(shift(pink)) in 190f..240f)
    }

    @Test
    fun white_and_alpha_are_kept() {
        val white = shift(floatArrayOf(1f, 1f, 1f))
        white.forEach { assertEquals(1f, it, 0.01f) }
        // Alpha row is identity, no offsets: transparent pixels stay transparent
        assertEquals(listOf(0f, 0f, 0f, 1f, 0f), matrix.slice(15..19))
        listOf(4, 9, 14).forEach { assertEquals(0f, matrix[it], 0f) }
    }
}
