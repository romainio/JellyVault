package tv.jellyvault.app.catalog.mdblist

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import tv.jellyvault.app.catalog.external.ExternalApiException
import tv.jellyvault.app.catalog.external.ExternalRef
import tv.jellyvault.app.catalog.external.KeyCheck
import tv.jellyvault.app.catalog.external.MdbListKeyStore
import tv.jellyvault.app.catalog.external.checkKey
import tv.jellyvault.app.catalog.external.getExternal
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.services.hilt.StandardOkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The public MDBList lists JellyVault can show as rows (maintained lists that mirror IMDb's charts)
 */
@Serializable
enum class MdbListRow(
    /** MDBList list id, more stable than the owner's name and slug */
    val listId: Int,
    val mediaType: TmdbMediaType,
) {
    /** "Top 250 Movies (iMDB)", mdblist.com/lists/snoak/imdb-top-250-movies */
    IMDB_TOP_MOVIES(101881, TmdbMediaType.MOVIE),

    /** "Top 250 Shows (iMDB)", mdblist.com/lists/snoak/imdb-top-250-shows */
    IMDB_TOP_SHOWS(101882, TmdbMediaType.TV),
}

/**
 * The ratings of a title from other sites, as MDBList gathers them. Each is null when the site has none.
 */
@Serializable
data class TitleRatings(
    /** Out of 10 */
    val imdb: Double? = null,
    val imdbVotes: Long? = null,
    /** Rotten Tomatoes critics, percent */
    val tomatoes: Int? = null,
    /** Out of 100 */
    val metacritic: Int? = null,
    /** Out of 5, like on Letterboxd */
    val letterboxd: Double? = null,
) {
    val isEmpty: Boolean get() = imdb == null && tomatoes == null && metacritic == null && letterboxd == null
}

@Serializable
internal data class MdbRating(
    val source: String = "",
    val value: Double? = null,
    val score: Double? = null,
    val votes: Long? = null,
)

/** `GET /tmdb/movie/{id}`: only the ratings are read (the `url` field is a number for some sources, a path for others) */
@Serializable
internal data class MdbMedia(
    val ratings: List<MdbRating> = emptyList(),
)

@Serializable
internal data class MdbIds(
    val tmdb: Int? = null,
)

@Serializable
internal data class MdbListItem(
    /** The TMDB id, also under ids.tmdb in newer answers */
    val id: Int? = null,
    val ids: MdbIds? = null,
    @SerialName("release_year") val releaseYear: Int? = null,
)

@Serializable
internal data class MdbListItems(
    val movies: List<MdbListItem> = emptyList(),
    val shows: List<MdbListItem> = emptyList(),
)

internal fun MdbMedia.toRatings(): TitleRatings {
    fun rating(source: String) = ratings.firstOrNull { it.source == source && (it.value != null || it.score != null) }
    val imdb = rating("imdb")
    val letterboxd = rating("letterboxd")
    return TitleRatings(
        imdb = imdb?.value?.takeIf { it > 0 },
        imdbVotes = imdb?.votes,
        tomatoes = rating("tomatoes")?.let { it.score ?: it.value }?.toInt(),
        metacritic = rating("metacritic")?.let { it.score ?: it.value }?.toInt()?.takeIf { it > 0 },
        // MDBList gives Letterboxd as a score out of 100: back to Letterboxd's own five stars
        letterboxd = letterboxd?.let { it.score?.div(20) ?: it.value?.div(2) }?.takeIf { it > 0 },
    )
}

internal fun MdbListItems.toRefs(mediaType: TmdbMediaType): List<ExternalRef> =
    (if (mediaType == TmdbMediaType.MOVIE) movies else shows)
        .mapNotNull { item ->
            val id = (item.ids?.tmdb ?: item.id)?.takeIf { it > 0 } ?: return@mapNotNull null
            ExternalRef(mediaType, id, item.releaseYear)
        }.distinctBy { it.tmdbId }

private val TmdbMediaType.mdbType: String get() = if (this == TmdbMediaType.MOVIE) "movie" else "show"

/**
 * MDBList with the user's API key: ratings of one title, items of a public list. The free plan allows about 1000
 * requests a day, so callers cache everything (see MdbListRatings and ExternalLists). Only TMDB/IMDb ids are sent.
 */
@Singleton
class MdbListClient
    @Inject
    constructor(
        @StandardOkHttpClient okHttpClient: OkHttpClient,
        private val keys: MdbListKeyStore,
    ) {
        private val client = okHttpClient.newBuilder().callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS).build()

        internal var baseUrl: HttpUrl = BASE_URL.toHttpUrl()

        val isConfigured: Boolean get() = keys.isSet

        /** `GET /tmdb/{movie|show}/{id}`; null when MDBList does not know the title */
        suspend fun ratings(
            mediaType: TmdbMediaType,
            tmdbId: Int,
        ): TitleRatings? = get(listOf("tmdb", mediaType.mdbType, tmdbId.toString()), MdbMedia.serializer())?.toRatings()

        /** `GET /imdb/{movie|show}/{tt…}`, for a library title without a TMDB id */
        suspend fun ratingsByImdb(
            mediaType: TmdbMediaType,
            imdbId: String,
        ): TitleRatings? = get(listOf("imdb", mediaType.mdbType, imdbId), MdbMedia.serializer())?.toRatings()

        /** `GET /lists/{id}/items?limit=…`, in the list's rank order */
        suspend fun listItems(
            list: MdbListRow,
            limit: Int = LIST_LIMIT,
        ): List<ExternalRef> =
            get(listOf("lists", list.listId.toString(), "items"), MdbListItems.serializer(), mapOf("limit" to limit.toString()))
                ?.toRefs(list.mediaType)
                .orEmpty()

        /** `GET /user`: the account's limits, a call that only needs a valid key */
        suspend fun check(key: String): KeyCheck =
            checkKey {
                val user = get(listOf("user"), JsonObject.serializer(), key = key.trim())
                // Some MDBList errors come back as 200 with an "error" field
                if (user == null || "error" in user) throw ExternalApiException(SERVICE, 403)
            }

        private suspend fun <T> get(
            segments: List<String>,
            strategy: DeserializationStrategy<T>,
            params: Map<String, String> = emptyMap(),
            key: String = keys.key(),
        ): T? {
            if (key.isBlank()) return null
            val url =
                baseUrl
                    .newBuilder()
                    .apply { segments.forEach { addPathSegment(it) } }
                    .apply { params.forEach { (k, v) -> addQueryParameter(k, v) } }
                    .addQueryParameter("apikey", key)
                    .build()
            val request =
                Request
                    .Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .build()
            return client.getExternal(SERVICE, request, strategy)
        }

        companion object {
            const val SERVICE = "MDBList"
            const val BASE_URL = "https://api.mdblist.com/"

            /** Enough for a 40-card row once the oldest titles are skipped by the catalog settings */
            const val LIST_LIMIT = 100
            const val TIMEOUT_SECONDS = 10L
        }
    }
