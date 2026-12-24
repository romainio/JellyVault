package tv.jellyvault.app.catalog

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import timber.log.Timber
import tv.jellyvault.app.catalog.account.SavedRating
import tv.jellyvault.app.catalog.external.ExternalSources
import tv.jellyvault.app.catalog.library.LibraryIndex
import tv.jellyvault.app.catalog.library.LibraryItemSource
import tv.jellyvault.app.catalog.library.TmdbKey
import tv.jellyvault.app.catalog.mdblist.MdbListRow
import tv.jellyvault.app.catalog.shelves.SHELF_FRONT
import tv.jellyvault.app.catalog.shelves.SHELF_SIZE
import tv.jellyvault.app.catalog.shelves.Shelf
import tv.jellyvault.app.catalog.shelves.ShelfCatalog
import tv.jellyvault.app.catalog.shelves.TasteHints
import tv.jellyvault.app.catalog.shelves.freshFirst
import tv.jellyvault.app.catalog.shelves.rankShelf
import tv.jellyvault.app.catalog.tmdb.TmdbClient
import tv.jellyvault.app.catalog.tmdb.TmdbDetails
import tv.jellyvault.app.catalog.tmdb.TmdbDiscoverQuery
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbListType
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.catalog.tmdb.TmdbSort
import tv.jellyvault.app.catalog.tmdb.isMainstream
import tv.jellyvault.app.catalog.tmdb.mainstream
import tv.jellyvault.app.catalog.top10.WeeklyTop10
import tv.jellyvault.app.catalog.trakt.TraktListKind
import tv.jellyvault.app.data.model.BaseItem
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Builds catalog rows from TMDB, marking titles the user already has in Jellyfin
 */
