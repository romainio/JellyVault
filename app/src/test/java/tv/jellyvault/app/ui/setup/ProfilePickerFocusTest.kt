package tv.jellyvault.app.ui.setup

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tv.jellyvault.app.data.model.JellyfinUser
import tv.jellyvault.app.ui.theme.JellyVaultTheme
import java.util.UUID

/**
 * "Who's watching?": Right walks the profile tiles up to "Add", Down reaches "Switch servers" and Up comes back.
 * The focused tile only scales (no lift), so D-pad focus search keeps reading its real place.
 */
@OptIn(ExperimentalTestApi::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
@RunWith(RobolectricTestRunner::class)
class ProfilePickerFocusTest {
    @get:Rule
    val rule = createComposeRule()

    private val serverId = UUID.randomUUID()

    private fun user(name: String) =
        JellyfinUserAndImage(
            user = JellyfinUser(id = UUID.randomUUID(), name = name, serverId = serverId, accessToken = "token"),
            imageUrl = null,
            known = true,
        )

    @Test
    fun right_walks_the_tiles_and_down_reaches_switch_server() {
        rule.setContent {
            JellyVaultTheme {
                UserList(
                    users = listOf(user("Alex"), user("Sam"), user("Guest")),
                    serverLabel = "Home server, jellyfin.local",
                    onSwitchUser = {},
                    onAddUser = {},
                    onRemoveUser = {},
                    onSwitchServer = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        rule.waitForIdle()
        // The first profile is focused when the screen opens
        rule.onNodeWithTag("user_tile_0").assertIsFocused()

        listOf("user_tile_1", "user_tile_2", "add_user").fold("user_tile_0") { from, to ->
            rule.onNodeWithTag(from).performKeyInput { pressKey(Key.DirectionRight) }
            rule.waitForIdle()
            rule.onNodeWithTag(to).assertIsFocused()
            to
        }

        rule.onNodeWithTag("add_user").performKeyInput { pressKey(Key.DirectionDown) }
        rule.waitForIdle()
        rule.onNodeWithTag("switch_server").assertIsFocused()

        rule.onNodeWithTag("switch_server").performKeyInput { pressKey(Key.DirectionUp) }
        rule.waitForIdle()
        rule.onNodeWithTag("add_user").assertIsFocused()
    }

    @Test
    fun down_from_a_middle_tile_reaches_switch_server() {
        rule.setContent {
            JellyVaultTheme {
                UserList(
                    users = listOf(user("Alex"), user("Sam"), user("Guest")),
                    serverLabel = "jellyfin.local",
                    onSwitchUser = {},
                    onAddUser = {},
                    onRemoveUser = {},
                    onSwitchServer = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithTag("user_tile_0").performKeyInput { pressKey(Key.DirectionRight) }
        rule.waitForIdle()
        rule.onNodeWithTag("user_tile_1").assertIsFocused()
        rule.onNodeWithTag("user_tile_1").performKeyInput { pressKey(Key.DirectionDown) }
        rule.waitForIdle()
        rule.onNodeWithTag("switch_server").assertIsFocused()
    }
}
