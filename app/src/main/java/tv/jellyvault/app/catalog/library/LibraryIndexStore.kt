package tv.jellyvault.app.catalog.library

import timber.log.Timber
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import java.io.File
import java.util.UUID

/**
 * The last library index of each user on disk, so the catalog rows can mark owned titles from the first second of a
 * launch instead of waiting for the whole library to be listed again (a few seconds on a big library)
 */
open class LibraryIndexStore(
    private val dir: File?,
) {
    private fun file(user: UUID) = dir?.let { File(it, "library_index_$user.txt") }

    /** One line per title: "m" or "t", the TMDB id, the Jellyfin item id */
    open fun read(user: UUID): Map<TmdbKey, UUID>? {
        val file = file(user)?.takeIf { it.exists() } ?: return null
        return try {
            val map = HashMap<TmdbKey, UUID>()
            file.forEachLine { line ->
                val parts = line.split(',')
                if (parts.size != 3) return@forEachLine
                val type = if (parts[0] == "t") TmdbMediaType.TV else TmdbMediaType.MOVIE
                val id = parts[1].toIntOrNull() ?: return@forEachLine
                map[TmdbKey(type, id)] = UUID.fromString(parts[2])
            }
            map
        } catch (e: Exception) {
            Timber.w(e, "Unreadable library index")
            file.delete()
            null
        }
    }

    open fun write(
        user: UUID,
        index: Map<TmdbKey, UUID>,
    ) {
        val file = file(user) ?: return
        try {
            file.parentFile?.mkdirs()
            val tmp = File(file.path + ".tmp")
            tmp.bufferedWriter().use { out ->
                index.forEach { (key, id) ->
                    out.write(if (key.mediaType == TmdbMediaType.TV) "t" else "m")
                    out.write(",${key.tmdbId},$id\n")
                }
            }
            if (!tmp.renameTo(file)) {
                file.delete()
                tmp.renameTo(file)
            }
        } catch (e: Exception) {
            Timber.w(e, "Could not save the library index")
        }
    }

    companion object {
        /** Nothing kept (unit tests) */
        val NONE = LibraryIndexStore(null)
    }
}
