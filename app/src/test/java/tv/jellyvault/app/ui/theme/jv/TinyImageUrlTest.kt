package tv.jellyvault.app.ui.theme.jv

import org.junit.Assert.assertEquals
import org.junit.Test

class TinyImageUrlTest {
    @Test
    fun jellyfin_pictures_are_asked_small() {
        assertEquals(
            "http://s/Items/1/Images/Backdrop?fillWidth=64&tag=a",
            tinyImageUrl("http://s/Items/1/Images/Backdrop?fillWidth=1920&tag=a", 64),
        )
        assertEquals(
            "http://s/Items/1/Images/Primary?tag=b&fillWidth=40",
            tinyImageUrl("http://s/Items/1/Images/Primary?fillHeight=348&tag=b", 40),
        )
    }

    @Test
    fun tmdb_pictures_use_the_smallest_size() {
        assertEquals("https://image.tmdb.org/t/p/w92/x.jpg", tinyImageUrl("https://image.tmdb.org/t/p/w500/x.jpg", 40))
    }

    @Test
    fun other_urls_are_left_alone() {
        assertEquals("https://example.com/p.jpg", tinyImageUrl("https://example.com/p.jpg", 40))
    }
}
