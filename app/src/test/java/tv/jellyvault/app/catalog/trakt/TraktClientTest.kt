package tv.jellyvault.app.catalog.trakt

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tv.jellyvault.app.catalog.external.ExternalApiException
import tv.jellyvault.app.catalog.external.ExternalRef
import tv.jellyvault.app.catalog.external.FakeHttp
import tv.jellyvault.app.catalog.external.FakeResponse
import tv.jellyvault.app.catalog.external.KeyCheck
import tv.jellyvault.app.catalog.external.TraktKeyStore
import tv.jellyvault.app.catalog.external.fixture
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.util.JvDispatchers
import tv.jellyvault.app.util.configure
import tv.jellyvault.app.util.reset
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class TraktClientTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = JvDispatchers.configure(testDispatcher)

    @After
    fun tearDown() = JvDispatchers.reset()

    private fun client(
        fake: FakeHttp,
        key: String = CLIENT_ID,
    ): TraktClient {
        val store = TraktKeyStore(folder.newFile()).also { it.save(key) }
        return TraktClient(fake.client(), store)
    }

    @Test
    fun trending_movies_become_tmdb_ids_in_order_skipping_titles_without_one() =
        runTest(testDispatcher) {
            val fake = FakeHttp(mapOf("/movies/trending" to FakeResponse(200, fixture("trakt/movies_trending.json"))))
            val refs = client(fake).list(TraktListKind.TRENDING, TmdbMediaType.MOVIE)
            assertEquals(
                listOf(ExternalRef(TmdbMediaType.MOVIE, 20526, 2010), ExternalRef(TmdbMediaType.MOVIE, 155, 2008)),
                refs,
            )
        }

    @Test
    fun trending_shows_read_the_show_object() =
        runTest(testDispatcher) {
            val fake = FakeHttp(mapOf("/shows/trending" to FakeResponse(200, fixture("trakt/shows_trending.json"))))
            val refs = client(fake).list(TraktListKind.TRENDING, TmdbMediaType.TV)
            assertEquals(listOf(1396, 1402), refs.map { it.tmdbId })
            assertTrue(refs.all { it.mediaType == TmdbMediaType.TV })
        }

    @Test
    fun anticipated_and_popular_shapes_are_both_read() =
        runTest(testDispatcher) {
            val fake =
                FakeHttp(
                    mapOf(
                        "/movies/anticipated" to FakeResponse(200, fixture("trakt/movies_anticipated.json")),
                        "/movies/popular" to FakeResponse(200, fixture("trakt/movies_popular.json")),
                    ),
                )
            val trakt = client(fake)
            assertEquals(listOf(131634, 209112), trakt.list(TraktListKind.ANTICIPATED, TmdbMediaType.MOVIE).map { it.tmdbId })
            assertEquals(listOf(155, 550), trakt.list(TraktListKind.POPULAR, TmdbMediaType.MOVIE).map { it.tmdbId })
        }

    @Test
    fun requests_carry_the_client_id_version_and_a_row_sized_limit() =
        runTest(testDispatcher) {
            val fake = FakeHttp(mapOf("/movies/trending" to FakeResponse(200, "[]")))
            client(fake).list(TraktListKind.TRENDING, TmdbMediaType.MOVIE)
            val request = fake.requests.single()
            assertEquals("api.trakt.tv", request.url.host)
            assertEquals(CLIENT_ID, request.header("trakt-api-key"))
            assertEquals("2", request.header("trakt-api-version"))
            assertEquals("application/json", request.header("Content-Type"))
            assertTrue(request.header("User-Agent")!!.startsWith("JellyVault/"))
            assertEquals("40", request.url.queryParameter("limit"))
            // The key travels in a header only, never in the URL
            assertTrue(CLIENT_ID !in request.url.toString())
        }

    @Test
    fun no_key_means_no_request_and_no_titles() =
        runTest(testDispatcher) {
            val fake = FakeHttp(mapOf("/movies/trending" to FakeResponse(200, fixture("trakt/movies_trending.json"))))
            val trakt = client(fake, key = "")
            assertTrue(trakt.list(TraktListKind.TRENDING, TmdbMediaType.MOVIE).isEmpty())
            assertTrue(fake.requests.isEmpty())
        }

    @Test
    fun too_many_requests_says_how_long_to_wait() =
        runTest(testDispatcher) {
            val fake = FakeHttp(mapOf("/movies/trending" to FakeResponse(429, "", mapOf("Retry-After" to "10"))))
            try {
                client(fake).list(TraktListKind.TRENDING, TmdbMediaType.MOVIE)
                fail("expected a rate limit")
            } catch (e: ExternalApiException) {
                assertTrue(e.rateLimited)
                assertEquals(10L, e.retryAfterSeconds)
                assertTrue(CLIENT_ID !in e.message.orEmpty())
            }
        }

    @Test
    fun key_check_tells_connected_refused_and_unreachable_apart() =
        runTest(testDispatcher) {
            val ok = FakeHttp(mapOf("/movies/trending" to FakeResponse(200, "[]")))
            assertEquals(KeyCheck.OK, client(ok, key = "").check(CLIENT_ID))
            assertEquals(
                "1",
                ok.requests
                    .single()
                    .url
                    .queryParameter("limit"),
            )
            assertEquals(CLIENT_ID, ok.requests.single().header("trakt-api-key"))

            val refused = FakeHttp(mapOf("/movies/trending" to FakeResponse(403, "")))
            assertEquals(KeyCheck.REJECTED, client(refused).check("wrong"))

            val down = FakeHttp(failWith = IOException("no network"))
            assertEquals(KeyCheck.UNREACHABLE, client(down).check(CLIENT_ID))
        }

    companion object {
        const val CLIENT_ID = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
    }
}
