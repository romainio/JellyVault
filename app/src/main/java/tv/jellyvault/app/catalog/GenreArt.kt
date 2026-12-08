package tv.jellyvault.app.catalog

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import timber.log.Timber
import tv.jellyvault.app.catalog.library.TmdbKey
import tv.jellyvault.app.catalog.tmdb.TmdbClient
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.catalog.tmdb.mainstream
import javax.inject.Inject
import javax.inject.Singleton

/** A genre tile: the same genre has different titles for movies and for series */
data class GenreArtKey(
    val genre: CatalogGenre,
    val mediaType: TmdbMediaType,
)

/**
 * The picture behind each genre tile: the backdrop of a popular title of that genre, fetched once per app session.
 * The request is the first page of the genre page's own grid, so opening the genre afterwards is answered from the TMDB
 * cache. The pictures themselves go through Coil, which keeps them on disk.
 */
@Singleton
class GenreArt internal constructor(
    private val fetch: suspend (GenreArtKey) -> List<TmdbItem>,
    private val now: () -> Long,
) {
    @Inject
    constructor(tmdb: TmdbClient) : this(
        fetch = { key ->
            gridQuery(BrowseTarget.Genre(key.genre, key.mediaType))
                ?.let { query -> tmdb.discover(query).items.let { if (query.mainstreamOnly) it.mainstream() else it } }
                .orEmpty()
        },
        now = System::currentTimeMillis,
    )

    private val _pictures = MutableStateFlow<Map<GenreArtKey, String>>(emptyMap())

    /** Picture URL of each tile loaded so far; a tile missing here stays plain glass */
    val pictures: StateFlow<Map<GenreArtKey, String>> = _pictures.asStateFlow()

    private val lock = Any()

    /** Tiles being loaded or already done, so scrolling back and forth never asks TMDB twice */
    private val requested = mutableSetOf<GenreArtKey>()

    /** When each tile last failed (offline, no TMDB token): tried again only after [RETRY_AFTER_MS] */
    private val failedAt = mutableMapOf<GenreArtKey, Long>()

    /** Titles already shown on a tile: Action and Superheroes would otherwise often show the same film */
    private val taken = mutableSetOf<TmdbKey>()

    /** A screen of tiles asks at once: a few requests at a time leaves the network to the rows above */
    private val semaphore = Semaphore(PARALLEL_REQUESTS)

    /**
     * Find the picture of [key] unless it is known or on its way. Failures are only logged: the tile stays glass.
     */
    suspend fun load(key: GenreArtKey) {
        synchronized(lock) {
            val failed = failedAt[key]
            if (failed != null && now() - failed < RETRY_AFTER_MS) return
            if (!requested.add(key)) return
        }
        try {
            val items = semaphore.withPermit { fetch(key) }
            val url =
                synchronized(lock) {
                    failedAt.remove(key)
                    pickGenreArt(items, taken)?.also { taken.add(it.key) }?.let(::genreArtUrl)
                }
            if (url != null) _pictures.update { it + (key to url) }
        } catch (e: CancellationException) {
            // The screen went away before the answer: the next one asks again
            synchronized(lock) { requested.remove(key) }
            throw e
        } catch (e: Exception) {
            Timber.w(e, "No picture for genre %s", key)
            synchronized(lock) {
                requested.remove(key)
                failedAt[key] = now()
            }
        }
    }

    companion object {
        const val PARALLEL_REQUESTS = 3
        const val RETRY_AFTER_MS = 5 * 60 * 1000L
    }
}

/**
 * The title whose backdrop stands for a genre: the most popular one with a backdrop that no other tile shows yet, or the
 * most popular one with a backdrop if they are all taken
 */
internal fun pickGenreArt(
    items: List<TmdbItem>,
    taken: Set<TmdbKey>,
): TmdbItem? {
    val withBackdrop = items.filter { !it.backdropPath.isNullOrBlank() }
    return withBackdrop.firstOrNull { it.key !in taken } ?: withBackdrop.firstOrNull()
}

/** A tile is about 200 × 112 dp (400 px wide on a 1080p TV): w500 stays sharp once scaled up on focus */
internal fun genreArtUrl(item: TmdbItem): String = "${TmdbItem.IMAGE_BASE_URL}/w500${item.backdropPath}"
