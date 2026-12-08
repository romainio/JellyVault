package tv.jellyvault.app.catalog.mdblist

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
import tv.jellyvault.app.catalog.external.MdbListKeyStore
import tv.jellyvault.app.catalog.external.fixture
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.util.JvDispatchers
import tv.jellyvault.app.util.configure
import tv.jellyvault.app.util.reset

@OptIn(ExperimentalCoroutinesApi::class)
class MdbListClientTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = JvDispatchers.configure(testDispatcher)

    @After
    fun tearDown() = JvDispatchers.reset()

    private fun client(
        fake: FakeHttp,
        key: String = KEY,
    ) = MdbListClient(fake.client(), MdbListKeyStore(folder.newFile()).also { it.save(key) })

    @Test
    fun ratings_of_a_title_by_tmdb_id() =
        runTest(testDispatcher) {
            val fake = FakeHttp(mapOf("/tmdb/movie/578" to FakeResponse(200, fixture("mdblist/tmdb_movie.json"))))
            val ratings = client(fake).ratings(TmdbMediaType.MOVIE, 578)!!
            assertEquals(8.1, ratings.imdb!!, 0.001)
            assertEquals(673852L, ratings.imdbVotes)
            assertEquals(97, ratings.tomatoes)
            assertEquals(87, ratings.metacritic)
            // Letterboxd's own scale: four stars out of five, not 8
            assertEquals(4.0, ratings.letterboxd!!, 0.001)
            val request = fake.requests.single()
            assertEquals("api.mdblist.com", request.url.host)
            assertEquals(KEY, request.url.queryParameter("apikey"))
        }

    @Test
    fun series_use_the_show_type_and_imdb_ids_their_own_path() =
        runTest(testDispatcher) {
            val fake =
                FakeHttp(
                    mapOf(
                        "/tmdb/show/1396" to FakeResponse(200, """{"ratings":[{"source":"imdb","value":9.5,"votes":2300000}]}"""),
                        "/imdb/movie/tt0073195" to FakeResponse(200, fixture("mdblist/tmdb_movie.json")),
                    ),
                )
            val mdb = client(fake)
            assertEquals(9.5, mdb.ratings(TmdbMediaType.TV, 1396)!!.imdb!!, 0.001)
            assertEquals(97, mdb.ratingsByImdb(TmdbMediaType.MOVIE, "tt0073195")!!.tomatoes)
        }

    @Test
    fun an_unknown_title_gives_no_ratings_and_missing_sites_stay_null() =
        runTest(testDispatcher) {
            val fake = FakeHttp(mapOf("/tmdb/movie/2" to FakeResponse(200, """{"ratings":[{"source":"metacritic","value":null}]}""")))
            val mdb = client(fake)
            assertNull(mdb.ratings(TmdbMediaType.MOVIE, 1))
            assertTrue(mdb.ratings(TmdbMediaType.MOVIE, 2)!!.isEmpty)
        }

    @Test
    fun list_items_are_tmdb_ids_in_rank_order() =
        runTest(testDispatcher) {
            val fake = FakeHttp(mapOf("/lists/101881/items" to FakeResponse(200, fixture("mdblist/list_items.json"))))
            val refs = client(fake).listItems(MdbListRow.IMDB_TOP_MOVIES)
            assertEquals(
                listOf(
                    ExternalRef(TmdbMediaType.MOVIE, 278, 1994),
                    ExternalRef(TmdbMediaType.MOVIE, 238, 1972),
                    ExternalRef(TmdbMediaType.MOVIE, 155, 2008),
                ),
                refs,
            )
            assertEquals(
                "100",
                fake.requests
                    .single()
                    .url
                    .queryParameter("limit"),
            )
        }

    @Test
    fun no_key_means_no_request() =
        runTest(testDispatcher) {
            val fake = FakeHttp(mapOf("/tmdb/movie/578" to FakeResponse(200, fixture("mdblist/tmdb_movie.json"))))
            val mdb = client(fake, key = "")
            assertNull(mdb.ratings(TmdbMediaType.MOVIE, 578))
            assertTrue(mdb.listItems(MdbListRow.IMDB_TOP_MOVIES).isEmpty())
            assertTrue(fake.requests.isEmpty())
        }

    @Test
    fun daily_limit_is_a_rate_limit_without_the_key_in_the_message() =
        runTest(testDispatcher) {
            val fake =
                FakeHttp(
                    mapOf(
                        "/tmdb/movie/578" to
                            FakeResponse(
                                429,
                                """{"error":"Daily API limit exceeded!"}""",
                                mapOf("Retry-After" to "43200"),
                            ),
                    ),
                )
            try {
                client(fake).ratings(TmdbMediaType.MOVIE, 578)
                fail("expected a rate limit")
            } catch (e: ExternalApiException) {
                assertTrue(e.rateLimited)
                assertEquals(43200L, e.retryAfterSeconds)
                assertTrue(KEY !in e.message.orEmpty())
            }
        }

    @Test
    fun key_check_reads_the_user_endpoint() =
        runTest(testDispatcher) {
            val ok = FakeHttp(mapOf("/user" to FakeResponse(200, fixture("mdblist/user.json"))))
            assertEquals(KeyCheck.OK, client(ok, key = "").check(KEY))
            assertEquals(
                KEY,
                ok.requests
                    .single()
                    .url
                    .queryParameter("apikey"),
            )

            assertEquals(KeyCheck.REJECTED, client(FakeHttp(mapOf("/user" to FakeResponse(401, "")))).check("bad"))
            assertEquals(
                KeyCheck.REJECTED,
                client(FakeHttp(mapOf("/user" to FakeResponse(200, """{"error":"Invalid API key!"}""")))).check("bad"),
            )
            assertEquals(KeyCheck.UNREACHABLE, client(FakeHttp(mapOf("/user" to FakeResponse(503, "")))).check(KEY))
        }

    companion object {
        const val KEY = "abcdefghijklmnopqrstuvwxy"
    }
}
