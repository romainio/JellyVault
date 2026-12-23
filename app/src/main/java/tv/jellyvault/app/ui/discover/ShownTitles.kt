package tv.jellyvault.app.ui.discover

import kotlinx.coroutines.CompletableDeferred
import tv.jellyvault.app.catalog.RowDedupe
import tv.jellyvault.app.catalog.library.TmdbKey
import java.util.concurrent.ConcurrentHashMap

/**
 * Keeps the rows of a genre page from repeating each other while they load side by side: a row waits for the rows
 * launched before it that it must not repeat, then leaves their titles out. [turn] is called in launch order.
 */
internal class ShownTitles {
    /** A row being loaded, or already loaded */
    internal class Loading(
        val index: Int,
        val dedupe: RowDedupe,
    ) {
        val finished = CompletableDeferred<Unit>()
    }

    private val launched = mutableListOf<Loading>()
    private val titles = ConcurrentHashMap<Int, Set<TmdbKey>>()

    @Synchronized
    fun turn(
        index: Int,
        dedupe: RowDedupe,
    ): Turn {
        val own = Loading(index, dedupe)
        val before = launched.filter { it.index != index && it.dedupe == dedupe.avoids }
        launched += own
        return Turn(own, before)
    }

    inner class Turn internal constructor(
        private val own: Loading,
        private val before: List<Loading>,
    ) {
        suspend fun alreadyShown(): Set<TmdbKey> {
            before.forEach { it.finished.await() }
            return before.flatMapTo(HashSet()) { titles[it.index].orEmpty() }
        }

        fun shows(keys: List<TmdbKey>) {
            titles[own.index] = keys.toSet()
        }

        fun done() {
            own.finished.complete(Unit)
        }
    }

    private val RowDedupe.avoids: RowDedupe?
        get() =
            when (this) {
                RowDedupe.HIGHLIGHT, RowDedupe.AFTER_HIGHLIGHTS -> RowDedupe.HIGHLIGHT
                RowDedupe.THEME -> RowDedupe.THEME
                RowDedupe.NONE -> null
            }
}
