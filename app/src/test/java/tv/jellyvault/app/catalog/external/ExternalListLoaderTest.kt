package tv.jellyvault.app.catalog.external

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tv.jellyvault.app.catalog.tmdb.TmdbException
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.util.JvDispatchers
import tv.jellyvault.app.util.configure
import tv.jellyvault.app.util.reset
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
class ExternalListLoaderTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = JvDispatchers.configure(testDispatcher)

    @After
    fun tearDown() = JvDispatchers.reset()

    private var time = 1_000_000L
    private var fetches = 0
    private val resolved = mutableListOf<Int>()

    private fun item(id: Int) = TmdbItem(id, TmdbMediaType.MOVIE, "T$id", null, "/p$id.jpg", null, "2020-01-01", 7.0, emptyList())

    private fun ref(
        id: Int,
        year: Int? = 2020,
    ) = ExternalRef(TmdbMediaType.MOVIE, id, year)

    private fun loader(
        dir: java.io.File = folder.root,
        resolve: suspend (ExternalRef) -> TmdbItem? = {
            resolved += it.tmdbId
            item(it.tmdbId)
        },
    ) = ExternalListLoader(ResolvedListCache(dir), resolve) { time }

    private suspend fun ExternalListLoader.load(
        refs: () -> List<ExternalRef>,
        minYear: Int = 0,
    ) = titles("Trakt", "trakt_trending_movie_fr-FR_y$minYear", TTL, minYear) {
        fetches++
        refs()
    }

    @Test
    fun titles_are_matched_to_tmdb_in_list_order() =
        runTest(testDispatcher) {
            val titles = loader().load({ listOf(ref(3), ref(1), ref(2)) })
            assertEquals(listOf(3, 1, 2), titles.map { it.tmdbId })
        }

    @Test
    fun the_list_is_kept_on_disk_until_it_expires() =
        runTest(testDispatcher) {
            loader().load({ listOf(ref(1)) })
            // A new loader (next launch) reads the file: no request
            time += TTL - 1
            assertEquals(listOf(1), loader().load({ listOf(ref(2)) }).map { it.tmdbId })
            assertEquals(1, fetches)
            time += 2
            assertEquals(listOf(2), loader().load({ listOf(ref(2)) }).map { it.tmdbId })
            assertEquals(2, fetches)
        }

    @Test
    fun titles_older_than_the_catalog_limit_are_skipped_before_asking_tmdb() =
        runTest(testDispatcher) {
            val titles = loader().load({ listOf(ref(1, 1972), ref(2, 2008), ref(3, null)) }, minYear = 1990)
            assertEquals(listOf(2, 3), titles.map { it.tmdbId })
            assertEquals(listOf(2, 3), resolved.sorted())
        }

    @Test
    fun titles_tmdb_cannot_show_are_dropped() =
        runTest(testDispatcher) {
            val titles =
                loader(resolve = {
                    if (it.tmdbId == 2) {
                        throw TmdbException("down")
                    } else if (it.tmdbId == 3) {
                        null
                    } else {
                        item(it.tmdbId)
                    }
                })
                    .load({ listOf(ref(1), ref(2), ref(3)) })
            assertEquals(listOf(1), titles.map { it.tmdbId })
        }

    @Test
    fun too_many_requests_keeps_the_old_list_and_waits_as_told() =
        runTest(testDispatcher) {
            val loader = loader()
            loader.load({ listOf(ref(1)) })
            time += TTL + 1
            var limited = true
            val refs = { if (limited) throw ExternalApiException("Trakt", 429, retryAfterSeconds = 60) else listOf(ref(2)) }
            assertEquals(listOf(1), loader.load(refs).map { it.tmdbId })
            assertEquals(2, fetches)
            // Not asked again before the minute is over
            limited = false
            time += TimeUnit.SECONDS.toMillis(30)
            assertEquals(listOf(1), loader.load(refs).map { it.tmdbId })
            assertEquals(2, fetches)
            time += TimeUnit.SECONDS.toMillis(31)
            assertEquals(listOf(2), loader.load(refs).map { it.tmdbId })
            assertEquals(3, fetches)
        }

    @Test
    fun a_failure_without_cache_hides_the_row_and_is_not_retried_at_once() =
        runTest(testDispatcher) {
            val loader = loader()
            val failing = { throw ExternalApiException("Trakt", 500) }
            assertTrue(loader.load(failing).isEmpty())
            assertTrue(loader.load(failing).isEmpty())
            assertEquals(1, fetches)
            time += ExternalListLoader.RETRY_AFTER_FAILURE_MS + 1
            assertEquals(listOf(4), loader.load({ listOf(ref(4)) }).map { it.tmdbId })
        }

    @Test
    fun nothing_matched_on_tmdb_is_not_saved_as_an_empty_list() =
        runTest(testDispatcher) {
            assertTrue(loader(resolve = { null }).load({ listOf(ref(1)) }).isEmpty())
            time += ExternalListLoader.RETRY_AFTER_FAILURE_MS + 1
            assertEquals(listOf(1), loader().load({ listOf(ref(1)) }).map { it.tmdbId })
        }

    companion object {
        val TTL = TimeUnit.HOURS.toMillis(6)
    }
}
