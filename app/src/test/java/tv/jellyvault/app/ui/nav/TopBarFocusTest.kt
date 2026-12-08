package tv.jellyvault.app.ui.nav

import android.app.Application
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tv.jellyvault.app.data.model.JellyfinUser
import java.util.UUID

/**
 * The top bar replaced the side rail: Up from the page must land on the current tab, Down must come back to the page
 */
@OptIn(ExperimentalTestApi::class)
@Config(application = Application::class, sdk = [34])
@RunWith(RobolectricTestRunner::class)
class TopBarFocusTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun up_from_the_page_reaches_the_current_tab_and_down_comes_back() = checkUpAndDown(selectedKey = "series", label = "Series")

    @Test
    fun the_last_tab_my_library_takes_and_gives_back_focus() {
        checkUpAndDown(selectedKey = "mylibrary", label = "My library")
        // Left from the right-most tab walks back through the libraries
        rule.onNodeWithText("My library").requestFocus()
        rule.onNodeWithText("My library").performKeyInput { pressKey(Key.DirectionLeft) }
        rule.waitForIdle()
        rule.onNodeWithText("Series").assertIsFocused()
    }

    private fun checkUpAndDown(
        selectedKey: String,
        label: String,
    ) {
        val user = JellyfinUser(id = UUID.randomUUID(), name = "Alex", serverId = UUID.randomUUID(), accessToken = null)
        rule.setContent {
            val selected = remember { FocusRequester() }
            Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                TopBar(
                    tabs =
                        listOf(
                            TopBarTab(key = "search", label = "Search") {},
                            TopBarTab(key = "home", label = "Home") {},
                            TopBarTab(key = "movies", label = "Movies") {},
                            TopBarTab(key = "series", label = "Series") {},
                            // "My library" closes the group on the right
                            TopBarTab(key = "mylibrary", label = "My library") {},
                        ),
                    selectedKey = selectedKey,
                    user = user,
                    userImageUrl = null,
                    showClock = false,
                    onClickAvatar = {},
                    selectedFocusRequester = selected,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    repeat(4) { col ->
                        val source = remember { MutableInteractionSource() }
                        Box(Modifier.size(116.dp, 172.dp).focusable(interactionSource = source).testTag("card_$col"))
                    }
                }
            }
        }
        rule.onNodeWithTag("card_0").requestFocus()
        rule.waitForIdle()
        rule.onNodeWithTag("card_0").performKeyInput { pressKey(Key.DirectionUp) }
        rule.waitForIdle()
        rule.onNodeWithText(label).assertIsFocused()
        rule.onNodeWithText(label).performKeyInput { pressKey(Key.DirectionDown) }
        rule.waitForIdle()
        // Back in the page (each page then restores its own last card)
        val focusedTags =
            rule
                .onAllNodes(isFocused())
                .fetchSemanticsNodes()
                .mapNotNull { it.config.getOrNull(SemanticsProperties.TestTag) }
        assertTrue("focus went to $focusedTags", focusedTags.any { it.startsWith("card_") })
    }
}
