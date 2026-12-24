package tv.jellyvault.app.catalog.taste

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import timber.log.Timber
import tv.jellyvault.app.catalog.CatalogFilter
import tv.jellyvault.app.catalog.CatalogRepository
import tv.jellyvault.app.catalog.MediaCard
import tv.jellyvault.app.catalog.key
import tv.jellyvault.app.catalog.library.TmdbKey
import tv.jellyvault.app.catalog.shelves.usualOldestYear
import tv.jellyvault.app.catalog.tmdb.TmdbClient
import tv.jellyvault.app.catalog.tmdb.TmdbDiscoverQuery
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbLanguage
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.catalog.tmdb.TmdbSeedProfile
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class BecauseCards(
    val seedTitle: String,
    val cards: List<MediaCard>,
)

/**
 * Films of the directors the user likes most, mixed, with their names for the row title
 */
data class DirectorCards(
    val directors: List<String>,
    val cards: List<MediaCard>,
)

/**
 * Personal recommendations from what the user watched: what TMDB recommends after each liked title, the best known and
 * best rated first. Computed once per [TTL_MS] for all rows.
 *
 * Cold cost, per media type: one /recommendations per seed and disliked title (up to [MAX_TASTE_SEEDS] +
 * [MAX_NEGATIVE_SEEDS], kept on disk between computations), plus for the "because" rows up to [MAX_BECAUSE_CANDIDATES]
 * seeds × (profile + page 2 + two searches, + page 1 when the seed is not among them), plus [FOR_YOU_MORE_SEEDS] pages 2
 * when "Pour toi" runs short. Usually 2 seeds × (profile + page 2).
 */
