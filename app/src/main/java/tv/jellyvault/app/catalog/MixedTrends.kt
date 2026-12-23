package tv.jellyvault.app.catalog

import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType

/** How much each source counts in a trending row */
data class TrendWeights(
    val tmdb: Double,
    val trakt: Double,
) {
    companion object {
        /**
         * TMDB is the better judge of films; its series are full of soaps and talk shows, where Trakt's viewers are more
         * varied. Trakt also has the better romance films.
         */
        fun of(
            mediaType: TmdbMediaType,
            genre: CatalogGenre? = null,
        ) = if (mediaType == TmdbMediaType.TV || genre == CatalogGenre.ROMANCE) TrendWeights(1.0, 2.0) else TrendWeights(2.0, 1.0)
    }
}

/** Only the top of each list counts */
private const val MIX_DEPTH = 40

/** Softens the first ranks: a title in both lists beats the first of a single one */
private const val MIX_RANK_OFFSET = 20

/**
 * One trending list from TMDB's and Trakt's: each title scores by its rank in each, so what both agree on comes first.
 * Without Trakt this is TMDB's order.
 */
fun mixTrends(
    tmdb: List<TmdbItem>,
    trakt: List<TmdbItem>,
    weights: TrendWeights,
): List<TmdbItem> {
    val items = LinkedHashMap<Any, TmdbItem>()
    val scores = HashMap<Any, Double>()
    listOf(tmdb to weights.tmdb, trakt to weights.trakt).forEach { (list, weight) ->
        list.distinctBy { it.key }.take(MIX_DEPTH).forEachIndexed { index, item ->
            items.putIfAbsent(item.key, item)
            scores[item.key] = (scores[item.key] ?: 0.0) + weight / (MIX_RANK_OFFSET + index + 1)
        }
    }
    return items.entries.sortedByDescending { scores.getValue(it.key) }.map { it.value }
}
