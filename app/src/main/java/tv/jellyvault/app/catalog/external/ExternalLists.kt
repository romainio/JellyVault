package tv.jellyvault.app.catalog.external

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import timber.log.Timber
import tv.jellyvault.app.catalog.CatalogFilter
import tv.jellyvault.app.catalog.mdblist.MdbListClient
import tv.jellyvault.app.catalog.mdblist.MdbListRow
import tv.jellyvault.app.catalog.tmdb.TmdbClient
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbLanguage
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.catalog.trakt.TraktClient
import tv.jellyvault.app.catalog.trakt.TraktListKind
import tv.jellyvault.app.util.JvDispatchers
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lists from outside TMDB (Trakt, MDBList), already matched to TMDB titles. Each source is off, and its lists empty,
 * until the user enters its key.
 */
interface ExternalSources {
    val traktEnabled: Boolean
    val mdbListEnabled: Boolean

    /** Raw titles of a Trakt list, before the catalog settings and the mainstream filter */
    suspend fun traktTitles(
        kind: TraktListKind,
        mediaType: TmdbMediaType,
    ): List<TmdbItem>

    /** Trakt's trending list much further down, to have enough titles left in one genre */
    suspend fun traktTrendingDeep(mediaType: TmdbMediaType): List<TmdbItem> = traktTitles(TraktListKind.TRENDING, mediaType)

    suspend fun mdbListTitles(list: MdbListRow): List<TmdbItem>

    companion object {
        /** No outside source: for tests and builds without them */
        val NONE: ExternalSources =
            object : ExternalSources {
                override val traktEnabled = false
                override val mdbListEnabled = false

                override suspend fun traktTitles(
                    kind: TraktListKind,
                    mediaType: TmdbMediaType,
                ) = emptyList<TmdbItem>()

                override suspend fun mdbListTitles(list: MdbListRow) = emptyList<TmdbItem>()
            }
    }
}

@Serializable
internal data class CachedList(
    val fetchedAt: Long,
    val items: List<TmdbItem>,
)

/**
 * One small JSON file per list, like the weekly top 10: rows show at once on the next launch, without a request
 */
internal class ResolvedListCache(
    private val dir: File,
) {
    fun read(name: String): CachedList? =
        runCatching { externalJson.decodeFromString(CachedList.serializer(), File(dir, "$name.json").readText()) }.getOrNull()

    fun write(
        name: String,
        list: CachedList,
    ) {
        try {
            dir.mkdirs()
            val tmp = File(dir, "$name.json.tmp")
            tmp.writeText(externalJson.encodeToString(CachedList.serializer(), list))
            tmp.renameTo(File(dir, "$name.json"))
        } catch (e: Exception) {
            Timber.w(e, "Could not save the %s list", name)
        }
    }
}

/**
 * Fetches an outside list, matches each title to TMDB and keeps the result on disk for a while. A source that fails or
 * says "too many requests" is not asked again for a while; the last list stays shown meanwhile, or none.
 */
