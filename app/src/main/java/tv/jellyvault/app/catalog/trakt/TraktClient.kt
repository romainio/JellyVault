package tv.jellyvault.app.catalog.trakt

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import tv.jellyvault.app.BuildConfig
import tv.jellyvault.app.catalog.external.ExternalRef
import tv.jellyvault.app.catalog.external.KeyCheck
import tv.jellyvault.app.catalog.external.TraktKeyStore
import tv.jellyvault.app.catalog.external.checkKey
import tv.jellyvault.app.catalog.external.getExternal
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.services.hilt.StandardOkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The public Trakt lists JellyVault shows as rows
 */
@Serializable
enum class TraktListKind(
    val path: String,
) {
    /** Most watched in the last 24 hours */
    TRENDING("trending"),

    /** On the most watchlists, not released yet */
    ANTICIPATED("anticipated"),

    /** Best liked over time (rating and number of ratings) */
    POPULAR("popular"),
}

@Serializable
internal data class TraktIds(
    val tmdb: Int? = null,
)

/**
 * One entry of a Trakt list. Trending and anticipated wrap the title (`{"watchers": 21, "movie": {...}}`), popular
 * returns the title itself: both shapes are read by the same class.
 */
@Serializable
internal data class TraktEntry(
    val movie: TraktTitle? = null,
    val show: TraktTitle? = null,
    val title: String? = null,
    val year: Int? = null,
    val ids: TraktIds? = null,
    @SerialName("list_count") val listCount: Int? = null,
) {
    val content: TraktTitle? get() = movie ?: show ?: ids?.let { TraktTitle(title, year, it) }
}

@Serializable
internal data class TraktTitle(
    val title: String? = null,
    val year: Int? = null,
    val ids: TraktIds? = null,
)

/**
 * The titles of a Trakt list body, as TMDB ids; titles Trakt has not matched to TMDB are skipped
 */
internal fun List<TraktEntry>.toRefs(mediaType: TmdbMediaType): List<ExternalRef> =
    mapNotNull { entry ->
        val content = entry.content ?: return@mapNotNull null
        val id = content.ids?.tmdb?.takeIf { it > 0 } ?: return@mapNotNull null
        ExternalRef(mediaType, id, content.year)
    }.distinctBy { it.tmdbId }

/**
 * Trakt public lists with the user's Client ID (no Trakt account, no OAuth). Nothing about the user is sent: the
 * Client ID identifies the app the user created on trakt.tv, the requests only ask for public lists.
 */
@Singleton
class TraktClient
    @Inject
    constructor(
        @StandardOkHttpClient okHttpClient: OkHttpClient,
        private val keys: TraktKeyStore,
    ) {
        private val client = okHttpClient.newBuilder().callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS).build()

        internal var baseUrl: HttpUrl = BASE_URL.toHttpUrl()

        val isConfigured: Boolean get() = keys.isSet

        /**
         * The first [limit] titles of a list ([TraktListKind.TRENDING]: `GET /movies/trending?limit=40`)
         */
        suspend fun list(
            kind: TraktListKind,
            mediaType: TmdbMediaType,
            limit: Int = DEFAULT_LIMIT,
        ): List<ExternalRef> {
            val key = keys.key()
            if (key.isBlank()) return emptyList()
            return fetch(key, kind, mediaType, limit).orEmpty().toRefs(mediaType)
        }

        /** One title of the trending movies: the cheapest call that needs a valid Client ID */
        suspend fun check(key: String): KeyCheck = checkKey { fetch(key.trim(), TraktListKind.TRENDING, TmdbMediaType.MOVIE, 1) }

        private suspend fun fetch(
            key: String,
            kind: TraktListKind,
            mediaType: TmdbMediaType,
            limit: Int,
        ): List<TraktEntry>? {
            val url =
                baseUrl
                    .newBuilder()
                    .addPathSegment(if (mediaType == TmdbMediaType.MOVIE) "movies" else "shows")
                    .addPathSegment(kind.path)
                    .addQueryParameter("page", "1")
                    .addQueryParameter("limit", limit.toString())
                    .build()
            val request =
                Request
                    .Builder()
                    .url(url)
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "JellyVault/${BuildConfig.VERSION_NAME}")
                    .header("trakt-api-version", "2")
                    .header("trakt-api-key", key)
                    .build()
            return client.getExternal(SERVICE, request, ListSerializer(TraktEntry.serializer()))
        }

        companion object {
            const val SERVICE = "Trakt"
            const val BASE_URL = "https://api.trakt.tv/"
            const val DEFAULT_LIMIT = 40
            const val TIMEOUT_SECONDS = 10L
        }
    }
