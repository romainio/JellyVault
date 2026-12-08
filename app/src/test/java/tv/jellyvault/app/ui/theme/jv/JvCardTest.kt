package tv.jellyvault.app.ui.theme.jv

import android.app.Application
import android.graphics.Bitmap
import android.view.KeyEvent.ACTION_DOWN
import android.view.KeyEvent.ACTION_UP
import android.view.KeyEvent.KEYCODE_DPAD_CENTER
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.surfaceColorAtElevation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tv.jellyvault.app.ui.theme.JellyVaultTheme
import kotlin.math.abs

/**
 * [JvCard] replaces the TV Material Card on the home rows: it must look and answer the remote exactly like the Card
 * it replaces (set up with [JvCardDefaults])
 */
@OptIn(ExperimentalTestApi::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = "w300dp-h300dp-xhdpi")
@RunWith(RobolectricTestRunner::class)
class JvCardTest {
    @get:Rule
    val rule = createComposeRule()

    private var useJvCard by mutableStateOf(false)

    /** Which card's set-up is compared */
    private var setup = Setup.POSTER
    private var clicks = 0
    private var longClicks = 0

    @Test
    fun looks_like_the_tv_material_card_focused_and_not() = comparePictures()

    @Test
    fun a_landscape_card_with_its_own_container_looks_the_same() {
        setup = Setup.LANDSCAPE
        comparePictures()
    }

    @Test
    fun a_round_person_card_with_its_thicker_edge_looks_the_same() {
        setup = Setup.PERSON
        comparePictures()
    }

    @Test
    fun a_shelf_card_that_does_not_grow_but_casts_a_shadow_looks_the_same() {
        setup = Setup.SHELF
        comparePictures()
    }

    private fun comparePictures() {
        rule.setCards()
        val tvIdle = rule.capture()
        rule.focusCard()
        val tvFocused = rule.capture()

        useJvCard = true
        rule.waitForIdle()
        val jvIdle = rule.capture()
        rule.focusCard()
        val jvFocused = rule.capture()

        assertSame("unfocused", tvIdle, jvIdle)
        assertSame("focused", tvFocused, jvFocused)
        // The focused capture really shows the focus (scale and edge), or the comparison would prove nothing
        assertTrue(differentPixels(tvIdle, tvFocused) > 1000)
    }

    @Test
    fun ok_clicks_on_release_and_a_held_ok_long_clicks_once() {
        listOf(false, true).forEach { jv ->
            useJvCard = jv
            clicks = 0
            longClicks = 0
            if (!jv) rule.setCards() else rule.waitForIdle()
            rule.focusCard()
            val card = rule.onNodeWithTag(CARD)

            card.performKeyPress(key(ACTION_DOWN, 0))
            assertEquals("no click on key down ($jv)", 0, clicks)
            card.performKeyPress(key(ACTION_UP, 0))
            assertEquals("click on key up ($jv)", 1, clicks)

            card.performKeyPress(key(ACTION_DOWN, 0))
            card.performKeyPress(key(ACTION_DOWN, 1))
            card.performKeyPress(key(ACTION_DOWN, 2))
            card.performKeyPress(key(ACTION_UP, 0))
            assertEquals("one long click when held ($jv)", 1, longClicks)
            assertEquals("no click after a long click ($jv)", 1, clicks)
        }
    }

    private fun key(
        action: Int,
        repeat: Int,
    ) = KeyEvent(android.view.KeyEvent(0L, 0L, action, KEYCODE_DPAD_CENTER, repeat))

    private fun ComposeContentTestRule.setCards() =
        setContent {
            JellyVaultTheme {
                Box(Modifier.fillMaxSize().background(JvColors.Night), contentAlignment = Alignment.Center) {
                    // A fresh interaction source per implementation, as each card owns its own
                    if (useJvCard) TestCard(jv = true) else TestCard(jv = false)
                }
            }
        }

    @Composable
    private fun TestCard(jv: Boolean) {
        val source = remember { MutableInteractionSource() }
        val size =
            when (setup) {
                Setup.LANDSCAPE -> DpSize(160.dp, 90.dp)
                Setup.PERSON -> DpSize(110.dp, 110.dp)
                else -> DpSize(100.dp, 150.dp)
            }
        val modifier = Modifier.size(size).testTag(CARD)
        val shape =
            when (setup) {
                Setup.LANDSCAPE -> JvShapes.Landscape
                Setup.PERSON -> CircleShape
                else -> JvShapes.Poster
            }
        val container =
            when (setup) {
                Setup.LANDSCAPE -> MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)
                Setup.PERSON -> Color.Transparent
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
        val edge =
            if (setup == Setup.PERSON) {
                BorderStroke(3.dp, MaterialTheme.colorScheme.border)
            } else {
                BorderStroke(JvFocus.BORDER, JvColors.Text.copy(alpha = 0.55f))
            }
        val scale = if (setup == Setup.SHELF) 1f else JvFocus.CARD_SCALE
        // The shelf card's glow is a black shadow, invisible on the night background: compared in azure instead
        val glow = if (setup == Setup.SHELF) Glow(elevationColor = JvColors.Accent, elevation = 12.dp) else Glow.None
        val content: @Composable () -> Unit = {
            Box(
                Modifier
                    .fillMaxSize(if (setup == Setup.LANDSCAPE) 0.5f else 1f)
                    .background(Brush.verticalGradient(listOf(Color(0xFFE0A030), Color(0xFF2050C0)))),
            )
        }
        if (jv) {
            JvCard(
                onClick = { clicks++ },
                onLongClick = { longClicks++ },
                interactionSource = source,
                modifier = modifier,
                shape = shape,
                containerColor = container,
                focusedScale = scale,
                focusedBorder = edge,
                focusedGlow = glow,
            ) { content() }
        } else {
            Card(
                onClick = { clicks++ },
                onLongClick = { longClicks++ },
                interactionSource = source,
                scale = CardDefaults.scale(focusedScale = scale),
                border = CardDefaults.border(focusedBorder = Border(edge, shape = shape)),
                glow = CardDefaults.glow(focusedGlow = glow),
                shape = CardDefaults.shape(shape),
                colors = CardDefaults.colors(containerColor = container),
                modifier = modifier,
            ) { content() }
        }
    }

    private fun ComposeContentTestRule.focusCard() {
        onNodeWithTag(CARD).requestFocus()
        mainClock.advanceTimeBy(2_000)
        waitForIdle()
    }

    private fun ComposeContentTestRule.capture(): Bitmap = onRoot().captureToImage().asAndroidBitmap()

    private fun differentPixels(
        a: Bitmap,
        b: Bitmap,
    ): Int {
        var n = 0
        for (y in 0 until a.height) {
            for (x in 0 until a.width) {
                val p = a.getPixel(x, y)
                val q = b.getPixel(x, y)
                val d =
                    maxOf(
                        abs((p shr 16 and 0xFF) - (q shr 16 and 0xFF)),
                        abs((p shr 8 and 0xFF) - (q shr 8 and 0xFF)),
                        abs((p and 0xFF) - (q and 0xFF)),
                    )
                if (d > TOLERANCE) n++
            }
        }
        return n
    }

    private fun assertSame(
        label: String,
        expected: Bitmap,
        actual: Bitmap,
    ) {
        assertEquals("$label size", expected.width to expected.height, actual.width to actual.height)
        assertEquals("$label: pixels that differ", 0, differentPixels(expected, actual))
    }

    private enum class Setup { POSTER, LANDSCAPE, PERSON, SHELF }

    private companion object {
        const val CARD = "card"
        const val TOLERANCE = 2
    }
}
