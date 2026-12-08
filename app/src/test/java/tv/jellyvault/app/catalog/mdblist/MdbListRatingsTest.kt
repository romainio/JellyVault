package tv.jellyvault.app.catalog.mdblist

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tv.jellyvault.app.catalog.external.ExternalApiException
import tv.jellyvault.app.catalog.library.TmdbKey
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import java.io.File
import java.util.concurrent.TimeUnit

class MdbListRatingsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private var time = 1_000_000L
    private var enabled = true
    private val asked = mutableListOf<Pair<TmdbKey, String?>>()
    private var answer: () -> TitleRatings? = { JAWS }

    private val file: File get() = File(folder.root, "ratings.json")

    private fun ratings() =
        MdbListRatings(
            enabled = { enabled },
            fetch = { key, imdb ->
                asked += key to imdb
                answer()
            },
            cache = RatingsCache(file),
            now = { time },
        )

    @Test
    fun nothing_is_asked_without_a_key() =
        runTest {
            enabled = false
            assertNull(ratings().ratings(KEY))
            assertEquals(0, asked.size)
        }

    @Test
    fun a_title_is_asked_once_a_week_even_across_launches() =
        runTest {
            assertEquals(JAWS, ratings().ratings(KEY, "tt0073195"))
            assertEquals(listOf(KEY to "tt0073195"), asked)
            time += TimeUnit.DAYS.toMillis(6)
            assertEquals(JAWS, ratings().ratings(KEY))
            assertEquals(1, asked.size)
            time += TimeUnit.DAYS.toMillis(2)
            ratings().ratings(KEY)
            assertEquals(2, asked.size)
        }

    @Test
    fun a_title_no_site_rates_is_remembered_too() =
        runTest {
            answer = { null }
            val ratings = ratings()
            assertNull(ratings.ratings(KEY))
            assertNull(ratings.ratings(KEY))
            assertEquals(1, asked.size)
        }

    @Test
    fun the_daily_limit_keeps_old_ratings_and_stops_asking_until_reset() =
        runTest {
            val ratings = ratings()
            ratings.ratings(KEY)
            time += TimeUnit.DAYS.toMillis(8)
            answer = { throw ExternalApiException("MDBList", 429, retryAfterSeconds = 3600) }
            assertEquals(JAWS, ratings.ratings(KEY))
            // Another title while the quota is spent: not asked
            assertNull(ratings.ratings(OTHER))
            assertEquals(2, asked.size)
            time += TimeUnit.HOURS.toMillis(1) + 1
            answer = { JAWS }
            assertEquals(JAWS, ratings.ratings(OTHER))
            assertEquals(3, asked.size)
        }

    @Test
    fun cached_ratings_are_read_without_any_request() =
        runTest {
            val ratings = ratings()
            assertNull(ratings.cached(KEY))
            ratings.ratings(KEY)
            val external: ExternalRatings = ratings()
            assertEquals(JAWS, external.cached(KEY))
            assertEquals(1, asked.size)
        }

    @Test
    fun the_cache_drops_the_oldest_titles_past_its_size() {
        val cache = RatingsCache(file, maxEntries = 2)
        (1..3).forEach { cache.put(TmdbKey(TmdbMediaType.MOVIE, it), CachedRatings(0, JAWS)) }
        val reread = RatingsCache(file, maxEntries = 2)
        assertNull(reread[TmdbKey(TmdbMediaType.MOVIE, 1)])
        assertEquals(JAWS, reread[TmdbKey(TmdbMediaType.MOVIE, 3)]?.ratings)
    }

    companion object {
        val KEY = TmdbKey(TmdbMediaType.MOVIE, 578)
        val OTHER = TmdbKey(TmdbMediaType.TV, 1396)
        val JAWS = TitleRatings(imdb = 8.1, imdbVotes = 673852, tomatoes = 97, metacritic = 87, letterboxd = 4.0)
    }
}
