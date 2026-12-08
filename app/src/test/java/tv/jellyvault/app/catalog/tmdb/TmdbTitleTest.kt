package tv.jellyvault.app.catalog.tmdb

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import tv.jellyvault.app.catalog.external.FakeHttp
import tv.jellyvault.app.catalog.external.FakeResponse
import tv.jellyvault.app.catalog.external.fixture
import tv.jellyvault.app.util.JvDispatchers
import tv.jellyvault.app.util.configure
import tv.jellyvault.app.util.reset

@OptIn(ExperimentalCoroutinesApi::class)
class TmdbTitleTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = JvDispatchers.configure(testDispatcher)

    @After
    fun tearDown() = JvDispatchers.reset()

    private fun client(fake: FakeHttp) = TmdbClient(fake.client()) { "test-token" }.also { it.language = { TmdbLanguage("fr", "fr-FR") } }

    @Test
    fun a_title_known_by_its_id_becomes_a_card_with_its_genres_and_is_asked_once() =
        runTest(testDispatcher) {
            val fake = FakeHttp(mapOf("/3/movie/27205" to FakeResponse(200, fixture("tmdb/movie_details.json"))))
            val tmdb = client(fake)
            val item = tmdb.item(TmdbMediaType.MOVIE, 27205)!!
            assertEquals(TmdbMediaType.MOVIE, item.mediaType)
            assertTrue(item.genreIds.isNotEmpty())
            assertTrue(item.posterPath.isNotBlank())
            tmdb.item(TmdbMediaType.MOVIE, 27205)
            assertEquals(1, fake.requests.size)
            // Nothing appended: a light request
            assertNull(
                fake.requests
                    .single()
                    .url
                    .queryParameter("append_to_response"),
            )
        }

    @Test
    fun a_title_without_poster_is_not_shown() =
        runTest(testDispatcher) {
            val fake =
                FakeHttp(mapOf("/3/tv/9" to FakeResponse(200, """{"id":9,"name":"No poster","genres":[{"id":18,"name":"Drame"}]}""")))
            assertNull(client(fake).item(TmdbMediaType.TV, 9))
        }
}
