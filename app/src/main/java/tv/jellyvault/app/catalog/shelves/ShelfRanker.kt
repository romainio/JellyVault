package tv.jellyvault.app.catalog.shelves

import tv.jellyvault.app.catalog.account.SavedRating
import tv.jellyvault.app.catalog.key
import tv.jellyvault.app.catalog.library.TmdbKey
import tv.jellyvault.app.catalog.sagaKey
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlin.random.Random

/** Titles a style shows */
internal const val SHELF_SIZE = 40

/** The titles of a row seen without scrolling, and a few more: they do not open the next rows again */
internal const val SHELF_FRONT = 10

/** With fewer coherent titles than this, a style takes the ones it only is a side genre of */
internal const val SHELF_MIN = 15

private const val FAME_WEIGHT = 0.35
private const val QUALITY_WEIGHT = 0.25
private const val TREND_WEIGHT = 0.2
private const val TASTE_WEIGHT = 0.2

/** Enough to change the order twice a week, not to lift an average title over a great one */
private const val ROTATION_WEIGHT = 0.1

/** A new title has not had time to collect votes */
private const val NEW_DAYS = 365L
private const val NEW_MOVIE_VOTES = 300
private const val NEW_SERIES_VOTES = 100

/** An average of 7.5 from 300 votes says less than one of 7.2 from 20 000: few votes pull towards the usual rating */
private const val USUAL_RATING = 6.5
private const val USUAL_VOTES = 2000

/** Fewer ratings say nothing about a genre or an age */
private const val MIN_RATINGS_FOR_AGE = 50
private const val LIFT_SHRINK = 10

/**
 * What the user's ratings say about a whole category
 */
data class TasteHints(
    /** By TMDB genre: how much better than their average the user rates it, close to 0 with few ratings */
    val genreLift: Map<Int, Double> = emptyMap(),
    /** 95% of the rated titles are from this year on; null without enough ratings */
    val oldestYear: Int? = null,
) {
    fun lift(item: TmdbItem): Double =
        if (item.genreIds.isEmpty()) 0.0 else item.genreIds.sumOf { genreLift[it] ?: 0.0 } / item.genreIds.size

    /** Older than nearly everything the user rates */
    fun isTooOld(item: TmdbItem): Boolean = oldestYear != null && (item.year ?: Int.MAX_VALUE) < oldestYear

    companion object {
        fun of(ratings: List<SavedRating>): TasteHints {
            if (ratings.isEmpty()) return TasteHints()
            val mean = ratings.sumOf { it.rating } / ratings.size
            val byGenre = HashMap<Int, MutableList<Double>>()
            ratings.forEach { r -> r.item.genreIds.forEach { byGenre.getOrPut(it) { mutableListOf() } += r.rating } }
            return TasteHints(
                byGenre.mapValues { (_, own) -> (own.average() - mean) * own.size / (own.size + LIFT_SHRINK) },
                usualOldestYear(ratings.mapNotNull { it.item.year }),
            )
        }
    }
}

internal fun usualOldestYear(years: List<Int>): Int? = if (years.size < MIN_RATINGS_FOR_AGE) null else years.sorted()[years.size / 20]

/** The average rating, pulled towards the usual one when few people voted */
internal fun TmdbItem.weightedRating(): Double = (voteCount * (voteAverage ?: 0.0) + USUAL_VOTES * USUAL_RATING) / (voteCount + USUAL_VOTES)

/** Share of the [items] each one beats on [value], from 0 to 1; equal values get the same share */
internal fun percentiles(
    items: List<TmdbItem>,
    value: (TmdbItem) -> Double,
): Map<TmdbKey, Double> {
    val sorted = items.map(value).sorted()
    val last = (sorted.size - 1).coerceAtLeast(1).toDouble()
    val rank = HashMap<Double, Int>()
    sorted.forEachIndexed { i, v -> rank.putIfAbsent(v, i) }
    return items.associate { it.key to rank.getValue(value(it)) / last }
}

