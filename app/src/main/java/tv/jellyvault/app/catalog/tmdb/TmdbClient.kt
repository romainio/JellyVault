package tv.jellyvault.app.catalog.tmdb

import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import tv.jellyvault.app.catalog.CatalogFilter
import tv.jellyvault.app.catalog.withinCatalogFilter
import tv.jellyvault.app.services.hilt.StandardOkHttpClient
import tv.jellyvault.app.util.JvDispatchers
import java.io.ByteArrayInputStream
import java.io.IOException
import java.time.LocalDate
import java.util.Collections
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Minimal TMDB v3 client for trending and discover lists
 *
 * Lists (and the light per-title answers the recommendations use) are also kept in [diskCache] for [CACHE_TTL_MS]: a
 * restart reads them from there instead of asking TMDB again, and without network an answer up to [STALE_MAX_MS] old
 * still fills its row.
 */
@Singleton
class TmdbClient
    internal constructor(
        okHttpClient: OkHttpClient,
        private val diskCache: TmdbDiskCache,
        private val credential: TmdbCredential,
    ) {
        @Inject
        constructor(
            @StandardOkHttpClient okHttpClient: OkHttpClient,
            diskCache: AppTmdbDiskCache,
            credential: TmdbCredential,
        ) : this(okHttpClient, diskCache as TmdbDiskCache, credential)

        /** Without a disk cache (tests) */
        constructor(
            okHttpClient: OkHttpClient,
            credential: TmdbCredential,
        ) : this(okHttpClient, TmdbDiskCache.NONE, credential)

        private val client =
            okHttpClient
                .newBuilder()
                .callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .build()

        private val json = Json { ignoreUnknownKeys = true }

        private val cache = lruCache<Pair<Long, TmdbResultPage>>(MAX_CACHED_RESPONSES)

        private val detailsCache = lruCache<Pair<Long, TmdbDetails>>(MAX_CACHED_DETAILS)

        private val brandCache = lruCache<Pair<Long, Any>>(MAX_CACHED_DETAILS)

        internal var now: () -> Long = System::currentTimeMillis

        /** Read at each request: the interface language can change while the app runs */
        internal var language: () -> TmdbLanguage = TmdbLanguage::current

        /** The user's limits on suggestions, read at each request: applied after the cache, which keeps raw pages */
        internal var filter: () -> CatalogFilter = { CatalogFilter.current }

        val isConfigured: Boolean get() = TmdbAuth.of(credential.current()) != null

        suspend fun trending(
            mediaType: TmdbMediaType,
            page: Int = 1,
        ): List<TmdbItem> =
            getList("trending/${mediaType.path}/week", mapOf("page" to page.toString()), mediaType).withinCatalogFilter(filter())

        suspend fun discover(
            mediaType: TmdbMediaType,
            genreId: Int,
        ): List<TmdbItem> = discoverPage(mediaType, genreId, 1).items

        /**
         * Popular, well-rated titles of a genre, one TMDB page (20 titles)
         */
        suspend fun discoverPage(
            mediaType: TmdbMediaType,
            genreId: Int,
            page: Int,
        ): TmdbResultPage =
            discover(TmdbDiscoverQuery(mediaType, genreId = genreId, minVotes = MIN_VOTE_COUNT, minRating = MIN_VOTE_AVERAGE), page)

        /**
         * One page of a discover [query] (20 titles)
         */
        suspend fun discover(
            query: TmdbDiscoverQuery,
            page: Int = 1,
        ): TmdbResultPage {
            val filtered = filter().apply(query) ?: return TmdbResultPage(emptyList(), page, 0)
            return getPage("discover/${query.mediaType.path}", filtered.params(page), query.mediaType)
        }

        /**
         * A TMDB list (popular, top rated, now playing for movies, on the air for series)
         */
        suspend fun list(
            type: TmdbListType,
            mediaType: TmdbMediaType,
            page: Int = 1,
        ): TmdbResultPage {
            val path =
                when (type) {
                    TmdbListType.POPULAR -> {
                        "${mediaType.path}/popular"
                    }

                    TmdbListType.TOP_RATED -> {
                        "${mediaType.path}/top_rated"
                    }

                    TmdbListType.NOW_PLAYING -> {
                        require(mediaType == TmdbMediaType.MOVIE) { "now_playing is only for movies" }
                        "movie/now_playing"
                    }

                    TmdbListType.ON_THE_AIR -> {
                        require(mediaType == TmdbMediaType.TV) { "on_the_air is only for series" }
                        "tv/on_the_air"
                    }
                }
            return getPage(
                path,
                mapOf("page" to page.toString()),
                mediaType,
            ).let { it.copy(items = it.items.withinCatalogFilter(filter())) }
        }

        /**
         * Movies and series matching [query] (people are dropped)
         */
        suspend fun search(
            query: String,
            page: Int = 1,
        ): TmdbResultPage =
            getPage(
                "search/multi",
                mapOf("query" to query, "include_adult" to "false", "page" to page.toString()),
                TmdbMediaType.MOVIE,
            )

        /**
         * What TMDB recommends after a title, best first (20 titles a page)
         */
        suspend fun recommendations(
            mediaType: TmdbMediaType,
            tmdbId: Int,
            page: Int = 1,
        ): List<TmdbItem> =
            getList(
                "${mediaType.path}/$tmdbId/recommendations",
                // Page 1 keeps its historical URL, so the cache entry is the one the title page and "Pour toi" already share
                if (page == 1) emptyMap() else mapOf("page" to page.toString()),
                mediaType,
            ).withinCatalogFilter(filter())

        /**
         * What a "because you watched" row needs to know about its title, in one light request: its genres, keywords,
         * saga and directors (creators for a series). No images, videos or cast.
         */
        suspend fun seedProfile(
            mediaType: TmdbMediaType,
            tmdbId: Int,
        ): TmdbSeedProfile {
            // A series names its creators in the title itself; a movie's director is only in its credits
            val append = if (mediaType == TmdbMediaType.MOVIE) "keywords,credits" else "keywords"
            return cached("${mediaType.path}/$tmdbId", mapOf("append_to_response" to append)) { url, path ->
                getJsonKept<TmdbRawSeedProfile>(url, path).toProfile(mediaType)
            }
        }

        suspend fun details(
            mediaType: TmdbMediaType,
            tmdbId: Int,
        ): TmdbDetails {
            val append =
                "videos,credits,recommendations,similar,images,external_ids," +
                    if (mediaType == TmdbMediaType.MOVIE) "release_dates" else "content_ratings"
            val path = "${mediaType.path}/$tmdbId"
            val lang = language()
            val url =
                buildUrl(
                    path,
                    mapOf(
                        "append_to_response" to append,
                        "include_video_language" to lang.mediaLanguages.joinToString(","),
                        "include_image_language" to (lang.mediaLanguages + "null").joinToString(","),
                    ),
                    lang,
                )
            val key = url.toString()
            detailsCache[key]?.let { (time, details) ->
                if (now() - time < CACHE_TTL_MS) return details.withinFilter()
            }
            val raw =
                getJson<TmdbRawDetails>(url, path).let {
                    // Many titles have no French summary on TMDB: the English one beats an empty header. One light
                    // request, only for those titles and only on a title page (lists never ask for it per card)
                    if (it.overview.isNullOrBlank() && lang.code != ENGLISH.code) it.copy(overview = englishOverview(path)) else it
                }
            val details = raw.toDetails(mediaType, lang) ?: throw TmdbException("TMDB title $path has no title or poster")
            detailsCache[key] = now() to details
            return details.withinFilter()
        }

        /** The English summary of the title at [path] ("movie/27205"), null when TMDB has none or fails */
        private suspend fun englishOverview(path: String): String? =
            try {
                cached(path, language = ENGLISH) { url, p ->
                    Optional(getJsonKept<TmdbRawTitle>(url, p).overview?.takeIf { it.isNotBlank() })
                }.value
            } catch (e: TmdbException) {
                Timber.w(e, "No English overview for %s", path)
                null
            }

        private fun TmdbDetails.withinFilter(): TmdbDetails {
            val filter = filter()
            return copy(
                recommendations = recommendations.withinCatalogFilter(filter),
                similarTitles = similarTitles.withinCatalogFilter(filter),
            )
        }

        /**
         * The movies [personId] directed, most popular first (TMDB's crew filter of discover also matches producers and writers)
         */
        suspend fun directedMovies(personId: Int): List<TmdbItem> =
            cached("person/$personId/movie_credits") { url, path ->
                getJsonKept<TmdbRawPersonCredits>(url, path)
                    .crew
                    .filter { it.job == "Director" }
                    .mapNotNull { it.toItem(TmdbMediaType.MOVIE) }
                    .distinctBy { it.tmdbId }
                    .sortedByDescending { it.popularity }
            }.withinCatalogFilter(filter())

        /**
         * The first director of a movie, from its credits only (much lighter than the whole title page)
         */
        suspend fun movieDirector(movieId: Int): TmdbNamed? =
            cached("movie/$movieId/credits") { url, path ->
                Optional(
                    getJson<TmdbRawCredits>(url, path)
                        .crew
                        .firstOrNull { it.job == "Director" && it.id > 0 }
                        ?.let { TmdbNamed(it.id, it.name) },
                )
            }.value

        /**
         * One title by id, as a list card (no credits, videos or images): for the titles of outside lists (Trakt, MDBList),
         * which only give TMDB ids. Null when TMDB cannot display it (no poster).
         */
        suspend fun item(
            mediaType: TmdbMediaType,
            tmdbId: Int,
        ): TmdbItem? =
            cached("${mediaType.path}/$tmdbId") { url, path ->
                Optional(getJsonKept<TmdbRawTitle>(url, path).toItem(mediaType))
            }.value

        /**
         * When a movie first came out for the home (digital, disc or TV), in any country; null when TMDB knows no such date
         */
        suspend fun homeRelease(movieId: Int): LocalDate? =
            cached("movie/$movieId/release_dates") { url, path ->
                Optional(getJsonKept<TmdbRawReleaseDates>(url, path).firstHomeRelease())
            }.value

        /** [cached] keeps non-null values */
        private data class Optional<T>(
            val value: T?,
        )

        suspend fun collection(id: Int): TmdbCollection =
            cached("collection/$id") { url, path -> getJsonKept<TmdbRawCollection>(url, path).toCollection() }

        suspend fun company(id: Int): TmdbBrand = cached("company/$id") { url, path -> getJson<TmdbRawBrand>(url, path).toBrand() }

        suspend fun network(id: Int): TmdbBrand = cached("network/$id") { url, path -> getJson<TmdbRawBrand>(url, path).toBrand() }

        @Suppress("UNCHECKED_CAST")
        private suspend fun <T : Any> cached(
            path: String,
            params: Map<String, String> = emptyMap(),
            language: TmdbLanguage = language(),
            fetch: suspend (HttpUrl, String) -> T,
        ): T {
            val url = buildUrl(path, params, language)
            val key = url.toString()
            brandCache[key]?.let { (time, value) ->
                if (now() - time < CACHE_TTL_MS) return value as T
            }
            val value = fetch(url, path)
            brandCache[key] = now() to value
            return value
        }

        private suspend fun getList(
            path: String,
            params: Map<String, String>,
            requestedType: TmdbMediaType,
        ): List<TmdbItem> = getPage(path, params, requestedType).items

        private suspend fun getPage(
            path: String,
            params: Map<String, String>,
            requestedType: TmdbMediaType,
        ): TmdbResultPage {
            val url = buildUrl(path, params)
            val key = url.toString()
            cache[key]?.let { (time, page) ->
                if (now() - time < CACHE_TTL_MS) return page
            }
            val (time, raw) = getJsonKeptAt<TmdbPage>(url, path)
            val page = TmdbResultPage(raw.results.mapNotNull { it.toItem(requestedType) }, raw.page, raw.totalPages)
            // Dated from when TMDB answered (maybe a previous run): the memory copy expires with the disk one
            cache[key] = time to page
            return page
        }

        private suspend inline fun <reified T> getJsonKept(
            url: HttpUrl,
            path: String,
        ): T = getJsonKeptAt<T>(url, path).second

        /**
         * [getJson] through [diskCache]: a fresh copy on disk is read instead of the network; a failed request falls back
         * on a copy up to [STALE_MAX_MS] old. Returns when TMDB gave that answer
         */
        private suspend inline fun <reified T> getJsonKeptAt(
            url: HttpUrl,
            path: String,
        ): Pair<Long, T> {
            val key = url.toString()
            val stored = withContext(JvDispatchers.IO) { diskCache.read(key) }
            if (stored != null && now() - stored.first in 0 until CACHE_TTL_MS) {
                decodeOrNull<T>(stored.second)?.let { return stored.first to it }
            }
            try {
                val body = getBytes(url, path)
                val value =
                    try {
                        json.decodeFromStream<T>(ByteArrayInputStream(body))
                    } catch (e: SerializationException) {
                        throw TmdbException("Invalid TMDB response for $path", e)
                    } catch (e: IllegalArgumentException) {
                        throw TmdbException("Invalid TMDB response for $path", e)
                    }
                val at = now()
                withContext(JvDispatchers.IO) { diskCache.write(key, at, body) }
                return at to value
            } catch (e: TmdbException) {
                // TMDB unreachable (no network, timeout): an older answer beats an empty row
                if (e.cause is IOException && stored != null && now() - stored.first < STALE_MAX_MS) {
                    decodeOrNull<T>(stored.second)?.let { return stored.first to it }
                }
                throw e
            }
        }

        private inline fun <reified T> decodeOrNull(body: ByteArray): T? =
            try {
                json.decodeFromStream<T>(ByteArrayInputStream(body))
            } catch (e: Exception) {
                null
            }

        /** The raw body of a TMDB GET (small answers only: lists and light title answers) */
        private suspend fun getBytes(
            url: HttpUrl,
            path: String,
        ): ByteArray =
            withContext(JvDispatchers.IO) {
                try {
                    val request =
                        Request
                            .Builder()
                            .tmdbRequest(url, credential.current())
                            .header("Accept", "application/json")
                            .build()
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            throw TmdbException("TMDB HTTP ${response.code} for $path")
                        }
                        response.body.bytes()
                    }
                } catch (e: IOException) {
                    throw TmdbException("TMDB unreachable", e)
                } catch (e: IllegalArgumentException) {
                    // A credential OkHttp refuses in a header; its message quotes the key, so no cause
                    throw TmdbException("TMDB credential is invalid")
                }
            }

        private fun buildUrl(
            path: String,
            params: Map<String, String>,
            language: TmdbLanguage = language(),
        ): HttpUrl {
            if (!isConfigured) throw TmdbException("TMDB read token is not configured")
            return BASE_URL
                .toHttpUrl()
                .newBuilder()
                .addPathSegments(path)
                .addQueryParameter("language", language.tag)
                .addQueryParameter("region", REGION)
                .apply { params.toSortedMap().forEach { (k, v) -> addQueryParameter(k, v) } }
                .build()
        }

        private suspend inline fun <reified T> getJson(
            url: HttpUrl,
            path: String,
        ): T =
            withContext(JvDispatchers.IO) {
                try {
                    val request =
                        Request
                            .Builder()
                            .tmdbRequest(url, credential.current())
                            .header("Accept", "application/json")
                            .build()
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            throw TmdbException("TMDB HTTP ${response.code} for $path")
                        }
                        // Parsed as it streams in: no copy of a whole title page as one big string on a small heap
                        json.decodeFromStream<T>(response.body.byteStream())
                    }
                } catch (e: IOException) {
                    throw TmdbException("TMDB unreachable", e)
                } catch (e: SerializationException) {
                    throw TmdbException("Invalid TMDB response for $path", e)
                } catch (e: IllegalArgumentException) {
                    // Last, as SerializationException is one too: a credential OkHttp refuses in a header; its message quotes the key, so no cause
                    throw TmdbException("TMDB credential is invalid")
                }
            }

        companion object {
            /** Searches and genre pages add up: keep memory bounded on low-RAM TVs */
            const val MAX_CACHED_RESPONSES = 200
            const val MAX_CACHED_DETAILS = 100

            private fun <V> lruCache(maxEntries: Int): MutableMap<String, V> =
                Collections.synchronizedMap(
                    object : LinkedHashMap<String, V>(16, 0.75f, true) {
                        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, V>?): Boolean = size > maxEntries
                    },
                )

            const val BASE_URL = "https://api.themoviedb.org/3/"

            /** Fallback language of the summaries */
            private val ENGLISH = TmdbLanguage("en", "en-US")
            const val REGION = "FR"
            const val MIN_VOTE_AVERAGE = 5.0
            const val MIN_VOTE_COUNT = 200
            const val TIMEOUT_SECONDS = 10L
            const val CACHE_TTL_MS = 6 * 60 * 60 * 1000L

            /** Without network, a list up to a week old still fills its row */
            const val STALE_MAX_MS = 7 * 24 * 60 * 60 * 1000L
        }
    }
