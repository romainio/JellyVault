package tv.jellyvault.app.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType

private val MOVIE_ORDER = GENRE_FIXED_ORDER.filterNot { it.seriesOnly }

class GenreChoicesTest {
    @Test
    fun movies_offer_every_genre() {
        val movies = browsableGenres(TmdbMediaType.MOVIE)
        assertEquals(CatalogGenre.OFFERED.filterNot { it.seriesOnly }, movies)
        assertEquals(22, movies.size)
        assertFalse(CatalogGenre.HORROR in movies)
    }

    @Test
    fun series_offer_one_genre_per_series_page() {
        val series = browsableGenres(TmdbMediaType.TV)
        assertEquals(23, series.size)
        assertTrue(series.all { it.tvGenreId != null || it.series != null })
        // Science fiction and Fantasy are one TMDB series genre: only one tile opens it
        assertEquals(series.size, series.map { Triple(it.tvGenreId, it.keywordIds, it.series) }.distinct().size)
        assertTrue(CatalogGenre.SCIENCE_FICTION in series)
        assertFalse(CatalogGenre.FANTASY in series)
        // Superheroes is Action narrowed by a keyword: its own page
        assertTrue(CatalogGenre.SUPERHEROES in series)
    }

    @Test
    fun fixed_order_holds_every_genre_once() {
        assertEquals(CatalogGenre.OFFERED.toSet(), GENRE_FIXED_ORDER.toSet())
        assertEquals(CatalogGenre.OFFERED.size, GENRE_FIXED_ORDER.size)
    }

    @Test
    fun without_taste_the_order_is_the_fixed_one() {
        assertEquals(MOVIE_ORDER, genresByTaste(TmdbMediaType.MOVIE, emptyMap()))
        assertEquals(GENRE_FIXED_ORDER.filter { it in browsableGenres(TmdbMediaType.TV) }, genresByTaste(TmdbMediaType.TV, emptyMap()))
    }

    @Test
    fun favourite_genres_come_first_then_the_fixed_order() {
        // War 1, Comedy 0.5, Music 0.2 (TMDB movie genre ids)
        val genres = genresByTaste(TmdbMediaType.MOVIE, mapOf(10752 to 1.0, 35 to 0.5, 10402 to 0.2))
        // Stand-up is comedy narrowed by a keyword: Comedy's score lowered (0.3), still ahead of Music (0.2)
        assertEquals(
            listOf(CatalogGenre.WAR, CatalogGenre.COMEDY, CatalogGenre.STAND_UP, CatalogGenre.MUSIC),
            genres.take(4),
        )
        // The genres without a score keep the fixed order after them
        assertEquals(MOVIE_ORDER - genres.take(4).toSet(), genres.drop(4))
        assertEquals(22, genres.size)
    }

    @Test
    fun a_narrower_genre_comes_after_the_other_favourite_genres() {
        // Comedy 1, Crime 0.7: Stand-up gets 0.6, so Comedy, Crime, then Stand-up
        val genres = genresByTaste(TmdbMediaType.MOVIE, mapOf(35 to 1.0, 80 to 0.7))
        assertEquals(listOf(CatalogGenre.COMEDY, CatalogGenre.CRIME, CatalogGenre.STAND_UP), genres.take(3))
    }

    @Test
    fun a_series_genre_standing_for_two_takes_the_better_score() {
        // Loves fantasy films, a little crime: the series page "Sci-Fi & Fantasy" (named Science fiction) comes first
        val genres = genresByTaste(TmdbMediaType.TV, mapOf(14 to 1.0, 80 to 0.3))
        assertEquals(listOf(CatalogGenre.SCIENCE_FICTION, CatalogGenre.CRIME), genres.take(2))
        assertEquals(23, genres.size)
        assertEquals(genres.size, genres.map { Triple(it.tvGenreId, it.keywordIds, it.series) }.distinct().size)
    }

    @Test
    fun zero_scores_count_as_unknown() {
        assertEquals(MOVIE_ORDER, genresByTaste(TmdbMediaType.MOVIE, mapOf(10752 to 0.0)))
    }
}