/**
 * Whether the style is what the title is about. TMDB lists a title's genres roughly from the main one to the least one,
 * so the style must be one of the first two: Pulp Fiction is also tagged comedy, after thriller and crime.
 */
internal fun Shelf.isAbout(item: TmdbItem): Boolean {
    val main = item.genreIds.take(2)
    if (main.isEmpty()) return true
    return (mainGenres.isEmpty() || main.any { it in mainGenres }) && !clashes(item)
}

private fun Shelf.clashes(item: TmdbItem) = item.genreIds.take(2).any { it in clashingGenres }

private fun Shelf.isKnown(
    item: TmdbItem,
    today: LocalDate,
    voteFactor: Double,
): Boolean {
    val new = if (item.mediaType == TmdbMediaType.MOVIE) NEW_MOVIE_VOTES else NEW_SERIES_VOTES
    val floor = if (item.isNew(today)) minOf(new, knownVotes) else knownVotes
    return item.voteCount >= floor * voteFactor
}

private fun TmdbItem.isNew(today: LocalDate): Boolean =
    try {
        releaseDate?.let(LocalDate::parse)?.isAfter(today.minusDays(NEW_DAYS)) ?: false
    } catch (e: DateTimeParseException) {
        false
    }

/**
 * The [items] TMDB found for a style, best first: known titles the style is really about, by how many people know them,
 * how good they are, how much they are watched now and how much the user likes their genres.
 *
 * @param voteFactor the user's popularity setting, see [tv.jellyvault.app.catalog.CatalogFilter]
 */
fun rankShelf(
    shelf: Shelf,
    items: List<TmdbItem>,
    taste: TasteHints,
    today: LocalDate,
    voteFactor: Double = 1.0,
): List<TmdbItem> {
    val known = items.distinctBy { it.key }.filter { shelf.isKnown(it, today, voteFactor) }
    val (about, others) = known.partition { shelf.isAbout(it) }
    // A side genre is better than an empty row, a clashing one is not
    val kept = if (about.size >= SHELF_MIN) about else about + others.filterNot { shelf.clashes(it) }.take(SHELF_MIN - about.size)
    val fame = percentiles(kept) { it.voteCount.toDouble() }
    val quality = percentiles(kept) { it.weightedRating() }
    val trend = percentiles(kept) { it.popularity }
    val liked = percentiles(kept) { taste.lift(it) }
    val period = ShelfPeriod.of(today).seed

    fun score(item: TmdbItem): Double {
        val key = item.key
        // Drawn per title and period: the same all along one period, whatever TMDB answers meanwhile
        val turn = Random(period * 31 + item.tmdbId).nextDouble()
        return FAME_WEIGHT * fame.getValue(key) + QUALITY_WEIGHT * quality.getValue(key) + TREND_WEIGHT * trend.getValue(key) +
            TASTE_WEIGHT * liked.getValue(key) + ROTATION_WEIGHT * turn
    }
    val scores = kept.associate { it.key to score(it) }
    return kept.sortedByDescending { scores.getValue(it.key) }
}

/**
 * The same titles with the ones that bring nothing new moved back: what opens a row above, a second film of a saga and
 * films older than what the user watches, then what they have already seen. Nothing is removed.
 */
fun freshFirst(
    ranked: List<TmdbItem>,
    seen: Set<TmdbKey>,
    shownAbove: Set<TmdbKey>,
    taste: TasteHints,
): List<TmdbItem> {
    val sagas = HashSet<String>()
    val place =
        ranked.associate { item ->
            item.key to
                when {
                    item.key in seen -> 2
                    item.key in shownAbove || taste.isTooOld(item) || !sagas.add(sagaKey(item.title)) -> 1
                    else -> 0
                }
        }
    return ranked.sortedBy { place.getValue(it.key) }
}
