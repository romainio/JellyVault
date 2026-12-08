package tv.jellyvault.app.catalog.external

import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.util.JvDispatchers
import java.io.IOException

/**
 * A failed call to an optional source. The message names the service and the status only: MDBList takes its key in
 * the URL, so a URL must never end up in a log.
 */
class ExternalApiException(
    val service: String,
    /** HTTP status, null when the service could not be reached or answered something unreadable */
    val code: Int?,
    /** Seconds to wait after a 429, when the service said */
    val retryAfterSeconds: Long? = null,
    cause: Throwable? = null,
) : Exception("$service ${code?.let { "HTTP $it" } ?: "unreachable"}", cause) {
    val rateLimited: Boolean get() = code == 429
    val rejectedKey: Boolean get() = code == 401 || code == 403
}

/** What a quick call says about a key just entered */
enum class KeyCheck {
    OK,
    REJECTED,
    UNREACHABLE,
}

/**
 * A movie or series of an outside list, as its TMDB id; [year] lets the oldest titles be skipped before asking TMDB
 */
data class ExternalRef(
    val mediaType: TmdbMediaType,
    val tmdbId: Int,
    val year: Int? = null,
)

internal val externalJson = Json { ignoreUnknownKeys = true }

/**
 * Runs [request] and parses the JSON body with [strategy]; a 404 gives null (the title is not known there)
 */
internal suspend fun <T> OkHttpClient.getExternal(
    service: String,
    request: Request,
    strategy: DeserializationStrategy<T>,
): T? =
    withContext(JvDispatchers.IO) {
        try {
            newCall(request).execute().use { response ->
                if (response.code == 404) return@use null
                if (!response.isSuccessful) {
                    throw ExternalApiException(service, response.code, response.header("Retry-After")?.trim()?.toLongOrNull())
                }
                externalJson.decodeFromString(strategy, response.body.string())
            }
        } catch (e: IOException) {
            throw ExternalApiException(service, null, cause = e)
        } catch (e: SerializationException) {
            throw ExternalApiException(service, null, cause = e)
        } catch (e: IllegalArgumentException) {
            // A key OkHttp refuses in a header: its message quotes the key, so it is not kept as the cause
            throw ExternalApiException(service, 403)
        }
    }

/**
 * What a cheap call with [key] says: accepted, refused, or the service could not be asked
 */
internal suspend fun checkKey(call: suspend () -> Unit): KeyCheck =
    try {
        call()
        KeyCheck.OK
    } catch (e: ExternalApiException) {
        if (e.rejectedKey) KeyCheck.REJECTED else KeyCheck.UNREACHABLE
    }