@Singleton
class CatalogRepository
    @Inject
    constructor(
        private val tmdb: TmdbClient,
        private val libraryIndex: LibraryIndex,
        private val source: LibraryItemSource,
        private val weeklyTop10: WeeklyTop10,
        private val seenTitles: SeenTitles,
        private val external: ExternalSources,
    ) {
        constructor(
            tmdb: TmdbClient,
            libraryIndex: LibraryIndex,
            source: LibraryItemSource,
            weeklyTop10: WeeklyTop10,
            seenTitles: SeenTitles,
        ) : this(tmdb, libraryIndex, source, weeklyTop10, seenTitles, ExternalSources.NONE)

        constructor(
            tmdb: TmdbClient,
            libraryIndex: LibraryIndex,
            source: LibraryItemSource,
            weeklyTop10: WeeklyTop10,
        ) : this(tmdb, libraryIndex, source, weeklyTop10, SeenTitles { emptySet() })

        internal var today: () -> LocalDate = LocalDate::now

        private val availability = Availability(tmdb) { today() }

        val isConfigured: Boolean get() = tmdb.isConfigured

        /**
         * [items] without what cannot be watched at home yet (see [Availability]); a title of the library always stays
         */
        suspend fun available(items: List<TmdbItem>): List<TmdbItem> {
            val kept = availability.filter(items)
            if (kept.size == items.size) return items
            val keys = kept.mapTo(HashSet()) { it.key }
            val index = libraryIndex.awaitIndex()
            return items.filter { it.key in keys || it.key in index }
        }

        /** A Trakt Client ID is set (Settings › Catalog): the Trakt rows can show */
        val traktEnabled: Boolean get() = isConfigured && external.traktEnabled

        /** An MDBList key is set: the IMDb chart rows can show */
        val mdbListEnabled: Boolean get() = isConfigured && external.mdbListEnabled

        /**
         * A Trakt list as catalog cards, empty without a Trakt key. Trending and popular lose the obscure foreign titles
         * like TMDB's trending; anticipated titles are not out yet by definition, so they keep their few votes.
         */
        suspend fun traktRow(
            kind: TraktListKind,
            mediaType: TmdbMediaType,
        ): List<MediaCard> {
            val items = external.traktTitles(kind, mediaType).withinCatalogFilter()
            return toCards(if (kind == TraktListKind.ANTICIPATED) items else available(items.mainstream()))
        }

        /** An IMDb chart from MDBList as catalog cards, in rank order; empty without an MDBList key */
        suspend fun mdbListRow(list: MdbListRow): List<MediaCard> = toCards(external.mdbListTitles(list).withinCatalogFilter())

        /**
         * What is trending now and can be watched at home, about 40 titles: TMDB's list mixed with Trakt's when the user has
         * a Trakt key, without the obscure foreign-language titles
         */
        suspend fun trendingRow(mediaType: TmdbMediaType): List<MediaCard> = toCards(trends(mediaType).take(TRENDING_SIZE))

        /** [genre] keeps its own titles only, looked for further down both lists */
        private suspend fun trends(
            mediaType: TmdbMediaType,
            genre: CatalogGenre? = null,
        ): List<TmdbItem> =
            coroutineScope {
                val query = genre?.let { it.discoverQuery(mediaType) ?: return@coroutineScope emptyList() }
                val first = async { tmdb.trending(mediaType) }
                val more =
                    (2..if (genre == null) TRENDING_PAGES else GENRE_TRENDING_PAGES).map { page ->
                        async { secondPage { tmdb.trending(mediaType, page) } }
                    }
                val fromTrakt =
                    async {
                        // An extra: TMDB's list alone still makes the row
                        secondPage {
                            if (genre == null) {
                                external.traktTitles(TraktListKind.TRENDING, mediaType)
                            } else {
                                external.traktTrendingDeep(mediaType)
                            }.withinCatalogFilter()
                        }
                    }
                val trakt = fromTrakt.await()
                val onTrakt = trakt.mapTo(HashSet()) { it.key }

                suspend fun List<TmdbItem>.fitting() =
                    available(filter { it.isMainstream(trendingElsewhere = it.key in onTrakt) && (query == null || query.hasGenreOf(it)) })
                val fromTmdb = (first.await() + more.flatMap { it.await() }).fitting()
                mixTrends(fromTmdb, trakt.fitting(), TrendWeights.of(mediaType, genre))
            }

        /** TMDB lists a title's genres roughly from the main one to the least one */
        private fun TmdbDiscoverQuery.isMainGenreOf(item: TmdbItem) =
            genreId == null || item.genreIds.isEmpty() || genreId in item.genreIds.take(MAIN_GENRES)

        private fun TmdbDiscoverQuery.hasGenreOf(item: TmdbItem) = genreId in item.genreIds && item.genreIds.none { it in withoutGenreIds }

        /**
         * A row of a genre page: up to [LONG_ROW_SIZE] titles, none of [exclude]. Short of [LONG_ROW_MIN] titles it takes
         * lesser known ones, and it is empty when even those are too few.
         */
        suspend fun longRow(
            row: BrowseRowKind.LongRow,
            exclude: Set<TmdbKey>,
        ): LongRowCards {
            val seen = exclude.toHashSet()
            val sagas = HashSet<String>()
            val found = mutableListOf<TmdbItem>()
            // The genre is only a side of these: Pulp Fiction on the comedy page. They complete a short row
            val sideGenre = mutableListOf<TmdbItem>()

            fun add(items: List<TmdbItem>) =
                items.forEach {
                    if (seen.add(it.key) && (!row.onePerSaga || sagas.add(sagaKey(it.title)))) {
                        if (row.query.isMainGenreOf(it)) found += it else sideGenre += it
                    }
                }
            row.trendingIn?.let { genre -> add(orEmpty("Genre trends") { trends(row.query.mediaType, genre) }) }
            for (query in listOfNotNull(row.query, row.lesserKnown())) {
                var page = 1
                var total = 1
                // One more than the row shows: is there anything behind "See more"?
                while (found.size <= LONG_ROW_SIZE && page <= minOf(total, LONG_ROW_PAGES)) {
                    val result =
                        if (page == 1 && query == row.query) {
                            tmdb.discover(query)
                        } else {
                            pageOrNull { tmdb.discover(query, page) } ?: break
                        }
                    total = result.totalPages
                    add(available(result.items.forQuery(query)))
                    page++
                }
                if (found.size + sideGenre.size >= LONG_ROW_MIN) break
            }
            val others = found.size > LONG_ROW_SIZE || (found.size >= LONG_ROW_MIN && sideGenre.isNotEmpty())
            if (found.size < LONG_ROW_MIN) found += sideGenre.take(LONG_ROW_MIN - found.size)
            if (found.size < LONG_ROW_MIN) return LongRowCards(emptyList(), hasMore = false)
            return LongRowCards(toCards(found.take(LONG_ROW_SIZE)), hasMore = others)
        }

        /** The same titles with fewer votes, null when the row has no lower floor */
        private fun BrowseRowKind.LongRow.lesserKnown() =
            query.takeIf { fallbackVotes < it.minVotes }?.copy(minVotes = fallbackVotes, maxVotes = query.minVotes - 1)

        /**
         * One page of every title of a genre page's row, with the total number of pages: its trends, its titles, then the
         * lesser known ones
         */
        suspend fun longRowPage(
            row: BrowseRowKind.LongRow,
            page: Int,
        ): Pair<List<MediaCard>, Int> {
            // Answered from the cache but for the first page of the grid
            val known = tmdb.discover(row.query).totalPages
            val lesserKnown = row.lesserKnown()
            val fewVotes = lesserKnown?.let { pageOrNull { tmdb.discover(it) }?.totalPages } ?: 0
            val trendPages = if (row.trendingIn != null) 1 else 0
            val index = page - trendPages
            val items =
                when {
                    index < 1 -> {
                        orEmpty("Genre trends") { trends(row.query.mediaType, row.trendingIn) }
                    }

                    index <= known -> {
                        tmdb.discover(row.query, index).items.forQuery(row.query)
                    }

                    lesserKnown != null && index <= known + fewVotes -> {
                        tmdb
                            .discover(
                                lesserKnown,
                                index - known,
                            ).items
                            .forQuery(lesserKnown)
                    }

                    else -> {
                        emptyList()
                    }
                }
            return toCards(available(items)) to trendPages + known + fewVotes
        }

        private suspend fun <T> pageOrNull(fetch: suspend () -> T): T? =
            try {
                fetch()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Next page failed")
                null
            }

        /**
         * The search page before anything is typed: this week's trending movies and series, mixed (about 80 titles)
         */
        suspend fun searchMosaic(): List<MediaCard> =
            coroutineScope {
                val movies = async { trends(TmdbMediaType.MOVIE).take(TRENDING_SIZE) }
                val series = async { trends(TmdbMediaType.TV).take(TRENDING_SIZE) }
                toCards(interleave(movies.await(), series.await()))
            }

        /** One ranking of a style at a time: rows loading together find the TMDB answers of the first one in the cache */
        private val shelfLocks = ConcurrentHashMap<String, Mutex>()

        /**
         * About 40 titles of a home style, see [rankShelf] and [freshFirst]
         *
         * @param above ids of the styles shown above this one: what opens them does not open this one
         */
        suspend fun shelfRow(
            shelf: Shelf,
            today: LocalDate,
            above: List<String> = emptyList(),
        ): List<MediaCard> =
            coroutineScope {
                val ratings = ratings()
                val taste = TasteHints.of(ratings)
                val seen = ratings.mapTo(HashSet()) { it.item.key }
                val openings =
                    above
                        .mapNotNull(ShelfCatalog::byId)
                        .filter { it.mediaType == shelf.mediaType && it.id != shelf.id }
                        .map { other ->
                            async {
                                orEmpty("Style above") { rankedShelf(other, today, taste).filter { it.key !in seen }.take(SHELF_FRONT) }
                            }
                        }
                val ranked = rankedShelf(shelf, today, taste)
                val shownAbove = openings.awaitAll().flatMapTo(HashSet()) { row -> row.map { it.key } }
                // Played on Jellyfin counts as seen too; a stable sort keeps the rest in order
                toCards(freshFirst(ranked, seen, shownAbove, taste))
                    .sortedBy { it is MediaCard.Owned && it.item.played }
                    .take(SHELF_SIZE)
            }

        private suspend fun rankedShelf(
            shelf: Shelf,
            today: LocalDate,
            taste: TasteHints,
        ): List<TmdbItem> =
            shelfLocks.getOrPut(shelf.id) { Mutex() }.withLock {
                val query = shelf.query(today)
                val first = tmdb.discover(query, 1)
                // A style with an order of its own (best rated, biggest box office) keeps it
                if (query.sort != TmdbSort.POPULARITY) {
                    val second = if (first.totalPages > 1) secondPage { tmdb.discover(query, 2).items } else emptyList()
                    return@withLock available((first.items + second).forQuery(query))
                }
                val pages = 2..minOf(first.totalPages, SHELF_PAGES)
                val items =
                    if (pages.isEmpty()) {
                        first.items
                    } else {
                        // What is watched now, and the best known titles of the style
                        val known = query.copy(sort = TmdbSort.VOTES)
                        coroutineScope {
                            val more = pages.map { page -> async { secondPage { tmdb.discover(query, page).items } } }
                            val best = (1..pages.last).map { page -> async { secondPage { tmdb.discover(known, page).items } } }
                            first.items + (more + best).awaitAll().flatten()
                        }
                    }
                available(rankShelf(shelf, items.forQuery(query), taste, today, CatalogFilter.current.voteFactor))
            }

        private suspend fun ratings(): List<SavedRating> =
            try {
                seenTitles.ratings()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "No ratings")
                emptyList()
            }

        private suspend fun secondPage(fetch: suspend () -> List<TmdbItem>): List<TmdbItem> =
            try {
                fetch()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Second page failed")
                emptyList()
            }

        suspend fun genreRow(
            genre: CatalogGenre,
            mediaType: CatalogMediaType,
        ): List<MediaCard> {
            // Titles the genre is a side of go last
            suspend fun titles(type: TmdbMediaType) =
                genreQuery(genre, type)
                    ?.let { query ->
                        tmdb.discover(query).items.sortedByDescending { query.isMainGenreOf(it) }
                    }.orEmpty()
            val items =
                when (mediaType) {
                    CatalogMediaType.MOVIE -> {
                        titles(TmdbMediaType.MOVIE)
                    }

                    CatalogMediaType.TV -> {
                        titles(TmdbMediaType.TV)
                    }

                    CatalogMediaType.BOTH -> {
                        coroutineScope {
                            val movies = async { titles(TmdbMediaType.MOVIE) }
                            val series = async { titles(TmdbMediaType.TV) }
                            interleave(movies.await(), series.await())
                        }
                    }
                }
            return toCards(available(items.mainstream()))
        }

        /** Popular, well-rated titles of a genre (its studios, keywords, no cartoons in live-action genres) */
        private fun genreQuery(
            genre: CatalogGenre,
            type: TmdbMediaType,
        ) = genre.discoverQuery(type)?.copy(minVotes = GENRE_MIN_VOTES, minRating = GENRE_MIN_RATING)

        /**
         * Convert TMDB titles to cards, marking the ones already in the library
         */
        suspend fun cards(items: List<TmdbItem>): List<MediaCard> = toCards(items)

        suspend fun listRow(
            type: TmdbListType,
            mediaType: TmdbMediaType,
        ): List<MediaCard> {
            val items = tmdb.list(type, mediaType).items
            // TMDB's popular list is where obscure foreign titles show up most
            return toCards(available(if (type == TmdbListType.POPULAR) items.mainstream() else items))
        }

        /**
         * TMDB titles matching [query]. TMDB forgives no typo ("games of thrones" finds nothing): a query without results is
         * searched again with its [searchVariants]
         */
        suspend fun searchCards(query: String): List<MediaCard> {
            val items = tmdb.search(query).items
            if (items.isNotEmpty()) return toCards(items)
            for (variant in searchVariants(query)) {
                val found = tmdb.search(variant).items
                if (found.isNotEmpty()) return toCards(found)
            }
            return emptyList()
        }

        suspend fun queryRow(query: TmdbDiscoverQuery): List<MediaCard> = toCards(available(tmdb.discover(query).items.forQuery(query)))

        /**
         * [query] without the titles of the rows above it ([exclude]), empty when too few are left to make a row worth showing
         */
        suspend fun queryRow(
            query: TmdbDiscoverQuery,
            exclude: List<TmdbDiscoverQuery>,
            pages: Int = 1,
            onePerSaga: Boolean = false,
        ): List<MediaCard> {
            val first = tmdb.discover(query)
            val more = (2..minOf(pages, first.totalPages)).flatMap { page -> secondPage { tmdb.discover(query, page).items } }
            val items =
                available((first.items + more).forQuery(query)).let {
                    if (onePerSaga) {
                        it.distinctBy { item ->
                            sagaKey(item.title)
                        }
                    } else {
                        it
                    }
                }
            if (exclude.isEmpty()) return toCards(items)
            // Same requests as the rows above: answered from the TMDB cache
            val shown = exclude.flatMap { tmdb.discover(it).items.forQuery(it) }.map { it.key }.toSet()
            val rest = items.filterNot { it.key in shown }
            return if (rest.size < MIN_DISTINCT_TITLES) emptyList() else toCards(rest)
        }

        /**
         * The rows under a TMDB title page, see [TitlePageRows]. A row that fails stays empty, the others still show.
         */
        suspend fun titleRows(details: TmdbDetails): TitlePageRows {
            val self = details.item.key
            val saga =
                details.collection
                    ?.takeIf { details.item.mediaType == TmdbMediaType.MOVIE }
                    ?.let { orEmpty("Saga row") { tmdb.collection(it.id).parts } }
                    .orEmpty()
                    .filter { it.key != self }
            val similar = available(fittingRecommendations(details, details.recommendations, saga.map { it.key }.toSet()))
            val shown = (saga + similar).map { it.key }.toSet() + self
            val byDirector =
                details.director
                    ?.let { director -> orEmpty("Director row") { available(tmdb.directedMovies(director.id).knownFilms()) } }
                    .orEmpty()
                    .filter { it.key !in shown }
            val (more, director) =
                if (byDirector.size >= DIRECTOR_MIN_TITLES) {
                    byDirector to details.director
                } else {
                    val sameGenre =
                        sameGenreQuery(details)?.let { query ->
                            orEmpty("Same genre row") { available(tmdb.discover(query).items.forQuery(query)) }
                        }
                    sameGenre.orEmpty().filter { it.key !in shown } to null
                }
            return TitlePageRows(saga = toCards(saga), similar = toCards(similar), more = toCards(more), director = director)
        }

        private suspend fun orEmpty(
            what: String,
            fetch: suspend () -> List<TmdbItem>,
        ): List<TmdbItem> =
            try {
                fetch()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "%s failed", what)
                emptyList()
            }

        /** The name TMDB gives a collection, in the interface language */
        suspend fun collectionName(id: Int): String = tmdb.collection(id).name

        /**
         * One page of [query], with the total number of pages
         */
        suspend fun queryPage(
            query: TmdbDiscoverQuery,
            page: Int,
        ): Pair<List<MediaCard>, Int> {
            val result = tmdb.discover(query, page)
            return toCards(available(result.items.forQuery(query))) to result.totalPages
        }

        private fun List<TmdbItem>.forQuery(query: TmdbDiscoverQuery) = if (query.mainstreamOnly) mainstream() else this

        /**
         * The movies of a saga, in release order
         */
        suspend fun sagaRow(saga: CatalogSaga): List<MediaCard> = collectionRow(saga.collectionId)

        /**
         * France Top 10 series of the week, matched to TMDB series, in rank order ("1. Title")
         */
        suspend fun weeklyTop10Row(): List<MediaCard> = toCards(topTenSeries())

        private suspend fun topTenSeries(): List<TmdbItem> {
            // Ten searches side by side instead of one after the other
            val semaphore = Semaphore(TOP_TEN_PARALLEL_SEARCHES)
            return coroutineScope {
                weeklyTop10
                    .titles()
                    .map { title ->
                        async {
                            val match =
                                semaphore.withPermit {
                                    try {
                                        tmdb.search(title).items.firstOrNull { it.mediaType == TmdbMediaType.TV }
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        Timber.w(e, "No TMDB match for %s", title)
                                        null
                                    }
                                }
                            // The rank is drawn as the big Top 10 numeral beside the card, not written in the title
                            match
                        }
                    }.mapNotNull { it.await() }
            }
        }

        /**
         * The movies of any TMDB collection, in release order
         */
        suspend fun collectionRow(id: Int): List<MediaCard> = toCards(tmdb.collection(id).parts)

        /**
         * One page of a genre for [mediaType], with the total number of pages (0 if the genre has no equivalent for this type)
         */
        suspend fun genrePage(
            genre: CatalogGenre,
            mediaType: TmdbMediaType,
            page: Int,
        ): Pair<List<MediaCard>, Int> {
            val query = genreQuery(genre, mediaType) ?: return emptyList<MediaCard>() to 0
            val result = tmdb.discover(query, page)
            return toCards(available(result.items.mainstream())) to result.totalPages
        }

        private suspend fun toCards(items: List<TmdbItem>): List<MediaCard> {
            val unique = items.distinctBy { it.key }
            val index = libraryIndex.awaitIndex()
            val ownedIds = unique.mapNotNull { index[it.key] }
            val owned =
                if (ownedIds.isEmpty()) {
                    emptyMap()
                } else {
                    try {
                        source.fetchItems(ownedIds).associateBy { it.id }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "Failed to fetch owned items, showing them as remote")
                        emptyMap()
                    }
                }
            val seen =
                try {
                    seenTitles.keys()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "No seen titles")
                    emptySet()
                }
            return unique.map { tmdbItem ->
                val dto = index[tmdbItem.key]?.let { owned[it] }
                if (dto != null) {
                    MediaCard.Owned(
                        BaseItem(dto, useSeriesForPrimary = true, inLibraryBadge = true, seenOnImdb = tmdbItem.key in seen),
                        tmdbItem,
                    )
                } else {
                    MediaCard.Remote(tmdbItem, seen = tmdbItem.key in seen)
                }
            }
        }
    }

