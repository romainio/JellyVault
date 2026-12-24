package tv.jellyvault.app.catalog.taste

import tv.jellyvault.app.catalog.account.SavedRating
import tv.jellyvault.app.catalog.key
import tv.jellyvault.app.catalog.library.TmdbKey
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import java.time.LocalDateTime
import kotlin.random.Random

/**
 * A title the user played, most recently played first in the list that carries it
 */
data class PlayedTitle(
    val key: TmdbKey,
    val title: String,
    /** When Jellyfin says it was last played, null when unknown */
    val playedAt: LocalDateTime? = null,
)

/**
 * The user's taste: [seeds] drive the recommendations, [watched] are never recommended again
 */
data class TasteHistory(
    val seeds: List<TasteSeed>,
    val watched: Set<TmdbKey>,
    /** Titles rated 5 or less: what TMDB recommends after them ranks lower */
    val negative: List<TasteSeed> = emptyList(),
    /** Titles rated 8 or more, for the genre affinity of the home styles */
    val liked: List<TmdbItem> = emptyList(),
    /**
     * The titles a "because you watched X" row may be about, best first: what was played lately (real Jellyfin dates),
     * then the best rated titles, taking turns among equal ratings, then older plays
     */
    val rowSeeds: List<TasteSeed> = seeds,
    /** How many of [rowSeeds], from the start, were played lately: the ratings go right after them */
    val recentPlays: Int = 0,
)

/** Enough for every liked title: with few seeds, the 9s and 10s leave no room for an 8 */
const val MAX_TASTE_SEEDS = 100
const val MAX_NEGATIVE_SEEDS = 20
private const val LIKED_MIN_RATING = 8.0
private const val DISLIKED_MAX_RATING = 5.0

/** A 10/10 weighs 1.5 (more than the last watched title), an 8/10 0.5 */
private const val RATING_SEED_SCALE = 1.5

/**
 * Add the account's ratings to a Jellyfin history: titles rated 8 or more become seeds weighted by the rating,
 * titles rated 5 or less become negative seeds, and every rated title counts as watched. A title in both keeps its
 * heavier weight; one the user played but disliked is no longer a seed at all, nor the subject of a row.
 *
 * The order of [ratings] says nothing about taste: after a bulk IMDb import it is the import order, not when the
 * user rated. So equal ratings take turns instead, shuffled by [rotation] (e.g. [tv.jellyvault.app.catalog.shelves.ShelfPeriod.seed]):
 * the same all along one period, different in the next one.
 */
fun TasteHistory.withRatings(
    ratings: List<SavedRating>,
    mediaType: TmdbMediaType,
    maxSeeds: Int = MAX_TASTE_SEEDS,
    rotation: Long = 0,
): TasteHistory {
    val mine = ratings.filter { it.item.mediaType == mediaType }.distinctBy { it.item.key }
    if (mine.isEmpty()) return this
    val liked = mine.filter { it.rating >= LIKED_MIN_RATING }
    // Stable sort: the shuffle decides the order among equal ratings only
    val inTurn = liked.shuffled(Random(rotation)).sortedByDescending { it.rating }
    val fromRatings =
        inTurn.map { r ->
            TasteSeed(r.item.key, r.item.title, (r.rating - 7) / 3 * RATING_SEED_SCALE)
        }
    val dislikedKeys = mine.filter { it.rating <= DISLIKED_MAX_RATING }.mapTo(HashSet()) { it.item.key }

    fun List<TasteSeed>.notDisliked() = filter { it.key !in dislikedKeys }
    val recent = rowSeeds.take(recentPlays).notDisliked()
    val merged =
        (seeds.notDisliked() + fromRatings)
            .groupBy { it.key }
            .map { (_, same) -> same.maxBy { it.weight } }
            .sortedByDescending { it.weight }
            .take(maxSeeds)
    val disliked =
        mine.filter { it.rating <= DISLIKED_MAX_RATING }.take(MAX_NEGATIVE_SEEDS).map {
            TasteSeed(it.item.key, it.item.title, (DISLIKED_MAX_RATING + 1 - it.rating) / DISLIKED_MAX_RATING)
        }
    return copy(
        seeds = merged,
        watched = watched + mine.map { it.item.key },
        negative = disliked,
        liked = liked.map { it.item },
        rowSeeds = (recent + fromRatings + rowSeeds.drop(recentPlays).notDisliked()).distinctBy { it.key },
        recentPlays = recent.size,
    )
}

/** Each older title weighs this much less than the one played right after it */
private const val RECENCY_DECAY = 0.92
private const val FAVORITE_BOOST = 1.6

/** A favorite that was never played counts less than anything recently watched: favorites can be a watchlist */
private const val UNPLAYED_FAVORITE_WEIGHT = 0.5

/**
 * @param recentSince plays from this date on lead the "because you watched" rows; null when no play counts as recent
 */
fun buildTasteHistory(
    playedNewestFirst: List<PlayedTitle>,
    favorites: Set<TmdbKey>,
    maxSeeds: Int,
    favoriteTitles: Map<TmdbKey, String> = emptyMap(),
    recentSince: LocalDateTime? = null,
): TasteHistory {
    var weight = 1.0
    val seeds = mutableListOf<TasteSeed>()
    // The same title in two libraries, or watched twice, is one seed
    val distinct = playedNewestFirst.distinctBy { it.key }
    distinct.forEach { played ->
        val boost = if (played.key in favorites) FAVORITE_BOOST else 1.0
        seeds += TasteSeed(played.key, played.title, weight * boost)
        weight *= RECENCY_DECAY
    }
    // Played titles only: a favorite never played may be a watchlist entry, not something the user saw
    val played = seeds.toList()
    val recentPlays =
        if (recentSince == null) 0 else distinct.takeWhile { it.playedAt != null && it.playedAt >= recentSince }.size
    val playedKeys = playedNewestFirst.map { it.key }.toSet()
    favorites.filter { it !in playedKeys }.forEach {
        seeds += TasteSeed(it, favoriteTitles[it] ?: "", UNPLAYED_FAVORITE_WEIGHT)
    }
    return TasteHistory(
        seeds = seeds.sortedByDescending { it.weight }.take(maxSeeds),
        watched = playedKeys + favorites,
        rowSeeds = played,
        recentPlays = recentPlays,
    )
}
