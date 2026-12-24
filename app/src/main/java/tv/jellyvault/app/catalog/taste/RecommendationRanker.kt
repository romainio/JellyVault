package tv.jellyvault.app.catalog.taste

import tv.jellyvault.app.catalog.key
import tv.jellyvault.app.catalog.library.TmdbKey
import tv.jellyvault.app.catalog.sagaKey
import tv.jellyvault.app.catalog.shelves.TasteHints
import tv.jellyvault.app.catalog.shelves.percentiles
import tv.jellyvault.app.catalog.shelves.weightedRating
import tv.jellyvault.app.catalog.tmdb.TmdbDiscoverQuery
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.catalog.tmdb.TmdbNamed
import tv.jellyvault.app.catalog.tmdb.TmdbSeedProfile
import tv.jellyvault.app.catalog.tmdb.TmdbSort
import tv.jellyvault.app.catalog.tmdb.isMainstream

/**
 * A title the user watched or liked, with how much it should count (recent and favorite titles count more)
 */
data class TasteSeed(
    val key: TmdbKey,
    val title: String,
    val weight: Double,
)

/**
 * What TMDB recommends after one [seed], best first
 */
data class SeedRecommendations(
    val seed: TasteSeed,
    val items: List<TmdbItem>,
)

data class BecauseRow(
    val seed: TasteSeed,
    val items: List<TmdbItem>,
)

private const val MIN_RATING = 6.0
private const val MIN_VOTES = 100

/** A title at the end of a seed's list counts half as much as the first one */
private const val POSITION_DECAY = 0.5

/** Titles of one main genre in "Pour toi" */
private const val MAX_PER_GENRE = 5

/** What TMDB recommends after a disliked title counts against it, at this share */
private const val NEGATIVE_FACTOR = 0.7

private fun TmdbItem.isGoodEnough(
    minRating: Double = MIN_RATING,
    minVotes: Int = MIN_VOTES,
) = (voteAverage ?: 0.0) >= minRating && voteCount >= minVotes && isMainstream()

private fun scoreAll(results: List<SeedRecommendations>): Map<TmdbKey, Double> {
    val scores = HashMap<TmdbKey, Double>()
    results.forEach { (seed, recommended) ->
        val size = recommended.size.coerceAtLeast(1)
        recommended.forEachIndexed { position, item ->
            scores[item.key] = (scores[item.key] ?: 0.0) + seed.weight * (1.0 - POSITION_DECAY * position / size)
        }
    }
    return scores
}

/**
 * "Pour toi": among what TMDB recommends after the user's titles, the best known and best rated ones. TMDB's own order
 * only counts between equals.
 * Already watched titles and the seeds themselves are left out, as are low-rated or obscure ones and those mostly
 * recommended after disliked titles. One film per saga, at most [MAX_PER_GENRE] of one main genre while others are left,
 * and films older than [oldestYear] last.
 */
fun rankForYou(
    results: List<SeedRecommendations>,
    exclude: Set<TmdbKey>,
    limit: Int,
    negative: List<SeedRecommendations> = emptyList(),
    minRating: Double = MIN_RATING,
    minVotes: Int = MIN_VOTES,
    oldestYear: Int? = null,
): List<TmdbItem> {
    val seeds = (results + negative).map { it.seed.key }.toSet()
    val items = LinkedHashMap<TmdbKey, TmdbItem>()
    results.forEach { (_, recommended) ->
        recommended.forEach { item ->
            if (item.key !in exclude && item.key !in seeds && item.isGoodEnough(minRating, minVotes)) items.putIfAbsent(item.key, item)
        }
    }
    val support = scoreAll(results)
    val against = scoreAll(negative)

    fun net(key: TmdbKey) = support.getValue(key) - NEGATIVE_FACTOR * (against[key] ?: 0.0)
    val kept = items.values.filter { net(it.key) > 0 }
    val fame = percentiles(kept) { it.voteCount.toDouble() }
    val quality = percentiles(kept) { it.weightedRating() }
    val ranked =
        kept
            // Stable sorts: ties go to what several seeds recommend, then to the first seen
            .sortedByDescending { net(it.key) }
            .sortedByDescending { fame.getValue(it.key) + quality.getValue(it.key) }
            .distinctBy { sagaKey(it.title) }
    val taste = TasteHints(oldestYear = oldestYear)
    val perGenre = HashMap<Int, Int>()
    val (varied, rest) =
        ranked.partition { item ->
            val genre = item.genreIds.firstOrNull()
            !taste.isTooOld(item) && (genre == null || perGenre.merge(genre, 1, Int::plus)!! <= MAX_PER_GENRE)
        }
    return (varied + rest).take(limit)
}

/**
 * Where a candidate of a "because you watched X" row comes from. A title found by several sources adds them up, which
 * lifts it within its tier, but the weights keep the tiers apart: a title TMDB recommends after X always comes before
 * one only the search found. TMDB's /similar list is left out: it matches on any shared keyword, so mostly noise.
 */
