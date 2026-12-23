package tv.jellyvault.app.catalog.tmdb

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import tv.jellyvault.app.util.JvDispatchers
import tv.jellyvault.app.util.configure
import tv.jellyvault.app.util.reset

/**
 * A title page whose French summary is empty on TMDB shows the English one, at the cost of one light request
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TmdbOverviewFallbackTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = JvDispatchers.configure(testDispatcher)

    @After
    fun tearDown() = JvDispatchers.reset()

    /** Answers by language: the full title page in the interface language, a bare title in English */
    private class Fake(
        private val localizedOverview: String,
        private val englishOverview: String?,
        private val englishCode: Int = 200,
    ) : Interceptor {
        val requests = mutableListOf<Request>()

        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            requests += request
            val english = request.url.queryParameter("language") == "en-US"
            val body =
                if (english) {
                    """{"id": 1, "title": "Title", "poster_path": "/p.jpg", "overview": ${englishOverview?.let { "\"$it\"" } ?: "null"}}"""
                } else {
                    """{"id": 1, "title": "Titre", "poster_path": "/p.jpg", "backdrop_path": "/b.jpg", "overview": "$localizedOverview"}"""
                }
            return Response
                .Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(if (english) englishCode else 200)
                .message("test")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }
    }

    private fun client(
        fake: Fake,
        language: TmdbLanguage = FRENCH,
    ) = TmdbClient(OkHttpClient.Builder().addInterceptor(fake).build()) { "t" }.also { it.language = { language } }

    @Test
    fun an_empty_french_summary_is_replaced_by_the_english_one() =
        runTest(testDispatcher) {
            val fake = Fake(localizedOverview = "", englishOverview = "A long English summary.")
            val details = client(fake).details(TmdbMediaType.MOVIE, 1)

            assertEquals("A long English summary.", details.item.overview)
            assertEquals(listOf("fr-FR", "en-US"), fake.requests.map { it.url.queryParameter("language") })
            // The English request is the bare title: nothing appended
            assertNull(fake.requests[1].url.queryParameter("append_to_response"))
        }

    @Test
    fun a_french_summary_is_kept_even_when_short() =
        runTest(testDispatcher) {
            val fake = Fake(localizedOverview = "Court.", englishOverview = "A much longer English summary of the story.")
            val details = client(fake).details(TmdbMediaType.MOVIE, 1)

            assertEquals("Court.", details.item.overview)
            assertEquals(1, fake.requests.size)
        }

    @Test
    fun an_english_interface_never_asks_twice() =
        runTest(testDispatcher) {
            val fake = Fake(localizedOverview = "", englishOverview = "Unused")
            // British English: answered by the fake as the interface language, with its empty summary
            val details = client(fake, TmdbLanguage("en", "en-GB")).details(TmdbMediaType.MOVIE, 1)

            assertNull(details.item.overview)
            assertEquals(1, fake.requests.size)
        }

    @Test
    fun the_page_still_loads_when_the_english_request_fails() =
        runTest(testDispatcher) {
            val fake = Fake(localizedOverview = "", englishOverview = null, englishCode = 500)
            val details = client(fake).details(TmdbMediaType.MOVIE, 1)

            assertEquals("Titre", details.item.title)
            assertNull(details.item.overview)
        }

    @Test
    fun the_details_with_their_fallback_are_kept_for_the_next_visit() =
        runTest(testDispatcher) {
            val fake = Fake(localizedOverview = "", englishOverview = "English.")
            val client = client(fake)
            client.details(TmdbMediaType.MOVIE, 1)
            val again = client.details(TmdbMediaType.MOVIE, 1)

            assertEquals("English.", again.item.overview)
            assertEquals(2, fake.requests.size)
        }
}
