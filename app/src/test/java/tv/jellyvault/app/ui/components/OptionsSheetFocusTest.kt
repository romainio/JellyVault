package tv.jellyvault.app.ui.components

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tv.jellyvault.app.ui.theme.JellyVaultTheme
import tv.jellyvault.app.ui.theme.jv.JvIcons

/**
 * The options sheet of the title pages: the D-pad walks its rows, Back goes back to the parent list of a sub-choice,
 * then closes the sheet and gives the focus back to the ⋯ More button
 */
@OptIn(ExperimentalTestApi::class)
@Config(application = Application::class, sdk = [34])
@RunWith(RobolectricTestRunner::class)
class OptionsSheetFocusTest {
    @get:Rule
    val rule = createComposeRule()

    private fun setUpSheet() {
        rule.setContent {
            JellyVaultTheme {
                var open by remember { mutableStateOf(false) }
                var sub by remember { mutableStateOf(false) }
                var returnKey by remember { mutableStateOf<String?>(null) }
                Box {
                    MoreButton(onClick = { open = true }, modifier = Modifier.testTag("more"))
                    if (open) {
                        // One sheet whose rows change, as TitleOptionsSheet does
                        OptionsSheet(
                            title = if (sub) "Version" else "Plus d’options",
                            caption = "Dune",
                            entries =
                                if (sub) {
                                    listOf(
                                        OptionRow("2160p", selected = false) {},
                                        OptionRow("1080p", selected = true) {},
                                    )
                                } else {
                                    listOf(
                                        OptionRow("Marquer comme vu", JvIcons.Check) {},
                                        OptionRow("Version", JvIcons.Film, value = "2160p", opensChoice = true, key = "version") {
                                            returnKey = "version"
                                            sub = true
                                        },
                                        OptionRow("Supprimer du serveur", JvIcons.Trash, danger = true) {},
                                    )
                                },
                            onDismissRequest = { open = false },
                            pageKey = sub,
                            focusKey = returnKey,
                            onBack = { sub = false }.takeIf { sub },
                        )
                    }
                }
            }
        }
        rule.onNodeWithTag("more").requestFocus()
        rule.onNodeWithTag("more").performKeyInput { pressKey(Key.DirectionCenter) }
        rule.waitForIdle()
    }

    @Test
    fun dpad_moves_between_rows_and_back_closes() {
        setUpSheet()
        rule.onNodeWithText("Marquer comme vu").assertExists()
        rule.onNodeWithTag("option_0").assertIsFocused()
        rule.onNodeWithTag("option_0").performKeyInput { pressKey(Key.DirectionDown) }
        rule.waitForIdle()
        rule.onNodeWithTag("option_1").assertIsFocused()
        rule.onNodeWithTag("option_1").performKeyInput { pressKey(Key.DirectionDown) }
        rule.waitForIdle()
        rule.onNodeWithTag("option_2").assertIsFocused()
        rule.onNodeWithTag("option_2").performKeyInput { pressKey(Key.DirectionUp) }
        rule.waitForIdle()
        rule.onNodeWithTag("option_1").assertIsFocused()
        rule.onNodeWithTag("option_1").performKeyInput { pressKey(Key.DirectionUp) }
        rule.waitForIdle()
        rule.onNodeWithTag("option_0").assertIsFocused()

        rule.onNodeWithTag("option_0").performKeyInput { pressKey(Key.Back) }
        rule.waitForIdle()
        rule.onNodeWithTag("options_sheet").assertDoesNotExist()
        rule.onNodeWithTag("more").assertIsFocused()
    }

    @Test
    fun back_from_a_choice_returns_to_the_list() {
        setUpSheet()
        rule.onNodeWithTag("option_0").performKeyInput { pressKey(Key.DirectionDown) }
        rule.waitForIdle()
        rule.onNodeWithTag("option_1").performKeyInput { pressKey(Key.DirectionCenter) }
        rule.waitForIdle()
        // The choice opens on its selected row
        rule.onNodeWithText("1080p").assertExists()
        rule.onNodeWithTag("option_1").assertIsFocused()

        rule.onNodeWithTag("option_1").performKeyInput { pressKey(Key.Back) }
        rule.waitForIdle()
        rule.onNodeWithText("Marquer comme vu").assertExists()
        rule.onNodeWithTag("option_1").assertIsFocused()
    }
}
