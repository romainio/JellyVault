package tv.jellyvault.app.catalog.taste

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.jellyvault.app.catalog.CatalogRepository
import tv.jellyvault.app.catalog.MediaCard
import tv.jellyvault.app.catalog.library.TmdbKey
import tv.jellyvault.app.catalog.tmdb.TmdbClient
import tv.jellyvault.app.catalog.tmdb.TmdbDiscoverQuery
import tv.jellyvault.app.catalog.tmdb.TmdbException
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbLanguage
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.catalog.tmdb.TmdbResultPage
import tv.jellyvault.app.catalog.tmdb.TmdbSeedProfile

class RecommenderTest {
    private val movie = TmdbMediaType.MOVIE
    private val tmdb = mockk<TmdbClient>()
    private val catalog = mockk<CatalogRepository>()
    private var history = TasteHistory(emptyList(), emptySet())
    private var calls = 0
    private var user: java.util.UUID? = java.util.UUID.randomUUID()
    private var tasteVersion = 0L
    private val taste =
        object : TasteSource {
            override val userId: java.util.UUID? get() = user

            override fun version() = tasteVersion

            override suspend fun history(mediaType: TmdbMediaType): TasteHistory {
                calls++
                return history
            }
        }
    private val affinityStore = mockk<TasteAffinityStore>(relaxed = true)
    private val directorDir =
        kotlin.io.path
            .createTempDirectory("directors")
            .toFile()
    private val recommender = Recommender(taste, tmdb, catalog, affinityStore, DirectorStore(directorDir))

    private fun item(id: Int) = TmdbItem(id, movie, "T$id", null, "/p.jpg", null, "2020-01-01", 7.5, emptyList(), "en", 1000, 10.0)

    private fun seed(
        id: Int,
        weight: Double = 1.0,
    ) = TasteSeed(TmdbKey(movie, id), "Seed$id", weight)

    init {
        coEvery { catalog.available(any()) } answers { firstArg() }
        coEvery { catalog.cards(any()) } answers { firstArg<List<TmdbItem>>().map { MediaCard.Remote(it) } }
    }

    @Test
    fun for_you_ranks_titles_recommended_by_several_seeds_and_skips_watched() =
        runTest {
            history = TasteHistory(listOf(seed(1), seed(2)), setOf(TmdbKey(movie, 50)))
            coEvery { tmdb.recommendations(movie, 1) } returns listOf(item(10), item(11), item(50))
            coEvery { tmdb.recommendations(movie, 2) } returns listOf(item(12), item(11))
            assertEquals(
                11,
                recommender
                    .forYou(movie)
                    .first()
                    .tmdb
                    ?.tmdbId,
            )
            assertTrue(recommender.forYou(movie).none { it.tmdb?.tmdbId == 50 })
        }

    @Test
    fun a_failing_seed_does_not_break_the_others() =
        runTest {
            history = TasteHistory(listOf(seed(1), seed(2)), emptySet())
            coEvery { tmdb.recommendations(movie, 1) } throws TmdbException("down")
            coEvery { tmdb.recommendations(movie, 2) } returns listOf(item(12))
            assertEquals(listOf(12), recommender.forYou(movie).map { it.tmdb?.tmdbId })
        }

    @Test
    fun no_history_gives_nothing_and_is_not_cached() =
        runTest {
            assertTrue(recommender.forYou(movie).isEmpty())
            assertTrue(recommender.because(movie).isEmpty())
            assertEquals(2, calls)
        }

    @Test
    fun results_are_computed_once_for_all_rows() =
        runTest {
            history = TasteHistory(listOf(seed(1)), emptySet())
            coEvery { tmdb.recommendations(movie, 1) } returns (10..40).map { item(it) }
            recommender.forYou(movie)
            recommender.because(movie)
            recommender.forYou(movie)
            assertEquals(1, calls)
            coVerify(exactly = 1) { tmdb.recommendations(movie, 1) }
        }

    @Test
    fun another_interface_language_recomputes() =
        runTest {
            val previous = TmdbLanguage.profileLanguageTag
            try {
                history = TasteHistory(listOf(seed(1)), emptySet())
                coEvery { tmdb.recommendations(movie, 1) } returns listOf(item(10))
                TmdbLanguage.profileLanguageTag = { "fr" }
                recommender.forYou(movie)
                recommender.forYou(movie)
                TmdbLanguage.profileLanguageTag = { "en" }
                recommender.forYou(movie)
                assertEquals(2, calls)
            } finally {
                TmdbLanguage.profileLanguageTag = previous
            }
        }

