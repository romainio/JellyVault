package tv.jellyvault.app.catalog

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import timber.log.Timber
import tv.jellyvault.app.catalog.tmdb.TmdbClient
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * Keeps suggestions to titles that can be watched at home: a film still in cinemas only, or not out at all, is not worth
 * proposing. A film counts from its first digital, disc or TV release in any country; a series from its first episode.
 */
class Availability(
    private val tmdb: TmdbClient,
    private val today: () -> LocalDate = LocalDate::now,
) {
    private enum class Answer { YES, NO, ASK }

    /**
     * [items] that can be watched at home, in the same order. Only films out for less than [HOME_BY_DAYS] days cost a
     * (cached) request.
     */
    suspend fun filter(items: List<TmdbItem>): List<TmdbItem> {
        val day = today()
        val answers = items.map { answer(it, day) }
        if (answers.all { it == Answer.YES }) return items
        val semaphore = Semaphore(PARALLEL_LOOKUPS)
        return coroutineScope {
            items
                .mapIndexed { i, item ->
                    async {
                        when (answers[i]) {
                            Answer.YES -> true
                            Answer.NO -> false
                            Answer.ASK -> semaphore.withPermit { isOutAtHome(item, day) }
                        }
                    }
                }.awaitAll()
                .let { keep -> items.filterIndexed { i, _ -> keep[i] } }
        }
    }

    private fun answer(
        item: TmdbItem,
        day: LocalDate,
    ): Answer {
        // The streamed red carpet of a film still to come has its own TMDB page, out at once
        if (item.mediaType == TmdbMediaType.MOVIE && item.title.endsWith(PREMIERE_EVENT, ignoreCase = true)) return Answer.NO
        val released = item.released()
        if (item.mediaType == TmdbMediaType.TV) return if (released == null || released <= day) Answer.YES else Answer.NO
        return when {
            // Listed before its date is known
            released == null -> Answer.ASK

            released > day -> Answer.NO

            released < day.minusDays(HOME_BY_DAYS) -> Answer.YES

            else -> Answer.ASK
        }
    }

    private suspend fun isOutAtHome(
        item: TmdbItem,
        day: LocalDate,
    ): Boolean =
        try {
            tmdb.homeRelease(item.tmdbId)?.let { it <= day } ?: false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "No release dates for %s", item.tmdbId)
            // About when most films reach the digital stores
            item.released()?.let { it <= day.minusDays(LIKELY_HOME_DAYS) } ?: false
        }

    private fun TmdbItem.released(): LocalDate? =
        try {
            releaseDate?.let(LocalDate::parse)
        } catch (e: DateTimeParseException) {
            null
        }

    companion object {
        /** TMDB often misses the digital date of small films: this long after the cinemas, they are out at home */
        const val HOME_BY_DAYS = 120L
        const val LIKELY_HOME_DAYS = 60L
        const val PARALLEL_LOOKUPS = 6
        const val PREMIERE_EVENT = " World Premiere"
    }
}
