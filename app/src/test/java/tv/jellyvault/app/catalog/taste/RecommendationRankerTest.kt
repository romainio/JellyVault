package tv.jellyvault.app.catalog.taste

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.jellyvault.app.catalog.library.TmdbKey
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.catalog.tmdb.TmdbSeedProfile
import tv.jellyvault.app.catalog.tmdb.TmdbSort

class RecommendationRankerTest {
    private fun item(
        id: Int,
        rating: Double = 7.5,
        votes: Int = 1000,
        language: String = "en",
    ) = TmdbItem(id, TmdbMediaType.MOVIE, "T$id", null, "/p.jpg", null, "2020-01-01", rating, emptyList(), language, votes, 10.0)

    private fun seed(
        id: Int,
        weight: Double = 1.0,
    ) = TasteSeed(TmdbKey(TmdbMediaType.MOVIE, id), "Seed$id", weight)

    private fun rec(
        seed: TasteSeed,
        vararg items: TmdbItem,
    ) = SeedRecommendations(seed, items.toList())

    @Test
    fun titles_recommended_by_several_seeds_rank_first() {
        val a = seed(100)
        val b = seed(101)
        val ranked = rankForYou(listOf(rec(a, item(1), item(2)), rec(b, item(3), item(2))), emptySet(), 10)
        assertEquals(2, ranked.first().tmdbId)
    }

    @Test
    fun heavier_seeds_weigh_more() {
        val heavy = seed(100, weight = 2.0)
        val light = seed(101, weight = 0.5)
        val ranked = rankForYou(listOf(rec(light, item(1)), rec(heavy, item(2))), emptySet(), 10)
        assertEquals(listOf(2, 1), ranked.map { it.tmdbId })
    }

    @Test
    fun watched_titles_seeds_and_low_quality_are_excluded() {
        val s = seed(100)
        val watched = TmdbKey(TmdbMediaType.MOVIE, 1)
        val ranked =
            rankForYou(
                listOf(rec(s, item(1), item(2, rating = 4.0), item(3, votes = 10), item(100), item(4))),
                setOf(watched),
                10,
            )
        assertEquals(listOf(4), ranked.map { it.tmdbId })
    }

    @Test
    fun obscure_foreign_titles_are_excluded() {
        val ranked = rankForYou(listOf(rec(seed(100), item(1, language = "ko", votes = 150), item(2))), emptySet(), 10)
        assertEquals(listOf(2), ranked.map { it.tmdbId })
    }

    @Test
    fun result_is_capped_and_deduplicated() {
        val items = (1..30).map { item(it) }
        val ranked = rankForYou(listOf(rec(seed(100), *items.toTypedArray()), rec(seed(101), *items.toTypedArray())), emptySet(), 12)
        assertEquals(12, ranked.size)
        assertEquals(12, ranked.map { it.tmdbId }.toSet().size)
    }

    @Test
    fun because_candidates_put_recommendations_first_then_similar_then_the_search() {
        val s = seed(100)
        val merged =
            mergeBecauseCandidates(
                s,
                listOf(
                    BecauseSource.RECOMMENDED to listOf(item(1), item(2), item(3)),
                    BecauseSource.SIMILAR to listOf(item(10), item(3), item(11)),
                    BecauseSource.DISCOVER to listOf(item(20), item(10), item(1)),
                ),
                exclude = emptySet(),
                limit = 20,
            )
        // 3 is also similar: it passes 2. 10 is similar and found by the search, yet stays behind every recommendation
        assertEquals(listOf(1, 3, 2, 10, 11, 20), merged.map { it.tmdbId })
    }

    @Test
    fun because_candidates_skip_watched_the_seed_low_quality_and_are_capped() {
        val s = seed(100)
        val merged =
            mergeBecauseCandidates(
                s,
                listOf(
                    BecauseSource.RECOMMENDED to listOf(item(1), item(100), item(2, rating = 5.0), item(3, votes = 20)),
                    BecauseSource.SIMILAR to (10..40).map { item(it) },
                ),
                exclude = setOf(TmdbKey(TmdbMediaType.MOVIE, 1)),
                limit = 12,
            )
        assertEquals((10..21).toList(), merged.map { it.tmdbId })
    }

    @Test
    fun two_seeds_of_one_saga_or_one_director_clash() {
        fun profile(
            collection: Int?,
            vararg makers: Int,
        ) = TmdbSeedProfile(emptyList(), emptyList(), collection, makers.toList(), emptyList())
        assertTrue(sameSagaOrMaker(profile(263, 1), profile(263, 2)))
        assertTrue(sameSagaOrMaker(profile(null, 525), profile(9, 7, 525)))
        assertFalse(sameSagaOrMaker(profile(null, 525), profile(null, 7467)))
        assertFalse(sameSagaOrMaker(null, profile(263, 525)))
    }

    @Test
    fun the_search_follows_the_seeds_genres_and_telling_keywords() {
        val profile = TmdbSeedProfile(listOf(10752, 18, 36), listOf(179431, 1956, 9663, 4458), null, emptyList(), emptyList())
        val (byKeyword, byGenres) = becauseDiscoverQueries(TmdbMediaType.MOVIE, profile)
        assertEquals(10752, byKeyword.genreId)
        // After-credits scenes and "sequel" say nothing about the story
        assertEquals(listOf(1956, 4458), byKeyword.keywordIds)
        assertEquals(TmdbSort.VOTES, byKeyword.sort)
        assertEquals(listOf(16), byKeyword.withoutGenreIds)
        assertEquals(listOf(18), byGenres.andGenreIds)
        assertTrue(byGenres.keywordIds.isEmpty())
        // An animated seed may lead to animation
        val animated = profile.copy(genreIds = listOf(16, 35))
        assertTrue(becauseDiscoverQueries(TmdbMediaType.MOVIE, animated).all { it.withoutGenreIds.isEmpty() })
        assertTrue(becauseDiscoverQueries(TmdbMediaType.MOVIE, profile.copy(genreIds = emptyList())).isEmpty())
    }
}
