package tv.jellyvault.app.catalog

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.jellyvault.app.catalog.library.LibraryIndex
import tv.jellyvault.app.catalog.library.LibraryItemSource
import tv.jellyvault.app.catalog.shelves.ShelfCatalog
import tv.jellyvault.app.catalog.tmdb.TmdbClient
import tv.jellyvault.app.catalog.tmdb.TmdbException
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.catalog.tmdb.TmdbResultPage
import tv.jellyvault.app.catalog.tmdb.TmdbSort
import tv.jellyvault.app.catalog.top10.WeeklyTop10
import java.time.LocalDate

class LongRowsTest {
    private val tmdb = mockk<TmdbClient>()
    private val top10 = mockk<WeeklyTop10>()
    private val index = mockk<LibraryIndex>()
    private val repo = CatalogRepository(tmdb, index, mockk<LibraryItemSource>(relaxed = true), top10)

    init {
        coEvery { index.awaitIndex(any()) } returns emptyMap()
        coEvery { top10.titles() } returns emptyList()
    }

    private fun item(
        id: Int,
        type: TmdbMediaType = TmdbMediaType.MOVIE,
        language: String = "en",
    ) = TmdbItem(id, type, "T$id", null, "/p.jpg", null, "2020-01-01", 7.0, emptyList(), language, 1000, 10.0)

    @Test
    fun trending_reads_three_pages_and_keeps_forty_titles() =
        runTest {
            coEvery { tmdb.trending(TmdbMediaType.MOVIE) } returns (1..20).map { item(it) }
            coEvery { tmdb.trending(TmdbMediaType.MOVIE, 2) } returns (20..40).map { item(it) }
            coEvery { tmdb.trending(TmdbMediaType.MOVIE, 3) } returns (41..60).map { item(it) }
            assertEquals((1..40).toList(), repo.trendingRow(TmdbMediaType.MOVIE).map { it.tmdb!!.tmdbId })
        }

    @Test
    fun series_trending_no_longer_opens_with_the_netflix_top_ten() =
        runTest {
            coEvery { top10.titles() } returns listOf("Alpha")
            coEvery { tmdb.trending(TmdbMediaType.TV) } returns listOf(item(9, TmdbMediaType.TV))
            coEvery { tmdb.trending(TmdbMediaType.TV, 2) } returns listOf(item(10, TmdbMediaType.TV))
            coEvery { tmdb.trending(TmdbMediaType.TV, 3) } throws TmdbException("down")
            assertEquals(listOf(9, 10), repo.trendingRow(TmdbMediaType.TV).map { it.tmdb!!.tmdbId })
            coVerify(exactly = 0) { top10.titles() }
        }

    @Test
    fun a_shelf_row_merges_two_pages_and_drops_obscure_titles() =
        runTest {
            val shelf = ShelfCatalog.byId("comedies")!!
            val query = shelf.query(LocalDate.of(2026, 10, 5))
            coEvery { tmdb.discover(query, 1) } returns TmdbResultPage((1..20).map { item(it) }, 1, 5)
            coEvery { tmdb.discover(query, 2) } returns
                TmdbResultPage((20..39).map { item(it) } + item(99, language = "ko").copy(voteCount = 10), 2, 5)
            val ids = repo.shelfRow(shelf, LocalDate.of(2026, 10, 5)).map { it.tmdb!!.tmdbId }
            // Equal titles: the order is the draw of the period
            assertEquals((1..39).toSet(), ids.toSet())
            assertEquals(39, ids.size)
        }

    @Test
    fun a_shelf_row_also_picks_the_best_known_titles_and_leaves_side_genres_out() =
        runTest {
            val shelf = ShelfCatalog.byId("comedies")!!
            val query = shelf.query(LocalDate.of(2026, 10, 5))
            val comedies = (1..20).map { item(it).copy(genreIds = listOf(35)) }
            val pulpFiction = item(50).copy(genreIds = listOf(53, 80, 35), voteCount = 30000)
            val theMask = item(60).copy(genreIds = listOf(35, 14), voteCount = 12000, voteAverage = 7.5)
            coEvery { tmdb.discover(query, any()) } returns TmdbResultPage(comedies + pulpFiction, 1, 2)
            coEvery { tmdb.discover(query.copy(sort = TmdbSort.VOTES), any()) } returns TmdbResultPage(listOf(pulpFiction, theMask), 1, 2)
            val ids = repo.shelfRow(shelf, LocalDate.of(2026, 10, 5)).map { it.tmdb!!.tmdbId }
            assertEquals(60, ids.first())
            assertEquals((1..20).toSet() + 60, ids.toSet())
        }

    @Test
    fun what_opens_a_style_does_not_open_the_next_one() =
        runTest {
            val day = LocalDate.of(2026, 10, 5)
            val adventure = ShelfCatalog.byId("adventure")!!
            val action = ShelfCatalog.byId("action_adventure")!!
            val hits = (1..10).map { item(it).copy(genreIds = listOf(28, 12), voteCount = 20000 + it) }
            val others = (11..30).map { item(it).copy(genreIds = listOf(28, 12)) }
            coEvery { tmdb.discover(adventure.query(day), 1) } returns TmdbResultPage(hits, 1, 1)
            coEvery { tmdb.discover(action.query(day), 1) } returns TmdbResultPage(hits + others, 1, 1)

            suspend fun first(above: List<String>) = repo.shelfRow(action, day, above).take(10).map { it.tmdb!!.tmdbId }
            assertEquals((1..10).toSet(), first(emptyList()).toSet())
            assertTrue(first(listOf("adventure", "tv_crime")).all { it > 10 })
            assertEquals(30, repo.shelfRow(action, day, listOf("adventure")).size)
        }

    @Test
    fun a_shelf_row_keeps_page_one_when_page_two_fails() =
        runTest {
            val shelf = ShelfCatalog.byId("comedies")!!
            val query = shelf.query(LocalDate.of(2026, 10, 5))
            coEvery { tmdb.discover(query, 1) } returns TmdbResultPage((1..3).map { item(it) }, 1, 5)
            coEvery { tmdb.discover(query, 2) } throws TmdbException("down")
            assertEquals(3, repo.shelfRow(shelf, LocalDate.of(2026, 10, 5)).size)
        }

    @Test
    fun a_shelf_with_a_single_page_reads_it_once() =
        runTest {
            val shelf = ShelfCatalog.byId("tv_cult")!!
            val query = shelf.query(LocalDate.of(2026, 10, 5))
            coEvery { tmdb.discover(query, 1) } returns TmdbResultPage((1..12).map { item(it, TmdbMediaType.TV) }, 1, 1)
            assertEquals(12, repo.shelfRow(shelf, LocalDate.of(2026, 10, 5)).size)
        }
}
