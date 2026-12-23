package tv.jellyvault.app.catalog.tmdb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Which TMDB backdrop a title page draws full screen. The pictures below are real TMDB entries (path, language, width,
 * votes) of the titles named, trimmed to the best voted few.
 */
class TmdbBackdropPickTest {
    private fun img(
        path: String,
        width: Int,
        vote: Double,
        count: Int,
        language: String? = null,
    ) = TmdbRawImage(path, language, width, width * 9 / 16, vote, count)

    @Test
    fun a_sharp_default_without_text_is_kept() {
        // Fear the Walking Dead: TMDB's pick is 4K, a better voted 1080p picture must not replace it
        val backdrops =
            listOf(
                img("/3LegYvcw54sAfAwceb18yamsRFS.jpg", 1920, 5.25, 16),
                img("/92B6765nyQkIW8yLWt3pNcS6Cip.jpg", 3840, 5.25, 14),
                img("/vUzBwKNDgy5wf3keQUVWU2eWBVQ.jpg", 3840, 5.024, 21),
            )
        assertEquals("/92B6765nyQkIW8yLWt3pNcS6Cip.jpg", pickBackdropPath("/92B6765nyQkIW8yLWt3pNcS6Cip.jpg", backdrops))
    }

    @Test
    fun a_720p_default_gives_way_to_the_best_voted_full_hd_picture_without_text() {
        // Men in Black: the default is 1280 px wide
        val backdrops =
            listOf(
                img("/aJMhYOP80cVBtq5ku3uyqASF3Ol.jpg", 1280, 10.0, 4),
                img("/o9puyKpayQoX8ikIaYtf2PfKv3.jpg", 1920, 5.25, 16),
                img("/1GJvBE7UWU1WOVi0XREl4JQc7f8.jpg", 1920, 5.25, 12),
                img("/fWN3GgKxSP5v5WP3AQ1fh0Gbe90.jpg", 3840, 3.334, 2),
            )
        assertEquals("/o9puyKpayQoX8ikIaYtf2PfKv3.jpg", pickBackdropPath("/aJMhYOP80cVBtq5ku3uyqASF3Ol.jpg", backdrops))
    }

    @Test
    fun a_soft_default_gives_way_to_a_4k_picture() {
        // L'Amant: the default is 1849 px wide, a 4K picture has the same rating and more votes
        val backdrops =
            listOf(
                img("/zHIOC4LMMGJaaw2nLfy6uLv0dMp.jpg", 3840, 3.334, 2),
                img("/rAAeLCrQyuJWxiUCkedJGgHUvo5.jpg", 1849, 3.334, 1),
                img("/mwK1JoxrgcI2vXOBhdmFo1YDLNP.jpg", 2865, 3.334, 1),
            )
        assertEquals("/zHIOC4LMMGJaaw2nLfy6uLv0dMp.jpg", pickBackdropPath("/rAAeLCrQyuJWxiUCkedJGgHUvo5.jpg", backdrops))
    }

    @Test
    fun pictures_with_text_are_never_picked() {
        val backdrops =
            listOf(
                img("/titled_fr.jpg", 3840, 9.0, 50, language = "fr"),
                img("/titled_en.jpg", 3840, 8.0, 50, language = "en"),
                img("/plain.jpg", 1920, 4.0, 2),
            )
        assertEquals("/plain.jpg", pickBackdropPath("/titled_fr.jpg", backdrops))
    }

    @Test
    fun a_default_with_text_gives_way_to_a_smaller_picture_without_text() {
        val backdrops =
            listOf(
                img("/titled.jpg", 1920, 6.0, 10, language = "en"),
                img("/plain_small.jpg", 1280, 5.0, 3),
            )
        assertEquals("/plain_small.jpg", pickBackdropPath("/titled.jpg", backdrops))
    }

    @Test
    fun a_soft_default_is_kept_when_nothing_sharper_exists() {
        val backdrops =
            listOf(
                img("/default.jpg", 1280, 5.0, 3),
                img("/smaller.jpg", 1000, 7.0, 9),
                img("/titled.jpg", 3840, 9.0, 9, language = "fr"),
            )
        assertEquals("/default.jpg", pickBackdropPath("/default.jpg", backdrops))
    }

    @Test
    fun a_soft_default_gives_way_to_a_wider_picture_under_full_hd() {
        val backdrops = listOf(img("/default.jpg", 1280, 5.0, 3), img("/wider.jpg", 1600, 4.0, 1))
        assertEquals("/wider.jpg", pickBackdropPath("/default.jpg", backdrops))
    }

    @Test
    fun without_images_the_default_is_kept() {
        assertEquals("/default.jpg", pickBackdropPath("/default.jpg", emptyList()))
        assertNull(pickBackdropPath(null, emptyList()))
    }

    @Test
    fun a_title_without_default_still_gets_a_picture_without_text() {
        val backdrops = listOf(img("/titled.jpg", 3840, 9.0, 9, language = "en"), img("/plain.jpg", 1280, 3.0, 1))
        assertEquals("/plain.jpg", pickBackdropPath(null, backdrops))
    }

    @Test
    fun a_default_missing_from_the_list_has_text_in_another_language() {
        // Only French, English and textless pictures are asked for: a default not among them carries foreign text
        val backdrops = listOf(img("/plain.jpg", 3840, 5.0, 4))
        assertEquals("/plain.jpg", pickBackdropPath("/japanese_text.jpg", backdrops))
    }

    @Test
    fun the_title_page_backdrop_is_the_original_of_the_picked_picture() {
        val raw =
            TmdbRawDetails(
                id = 607,
                title = "Men in Black",
                posterPath = "/p.jpg",
                backdropPath = "/aJMhYOP80cVBtq5ku3uyqASF3Ol.jpg",
                images =
                    TmdbRawImages(
                        backdrops =
                            listOf(
                                img("/aJMhYOP80cVBtq5ku3uyqASF3Ol.jpg", 1280, 10.0, 4),
                                img("/o9puyKpayQoX8ikIaYtf2PfKv3.jpg", 1920, 5.25, 16),
                            ),
                    ),
            )
        val details = raw.toDetails(TmdbMediaType.MOVIE, TmdbLanguage("fr", "fr-FR"))!!
        assertEquals("https://image.tmdb.org/t/p/original/o9puyKpayQoX8ikIaYtf2PfKv3.jpg", details.item.detailBackdropUrl)
    }
}
