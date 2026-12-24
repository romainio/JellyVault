package tv.jellyvault.app.ui.playback

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import io.mockk.every
import io.mockk.mockk
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tv.jellyvault.app.data.model.BaseItem
import tv.jellyvault.app.services.ImageUrlService
import tv.jellyvault.app.ui.LocalImageUrlService
import tv.jellyvault.app.ui.playback.overlay.PlaybackOverlay
import tv.jellyvault.app.ui.theme.JellyVaultTheme
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

/**
 * The panel at the bottom of the player: everything starts and ends on the same lines, and nothing moves when the seek
 * bar takes focus
 */
@OptIn(ExperimentalTestApi::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
@RunWith(RobolectricTestRunner::class)
class PlaybackOverlayLayoutTest {
    @get:Rule
    val rule = createComposeRule()

    private val player =
        mockk<Player>(relaxed = true) {
            every { duration } returns 7_260_000L
            every { currentPosition } returns 2_400_000L
            every { bufferedPosition } returns 2_900_000L
            every { playbackParameters } returns PlaybackParameters.DEFAULT
        }

    private fun show(year: Int?) {
        // The times are refreshed in an endless loop: the clock is moved by hand
        rule.mainClock.autoAdvance = false
        val controls = ControllerViewState(5_000, true).also { it.showControls() }
        val film = BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.MOVIE, name = "A film", productionYear = year)
        rule.setContent {
            CompositionLocalProvider(LocalImageUrlService provides mockk<ImageUrlService>(relaxed = true)) {
                JellyVaultTheme {
                    PlaybackOverlay(
                        item = BaseItem(film),
                        chapters = emptyList(),
                        player = player,
                        controllerViewState = controls,
                        showPlay = false,
                        showClock = false,
                        previousEnabled = true,
                        nextEnabled = true,
                        seekEnabled = true,
                        seekBack = 10.seconds,
                        skipBackOnResume = null,
                        seekForward = 30.seconds,
                        onPlaybackActionClick = {},
                        onClickPlaybackDialogType = {},
                        onSeekBarChange = {},
                        showDebugInfo = false,
                        currentPlayback = null,
                        currentSegment = null,
                        analyticsState = AnalyticsState(),
                        queue = emptyList(),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        rule.mainClock.advanceTimeBy(1_500)
    }

    private fun focusSeekBar() {
        rule.onNode(isFocused()).performKeyInput { pressKey(Key.DirectionUp) }
        rule.mainClock.advanceTimeBy(1_500)
    }

    private fun bounds(text: String) = rule.onNodeWithText(text, substring = true).getBoundsInRoot()

    private fun bounds(matcher: SemanticsMatcher): DpRect = rule.onNode(matcher).getBoundsInRoot()

    private fun assertSame(
        expected: Dp,
        actual: Dp,
    ) = assertEquals(expected.value, actual.value, 0.6f)

    @Test
    fun the_texts_and_the_seek_bar_start_and_end_on_the_same_lines() {
        show(year = 2014)
        focusSeekBar()
        val bar = bounds(isFocused())
        assertSame(40.dp, bar.left)
        assertSame(920.dp, bar.right)
        listOf("A film", "2014", "Queue").forEach { assertSame(bar.left, bounds(it).left) }
        listOf("Ends at", "-1").forEach { assertSame(bar.right, bounds(it).right) }
    }

    @Test
    fun the_end_time_stays_on_the_right_without_a_year() {
        show(year = null)
        assertSame(920.dp, bounds("Ends at").right)
    }

    @Test
    fun focusing_the_seek_bar_moves_nothing_and_its_time_shows_above_the_panel() {
        show(year = 2014)
        val before = listOf("A film", "2014", "Queue").map { bounds(it) }
        focusSeekBar()
        assertEquals(before, listOf("A film", "2014", "Queue").map { bounds(it) })
        // The time played is under the bar, and in the preview
        val times = rule.onAllNodesWithText("40", substring = true)
        val shown = times.fetchSemanticsNodes().indices.map { times[it].getBoundsInRoot() }
        assertEquals(2, shown.size)
        assertTrue(shown.minOf { it.bottom } <= before[0].top)
    }
}
