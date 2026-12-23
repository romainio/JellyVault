package tv.jellyvault.app.catalog

import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import tv.jellyvault.app.data.model.BaseItem
import java.util.UUID

class TmdbTitleExtrasTest {
    private val long = "Un résumé de TMDB qui raconte l'histoire en détail, ses personnages et ce qui les attend au bout du voyage."

    private fun movie(
        overview: String?,
        backdropTags: List<String>? = listOf("tag"),
    ) = BaseItem(
        BaseItemDto(
            id = UUID.randomUUID(),
            type = BaseItemKind.MOVIE,
            name = "Film",
            overview = overview,
            backdropImageTags = backdropTags,
        ),
    )

    @Test
    fun the_library_summary_is_kept_when_it_has_some_substance() {
        val own = "Un résumé écrit sur le serveur, un peu plus long qu'une ligne, avec assez de détails pour se suffire à lui-même."
        assertEquals(own, richerOverview(own, long + long))
    }

    @Test
    fun an_empty_library_summary_takes_tmdb_s() {
        assertEquals(long, richerOverview(null, long))
        assertEquals(long, richerOverview("  ", long))
    }

    @Test
    fun a_stub_takes_tmdb_s_only_when_it_is_much_longer() {
        assertEquals(long, richerOverview("Un film.", long))
        val stub = "Un homme part en voyage et découvre qu'il n'est pas seul sur la route."
        assertEquals(stub, richerOverview(stub, stub + " Fin."))
    }

    @Test
    fun without_a_tmdb_summary_nothing_changes() {
        assertNull(richerOverview(null, null))
        assertEquals("Court.", richerOverview("Court.", ""))
    }

    @Test
    fun a_title_jellyfin_has_no_backdrop_for_gets_tmdb_s() {
        val item = movie(overview = long, backdropTags = emptyList())
        val richer = item.withTmdbExtras(TmdbTitleExtras(overview = null, backdropUrl = "https://image.tmdb.org/t/p/original/b.jpg"))
        assertEquals("https://image.tmdb.org/t/p/original/b.jpg", richer.backdropUrlOverride)
        assertEquals(long, richer.data.overview)
    }

    @Test
    fun a_jellyfin_backdrop_is_never_replaced() {
        val item = movie(overview = long)
        assertSame(item, item.withTmdbExtras(TmdbTitleExtras(overview = long, backdropUrl = "https://image.tmdb.org/t/p/original/b.jpg")))
    }

    @Test
    fun an_empty_summary_is_filled_in() {
        val item = movie(overview = null)
        assertEquals(long, item.withTmdbExtras(TmdbTitleExtras(overview = long, backdropUrl = null)).data.overview)
    }

    @Test
    fun no_extras_leave_the_title_as_it_is() {
        val item = movie(overview = null, backdropTags = null)
        assertSame(item, item.withTmdbExtras(null))
        assertSame(item, item.withTmdbExtras(TmdbTitleExtras(null, null)))
    }
}
