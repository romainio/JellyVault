package tv.jellyvault.app.catalog

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import tv.jellyvault.app.catalog.library.LibraryIndex
import tv.jellyvault.app.catalog.library.TmdbKey
import tv.jellyvault.app.catalog.tmdb.TmdbClient
import tv.jellyvault.app.catalog.tmdb.TmdbException
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import java.time.LocalDate
import java.util.UUID

class AvailabilityTest {
    private val today = LocalDate.of(2026, 12, 23)
    private val tmdb = mockk<TmdbClient>()
    private val availability = Availability(tmdb) { today }

    private fun film(
        id: Int,
        date: String?,
        type: TmdbMediaType = TmdbMediaType.MOVIE,
    ) = TmdbItem(id, type, "T$id", null, "/p.jpg", null, date, 7.0, emptyList(), "en", 1000, 10.0)

    private suspend fun kept(vararg items: TmdbItem) = availability.filter(items.toList()).map { it.tmdbId }

    @Test
    fun a_film_shows_once_it_is_out_at_home_however_recent() =
        runTest {
            // 49 days after the cinemas, already on the digital stores
            coEvery { tmdb.homeRelease(1) } returns LocalDate.of(2026, 12, 1)
            // In cinemas, digital date to come
            coEvery { tmdb.homeRelease(2) } returns LocalDate.of(2027, 1, 20)
            // In cinemas, no digital date known
            coEvery { tmdb.homeRelease(3) } returns null
            assertEquals(listOf(1), kept(film(1, "2026-11-04"), film(2, "2026-12-16"), film(3, "2026-12-16")))
        }

    @Test
    fun films_to_come_are_hidden_and_older_ones_kept_without_a_request() =
        runTest {
            assertEquals(listOf(2), kept(film(1, "2027-03-01"), film(2, "2026-08-01")))
            coVerify(exactly = 0) { tmdb.homeRelease(any()) }
        }

    @Test
    fun the_streamed_premiere_of_a_film_to_come_is_not_a_film() =
        runTest {
            coEvery { tmdb.homeRelease(1) } returns LocalDate.of(2026, 12, 14)
            assertEquals(emptyList<Int>(), kept(film(1, "2026-12-14").copy(title = "Avengers: Doomsday World Premiere")))
        }

    @Test
    fun a_film_without_a_date_is_asked_about() =
        runTest {
            coEvery { tmdb.homeRelease(1) } returns null
            assertEquals(emptyList<Int>(), kept(film(1, null)))
        }

    @Test
    fun without_an_answer_two_months_after_the_cinemas_is_enough() =
        runTest {
            coEvery { tmdb.homeRelease(any()) } throws TmdbException("down")
            assertEquals(listOf(1), kept(film(1, "2026-10-01"), film(2, "2026-12-01")))
        }

    @Test
    fun a_series_shows_from_its_first_episode() =
        runTest {
            assertEquals(listOf(1), kept(film(1, "2026-12-23", TmdbMediaType.TV), film(2, "2027-01-02", TmdbMediaType.TV)))
        }

    @Test
    fun a_title_of_the_library_always_stays() =
        runTest {
            coEvery { tmdb.homeRelease(any()) } returns null
            val index =
                mockk<LibraryIndex> {
                    coEvery { awaitIndex(any()) } returns
                        mapOf(TmdbKey(TmdbMediaType.MOVIE, 2) to UUID.randomUUID())
                }
            val repo = CatalogRepository(tmdb, index, mockk(relaxed = true), mockk(relaxed = true)).also { it.today = { today } }
            val items = listOf(film(1, "2026-12-16"), film(2, "2026-12-16"), film(3, "2020-01-01"))
            assertEquals(listOf(2, 3), repo.available(items).map { it.tmdbId })
        }
}
