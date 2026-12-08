package tv.jellyvault.app.catalog.taste

import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import java.io.File
import java.util.UUID

/**
 * "Pour toi" and the "because you watched" rows as last computed, for one user, media type and language
 */
@Serializable
data class StoredRecommendations(
    val at: Long,
    /** The taste version they were computed from (IMDb ratings, TMDB account) */
    val version: Long,
    /** The catalog limits they were filtered with, as text: other limits make them unusable */
    val filter: String,
    val forYou: List<TmdbItem>,
    val because: List<StoredBecause>,
)

@Serializable
data class StoredBecause(
    val seedTitle: String,
    val items: List<TmdbItem>,
)

/**
 * The recommendations kept on disk, so a restart shows "Pour toi" at once instead of after some fifty TMDB requests.
 * [scope] runs the recomputation of a stale result in the background
 */
open class RecommendationStore(
    private val dir: File?,
    val scope: CoroutineScope?,
) {
    private val json = Json { ignoreUnknownKeys = true }

    private fun file(
        user: UUID,
        mediaType: TmdbMediaType,
        language: String,
    ): File? = dir?.let { File(it, "recommendations_${user}_${mediaType.path}_$language.json") }

    open fun read(
        user: UUID,
        mediaType: TmdbMediaType,
        language: String,
    ): StoredRecommendations? {
        val file = file(user, mediaType, language)?.takeIf { it.exists() } ?: return null
        return try {
            json.decodeFromString(StoredRecommendations.serializer(), file.readText())
        } catch (e: Exception) {
            Timber.w(e, "Unreadable stored recommendations")
            file.delete()
            null
        }
    }

    open fun write(
        user: UUID,
        mediaType: TmdbMediaType,
        language: String,
        value: StoredRecommendations,
    ) {
        val file = file(user, mediaType, language) ?: return
        try {
            file.parentFile?.mkdirs()
            val tmp = File(file.path + ".tmp")
            tmp.writeText(json.encodeToString(StoredRecommendations.serializer(), value))
            if (!tmp.renameTo(file)) {
                file.delete()
                tmp.renameTo(file)
            }
        } catch (e: Exception) {
            Timber.w(e, "Could not store the recommendations")
        }
    }

    companion object {
        /** Nothing kept (unit tests) */
        val NONE = RecommendationStore(null, null)
    }
}