private val WHITESPACE = Regex("""\s+""")

/** Shorter words lose no "s": "bus", "gas" */
private const val PLURAL_MIN_LENGTH = 4

/**
 * Looser forms of a search that found nothing, to try in order: every word without its plural "s" ("games of thrones" →
 * "game of throne", TMDB matches the start of words), then the longest word alone ("thrones")
 */
fun searchVariants(query: String): List<String> {
    val words =
        query
            .trim()
            .lowercase()
            .split(WHITESPACE)
            .filter { it.isNotEmpty() }
    if (words.isEmpty()) return emptyList()
    val singular =
        words.joinToString(" ") { word ->
            if (word.length >= PLURAL_MIN_LENGTH && word.endsWith('s') && !word.endsWith("ss")) word.dropLast(1) else word
        }
    val longest = words.maxBy { it.length }.takeIf { words.size > 1 && it.length >= PLURAL_MIN_LENGTH }
    return listOfNotNull(singular, longest).distinct().filter { it != words.joinToString(" ") }
}

private val SAGA_SUFFIX =
    Regex(
        """(\s*:.*$)|(\s+[–-]\s+.*$)|(\s+(part|partie|chapter|chapitre|vol\.?|volume)\s+\S+$)|(\s+(\d+|[ivx]+)$)""",
        RegexOption.IGNORE_CASE,
    )