    @Test
    fun cache_expires() =
        runTest {
            var time = 0L
            recommender.now = { time }
            history = TasteHistory(listOf(seed(1)), emptySet())
            coEvery { tmdb.recommendations(movie, 1) } returns listOf(item(10))
            recommender.forYou(movie)
            time = Recommender.TTL_MS + 1
            recommender.forYou(movie)
            assertEquals(2, calls)
        }

    @Test
    fun for_you_leaves_out_what_the_because_rows_show() =
        runTest {
            history = TasteHistory(listOf(seed(1, 2.0), seed(2, 1.0)), emptySet())
            coEvery { tmdb.recommendations(movie, 1) } returns (10..49).map { item(it) }
            coEvery { tmdb.recommendations(movie, 2) } returns (10..69).map { item(it) }
            val forYou = recommender.forYou(movie).map { it.tmdb!!.tmdbId }.toSet()
            val because = recommender.because(movie)
            assertEquals(listOf("Seed1", "Seed2"), because.map { it.seedTitle })
            // Row 0 keeps the heaviest seed's best titles: "Pour toi" no longer takes them first
            assertEquals((10..29).toList(), because[0].cards.map { it.tmdb!!.tmdbId })
            because.forEach { row -> assertTrue(row.cards.none { it.tmdb!!.tmdbId in forYou }) }
        }

    private fun profile(
        collection: Int? = null,
        makers: List<Int> = emptyList(),
        keywords: List<Int> = emptyList(),
    ) = TmdbSeedProfile(listOf(28, 53), keywords, collection, makers)

    @Test
    fun a_seed_whose_first_page_is_mostly_watched_still_fills_its_row() =
        runTest {
            // The user saw 16 of the 20 titles TMDB recommends first
            history = TasteHistory(listOf(seed(1)), (10..25).map { TmdbKey(movie, it) }.toSet())
            coEvery { tmdb.recommendations(movie, 1) } returns (10..29).map { item(it) }
            coEvery { tmdb.recommendations(movie, 1, 2) } returns (30..34).map { item(it) }
            coEvery { tmdb.seedProfile(movie, 1) } returns profile(keywords = listOf(9999))
            coEvery { tmdb.discover(any<TmdbDiscoverQuery>(), any()) } returns TmdbResultPage((50..70).map { item(it) }, 1, 1)
            val row = recommender.because(movie).single()
            assertEquals(Recommender.BECAUSE_ROW_SIZE, row.cards.size)
            // Recommendations first (page 1 then page 2), the search last
            assertEquals(
                (26..29) + (30..34) + (50..60),
                row.cards.map { it.tmdb!!.tmdbId },
            )
            // The keyword search was enough: the genre-only search is never asked
            coVerify(exactly = 1) { tmdb.discover(any<TmdbDiscoverQuery>(), any()) }
        }

    @Test
    fun a_seed_with_enough_on_its_first_page_costs_no_extra_request() =
        runTest {
            history = TasteHistory(listOf(seed(1)), emptySet())
            coEvery { tmdb.recommendations(movie, 1) } returns (10..39).map { item(it) }
            coEvery { tmdb.seedProfile(movie, 1) } returns profile()
            assertEquals(
                (10..29).toList(),
                recommender
                    .because(movie)
                    .single()
                    .cards
                    .map { it.tmdb!!.tmdbId },
            )
            coVerify(exactly = 0) { tmdb.discover(any<TmdbDiscoverQuery>(), any()) }
        }

    @Test
    fun a_seed_short_of_titles_after_every_source_gives_way_to_the_next() =
        runTest {
            history = TasteHistory(listOf(seed(1, 2.0), seed(2, 1.0)), emptySet())
            // 11 titles at most for seed 1, even with page 2: one short of a row
            coEvery { tmdb.recommendations(movie, 1) } returns (10..20).map { item(it) }
            coEvery { tmdb.recommendations(movie, 2) } returns (100..130).map { item(it) }
            val because = recommender.because(movie)
            assertEquals(listOf("Seed2"), because.map { it.seedTitle })
            assertTrue(because.single().cards.size >= Recommender.BECAUSE_MIN_ITEMS)
        }

    @Test
    fun two_rows_are_never_about_one_saga_or_one_director() =
        runTest {
            history = TasteHistory(listOf(seed(1, 3.0), seed(2, 2.0), seed(3, 1.0)), emptySet())
            (1..3).forEach { s -> coEvery { tmdb.recommendations(movie, s) } returns (s * 100 until s * 100 + 30).map { item(it) } }
            coEvery { tmdb.seedProfile(movie, 1) } returns profile(collection = 263, makers = listOf(525))
            // The Dark Knight after Batman Begins: same saga, skipped
            coEvery { tmdb.seedProfile(movie, 2) } returns profile(collection = 263, makers = listOf(525))
            coEvery { tmdb.seedProfile(movie, 3) } returns profile(collection = null, makers = listOf(7467))
            assertEquals(listOf("Seed1", "Seed3"), recommender.because(movie).map { it.seedTitle })
        }

