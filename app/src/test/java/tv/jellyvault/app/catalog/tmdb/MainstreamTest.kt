package tv.jellyvault.app.catalog.tmdb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainstreamTest {
    private fun item(
        language: String?,
        votes: Int = 0,
        popularity: Double = 0.0,
        genres: List<Int> = emptyList(),
        overview: String? = "text",
        type: TmdbMediaType = TmdbMediaType.MOVIE,
    ) = TmdbItem(1, type, "T", overview, "/p.jpg", null, "2020-01-01", 7.0, genres, language, votes, popularity)

    @Test
    fun french_and_english_titles_always_pass() {
        assertTrue(item("fr").isMainstream())
        assertTrue(item("en").isMainstream())
        assertTrue(item(null).isMainstream())
    }

    @Test
    fun horror_films_are_not_suggested_but_films_with_a_touch_of_it_are() {
        assertFalse(item("en", votes = 20000, genres = listOf(27, 878)).isMainstream())
        assertTrue(item("en", votes = 20000, genres = listOf(28, 27)).isMainstream())
        // The titles that go with a horror film the user opened
        assertEquals(1, listOf(item("en", genres = listOf(27))).mainstream(horror = true).size)
    }

    @Test
    fun other_languages_need_a_real_success() {
        assertFalse(item("ko", votes = 120, popularity = 30.0).isMainstream())
        assertFalse(item("es", votes = 400, popularity = 60.0).isMainstream())
        assertTrue(item("ko", votes = 6000).isMainstream())
        assertTrue(item("es", votes = 1000, popularity = 400.0).isMainstream())
        // Known in its region only
        assertFalse(item("zh", votes = 3800).isMainstream())
        assertTrue(item("es", votes = 3800, type = TmdbMediaType.TV).isMainstream())
        // A daily soap: very popular in one country, voted by nobody
        assertFalse(item("tr", votes = 50, popularity = 400.0).isMainstream())
        // Also trending on Trakt: known beyond its country, if enough people voted
        assertTrue(item("ko", votes = 1400, popularity = 60.0).isMainstream(trendingElsewhere = true))
        assertFalse(item("zh", votes = 40, popularity = 60.0).isMainstream(trendingElsewhere = true))
    }

    @Test
    fun japanese_animation_passes_other_cartoons_need_a_few_votes() {
        assertTrue(item("ja", genres = listOf(16)).isMainstream())
        assertFalse(item("ru", votes = 100, genres = listOf(16)).isMainstream())
        assertTrue(item("es", votes = 5000, genres = listOf(16)).isMainstream())
    }

    @Test
    fun indian_films_and_titles_without_a_text_in_the_users_language_are_never_suggested() {
        // Dilwale Dulhania Le Jayenge, RRR: many votes, hardly known here
        assertFalse(item("hi", votes = 9000, popularity = 400.0).isMainstream(trendingElsewhere = true))
        assertFalse(item("te", votes = 9000, genres = listOf(16)).isMainstream())
        assertFalse(item("ko", votes = 9000, overview = null).isMainstream())
    }

    @Test
    fun filter_keeps_order_and_drops_obscure_titles() {
        val items = listOf(item("fr"), item("ko", votes = 10), item("en"))
        assertEquals(listOf("fr", "en"), items.mainstream().map { it.originalLanguage })
    }
}
