package tv.jellyvault.app.ui.main

import android.app.Application
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.SuccessResult
import io.mockk.mockk
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.data.model.BaseItem
import tv.jellyvault.app.data.model.HomeRowConfig
import tv.jellyvault.app.services.ImageUrlService
import tv.jellyvault.app.ui.LocalImageUrlService
import tv.jellyvault.app.ui.data.RowColumn
import tv.jellyvault.app.ui.theme.JellyVaultTheme
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.ui.util.StringStringProvider
import tv.jellyvault.app.util.HomeRowLoadingState
import java.util.UUID
import kotlin.io.path.createTempDirectory

/**
 * Launch with the last home: the snapshot's rows are on screen before any network answer, then the fresh rows replace
 * them in place while the remote stays on the same card
 */
@OptIn(ExperimentalTestApi::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
@RunWith(RobolectricTestRunner::class)
class HomeSnapshotSwapTest {
    @get:Rule
    val rule = createComposeRule()

    private val ids = List(3) { r -> List(12) { UUID.randomUUID() } }
    private val keys: List<HomeRowConfig> =
        listOf(
            HomeRowConfig.TmdbTrending(TmdbMediaType.MOVIE),
            HomeRowConfig.ContinueWatching(),
            HomeRowConfig.TmdbForYou(TmdbMediaType.MOVIE),
        )

    private fun rows(label: String): List<HomeRowLoadingState> =
        (0 until 3).map { r ->
            HomeRowLoadingState.Success(
                title = StringStringProvider("Row $r"),
                items =
                    (0 until 12).map { c ->
                        BaseItem(BaseItemDto(id = ids[r][c], type = BaseItemKind.MOVIE, name = "$label $r-$c", productionYear = 2000 + c))
                    },
                rowType = keys[r],
            )
        }

    @Before
    fun setUp() {
        // Pictures load at once, as from Coil's disk cache
        val context = ApplicationProvider.getApplicationContext<Application>()
        SingletonImageLoader.setUnsafe(
            ImageLoader
                .Builder(context)
                .components {
                    add(
                        Interceptor { chain ->
                            SuccessResult(ColorDrawable(android.graphics.Color.BLUE).asImage(), chain.request, DataSource.DISK)
                        },
                    )
                }.build(),
        )
    }

    @After
    fun tearDown() {
        SingletonImageLoader.reset()
    }

    @Test
    fun snapshot_shows_without_network_then_fresh_rows_swap_in_keeping_the_focus() {
        // The snapshot as the last launch saved it, read back from disk: no server, no TMDB involved
        val dir = createTempDirectory("snapshot").toFile()
        val files = HomeSnapshotFiles(dir, appBuild = { "1-1" })
        val server = UUID.randomUUID()
        val user = UUID.randomUUID()
        files.write(files.snapshot(server, user, "fr-FR", snapshotRows(keys, rows("Old"))))
        val snapshot = files.read(server, user)!!
        dir.deleteRecursively()

        var homeRows by mutableStateOf(snapshot.homeRows())
        var position by mutableStateOf(RowColumn(-1, -1))
        rule.setContent {
            CompositionLocalProvider(LocalImageUrlService provides mockk<ImageUrlService>(relaxed = true)) {
                JellyVaultTheme {
                    Box(Modifier.size(960.dp, 540.dp).background(JvColors.Night)) {
                        HomePageContent(
                            homeRows = homeRows,
                            position = position,
                            onFocusPosition = { position = it },
                            onClickItem = { _, _ -> },
                            onLongClickItem = { _, _ -> },
                            onClickPlay = { _, _ -> },
                            showClock = false,
                            onUpdateBackdrop = {},
                            showLogo = false,
                            showViewMore = true,
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
        if (rule.onAllNodes(isFocused()).fetchSemanticsNodes().isEmpty()) rule.onAllNodes(isFocusable())[0].requestFocus()
        repeat(3) {
            rule.onNode(isFocused()).performKeyInput { pressKey(Key.DirectionRight) }
            rule.waitForIdle()
        }
        assertEquals(RowColumn(0, 3), position)
        // The header shows the focused snapshot title
        rule.onNodeWithText("Old 0-3").assertIsDisplayed()

        // The fresh rows: same titles (same ids), newer data
        homeRows = rows("New")
        rule.waitForIdle()
        assertEquals("the focus did not move", RowColumn(0, 3), position)
        rule.onNodeWithText("New 0-3").assertIsDisplayed()
        // Still on that card: the next press goes to the next one
        rule.onNode(isFocused()).performKeyInput { pressKey(Key.DirectionRight) }
        rule.waitForIdle()
        assertEquals(RowColumn(0, 4), position)
    }
}
