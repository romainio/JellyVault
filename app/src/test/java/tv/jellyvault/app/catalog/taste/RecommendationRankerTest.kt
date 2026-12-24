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
    fun the_best_known_and_rated_titles_beat_the_order_of_the_lists() {
        val ranked = rankForYou(listOf(rec(seed(100), item(1, votes = 600), item(2, votes = 20000, rating = 8.2))), emptySet(), 10)
        assertEquals(listOf(2, 1), ranked.map { it.tmdbId })
    }

    @Test
    fun for_you_is_varied_one_film_per_saga_few_of_one_genre_and_old_films_last() {
        val thrillers = (1..8).map { item(it, votes = 20000 - it).copy(genreIds = listOf(53)) }
        val comedy = item(20).copy(genreIds = listOf(35))
        val saga = listOf(item(30, votes = 900).copy(title = "Shrek"), item(31, votes = 800).copy(title = "Shrek 2"))
        val old = item(40, votes = 30000).copy(releaseDate = "1960-01-01")
        val ranked =
            rankForYou(listOf(SeedRecommendations(seed(100), thrillers + comedy + saga + old)), emptySet(), 20, oldestYear = 1994)
                .map { it.tmdbId }
        assertEquals(listOf(1, 2, 3, 4, 5, 20, 30), ranked.take(7))
        assertEquals(setOf(6, 7, 8, 40), ranked.drop(7).toSet())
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
    fun because_candidates_put_recommendations_first_then_the_search() {
        val s = seed(100)
        val merged =
            mergeBecauseCandidates(
                s,
                listOf(
                    BecauseSource.RECOMMENDED to listOf(item(1), item(2), item(3)),
                    BecauseSource.DISCOVER to listOf(item(3), item(20), item(10)),
                ),
                exclude = emptySet(),
                limit = 20,
            )
        // Found by the search too, 3 gains but stays with the recommendations; the rest of the search comes after them
        assertEquals(listOf(1, 2, 3, 20, 10), merged.map { it.tmdbId })
    }

    @Test
    fun because_candidates_skip_watched_the_seed_low_quality_and_are_capped() {
        val s = seed(100)
        val merged =
            mergeBecauseCandidates(
                s,
                listOf(
                    BecauseSource.RECOMMENDED to listOf(item(1), item(100), item(2, rating = 5.0), item(3, votes = 20)),
                    BecauseSource.DISCOVER to (10..40).map { item(it) },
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
        ) = TmdbSeedProfile(emptyList(), emptyList(), collection, makers.toList())
        assertTrue(sameSagaOrMaker(profile(263, 1), profile(263, 2)))
        assertTrue(sameSagaOrMaker(profile(null, 525), profile(9, 7, 525)))
        assertFalse(sameSagaOrMaker(profile(null, 525), profile(null, 7467)))
        assertFalse(sameSagaOrMaker(null, profile(263, 525)))
    }

    @Test
    fun the_search_follows_the_seeds_genres_and_telling_keywords() {
        val profile = TmdbSeedProfile(listOf(10752, 18, 36), listOf(179431, 1956, 9663, 4458), null, emptyList())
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