    @Test
    fun for_you_keeps_its_twenty_titles_without_repeating_the_because_rows() =
        runTest {
            val seeds = (1..5).map { seed(it, 2.0 - it * 0.2) }
            history = TasteHistory(seeds, emptySet())
            // The same 30 titles after every seed: row 0 takes 20 of them, row 1 the last 10 and page 2: nothing left on pages 1
            seeds.forEach { s ->
                coEvery { tmdb.recommendations(movie, s.key.tmdbId) } returns (10..39).map { item(it) }
                coEvery { tmdb.recommendations(movie, s.key.tmdbId, 2) } returns (40..79).map { item(it) }
            }
            val because = recommender.because(movie)
            val forYou = recommender.forYou(movie).map { it.tmdb!!.tmdbId }
            assertEquals(Recommender.FOR_YOU_SIZE, forYou.size)
            assertEquals(Recommender.BECAUSE_ROW_SIZE, because.first().cards.size)
            val shown = because.flatMap { row -> row.cards.map { it.tmdb!!.tmdbId } }
            assertEquals(shown.size, shown.toSet().size)
            assertTrue(forYou.none { it in shown })
        }

    @Test
    fun seeds_without_a_title_get_no_because_row() =
        runTest {
            history = TasteHistory(listOf(TasteSeed(TmdbKey(movie, 1), "", 2.0)), emptySet())
            coEvery { tmdb.recommendations(movie, 1) } returns (10..49).map { item(it) }
            assertTrue(recommender.because(movie).isEmpty())
        }

    @Test
    fun another_user_never_sees_the_previous_users_recommendations() =
        runTest {
            history = TasteHistory(listOf(seed(1)), emptySet())
            coEvery { tmdb.recommendations(movie, 1) } returns listOf(item(10))
            recommender.forYou(movie)
            user = java.util.UUID.randomUUID()
            history = TasteHistory(listOf(seed(2)), emptySet())
            coEvery { tmdb.recommendations(movie, 2) } returns listOf(item(20))
            assertEquals(listOf(20), recommender.forYou(movie).map { it.tmdb?.tmdbId })
        }

    @Test
    fun the_taste_affinity_is_saved_for_the_home_plan() =
        runTest {
            history = TasteHistory(listOf(seed(1)), emptySet())
            coEvery { tmdb.recommendations(movie, 1) } returns listOf(item(10).copy(genreIds = listOf(27)))
            recommender.forYou(movie)
            coVerify { affinityStore.save(user!!, mapOf(27 to 1.0)) }
        }

    @Test
    fun for_you_uses_the_disliked_titles_and_asks_for_well_rated_titles() =
        runTest {
            history = TasteHistory(listOf(seed(1)), emptySet(), negative = listOf(seed(2, 3.0)))
            coEvery { tmdb.recommendations(movie, 1) } returns listOf(item(10), item(11), item(12).copy(voteAverage = 6.0))
            coEvery { tmdb.recommendations(movie, 2) } returns listOf(item(10))
            assertEquals(listOf(11), recommender.forYou(movie).map { it.tmdb?.tmdbId })
            coVerify(exactly = 1) { tmdb.recommendations(movie, 2) }
        }

    @Test
    fun new_ratings_recompute_at_once() =
        runTest {
            history = TasteHistory(listOf(seed(1)), emptySet())
            coEvery { tmdb.recommendations(movie, 1) } returns listOf(item(10))
            recommender.forYou(movie)
            history = TasteHistory(listOf(seed(1)), setOf(TmdbKey(movie, 10)))
            assertEquals(listOf(10), recommender.forYou(movie).map { it.tmdb?.tmdbId })
            tasteVersion = 1
            assertTrue(recommender.forYou(movie).isEmpty())
        }

    @Test
    fun titles_not_out_at_home_are_never_recommended() =
        runTest {
            history = TasteHistory(listOf(seed(1)), emptySet())
            coEvery { tmdb.recommendations(movie, 1) } returns listOf(item(10), item(11))
            coEvery { catalog.available(any()) } answers { firstArg<List<TmdbItem>>().filter { it.tmdbId != 10 } }
            assertEquals(listOf(11), recommender.forYou(movie).map { it.tmdb?.tmdbId })
        }
}
