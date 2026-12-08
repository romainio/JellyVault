package tv.jellyvault.app.ui.main

import tv.jellyvault.app.data.model.HomeRowConfig
import tv.jellyvault.app.util.HomeRowLoadingState

/**
 * The first rows of a new load: a row already on screen with the same config (from the launch snapshot or the
 * previous load) keeps its cards until its fresh data arrives, every other row is a placeholder.
 *
 * @return the rows, and the indices of the kept rows that are [stale] (snapshot rows, still to be refreshed)
 */
internal fun alignRows(
    newKeys: List<HomeRowConfig>,
    placeholders: List<HomeRowLoadingState>,
    oldKeys: List<HomeRowConfig>,
    oldRows: List<HomeRowLoadingState>,
    stale: Set<Int>,
): Pair<List<HomeRowLoadingState>, Set<Int>> {
    val used = BooleanArray(oldRows.size)
    val newStale = HashSet<Int>()
    val rows =
        newKeys.mapIndexed { index, key ->
            val old =
                oldKeys.indices.firstOrNull { j ->
                    !used[j] && oldKeys[j] == key && oldRows.getOrNull(j) is HomeRowLoadingState.Success
                }
            if (old != null) {
                used[old] = true
                if (old in stale) newStale += index
                oldRows[old]
            } else {
                placeholders[index]
            }
        }
    return rows to newStale
}

/**
 * A row's fresh result against what is on screen: a failed refresh keeps the cards already shown (the snapshot's, or
 * the previous load's) rather than turning a filled row into an error
 */
internal fun mergeFresh(
    current: HomeRowLoadingState?,
    fresh: HomeRowLoadingState,
): HomeRowLoadingState =
    if (fresh is HomeRowLoadingState.Error && current is HomeRowLoadingState.Success && current.items.isNotEmpty()) {
        current
    } else {
        fresh
    }

/**
 * Whether the fresh row must wait until the remote leaves it: the user is on a card further along it, and the new
 * cards would put another title (or none) under the focus. Same title under the focus, or the first card: swapped at once,
 * the focus and the scroll do not move
 */
internal fun deferSwap(
    current: HomeRowLoadingState?,
    fresh: HomeRowLoadingState,
    focusedColumn: Int?,
): Boolean {
    if (focusedColumn == null || focusedColumn < 0) return false
    val shown = (current as? HomeRowLoadingState.Success)?.items ?: return false
    if (shown.isEmpty()) return false
    val next = (fresh as? HomeRowLoadingState.Success)?.items ?: return false
    if (next.isEmpty()) return true
    if (focusedColumn == 0) return false
    // On the "view more" card past the end: another length would put a title card at its place
    if (focusedColumn >= shown.size) return next.size != shown.size
    return shown[focusedColumn]?.id != next.getOrNull(focusedColumn)?.id
}
