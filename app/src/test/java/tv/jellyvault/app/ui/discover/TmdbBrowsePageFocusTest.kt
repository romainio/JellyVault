package tv.jellyvault.app.ui.discover

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tv.jellyvault.app.catalog.BrowseRowKind
import tv.jellyvault.app.catalog.BrowseTarget
import tv.jellyvault.app.catalog.CatalogGenre
import tv.jellyvault.app.catalog.CatalogRepository
import tv.jellyvault.app.catalog.LongRowCards
import tv.jellyvault.app.catalog.MediaCard
import tv.jellyvault.app.catalog.RowGroup
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.catalog.toBaseItem
import tv.jellyvault.app.preferences.AppPreferences
import tv.jellyvault.app.preferences.UserPreferences
import tv.jellyvault.app.services.ImageUrlService
import tv.jellyvault.app.services.NavigationManager
import tv.jellyvault.app.ui.LocalImageUrlService
import tv.jellyvault.app.ui.nav.Destination
import tv.jellyvault.app.ui.theme.JellyVaultTheme
import tv.jellyvault.app.ui.util.StringStringProvider
import tv.jellyvault.app.util.HomeRowLoadingState

/**
 * The remote on a genre page: the shortcuts, the rows and "See more"
 */
@OptIn(ExperimentalTestApi::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
@RunWith(RobolectricTestRunner::class)
class TmdbBrowsePageFocusTest {
    @get:Rule
    val rule = createComposeRule()

    private val navigation = mockk<NavigationManager>(relaxed = true)
    private val catalog = mockk<CatalogRepository>()
    private val genre = BrowseTarget.Genre(CatalogGenre.DRAMA, TmdbMediaType.MOVIE)
    private lateinit var viewModel: TmdbBrowseViewModel

    private fun card(id: Int) =
        MediaCard.Remote(TmdbItem(id, TmdbMediaType.MOVIE, "Film $id", null, "/p.jpg", null, "2020-01-01", 7.0, listOf(18)))

    private fun show(target: BrowseTarget) {
        var row = 0
        coEvery { catalog.longRow(any(), any()) } answers {
            val first = 100 * ++row
            // Three titles then "See more": quick to reach with the remote
            LongRowCards((1..3).map { card(first + it) }, hasMore = true)
        }
        coEvery { catalog.queryPage(any(), any()) } returns ((9001..9006).map { card(it) } to 1)
        coEvery { catalog.longRowPage(any<BrowseRowKind.LongRow>(), any()) } returns ((9001..9012).map { card(it) } to 1)
        viewModel = TmdbBrowseViewModel(catalog, navigation, mockk(relaxed = true))
        showPage(target, viewModel)
        rule.waitUntil(5_000) { target !is BrowseTarget.Genre || viewModel.rows.value.isNotEmpty() }
        settle()
    }

    private fun showPage(
        target: BrowseTarget,
        viewModel: TmdbBrowseViewModel,
    ) {
        rule.setContent {
            CompositionLocalProvider(LocalImageUrlService provides mockk<ImageUrlService>(relaxed = true)) {
                JellyVaultTheme {
                    Box(Modifier.size(960.dp, 540.dp)) {
                        TmdbBrowsePage(
                            target,
                            UserPreferences(AppPreferences.getDefaultInstance(), null),
                            viewModel = viewModel,
                        )
                    }
                }
            }
        }
    }

    private fun settle() {
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
    }

    private fun press(key: Key) {
        rule.onNode(isFocused()).performKeyInput { pressKey(key) }
        settle()
    }

    private fun focusOn(text: String): SemanticsMatcher = isFocused() and (hasText(text) or hasAnyDescendant(hasText(text)))

    @Test
    fun up_from_the_first_row_reaches_the_shortcuts_and_down_goes_back() {
        show(genre)
        press(Key.DirectionUp)
        rule.onNode(focusOn("Highlights")).assertIsFocused()
        press(Key.DirectionDown)
        assertTrue(rule.onAllNodes(focusOn("Highlights")).fetchSemanticsNodes().isEmpty())
        rule.onNode(isFocused()).assertIsFocused()
    }

    @Test
    fun up_walks_back_through_the_rows_before_the_shortcuts() {
        show(genre)
        repeat(3) { press(Key.DirectionDown) }
        repeat(3) {
            press(Key.DirectionUp)
            assertTrue("row skipped", rule.onAllNodes(focusOn("Highlights")).fetchSemanticsNodes().isEmpty())
        }
        press(Key.DirectionUp)
        rule.onNode(focusOn("Highlights")).assertIsFocused()
    }

    @Test
    fun a_shortcut_swaps_the_rows_and_down_enters_the_first_one() {
        show(genre)
        // From further down the page, so an old position would show
        repeat(2) { press(Key.DirectionDown) }
        repeat(3) { press(Key.DirectionUp) }
        repeat(viewModel.groups.value.indexOf(RowGroup.DECADES)) { press(Key.DirectionRight) }
        press(Key.DirectionCenter)
        assertEquals(RowGroup.DECADES, viewModel.selectedGroup.value)
        rule.onNode(focusOn("Decades")).assertIsFocused()
        rule.onNode(hasText("2020s")).assertExists()
        press(Key.DirectionDown)
        repeat(3) { press(Key.DirectionRight) }
        press(Key.DirectionCenter)
        verify {
            navigation.navigateTo(
                match { it is Destination.TmdbBrowse && (it.target as BrowseTarget.GenreRow).index == firstDecade() },
            )
        }
    }

    private fun firstDecade() =
        tv.jellyvault.app.catalog
            .browseRows(genre, java.time.LocalDate.now())
            .indexOfFirst { it.group == RowGroup.DECADES }

    @Test
    fun see_more_page_takes_focus_and_moves_through_its_grid() {
        show(BrowseTarget.GenreRow(CatalogGenre.DRAMA, TmdbMediaType.MOVIE, 0))
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        // Second line of six, first column
        verify { navigation.navigateTo(match { it is Destination.TmdbDetail && it.item.tmdbId == 9007 }) }
    }

    @Test
    fun rows_that_arrive_after_the_grid_title_are_still_at_the_top_of_the_page() {
        val rows = MutableStateFlow<List<HomeRowLoadingState>>(emptyList())
        val pager = TmdbGridPager(CoroutineScope(Dispatchers.Unconfined)) { (9001..9012).map { card(it) } to 1 }
        pager.start()
        val lateRows =
            mockk<TmdbBrowseViewModel>(relaxed = true) {
                every { this@mockk.rows } returns rows
                every { grid } returns MutableStateFlow(pager)
                every { groups } returns MutableStateFlow(listOf(RowGroup.HIGHLIGHTS, RowGroup.DECADES))
                every { selectedGroup } returns MutableStateFlow(RowGroup.HIGHLIGHTS)
            }
        showPage(genre, lateRows)
        settle()
        // The rows come as placeholders, then load one right after the other
        // Never idle while a placeholder shimmers: the clock is moved by hand
        rule.mainClock.autoAdvance = false
        rows.value = (1..4).map { HomeRowLoadingState.Pending(StringStringProvider("Row $it")) }
        rule.mainClock.advanceTimeBy(500)
        (1..4).forEach { row ->
            rows.update { states ->
                states.toMutableList().also {
                    val cards = (1..3).map { id -> card(100 * row + id).toBaseItem() }
                    it[row - 1] = HomeRowLoadingState.Success(StringStringProvider("Row $row"), cards)
                }
            }
            rule.mainClock.advanceTimeBy(32)
        }
        rule.mainClock.autoAdvance = true
        settle()
        rule.onNode(hasText("Row 1")).assertIsDisplayed()
    }
}
