package tv.jellyvault.app.ui.components

import android.app.Application
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tv.jellyvault.app.catalog.CatalogGenre
import tv.jellyvault.app.catalog.GenreArtKey
import tv.jellyvault.app.catalog.genresByTaste
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.ui.search.SEARCH_GENRE_COLUMNS
import tv.jellyvault.app.ui.search.SearchGenreGrid
import tv.jellyvault.app.ui.search.SearchKeyboard

/**
 * The search page's genres, laid out like the page (field and keyboard on the left, genres on the right). The tiles grow
 * and glow on focus but never move, so Down walks every column to its end with the focused tile fully inside the grid;
 * Up from the first line and Right from the field reach the Movies / Series switch; the switch changes the genres and the
 * kind of page they open.
 */
@OptIn(ExperimentalTestApi::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
@RunWith(RobolectricTestRunner::class)
class GenreTilesFocusTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Application>()

    private fun name(genre: CatalogGenre) = context.getString(genre.titleRes)

    private val asked = mutableListOf<GenreArtKey>()
    private val clicked = mutableListOf<Pair<CatalogGenre, TmdbMediaType>>()

    private fun setPage() {
        rule.setContent {
            var kind by remember { mutableStateOf(TmdbMediaType.MOVIE) }
            Row(
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                modifier = Modifier.size(960.dp, 480.dp),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.width(320.dp).padding(horizontal = 16.dp),
                ) {
                    // Stands for the search field, at the same height as the switch on the right
                    Box(
                        Modifier
                            .padding(top = 16.dp)
                            .fillMaxWidth()
                            .height(40.dp)
                            .testTag("field")
                            .focusable(),
                    )
                    SearchKeyboard(onType = {}, onErase = {}, onClear = {})
                }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    SearchGenreGrid(
                        kind = kind,
                        genres = genresByTaste(kind, emptyMap()),
                        pictures = mapOf(GenreArtKey(CatalogGenre.THRILLER, TmdbMediaType.MOVIE) to "https://example.invalid/b.jpg"),
                        onRequestPicture = { asked += it },
                        onKindChange = { kind = it },
                        onClickGenre = { genre, k -> clicked += genre to k },
                        focusRequester = remember { FocusRequester() },
                        modifier = Modifier.padding(top = 16.dp).testTag("genres"),
                    )
                }
            }
        }
    }

    private fun focused(): SemanticsNodeInteraction = rule.onNode(isFocused())

    private fun focusedText(): String? =
        focused()
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.Text)
            ?.joinToString { it.text }

    private fun press(key: Key) {
        focused().performKeyInput { pressKey(key) }
        rule.waitForIdle()
    }

    @Test
    fun down_from_a_search_tile_goes_to_the_tile_below() {
        setPage()
        // Thriller, Science fiction, Crime on the first line; Action under Thriller
        rule.onNodeWithText(name(CatalogGenre.THRILLER)).requestFocus()
        rule.waitForIdle()
        press(Key.DirectionDown)
        rule.onNodeWithText(name(CatalogGenre.ACTION)).assertIsFocused()
        assertEquals(TmdbMediaType.MOVIE, asked.map { it.mediaType }.distinct().single())
        assertEquals(CatalogGenre.THRILLER, asked.first().genre)
    }

    /**
     * Down from the top of [column] walks it to its end, the focused tile always at least its growth away from the grid's
     * edges; at the end, Down stays on the grid's last line (a shorter column steps onto it)
     */
    private fun walkDown(column: Int) {
        setPage()
        val genres = genresByTaste(TmdbMediaType.MOVIE, emptyMap())
        val grid = rule.onNodeWithTag("genres").getBoundsInRoot()
        rule.onNodeWithText(name(genres[column])).requestFocus()
        rule.waitForIdle()
        val expected = genres.indices.filter { it % SEARCH_GENRE_COLUMNS == column }
        expected.drop(1).forEach { index ->
            press(Key.DirectionDown)
            assertEquals(name(genres[index]), focusedText())
            // Grown by 6 % on focus, so 2.25 dp over a 75 dp tile
            val tile = focused().getBoundsInRoot()
            assertTrue("${genres[index]} cut at the bottom", tile.bottom <= grid.bottom - 3.dp)
            assertTrue("${genres[index]} cut at the top", tile.top >= grid.top + 3.dp)
        }
        press(Key.DirectionDown)
        val lastLine = genres.drop((genres.size - 1) / SEARCH_GENRE_COLUMNS * SEARCH_GENRE_COLUMNS).map(::name)
        val text = focusedText()
        assertTrue("Down from the end of column $column focused $text", text == name(genres[expected.last()]) || text in lastLine)
    }

    @Test
    fun down_reaches_the_end_of_the_first_column_and_up_comes_back_to_the_switch() {
        walkDown(0)
        val genres = genresByTaste(TmdbMediaType.MOVIE, emptyMap())
        val grid = rule.onNodeWithTag("genres").getBoundsInRoot()
        genres.indices.filter { it % SEARCH_GENRE_COLUMNS == 0 }.reversed().drop(1).forEach { index ->
            press(Key.DirectionUp)
            assertEquals(name(genres[index]), focusedText())
            assertTrue("${genres[index]} cut at the top", focused().getBoundsInRoot().top >= grid.top + 3.dp)
        }
        press(Key.DirectionUp)
        rule.onNodeWithTag("segment_0").assertIsFocused()
    }

    @Test
    fun down_reaches_the_end_of_the_second_column() = walkDown(1)

    @Test
    fun down_reaches_the_end_of_the_third_column() = walkDown(2)

    @Test
    fun up_from_any_tile_of_the_first_line_goes_to_the_switch() {
        setPage()
        val genres = genresByTaste(TmdbMediaType.MOVIE, emptyMap())
        for (column in 0 until SEARCH_GENRE_COLUMNS) {
            rule.onNodeWithText(name(genres[column])).requestFocus()
            rule.waitForIdle()
            press(Key.DirectionUp)
            // Films is the current choice
            rule.onNodeWithTag("segment_0").assertIsFocused()
        }
    }

    @Test
    fun right_from_the_field_reaches_the_switch_and_down_goes_back_to_the_genres() {
        setPage()
        rule.onNodeWithTag("field").requestFocus()
        rule.waitForIdle()
        press(Key.DirectionRight)
        rule.onNodeWithTag("segment_0").assertIsFocused()
        press(Key.DirectionLeft)
        rule.onNodeWithTag("field").assertIsFocused()
        press(Key.DirectionRight)
        press(Key.DirectionDown)
        val firstLine = genresByTaste(TmdbMediaType.MOVIE, emptyMap()).take(SEARCH_GENRE_COLUMNS).map(::name)
        val text = focusedText()
        assertTrue("Down from the switch focused $text", text in firstLine)
    }

    @Test
    fun right_from_the_keyboard_goes_to_the_genres() {
        setPage()
        rule.onNodeWithText("f").requestFocus()
        rule.waitForIdle()
        press(Key.DirectionRight)
        rule.onNodeWithText(name(CatalogGenre.THRILLER)).assertIsFocused()
    }

    @Test
    fun series_show_series_genres_and_open_series_pages() {
        setPage()
        // On the remote: to the switch, onto Series, OK
        rule.onNodeWithTag("segment_0").requestFocus()
        rule.waitForIdle()
        press(Key.DirectionRight)
        rule.onNodeWithTag("segment_1").assertIsFocused()
        press(Key.DirectionCenter)
        val series = genresByTaste(TmdbMediaType.TV, emptyMap())
        rule.onNodeWithText(name(series.first())).requestFocus()
        rule.waitForIdle()
        // Up lands on the current choice, now Series
        press(Key.DirectionUp)
        assertEquals("Series", focusedText())
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        assertEquals(TmdbMediaType.TV, clicked.single().second)
        // The series tiles ask for series pictures
        assertTrue(asked.any { it.mediaType == TmdbMediaType.TV && it.genre == series.first() })
    }
}
