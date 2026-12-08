package tv.jellyvault.app.ui.main

import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.data.model.BaseItem
import tv.jellyvault.app.data.model.HomeRowConfig
import tv.jellyvault.app.ui.util.StringStringProvider
import tv.jellyvault.app.util.HomeRowLoadingState
import java.util.UUID

/**
 * How the launch snapshot gives way to the fresh rows: matched by config, never an error over cards, never a change
 * under the focus
 */
class HomeRowsMergeTest {
    private val ids = List(10) { UUID.randomUUID() }

    private fun item(n: Int) = BaseItem(BaseItemDto(id = ids[n], type = BaseItemKind.MOVIE, name = "M$n"))

    private fun row(vararg n: Int) = HomeRowLoadingState.Success(StringStringProvider("row"), n.map(::item))

    private fun pending(title: String) = HomeRowLoadingState.Pending(StringStringProvider(title))

    private val trending = HomeRowConfig.TmdbTrending(TmdbMediaType.MOVIE)
    private val resume = HomeRowConfig.ContinueWatching()
    private val forYou = HomeRowConfig.TmdbForYou(TmdbMediaType.MOVIE)

    @Test
    fun same_rows_keep_the_snapshot_until_fresh_data() {
        val snapshot = listOf(row(1, 2), row(3))
        val (rows, stale) =
            alignRows(listOf(trending, resume), listOf(pending("a"), pending("b")), listOf(trending, resume), snapshot, setOf(0, 1))
        assertSame(snapshot[0], rows[0])
        assertSame(snapshot[1], rows[1])
        assertEquals(setOf(0, 1), stale)
    }

    @Test
    fun rows_moved_or_added_in_settings_follow_their_config() {
        val snapshot = listOf(row(1), row(2))
        val (rows, stale) =
            alignRows(
                listOf(forYou, resume, trending),
                listOf(pending("for you"), pending("resume"), pending("trending")),
                listOf(trending, resume),
                snapshot,
                setOf(0),
            )
        assertTrue(rows[0] is HomeRowLoadingState.Pending)
        assertSame(snapshot[1], rows[1])
        assertSame(snapshot[0], rows[2])
        // Only the snapshot's stale row stays stale, at its new place
        assertEquals(setOf(2), stale)
    }

    @Test
    fun placeholders_of_the_snapshot_are_not_kept() {
        val (rows, _) = alignRows(listOf(trending), listOf(pending("fresh title")), listOf(trending), listOf(pending("old")), setOf())
        assertEquals(StringStringProvider("fresh title"), rows[0].title)
    }

    @Test
    fun a_failed_refresh_keeps_the_cards() {
        val shown = row(1, 2)
        val error = HomeRowLoadingState.Error(StringStringProvider("row"), "offline")
        assertSame(shown, mergeFresh(shown, error))
        assertSame(error, mergeFresh(pending("row"), error))
        val fresh = row(3)
        assertSame(fresh, mergeFresh(shown, fresh))
    }

    @Test
    fun the_row_under_the_focus_waits_when_another_title_would_take_its_place() {
        val shown = row(1, 2, 3, 4)
        assertTrue(deferSwap(shown, row(1, 5, 3, 4), focusedColumn = 1))
        // Same title under the focus: swapped at once
        assertFalse(deferSwap(shown, row(1, 2, 6), focusedColumn = 1))
        // On the first card nothing scrolls: swapped at once
        assertFalse(deferSwap(shown, row(7, 8), focusedColumn = 0))
        // The row would vanish under the focus
        assertTrue(deferSwap(shown, HomeRowLoadingState.Success(StringStringProvider("row"), emptyList()), focusedColumn = 0))
        // Not focused
        assertFalse(deferSwap(shown, row(5, 6), focusedColumn = null))
    }

    @Test
    fun the_view_more_card_keeps_its_place_only_with_the_same_length() {
        val shown = row(1, 2)
        assertFalse(deferSwap(shown, row(3, 4), focusedColumn = 2))
        assertTrue(deferSwap(shown, row(3, 4, 5), focusedColumn = 2))
    }

    @Test
    fun a_placeholder_row_is_filled_at_once() {
        assertFalse(deferSwap(pending("row"), row(1), focusedColumn = 3))
    }
}
