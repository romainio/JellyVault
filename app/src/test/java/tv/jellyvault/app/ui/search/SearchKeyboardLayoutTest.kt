package tv.jellyvault.app.ui.search

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tv.jellyvault.app.ui.theme.JellyVaultTheme

@Config(application = Application::class, sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
@RunWith(RobolectricTestRunner::class)
class SearchKeyboardLayoutTest {
    @get:Rule
    val rule = createComposeRule()

    private fun right(text: String) =
        rule
            .onNode(hasText(text) and hasClickAction())
            .getBoundsInRoot()
            .right.value

    @Test
    fun the_view_options_end_where_the_keyboard_ends() {
        rule.setContent {
            JellyVaultTheme {
                Column(Modifier.width(288.dp)) {
                    SearchKeyboard({}, {}, {})
                    SearchKeyboardFooter({})
                }
            }
        }
        assertEquals(right("Clear"), right("View options"), 0.6f)
    }
}