@Singleton
class Recommender
    @Inject
    constructor(
        private val taste: TasteSource,
        private val tmdb: TmdbClient,
        private val catalog: CatalogRepository,
        private val affinityStore: TasteAffinityStore,
        private val directorStore: DirectorStore,
        private val store: RecommendationStore = RecommendationStore.NONE,
    ) {
        private class Computed(
            val at: Long,
            val history: TasteHistory,
            val results: List<SeedRecommendations>,
            /** "Pour toi", without the titles of the "because you watched" rows */
            val forYou: List<TmdbItem>,
            val because: List<BecauseRow>,
            val version: Long = 0,
            /** The catalog limits the recommendations were filtered with */
            val filter: CatalogFilter = CatalogFilter(),
        )

        private val mutex = Mutex()
        private val cache = HashMap<Triple<UUID?, TmdbMediaType, String>, Computed>()

        internal var now: () -> Long = System::currentTimeMillis

        /** What [store] gave, read once per process and key */
        private val stored = HashMap<Triple<UUID, TmdbMediaType, String>, StoredRecommendations>()

        /** Keys being recomputed in the background */
        private val refreshing = HashSet<Triple<UUID?, TmdbMediaType, String>>()

        /**
         * Forget what was computed, e.g. when the user changes
         */
        suspend fun reset() =
            mutex.withLock {
                cache.clear()
                synchronized(stored) { stored.clear() }
            }

        /**
         * "Pour toi": wide but well rated, pushed away from what the user disliked, and never a title one of the
         * [BECAUSE_ROWS] "because you watched" rows already shows (the Movies and Series tabs show both rows, the home
         * the first one: the same "Pour toi" everywhere is simpler than one per screen, and it still has its 20 titles)
         */
        suspend fun forYou(mediaType: TmdbMediaType): List<MediaCard> = catalog.cards(outputs(mediaType).forYou)

        /**
         * Up to [maxRows] "because you watched X" rows of [BECAUSE_MIN_ITEMS] to [BECAUSE_ROW_SIZE] titles, never
         * showing a title twice
         */
        suspend fun because(
            mediaType: TmdbMediaType,
            maxRows: Int = BECAUSE_ROWS,
        ): List<BecauseCards> = outputs(mediaType).because.take(maxRows).map { BecauseCards(it.seedTitle, catalog.cards(it.items)) }

        /**
         * The rows' titles: computed in this run if fresh; else the last ones on disk, as they are for [TTL_MS] and
         * while being recomputed in the background up to [STALE_MS] (a restart shows them at once, not after some fifty
         * TMDB requests); else computed now
         */
        private suspend fun outputs(mediaType: TmdbMediaType): StoredRecommendations {
            val language = TmdbLanguage.current().tag
            val user = taste.userId
            val version = taste.version()
            val filter = CatalogFilter.current
            mutex.withLock {
                cache[Triple(user, mediaType, language)]
                    ?.takeIf { now() - it.at < TTL_MS && it.version == version && it.filter == filter }
                    ?.let { return it.stored() }
            }
            if (user != null) {
                val key = Triple(user, mediaType, language)
                val kept =
                    synchronized(stored) { stored[key] }
                        ?: store.read(user, mediaType, language)?.also { synchronized(stored) { stored[key] = it } }
                if (kept != null && kept.filter == filter.toString()) {
                    val age = now() - kept.at
                    if (age in 0 until TTL_MS && kept.version == version) return kept
                    if (age in 0 until STALE_MS && recomputeInBackground(mediaType)) return kept
                }
            }
            return compute(mediaType).stored()
        }

        /** Starts a recomputation off the caller, once per key; false when there is no background scope */
        private fun recomputeInBackground(mediaType: TmdbMediaType): Boolean {
            val scope = store.scope ?: return false
            val key = Triple(taste.userId, mediaType, TmdbLanguage.current().tag)
            synchronized(refreshing) { if (!refreshing.add(key)) return true }
            scope.launch {
                try {
                    compute(mediaType)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Background recommendations failed, keeping the stored ones")
                } finally {
                    synchronized(refreshing) { refreshing.remove(key) }
                }
            }
            return true
        }

        private fun Computed.stored() =
            StoredRecommendations(
                at = at,
                version = version,
                filter = filter.toString(),
                forYou = forYou,
                because = because.map { StoredBecause(it.seed.title, it.items) },
            )

        private suspend fun compute(mediaType: TmdbMediaType): Computed =
            mutex.withLock {
                // Keyed by user: a profile switch must never show the previous profile's taste; and by language, as the titles are
                val cacheKey = Triple(taste.userId, mediaType, TmdbLanguage.current().tag)
                val version = taste.version()
                // New IMDb ratings or another TMDB account: recompute at once
                val filter = CatalogFilter.current
                // New limits in Settings › Catalog too
                cache[cacheKey]?.takeIf { now() - it.at < TTL_MS && it.version == version && it.filter == filter }?.let { return it }
                val history = taste.history(mediaType)
                val computed =
                    coroutineScope {
                        val fetch = Fetcher(this, mediaType, Semaphore(PARALLEL_CALLS))
                        val rowSeeds = history.rowSeeds.filter { it.title.isNotBlank() }.take(MAX_BECAUSE_CANDIDATES)
                        // Everything surely needed starts at once, PARALLEL_CALLS at a time. The first "because" seeds go
                        // first in the queue: their rows are picked one after the other, "Pour toi" waits for them anyway.
                        rowSeeds.take(BECAUSE_ROWS + 1).forEach { seed ->
                            fetch.profile(seed)
                            val first = fetch.recommendations(seed, 1)
                            launch {
                                // Page 2 too when page 1 is mostly watched: likely for a title the user loved
                                if (first.await().count { it.key !in history.watched } < BECAUSE_ROW_SIZE) fetch.recommendations(seed, 2)
                            }
                        }
                        val positive = history.seeds.map { fetch.recommendations(it, 1) }
                        val against = history.negative.map { fetch.recommendations(it, 1) }
                        val results = history.seeds.zip(positive) { seed, items -> SeedRecommendations(seed, items.await()) }
                        val negative = history.negative.zip(against) { seed, items -> SeedRecommendations(seed, items.await()) }
                        // The "because" rows first: "Pour toi" draws from many seeds and can do without their titles
                        val because = becauseRows(fetch, rowSeeds, history.watched)
                        val shown = because.flatMap { row -> row.items.map { it.key } }
                        val forYou =
                            forYou(fetch, results, negative, history.watched + shown, usualOldestYear(history.liked.mapNotNull { it.year }))
                        Computed(now(), history, results, forYou, because, version, filter)
                    }
                val results = computed.results
                // Nothing to recommend (no history, TMDB down): try again next time instead of caching the emptiness
                if (results.any { it.items.isNotEmpty() }) {
                    cache[cacheKey] = computed
                    // For the next start
                    taste.userId?.let { user ->
                        val kept = computed.stored()
                        synchronized(stored) { stored[Triple(user, mediaType, cacheKey.third)] = kept }
                        store.write(user, mediaType, cacheKey.third, kept)
                    }
                    // The home plan reads this snapshot later, without waiting on the network
                    taste.userId?.let { user ->
                        val mine = cache.filterKeys { it.first == user }.values
                        // What TMDB recommends after the user's titles, plus the titles they rated 8 or more
                        val liked = mine.map { SeedRecommendations(LIKED_SEED, it.history.liked) }
                        affinityStore.save(user, genreAffinity(mine.flatMap { it.results } + liked))
                    }
                }
                computed
            }

        /**
         * One row per seed in [rowSeeds] order, skipping a seed with fewer than [BECAUSE_MIN_ITEMS] new titles or of the
         * same saga or director as a row already chosen
         */
        private suspend fun becauseRows(
            fetch: Fetcher,
            rowSeeds: List<TasteSeed>,
            watched: Set<TmdbKey>,
        ): List<BecauseRow> {
            val rows = mutableListOf<Pair<BecauseRow, TmdbSeedProfile?>>()
            val used = HashSet<TmdbKey>()
            for (seed in rowSeeds) {
                if (rows.size >= BECAUSE_ROWS) break
                val profile = fetch.profile(seed).await()
                if (rows.any { sameSagaOrMaker(it.second, profile) }) continue
                val items = becauseItems(fetch, seed, profile, watched + used)
                if (items.size < BECAUSE_MIN_ITEMS) continue
                used += items.map { it.key }
                rows += BecauseRow(seed, items) to profile
            }
            return rows.map { it.first }
        }

        /**
         * The titles of one "because you watched [seed]" row, asking TMDB for more only while the row is short:
         * recommendations page 1, then page 2, then a search on the seed's genres and keywords
         */
        private suspend fun becauseItems(
            fetch: Fetcher,
            seed: TasteSeed,
            profile: TmdbSeedProfile?,
            exclude: Set<TmdbKey>,
        ): List<TmdbItem> {
            fun merge(sources: List<Pair<BecauseSource, List<TmdbItem>>>) = mergeBecauseCandidates(seed, sources, exclude, BECAUSE_ROW_SIZE)

            val first = fetch.recommendations(seed, 1).await()
            var row = merge(listOf(BecauseSource.RECOMMENDED to first))
            if (row.size >= BECAUSE_ROW_SIZE) return row
            val sources = listOf(BecauseSource.RECOMMENDED to first + fetch.recommendations(seed, 2).await())
            row = merge(sources)
            if (row.size >= BECAUSE_ROW_SIZE || profile == null) return row
            var found = emptyList<TmdbItem>()
            for (query in becauseDiscoverQueries(seed.key.mediaType, profile)) {
                // One list for both searches: they share a tier
                found = (found + fetch.discover(query).await()).distinctBy { it.key }
                row = merge(sources + (BecauseSource.DISCOVER to found))
                if (row.size >= BECAUSE_ROW_SIZE) break
            }
            return row
        }

        /**
         * The best ranked titles, taking more of the heaviest seeds' TMDB lists when the "because" rows took too many
         */
        private suspend fun forYou(
            fetch: Fetcher,
            results: List<SeedRecommendations>,
            negative: List<SeedRecommendations>,
            exclude: Set<TmdbKey>,
            oldestYear: Int?,
        ): List<TmdbItem> {
            fun rank(from: List<SeedRecommendations>) =
                rankForYou(from, exclude, FOR_YOU_SIZE, negative, FOR_YOU_MIN_RATING, FOR_YOU_MIN_VOTES, oldestYear)

            val ranked = rank(results)
            if (ranked.size >= FOR_YOU_SIZE) return ranked
            val heaviest = results.filter { it.items.isNotEmpty() }.sortedByDescending { it.seed.weight }.take(FOR_YOU_MORE_SEEDS)
            if (heaviest.isEmpty()) return ranked
            val more = heaviest.associate { it.seed.key to fetch.recommendations(it.seed, 2) }
            val extended = results.map { r -> more[r.seed.key]?.let { r.copy(items = r.items + it.await()) } ?: r }
            return rank(extended)
        }

        /**
         * Each TMDB request of one computation once, at most [Fetcher.semaphore] permits at a time. A failed request
         * gives an empty answer: one seed TMDB cannot answer for must not break the other rows.
         */
        private inner class Fetcher(
            private val scope: CoroutineScope,
            private val mediaType: TmdbMediaType,
            private val semaphore: Semaphore,
        ) {
            private val calls = HashMap<Any, Deferred<Any?>>()

            @Suppress("UNCHECKED_CAST")
            private fun <T> call(
                key: Any,
                fallback: T,
                fetch: suspend () -> T,
            ): Deferred<T> =
                synchronized(calls) {
                    calls.getOrPut(key) {
                        scope.async {
                            semaphore.withPermit {
                                try {
                                    fetch()
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    Timber.w(e, "TMDB request %s failed", key)
                                    fallback
                                }
                            }
                        }
                    }
                } as Deferred<T>

            fun recommendations(
                seed: TasteSeed,
                page: Int,
            ): Deferred<List<TmdbItem>> =
                call(Triple("recommendations", seed.key, page), emptyList()) {
                    catalog.available(tmdb.recommendations(mediaType, seed.key.tmdbId, page))
                }

            fun profile(seed: TasteSeed): Deferred<TmdbSeedProfile?> =
                call("profile" to seed.key, null) { tmdb.seedProfile(mediaType, seed.key.tmdbId) }

            fun discover(query: TmdbDiscoverQuery): Deferred<List<TmdbItem>> =
                call(query, emptyList()) { catalog.available(tmdb.discover(query).items) }
        }

        /**
         * "Your directors": the films not seen yet of the directors behind most of the movies the user rated 8 or more
         * (Nolan, Fincher...), mixed so each director shows up early. Null without at least two liked films by one director.
         */
        suspend fun favoriteDirectors(): DirectorCards? {
            // The history alone: no need to wait for every recommendation request of "Pour toi"
            val history = movieHistory()
            val semaphore = Semaphore(PARALLEL_CALLS)
            // Kept on disk: only films rated since the last start are looked up
            val directors =
                directorStore.directors(history.liked.take(MAX_LIKED_FOR_DIRECTORS).map { it.tmdbId }) { missing ->
                    coroutineScope {
                        missing
                            .map { id ->
                                async {
                                    semaphore.withPermit {
                                        try {
                                            id to tmdb.movieDirector(id)
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            Timber.w(e, "No director for %s", id)
                                            null
                                        }
                                    }
                                }
                            }.mapNotNull { it.await() }
                            .toMap()
                    }
                }
            val favorites = rankDirectors(directors, DIRECTOR_ROWS_MAX, DIRECTOR_MIN_LIKED)
            if (favorites.isEmpty()) return null
            val films =
                favorites.map { director ->
                    try {
                        catalog.available(tmdb.directedMovies(director.id))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "No films for %s", director.name)
                        emptyList()
                    }
                }
            val mixed = mixDirectorFilms(films, history.watched, DIRECTOR_FILM_MIN_VOTES)
            if (mixed.size < BECAUSE_MIN_ITEMS) return null
            return DirectorCards(favorites.map { it.name }, catalog.cards(mixed))
        }

        private suspend fun movieHistory(): TasteHistory {
            val language = TmdbLanguage.current().tag
            mutex.withLock {
                cache[Triple(taste.userId, TmdbMediaType.MOVIE, language)]
                    ?.takeIf { now() - it.at < TTL_MS && it.version == taste.version() }
                    ?.let { return it.history }
            }
            return taste.history(TmdbMediaType.MOVIE)
        }

        companion object {
            const val FOR_YOU_SIZE = 20
            const val FOR_YOU_MIN_RATING = 6.5
            const val FOR_YOU_MIN_VOTES = 500
            private val LIKED_SEED = TasteSeed(TmdbKey(TmdbMediaType.MOVIE, 0), "", 1.0)
            const val BECAUSE_ROWS = 2
            const val BECAUSE_MIN_ITEMS = 12
            const val BECAUSE_ROW_SIZE = 20

            /** Seeds tried for the "because" rows before giving up: each one costs up to five TMDB requests */
            const val MAX_BECAUSE_CANDIDATES = 5

            /** Seeds whose page 2 of recommendations tops "Pour toi" up when the "because" rows took too much */
            const val FOR_YOU_MORE_SEEDS = 4
            const val TTL_MS = 30 * 60 * 1000L

            /** Stored results older than [TTL_MS] still show while recomputed, up to this age */
            const val STALE_MS = 24 * 60 * 60 * 1000L
            const val PARALLEL_CALLS = 8

            /** Liked films looked at for their director, most recently rated first */
            const val MAX_LIKED_FOR_DIRECTORS = 60
            const val DIRECTOR_ROWS_MAX = 3
            const val DIRECTOR_MIN_LIKED = 2
            const val DIRECTOR_FILM_MIN_VOTES = 300
        }
    }
