package tv.jellyvault.app.catalog.tmdb

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import tv.jellyvault.app.util.JvDispatchers
import tv.jellyvault.app.util.configure
import tv.jellyvault.app.util.reset
import java.io.IOException
import kotlin.io.path.createTempDirectory

/**
 * TMDB lists survive a restart on disk for the same 6 hours as in memory, and fill their rows without network
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TmdbDiskCacheTest {
    private val testDispatcher = StandardTestDispatcher()
    private val dir = createTempDirectory("tmdb-cache").toFile()
    private var time = 1_000_000_000L
    private var offline = false
    private var requests = 0

    @Before
    fun setUp() = JvDispatchers.configure(testDispatcher)

    @After
    fun tearDown() {
        JvDispatchers.reset()
        dir.deleteRecursively()
    }

    private val fake =
        Interceptor { chain ->
            requests++
            if (offline) throw IOException("no network")
            Response
                .Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("ok")
                .body(PAGE.toResponseBody("application/json".toMediaType()))
                .build()
        }

    /** A new client is a new process: empty memory cache, same disk */
    private fun client() =
        TmdbClient(OkHttpClient.Builder().addInterceptor(fake).build(), TmdbDiskCache(dir)) { "t" }.also {
            it.language = { FRENCH }
            it.now = { time }
        }

    @Test
    fun a_restart_reads_the_list_from_disk_within_six_hours() =
        runTest(testDispatcher) {
            assertEquals(listOf(7), client().trending(TmdbMediaType.MOVIE).map { it.tmdbId })
            assertEquals(1, requests)

            time += TmdbClient.CACHE_TTL_MS - 1
            assertEquals(listOf(7), client().trending(TmdbMediaType.MOVIE).map { it.tmdbId })
            assertEquals("no request after a restart", 1, requests)
        }

    @Test
    fun after_six_hours_the_list_is_asked_again() =
        runTest(testDispatcher) {
            client().trending(TmdbMediaType.MOVIE)
            time += TmdbClient.CACHE_TTL_MS
            client().trending(TmdbMediaType.MOVIE)
            assertEquals(2, requests)
        }

    @Test
    fun without_network_an_older_list_still_fills_the_row() =
        runTest(testDispatcher) {
            client().trending(TmdbMediaType.MOVIE)
            time += TmdbClient.STALE_MAX_MS - 1
            offline = true
            assertEquals(listOf(7), client().trending(TmdbMediaType.MOVIE).map { it.tmdbId })
        }

    @Test
    fun without_network_a_list_older_than_a_week_is_not_used() =
        runTest(testDispatcher) {
            client().trending(TmdbMediaType.MOVIE)
            time += TmdbClient.STALE_MAX_MS
            offline = true
            try {
                client().trending(TmdbMediaType.MOVIE)
                fail("expected TmdbException")
            } catch (e: TmdbException) {
                assertTrue(e.cause is IOException)
            }
        }

    @Test
    fun another_language_is_another_entry() =
        runTest(testDispatcher) {
            client().trending(TmdbMediaType.MOVIE)
            client().also { it.language = { TmdbLanguage("en", "en-US") } }.trending(TmdbMediaType.MOVIE)
            assertEquals(2, requests)
        }

    @Test
    fun entries_are_bounded() {
        val cache = TmdbDiskCache(dir, maxBytes = 1_000)
        repeat(10) { cache.write("https://x/$it", it.toLong(), ByteArray(300)) }
        cache.trim()
        assertTrue(dir.listFiles()!!.sumOf { it.length() } <= 1_000)
    }

    @Test
    fun no_disk_keeps_nothing() {
        TmdbDiskCache.NONE.write("k", 1, ByteArray(3))
        assertNull(TmdbDiskCache.NONE.read("k"))
    }

    private companion object {
        const val PAGE =
            """{"page":1,"total_pages":1,"results":[{"id":7,"media_type":"movie","title":"Seven","poster_path":"/p.jpg",""" +
                """"release_date":"1995-09-22","vote_average":8.3,"genre_ids":[80]}]}"""
    }
}
