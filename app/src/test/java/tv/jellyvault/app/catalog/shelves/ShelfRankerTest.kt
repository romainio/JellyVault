package tv.jellyvault.app.catalog.shelves

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.jellyvault.app.catalog.account.SavedRating
import tv.jellyvault.app.catalog.key
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import java.time.LocalDate

class ShelfRankerTest {
    private val today = LocalDate.of(2026, 12, 24)

    private fun film(
        id: Int,
        genres: List<Int> = listOf(35),
        votes: Int = 5000,
        rating: Double = 7.0,
        title: String = "T$id",
        date: String = "2015-01-01",
        popularity: Double = 10.0,
    ) = TmdbItem(id, TmdbMediaType.MOVIE, title, "text", "/p.jpg", null, date, rating, genres, "en", votes, popularity)

    private fun shelf(id: String) = ShelfCatalog.byId(id)!!

    private fun rank(
        id: String,
        items: List<TmdbItem>,
        taste: TasteHints = TasteHints(),
    ) = rankShelf(shelf(id), items, taste, today).map { it.tmdbId }

    @Test
    fun a_style_is_one_of_the_two_main_genres_of_its_titles() {
        val comedies = shelf("comedies")
        assertTrue("The Mask", comedies.isAbout(film(1, listOf(10749, 35, 80, 14))))
        assertTrue("Love Actually", comedies.isAbout(film(2, listOf(35, 10749, 18))))
        assertFalse("Pulp Fiction", comedies.isAbout(film(3, listOf(53, 80, 35))))
        assertFalse("Parasite", comedies.isAbout(film(4, listOf(35, 53, 18))))
        assertFalse("The Wolf of Wall Street", comedies.isAbout(film(5, listOf(80, 18, 35))))
        assertFalse("Inception is no crime film", shelf("crime").isAbout(film(6, listOf(28, 878, 80))))
        assertFalse("The Conjuring is no true story", shelf("true_story").isAbout(film(7, listOf(27, 53))))
    }

    @Test
    fun a_poor_style_takes_side_genres_but_never_clashing_ones() {
        val about = (1..5).map { film(it) }
        val side = (11..30).map { film(it, listOf(28, 12, 35)) }
        val clashing = listOf(film(90, listOf(53, 80, 35)))
        val row = rank("comedies", about + clashing + side)
        assertEquals(SHELF_MIN, row.size)
        assertFalse(90 in row)
        assertEquals((1..20).toSet(), rank("comedies", (1..20).map { film(it) } + side).toSet())
    }

    @Test
    fun the_best_known_and_rated_titles_come_first_and_unknown_ones_stay_out() {
        val row =
            rank(
                "comedies",
                (10..29).map { film(it, votes = 1500, rating = 6.0) } + film(1, votes = 20000, rating = 8.0) +
                    film(2, votes = 400, rating = 9.0),
            )
        assertEquals(1, row.first())
        assertFalse(2 in row)
        // A film of this year needs fewer votes
        assertTrue(3 in rank("comedies", listOf(film(3, votes = 400, date = "2026-07-01"))))
    }

    @Test
    fun the_order_is_the_same_within_a_period_and_moves_with_the_next_one() {
        val films = (1..40).map { film(it) }
        val monday = LocalDate.of(2026, 12, 21)

        fun on(day: LocalDate) = rankShelf(shelf("comedies"), films, TasteHints(), day).map { it.tmdbId }
        assertEquals(on(monday), on(monday.plusDays(2)))
        assertEquals(on(monday), rankShelf(shelf("comedies"), films.reversed(), TasteHints(), monday).map { it.tmdbId })
        assertFalse(on(monday) == on(monday.plusDays(3)))
    }

    @Test
    fun seen_films_second_saga_films_old_ones_and_the_openings_above_move_back() {
        val films =
            listOf(
                film(1),
                film(2, title = "Shrek"),
                film(3, title = "Shrek 2"),
                film(4),
                film(5, date = "1966-01-01"),
                film(6),
            )
        val order = freshFirst(films, setOf(films[0].key), setOf(films[3].key), TasteHints(oldestYear = 1994))
        assertEquals(listOf(2, 6, 3, 4, 5, 1), order.map { it.tmdbId })
    }

    @Test
    fun ratings_tell_the_genres_and_the_age_the_user_likes() {
        val ratings =
            (1..60).map {
                SavedRating(film(it, listOf(if (it % 2 == 0) 36 else 27), date = "${1950 + it}-01-01"), if (it % 2 == 0) 9.0 else 5.0)
            }
        val taste = TasteHints.of(ratings)
        assertTrue(taste.genreLift.getValue(36) > 1.0)
        assertTrue(taste.genreLift.getValue(27) < -1.0)
        assertEquals(1954, taste.oldestYear)
        assertNull(TasteHints.of(ratings.take(10)).oldestYear)
        assertFalse(TasteHints.of(emptyList()).isTooOld(film(1, date = "1920-01-01")))
        // One rating is no taste yet
        assertTrue(TasteHints.of(listOf(ratings[0], ratings[1])).genreLift.getValue(36) < 0.5)
    }

    @Test
    fun equal_values_get_the_same_percentile() {
        val films = listOf(film(1, votes = 10), film(2, votes = 20), film(3, votes = 20), film(4, votes = 30))
        val shares = percentiles(films) { it.voteCount.toDouble() }
        assertEquals(listOf(0.0, 1 / 3.0, 1 / 3.0, 1.0), films.map { shares.getValue(it.key) })
    }
}
