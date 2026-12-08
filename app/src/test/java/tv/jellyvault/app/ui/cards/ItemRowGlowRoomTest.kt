package tv.jellyvault.app.ui.cards

import android.app.Application
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The rows are measured bigger than the place they take (room for the focused card's halo, and the page margins when
 * they run to the screen edges): the D-pad must still go straight down to the next row, and the rows must not move.
 */
@OptIn(ExperimentalTestApi::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w960dp-h540dp")
@RunWith(RobolectricTestRunner::class)
class ItemRowGlowRoomTest {
    @get:Rule
    val rule = createComposeRule()

    private fun setRows(bleed: Boolean) {
        rule.setContent {
            Column {
                repeat(2) { row ->
                    ItemRow(
                        title = "Row $row",
                        items = List(8) { it },
                        onClickItem = { _, _ -> },
                        onLongClickItem = { _, _ -> },
                        bleedStart = if (bleed) 48.dp else 0.dp,
                        bleedEnd = if (bleed) 16.dp else 0.dp,
                        cardContent = { index, _, modifier, _, _ ->
                            Box(modifier.size(116.dp, 172.dp).focusable().testTag("card_${row}_$index"))
                        },
                    )
                }
            }
        }
    }

    private fun focusedTag(): String? =
        rule
            .onAllNodes(isFocused())
            .fetchSemanticsNodes()
            .firstNotNullOfOrNull { it.config.getOrNull(SemanticsProperties.TestTag) }

    @Test
    fun down_and_up_move_between_the_rows() {
        setRows(bleed = true)
        rule.onNodeWithTag("card_0_2").requestFocus()
        rule.waitForIdle()
        rule.onNodeWithTag("card_0_2").performKeyInput { pressKey(Key.DirectionDown) }
        rule.waitForIdle()
        // Each row restores its own card on entry: Down lands in the next row, not on a neighbour of the same row
        val down = focusedTag()
        assertTrue("focus went to $down", down?.startsWith("card_1_") == true)
        rule.onNodeWithTag(down!!).performKeyInput { pressKey(Key.DirectionUp) }
        rule.waitForIdle()
        val up = focusedTag()
        assertTrue("focus went to $up", up?.startsWith("card_0_") == true)
        // Left and right stay in the row
        val column = up!!.substringAfterLast('_').toInt()
        rule.onNodeWithTag(up).performKeyInput { pressKey(Key.DirectionRight) }
        rule.waitForIdle()
        rule.onNodeWithTag("card_0_${column + 1}").assertIsFocused()
    }

    @Test
    fun the_halo_room_does_not_move_the_rows_and_cards_keep_their_place() {
        setRows(bleed = true)
        val secondTitle = rule.onNodeWithText("Row 1").getUnclippedBoundsInRoot()
        val firstCard = rule.onNodeWithTag("card_0_0").getUnclippedBoundsInRoot()
        // Title, 8 dp, then the cards between 8 dp of padding: the next row starts right under them
        val firstTitle = rule.onNodeWithText("Row 0").getUnclippedBoundsInRoot()
        assertEquals(firstTitle.bottom + 8.dp + 8.dp, firstCard.top)
        assertEquals(firstCard.bottom + 8.dp, secondTitle.top)
        // The cards stay 16 dp in from the row, the bleed only lets the row run on past its edges
        assertEquals(16.dp, firstCard.left)
    }
}
