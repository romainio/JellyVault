package tv.jellyvault.app.catalog.taste

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import tv.jellyvault.app.catalog.CatalogRepository
import tv.jellyvault.app.catalog.MediaCard
import tv.jellyvault.app.catalog.library.TmdbKey
import tv.jellyvault.app.catalog.tmdb.TmdbClient
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbLanguage
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import java.util.UUID
import kotlin.io.path.createTempDirectory

/**
 * "Pour toi" after a restart: the stored result shows at once, fresh for 30 minutes, then while recomputed in the
 * background for up to a day
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RecommenderStoreTest {
    private val movie = TmdbMediaType.MOVIE
    private val tmdb = mockk<TmdbClient>()
    private val catalog = mockk<CatalogRepository>()
    private val dir = createTempDirectory("recommendations").toFile()
    private val user = UUID.randomUUID()
    private var calls = 0
    private var time = 1_000_000_000L
    private val taste =
        object : TasteSource {
            override val userId: UUID get() = user

            override fun version() = 0L

            override suspend fun history(mediaType: TmdbMediaType): TasteHistory {
                calls++
                return TasteHistory(listOf(TasteSeed(TmdbKey(movie, 1), "Seed", 1.0)), emptySet())
            }
        }

    init {
        coEvery { catalog.available(any()) } answers { firstArg() }
        coEvery { catalog.cards(any()) } answers { firstArg<List<TmdbItem>>().map { MediaCard.Remote(it) } }
        coEvery { tmdb.recommendations(movie, 1) } returns listOf(item(10), item(11))
    }

    @After
    fun tearDown() {
        dir.deleteRecursively()
    }

    private fun item(id: Int) = TmdbItem(id, movie, "T$id", null, "/p.jpg", null, "2020-01-01", 7.5, emptyList(), "en", 1000, 10.0)

    /** A new instance is a restart: nothing in memory, the same files */
    private fun TestScope.recommender() =
        Recommender(
            taste,
            tmdb,
            catalog,
            mockk(relaxed = true),
            DirectorStore(dir),
            RecommendationStore(dir, backgroundScope),
        ).also { it.now = { time } }

    @Test
    fun a_restart_reuses_the_stored_result_without_tmdb() =
        runTest {
            assertEquals(listOf(10, 11), recommender().forYou(movie).map { it.tmdb?.tmdbId })
            assertEquals(1, calls)
            assertNotNull(RecommendationStore(dir, null).read(user, movie, TmdbLanguage.current().tag))

            time += Recommender.TTL_MS - 1
            assertEquals(listOf(10, 11), recommender().forYou(movie).map { it.tmdb?.tmdbId })
            runCurrent()
            assertEquals("not computed again", 1, calls)
            coVerify(exactly = 1) { tmdb.recommendations(movie, 1) }
        }

    @Test
    fun a_stale_result_shows_at_once_and_is_recomputed_behind() =
        runTest {
            recommender().forYou(movie)
            time += Recommender.TTL_MS + 1
            coEvery { tmdb.recommendations(movie, 1) } returns listOf(item(20), item(21))
            val restarted = recommender()
            // The stored titles right away
            assertEquals(listOf(10, 11), restarted.forYou(movie).map { it.tmdb?.tmdbId })
            runCurrent()
            assertEquals(2, calls)
            // The recomputed ones next time
            assertEquals(listOf(20, 21), restarted.forYou(movie).map { it.tmdb?.tmdbId })
            assertEquals(2, calls)
        }

    @Test
    fun older_than_a_day_is_computed_before_showing() =
        runTest {
            recommender().forYou(movie)
            time += Recommender.STALE_MS
            coEvery { tmdb.recommendations(movie, 1) } returns listOf(item(30))
            assertEquals(listOf(30), recommender().forYou(movie).map { it.tmdb?.tmdbId })
        }
}