enum class BecauseSource(
    val weight: Double,
) {
    /** /recommendations, pages 1 and 2 as one list: what people who liked X also liked */
    RECOMMENDED(1.0),

    /** /discover on X's own genres and keywords, most voted first */
    DISCOVER(0.12),
}

/**
 * One "because you watched [seed]" row from its [sources], best first: at most [limit] titles, none of [exclude],
 * the seed or low-rated and obscure titles
 */
fun mergeBecauseCandidates(
    seed: TasteSeed,
    sources: List<Pair<BecauseSource, List<TmdbItem>>>,
    exclude: Set<TmdbKey>,
    limit: Int,
): List<TmdbItem> {
    val scores = LinkedHashMap<TmdbKey, Double>()
    val items = HashMap<TmdbKey, TmdbItem>()
    sources.forEach { (source, list) ->
        val size = list.size.coerceAtLeast(1)
        list.forEachIndexed { position, item ->
            val key = item.key
            if (key in exclude || key == seed.key || !item.isGoodEnough()) return@forEachIndexed
            items.putIfAbsent(key, item)
            scores[key] = (scores[key] ?: 0.0) + source.weight * (1.0 - POSITION_DECAY * position / size)
        }
    }
    // Stable sort: ties keep the order in which they were first seen
    return scores.entries
        .sortedByDescending { it.value }
        .take(limit)
        .map { items.getValue(it.key) }
}

/**
 * Whether two "because you watched" rows would be about the same thing: two films of one saga, or of one director
 * (one creator for series). Unknown profiles never clash.
 */
fun sameSagaOrMaker(
    a: TmdbSeedProfile?,
    b: TmdbSeedProfile?,
): Boolean {
    if (a == null || b == null) return false
    if (a.collectionId != null && a.collectionId == b.collectionId) return true
    return a.makerIds.any { it in b.makerIds }
}

private const val ANIMATION_GENRE = 16

/** Series genres that are no fiction: never suggested after a drama unless the seed is one of them */
private val TV_NON_FICTION_GENRES = listOf(10763, 10764, 10767)

/**
 * TMDB keywords that say nothing about a title's story: after-credits scenes, "sequel", "based on novel or book",
 * "woman director", "remake", "independent film"
 */
private val GENERIC_KEYWORDS = setOf(179430, 179431, 9663, 818, 187056, 9714, 10183)

private const val DISCOVER_MAX_KEYWORDS = 8
private const val DISCOVER_MIN_VOTES = 300

/**
 * Searches for titles like a seed, for a "because you watched" row still short after TMDB's own lists: first its main
 * genre with any of its telling keywords, then its two main genres together; most voted first, well rated only. The
 * user's catalog limits (oldest year, popularity) apply in [tv.jellyvault.app.catalog.tmdb.TmdbClient.discover].
 */
fun becauseDiscoverQueries(
    mediaType: TmdbMediaType,
    profile: TmdbSeedProfile,
): List<TmdbDiscoverQuery> {
    val genres = profile.genreIds.take(2)
    if (genres.isEmpty()) return emptyList()
    val without =
        buildList {
            // No cartoon after a war film, no talk show after a thriller
            if (ANIMATION_GENRE !in profile.genreIds) add(ANIMATION_GENRE)
            if (mediaType == TmdbMediaType.TV) addAll(TV_NON_FICTION_GENRES.filter { it !in profile.genreIds })
        }
    val base =
        TmdbDiscoverQuery(
            mediaType,
            genreId = genres.first(),
            sort = TmdbSort.VOTES,
            minVotes = DISCOVER_MIN_VOTES,
            minRating = MIN_RATING,
            withoutGenreIds = without,
        )
    val keywords = profile.keywordIds.filter { it !in GENERIC_KEYWORDS }.take(DISCOVER_MAX_KEYWORDS)
    return listOfNotNull(
        base.copy(keywordIds = keywords).takeIf { keywords.isNotEmpty() },
        base.copy(andGenreIds = genres.drop(1)),
    )
}

/**
 * The directors behind most of [likedDirectors] (one entry per liked film, null when unknown), at least [minLiked] films
 * each, most liked first and the most recent one on ties
 */
fun rankDirectors(
    likedDirectors: List<TmdbNamed?>,
    max: Int,
    minLiked: Int,
): List<TmdbNamed> =
    likedDirectors
        .filterNotNull()
        .groupBy { it.id }
        .values
        .filter { it.size >= minLiked }
        // groupBy keeps the first appearance order: a stable sort keeps the most recent first on ties
        .sortedByDescending { it.size }
        .take(max)
        .map { it.first() }

/**
 * The directors' films, one of each in turn (most popular first), without what the user has seen or nobody knows
 */
fun mixDirectorFilms(
    films: List<List<TmdbItem>>,
    watched: Set<TmdbKey>,
    minVotes: Int,
): List<TmdbItem> {
    val lists = films.map { list -> list.filter { it.key !in watched && it.voteCount >= minVotes } }
    val longest = lists.maxOfOrNull { it.size } ?: 0
    return (0 until longest).flatMap { i -> lists.mapNotNull { it.getOrNull(i) } }.distinctBy { it.key }
}
