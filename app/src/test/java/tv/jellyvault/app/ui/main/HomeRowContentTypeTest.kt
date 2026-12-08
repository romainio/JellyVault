package tv.jellyvault.app.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.catalog.toRemoteBaseItem
import tv.jellyvault.app.ui.util.EmptyStringProvider
import tv.jellyvault.app.util.HomeRowLoadingState

/**
 * The home's lazy column reuses a row's composition only for a row of the same kind
 */
class HomeRowContentTypeTest {
    private val item =
        TmdbItem(1, TmdbMediaType.MOVIE, "T", null, "/p.jpg", null, null, null, emptyList()).toRemoteBaseItem()

    @Test
    fun loaded_rows_share_a_type_apart_from_placeholders_errors_and_empty_rows() {
        val cards = homeRowContentType(HomeRowLoadingState.Success(EmptyStringProvider, listOf(item)))
        assertEquals(cards, homeRowContentType(HomeRowLoadingState.Success(EmptyStringProvider, listOf(item, item))))
        assertEquals(
            homeRowContentType(HomeRowLoadingState.Pending(EmptyStringProvider)),
            homeRowContentType(HomeRowLoadingState.Loading(EmptyStringProvider)),
        )
        val others =
            listOf(
                homeRowContentType(HomeRowLoadingState.Pending(EmptyStringProvider)),
                homeRowContentType(HomeRowLoadingState.Error(EmptyStringProvider, message = "x")),
                homeRowContentType(HomeRowLoadingState.Success(EmptyStringProvider, emptyList())),
            )
        others.forEach { assertNotEquals(cards, it) }
        assertEquals(3, others.toSet().size)
    }
}