internal class ExternalListLoader(
    private val cache: ResolvedListCache,
    private val resolve: suspend (ExternalRef) -> TmdbItem?,
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** Per service: after a 429, nothing is asked before this time */
    private val blockedUntil = ConcurrentHashMap<String, Long>()

    /** Per list: after a failure, the list is not asked again before this time */
    private val retryAt = ConcurrentHashMap<String, Long>()

    /** One download per list at a time, even when the home and the Films tab ask together */
    private val locks = ConcurrentHashMap<String, Mutex>()

    suspend fun titles(
        service: String,
        name: String,
        ttlMs: Long,
        minYear: Int,
        maxTitles: Int = MAX_RESOLVED,
        fetch: suspend () -> List<ExternalRef>,
    ): List<TmdbItem> =
        locks.getOrPut(name) { Mutex() }.withLock {
            val cached = withContext(JvDispatchers.IO) { cache.read(name) }
            val time = now()
            if (cached != null && time - cached.fetchedAt < ttlMs) return@withLock cached.items
            if (time < (blockedUntil[service] ?: 0L) || time < (retryAt[name] ?: 0L)) return@withLock cached?.items.orEmpty()
            try {
                val refs = fetch().filter { minYear <= 0 || (it.year ?: Int.MAX_VALUE) >= minYear }.take(maxTitles)
                val items = resolveAll(refs)
                if (refs.isNotEmpty() && items.isEmpty()) {
                    // Nothing matched on TMDB: TMDB is down or not configured, not an empty list worth keeping
                    retryAt[name] = time + RETRY_AFTER_FAILURE_MS
                    return@withLock cached?.items.orEmpty()
                }
                withContext(JvDispatchers.IO) { cache.write(name, CachedList(time, items)) }
                items
            } catch (e: CancellationException) {
                throw e
            } catch (e: ExternalApiException) {
                if (e.rateLimited) {
                    blockedUntil[service] = time + TimeUnit.SECONDS.toMillis(e.retryAfterSeconds ?: DEFAULT_BLOCK_SECONDS)
                } else {
                    retryAt[name] = time + RETRY_AFTER_FAILURE_MS
                }
                Timber.w("%s list %s unavailable: %s", service, name, e.message)
                cached?.items.orEmpty()
            }
        }

    private suspend fun resolveAll(refs: List<ExternalRef>): List<TmdbItem> {
        val semaphore = Semaphore(PARALLEL_LOOKUPS)
        return coroutineScope {
            refs
                .map { ref ->
                    async {
                        semaphore.withPermit {
                            try {
                                resolve(ref)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Timber.w("No TMDB title for %s %s: %s", ref.mediaType, ref.tmdbId, e.message)
                                null
                            }
                        }
                    }
                }.awaitAll()
                .filterNotNull()
        }
    }

    companion object {
        /** A row shows 40 cards: a few more cover the titles TMDB cannot display */
        const val MAX_RESOLVED = 48
        const val PARALLEL_LOOKUPS = 6
        val RETRY_AFTER_FAILURE_MS = TimeUnit.MINUTES.toMillis(15)
        const val DEFAULT_BLOCK_SECONDS = 600L
    }
}

/**
 * Trakt and MDBList lists as TMDB titles, cached on disk: Trakt lists for 6 hours (trending moves daily), MDBList lists
 * for a day (the IMDb charts move slowly and the MDBList quota is small)
 */
@Singleton
class ExternalLists
    @Inject
    constructor(
        private val trakt: TraktClient,
        private val mdbList: MdbListClient,
        private val tmdb: TmdbClient,
        @ApplicationContext context: Context,
    ) : ExternalSources {
        private val loader =
            ExternalListLoader(ResolvedListCache(File(context.filesDir, CACHE_DIR)), { ref -> tmdb.item(ref.mediaType, ref.tmdbId) })

        override val traktEnabled: Boolean get() = trakt.isConfigured
        override val mdbListEnabled: Boolean get() = mdbList.isConfigured

        override suspend fun traktTitles(
            kind: TraktListKind,
            mediaType: TmdbMediaType,
        ): List<TmdbItem> {
            if (!traktEnabled || !tmdb.isConfigured) return emptyList()
            val minYear = CatalogFilter.current.minYear
            return loader.titles(TraktClient.SERVICE, cacheName("trakt_${kind.path}_${mediaType.path}", minYear), TRAKT_TTL_MS, minYear) {
                trakt.list(kind, mediaType)
            }
        }

        override suspend fun traktTrendingDeep(mediaType: TmdbMediaType): List<TmdbItem> {
            if (!traktEnabled || !tmdb.isConfigured) return emptyList()
            val minYear = CatalogFilter.current.minYear
            val name = cacheName("trakt_trending_deep_${mediaType.path}", minYear)
            return loader.titles(TraktClient.SERVICE, name, TRAKT_TTL_MS, minYear, maxTitles = DEEP_LIMIT) {
                trakt.list(TraktListKind.TRENDING, mediaType, limit = DEEP_LIMIT)
            }
        }

        override suspend fun mdbListTitles(list: MdbListRow): List<TmdbItem> {
            if (!mdbListEnabled || !tmdb.isConfigured) return emptyList()
            val minYear = CatalogFilter.current.minYear
            return loader.titles(MdbListClient.SERVICE, cacheName("mdblist_${list.listId}", minYear), MDBLIST_TTL_MS, minYear) {
                mdbList.listItems(list)
            }
        }

        /** Titles and overviews are in the interface language, and the oldest titles are skipped before matching */
        private fun cacheName(
            list: String,
            minYear: Int,
        ) = "${list}_${TmdbLanguage.current().tag}_y$minYear"

        companion object {
            const val CACHE_DIR = "external_lists"
            const val DEEP_LIMIT = 100
            val TRAKT_TTL_MS = TimeUnit.HOURS.toMillis(6)
            val MDBLIST_TTL_MS = TimeUnit.HOURS.toMillis(24)
        }
    }
