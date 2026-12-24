package tv.jellyvault.app.catalog

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.jellyvault.app.catalog.library.LibraryIndex
import tv.jellyvault.app.catalog.library.TmdbKey
import tv.jellyvault.app.catalog.tmdb.TmdbClient
import tv.jellyvault.app.catalog.tmdb.TmdbDiscoverQuery
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.catalog.tmdb.TmdbResultPage

class LongGenreRowTest {
    private val movie = TmdbMediaType.MOVIE
    private val tmdb = mockk<TmdbClient>()
    private val index = mockk<LibraryIndex> { coEvery { awaitIndex(any()) } returns emptyMap() }
    private val repo = CatalogRepository(tmdb, index, mockk(relaxed = true), mockk(relaxed = true))
    private val query = CatalogGenre.THRILLER.discoverQuery(movie)!!.copy(minVotes = 200, mainstreamOnly = true)
    private val lesserKnown = query.copy(minVotes = 50, maxVotes = 199)
    private val row = BrowseRowKind.LongRow(query, RowDedupe.THEME)

    private fun item(
        id: Int,
        genres: List<Int> = listOf(53),
        title: String = "T$id",
    ) = TmdbItem(id, movie, title, null, "/p.jpg", null, "2020-01-01", 7.0, genres, "en", 1000, 10.0)

    private fun pages(
        of: TmdbDiscoverQuery,
        vararg pages: IntRange,
    ) = pages.forEachIndexed { i, ids ->
        coEvery { tmdb.discover(of, i + 1) } returns TmdbResultPage(ids.map { item(it) }, i + 1, pages.size)
    }

    private fun LongRowCards.ids() = cards.map { it.tmdb!!.tmdbId }

    @Test
    fun a_row_has_twenty_five_titles_and_see_more_when_there_are_others() =
        runTest {
            pages(query, 1..20, 21..40, 41..60)
            val result = repo.longRow(row, emptySet())
            assertEquals((1..25).toList(), result.ids())
            assertTrue(result.hasMore)
            // Two pages are enough
            coVerify(exactly = 0) { tmdb.discover(query, 3) }
        }

    @Test
    fun titles_shown_above_are_replaced_from_the_next_pages() =
        runTest {
            pages(query, 1..20, 21..40)
            val result = repo.longRow(row, (1..20).map { TmdbKey(movie, it) }.toSet())
            assertEquals((21..40).toList(), result.ids())
            assertFalse(result.hasMore)
        }

    @Test
    fun a_short_row_takes_lesser_known_titles_after_the_known_ones() =
        runTest {
            pages(query, 1..9)
            pages(lesserKnown, 101..112)
            assertEquals((1..9) + (101..112), repo.longRow(row, emptySet()).ids())
        }

    @Test
    fun a_row_still_under_fifteen_titles_is_not_shown() =
        runTest {
            pages(query, 1..9)
            pages(lesserKnown, 101..105)
            val result = repo.longRow(row, emptySet())
            assertTrue(result.cards.isEmpty())
            assertFalse(result.hasMore)
        }

    @Test
    fun titles_the_genre_is_a_side_of_only_complete_a_short_row() =
        runTest {
            val side = (51..60).map { item(it, listOf(35, 18, 53)) }
            coEvery { tmdb.discover(query, 1) } returns TmdbResultPage(side + (1..9).map { item(it) }, 1, 1)
            assertEquals((1..9) + (51..56), repo.longRow(row, emptySet()).ids())
            coEvery { tmdb.discover(query, 1) } returns TmdbResultPage(side + (1..16).map { item(it) }, 1, 1)
            val long = repo.longRow(row, emptySet())
            assertEquals((1..16).toList(), long.ids())
            // They are behind "See more"
            assertTrue(long.hasMore)
        }

    @Test
    fun a_top_rated_row_has_one_film_per_saga() =
        runTest {
            val titles = (1..16).map { item(it) } + item(50, title = "Saw") + item(51, title = "Saw II") + item(52, title = "Saw 3")
            coEvery { tmdb.discover(query, 1) } returns TmdbResultPage(titles, 1, 1)
            assertEquals((1..16) + 50, repo.longRow(row.copy(onePerSaga = true), emptySet()).ids())
        }

    @Test
    fun genre_trends_keep_the_genre_then_the_popular_titles_complete_them() =
        runTest {
            coEvery { tmdb.trending(movie, any()) } returns emptyList()
            // 2 is a cartoon, 3 another genre
            coEvery { tmdb.trending(movie) } returns listOf(item(1), item(2, listOf(53, 16)), item(3, listOf(35)), item(4, listOf(18, 53)))
            pages(query, 4..23)
            val result = repo.longRow(row.copy(trendingIn = CatalogGenre.THRILLER), emptySet())
            assertEquals(listOf(1, 4) + (5..23), result.ids())
        }

    @Test
    fun see_more_lists_the_trends_then_every_page_then_the_lesser_known_titles() =
        runTest {
            coEvery { tmdb.trending(movie, any()) } returns emptyList()
            coEvery { tmdb.trending(movie) } returns listOf(item(900))
            pages(query, 1..20, 21..40)
            pages(lesserKnown, 101..120)
            val trends = row.copy(trendingIn = CatalogGenre.THRILLER)
            val pages = (1..4).map { repo.longRowPage(trends, it) }
            assertTrue(pages.all { it.second == 4 })
            assertEquals(listOf(900, 1, 21, 101), pages.map { (cards, _) -> cards.first().tmdb!!.tmdbId })
        }
}
