package tv.jellyvault.app.catalog.mdblist

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import timber.log.Timber
import tv.jellyvault.app.catalog.external.ExternalApiException
import tv.jellyvault.app.catalog.external.externalJson
import tv.jellyvault.app.catalog.library.TmdbKey
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Ratings from other sites already on the device, never waiting on the network: for code that ranks many titles at
 * once (a recommendation filter) and must not spend the MDBList quota on each of them.
 */
fun interface ExternalRatings {
    fun cached(key: TmdbKey): TitleRatings?
}

@Serializable
internal data class CachedRatings(
    val fetchedAt: Long,
    /** Empty when MDBList had nothing for the title: not asked again before the cache expires either */
    val ratings: TitleRatings,
)

/**
 * The ratings of the titles opened lately, in one small JSON file, oldest dropped past [maxEntries]
 */
internal class RatingsCache(
    private val file: File,
    private val maxEntries: Int = MAX_ENTRIES,
) {
    private val serializer = MapSerializer(String.serializer(), CachedRatings.serializer())
    private var entries: LinkedHashMap<String, CachedRatings>? = null

    private fun TmdbKey.id() = "${mediaType.path}:$tmdbId"

    @Synchronized
    private fun load(): LinkedHashMap<String, CachedRatings> =
        entries ?: LinkedHashMap(
            runCatching { externalJson.decodeFromString(serializer, file.readText()) }.getOrDefault(emptyMap()),
        ).also { entries = it }

    @Synchronized
    operator fun get(key: TmdbKey): CachedRatings? = load()[key.id()]

    @Synchronized
    fun put(
        key: TmdbKey,
        value: CachedRatings,
    ) {
        val map = load()
        map.remove(key.id())
        map[key.id()] = value
        while (map.size > maxEntries) map.remove(map.keys.first())
        try {
            file.parentFile?.mkdirs()
            val tmp = File(file.path + ".tmp")
            tmp.writeText(externalJson.encodeToString(serializer, map))
            tmp.renameTo(file)
        } catch (e: Exception) {
            Timber.w(e, "Could not save the ratings cache")
        }
    }

    companion object {
        const val MAX_ENTRIES = 1500
    }
}

/**
 * IMDb, Rotten Tomatoes, Metacritic and Letterboxd ratings of the title page being opened, from MDBList. One request per
 * title per week at most (the free plan allows about 1000 a day), none when no MDBList key is set.
 */
class MdbListRatings internal constructor(
    private val enabled: () -> Boolean,
    private val fetch: suspend (TmdbKey, String?) -> TitleRatings?,
    private val cache: RatingsCache,
    private val now: () -> Long = System::currentTimeMillis,
) : ExternalRatings {
    constructor(client: MdbListClient, file: File) : this(
        enabled = { client.isConfigured },
        fetch = { key, imdbId ->
            // A negative id stands for a library title known only by its IMDb id
            (if (key.tmdbId > 0) client.ratings(key.mediaType, key.tmdbId) else null)
                ?: imdbId?.let { client.ratingsByImdb(key.mediaType, it) }
        },
        cache = RatingsCache(file),
    )

    @Volatile
    private var blockedUntil = 0L

    val isEnabled: Boolean get() = enabled()

    override fun cached(key: TmdbKey): TitleRatings? = cache[key]?.ratings?.takeUnless { it.isEmpty }

    /**
     * The ratings of [key] ([imdbId] when MDBList does not know the TMDB id), from the cache while it is less than a
     * week old; null without a key, when no site rates the title, or when MDBList cannot be reached and nothing is cached
     */
    suspend fun ratings(
        key: TmdbKey,
        imdbId: String? = null,
    ): TitleRatings? {
        if (!enabled()) return null
        val cached = cache[key]
        if (cached != null && now() - cached.fetchedAt < TTL_MS) return cached.ratings.takeUnless { it.isEmpty }
        if (now() < blockedUntil) return cached?.ratings?.takeUnless { it.isEmpty }
        return try {
            val fresh = fetch(key, imdbId) ?: TitleRatings()
            cache.put(key, CachedRatings(now(), fresh))
            fresh.takeUnless { it.isEmpty }
        } catch (e: CancellationException) {
            throw e
        } catch (e: ExternalApiException) {
            if (e.rateLimited) {
                // The daily quota is spent: ask again when MDBList says it resets, or in an hour when it does not say
                blockedUntil = now() + TimeUnit.SECONDS.toMillis(e.retryAfterSeconds ?: DEFAULT_BLOCK_SECONDS)
            }
            Timber.w("MDBList ratings unavailable: %s", e.message)
            cached?.ratings?.takeUnless { it.isEmpty }
        }
    }

    companion object {
        val TTL_MS = TimeUnit.DAYS.toMillis(7)
        const val DEFAULT_BLOCK_SECONDS = 3600L
    }
}
