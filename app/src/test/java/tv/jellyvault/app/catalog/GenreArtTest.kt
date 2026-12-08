package tv.jellyvault.app.catalog

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.jellyvault.app.catalog.library.TmdbKey
import tv.jellyvault.app.catalog.tmdb.TmdbException
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType

class GenreArtTest {
    private fun item(
        id: Int,
        backdrop: String? = "/b$id.jpg",
        type: TmdbMediaType = TmdbMediaType.MOVIE,
    ) = TmdbItem(id, type, "T$id", null, "/p$id.jpg", backdrop, null, null, emptyList())

    private val action = GenreArtKey(CatalogGenre.ACTION, TmdbMediaType.MOVIE)
    private val superheroes = GenreArtKey(CatalogGenre.SUPERHEROES, TmdbMediaType.MOVIE)

    @Test
    fun picks_the_first_title_with_a_backdrop() {
        val picked = pickGenreArt(listOf(item(1, backdrop = null), item(2, backdrop = ""), item(3), item(4)), emptySet())
        assertEquals(3, picked?.tmdbId)
    }

    @Test
    fun skips_titles_another_tile_already_shows() {
        val picked = pickGenreArt(listOf(item(1), item(2)), setOf(TmdbKey(TmdbMediaType.MOVIE, 1)))
        assertEquals(2, picked?.tmdbId)
    }

    @Test
    fun reuses_a_taken_title_rather_than_no_picture() {
        val picked = pickGenreArt(listOf(item(1), item(2, backdrop = null)), setOf(TmdbKey(TmdbMediaType.MOVIE, 1)))
        assertEquals(1, picked?.tmdbId)
    }

    @Test
    fun no_backdrop_at_all_means_no_picture() {
        assertNull(pickGenreArt(listOf(item(1, backdrop = null)), emptySet()))
        assertNull(pickGenreArt(emptyList(), emptySet()))
    }

    @Test
    fun url_is_a_small_tmdb_backdrop() {
        assertEquals("https://image.tmdb.org/t/p/w500/b7.jpg", genreArtUrl(item(7)))
    }

    @Test
    fun a_genre_is_fetched_once_per_session() =
        runTest {
            var calls = 0
            val art =
                GenreArt(fetch = {
                    calls++
                    listOf(item(1))
                }, now = { 0L })

            art.load(action)
            art.load(action)

            assertEquals(1, calls)
            assertEquals(mapOf(action to "https://image.tmdb.org/t/p/w500/b1.jpg"), art.pictures.value)
        }

    @Test
    fun two_genres_with_the_same_top_title_show_different_pictures() =
        runTest {
            val art = GenreArt(fetch = { listOf(item(1), item(2)) }, now = { 0L })

            art.load(action)
            art.load(superheroes)

            assertTrue(art.pictures.value[action]!!.endsWith("/b1.jpg"))
            assertTrue(art.pictures.value[superheroes]!!.endsWith("/b2.jpg"))
        }

    @Test
    fun movie_and_series_tiles_of_a_genre_are_separate() =
        runTest {
            val asked = mutableListOf<GenreArtKey>()
            val art =
                GenreArt(fetch = { key ->
                    asked += key
                    listOf(item(1, type = key.mediaType))
                }, now = { 0L })
            val actionTv = GenreArtKey(CatalogGenre.ACTION, TmdbMediaType.TV)

            art.load(action)
            art.load(actionTv)

            assertEquals(listOf(action, actionTv), asked)
            assertEquals(2, art.pictures.value.size)
        }

    @Test
    fun a_failure_leaves_the_tile_glass_and_retries_only_later() =
        runTest {
            var time = 0L
            var calls = 0
            var fail = true
            val art =
                GenreArt(fetch = {
                    calls++
                    if (fail) throw TmdbException("TMDB unreachable")
                    listOf(item(1))
                }, now = { time })

            art.load(action)
            assertTrue(art.pictures.value.isEmpty())

            // Scrolling back to the tile right away does not hammer an unreachable TMDB
            time += 60_000L
            art.load(action)
            assertEquals(1, calls)

            fail = false
            time += GenreArt.RETRY_AFTER_MS
            art.load(action)
            assertEquals(2, calls)
            assertEquals(1, art.pictures.value.size)
        }

    @Test
    fun a_genre_without_a_backdrop_is_not_asked_again() =
        runTest {
            var calls = 0
            val art =
                GenreArt(fetch = {
                    calls++
                    listOf(item(1, backdrop = null))
                }, now = { 0L })

            art.load(action)
            art.load(action)

            assertEquals(1, calls)
            assertTrue(art.pictures.value.isEmpty())
        }

    @Test
    fun a_load_cancelled_with_its_screen_is_asked_again_by_the_next_one() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            var calls = 0
            val art =
                GenreArt(fetch = {
                    calls++
                    if (calls == 1) {
                        gate.await()
                        throw CancellationException("screen closed")
                    }
                    listOf(item(1))
                }, now = { 0L })

            val first = launch { art.load(action) }
            testScheduler.advanceUntilIdle()
            first.cancel()
            gate.complete(Unit)
            first.join()

            art.load(action)
            assertEquals(2, calls)
            assertEquals(1, art.pictures.value.size)
        }
}