/**
 * What a title has in common with the other films of its saga: "Gabriel's Inferno: Part II" → "gabriel's inferno"
 */
internal fun sagaKey(title: String): String {
    var key = title.trim()
    while (true) {
        val shorter = key.replace(SAGA_SUFFIX, "").trim()
        if (shorter == key || shorter.isEmpty()) return key.lowercase()
        key = shorter
    }
}

/** A genre page's row; [hasMore] when "See more" would show other titles */
data class LongRowCards(
    val cards: List<MediaCard>,
    val hasMore: Boolean,
)

private const val TRENDING_SIZE = 40

/** Pages of each of the two lists a style is chosen from */
private const val SHELF_PAGES = 3
private const val MAIN_GENRES = 2

/** Titles not out yet leave the row: a third page makes up for them */
private const val TRENDING_PAGES = 3

/** One genre is a small part of the trending list */
private const val GENRE_TRENDING_PAGES = 5
private const val LONG_ROW_PAGES = 4
private const val TOP_TEN_PARALLEL_SEARCHES = 4
private const val GENRE_MIN_VOTES = 200
private const val GENRE_MIN_RATING = 5.0

/** A row that only repeats the rows above it, but for a few titles, is not shown */
internal const val MIN_DISTINCT_TITLES = 8

/**
 * Titles the user has seen (rated on IMDb), never waiting on the network
 */
fun interface SeenTitles {
    suspend fun keys(): Set<TmdbKey>

    /** The ratings themselves, for what they say about the user's taste */
    suspend fun ratings(): List<SavedRating> = emptyList()
}

internal fun <T> interleave(
    first: List<T>,
    second: List<T>,
): List<T> =
    buildList {
        val max = maxOf(first.size, second.size)
        for (i in 0 until max) {
            first.getOrNull(i)?.let(::add)
            second.getOrNull(i)?.let(::add)
        }
    }
