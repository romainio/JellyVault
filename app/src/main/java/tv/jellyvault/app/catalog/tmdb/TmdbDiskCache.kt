package tv.jellyvault.app.catalog.tmdb

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * TMDB answers kept on disk, so a restart does not ask TMDB again for the lists the home and the recommendations just
 * read (the in-memory cache of [TmdbClient] is lost with the process). One small file per URL: the time it was
 * fetched, then the raw JSON. Bounded: past [maxBytes] the oldest files go.
 */
open class TmdbDiskCache(
    private val dir: File?,
    private val maxBytes: Long = MAX_BYTES,
) {
    private val writes = AtomicInteger()

    /** The body stored for [key] and when it was fetched, whatever its age; null when absent or unreadable */
    open fun read(key: String): Pair<Long, ByteArray>? {
        val file = file(key) ?: return null
        if (!file.exists()) return null
        return try {
            DataInputStream(file.inputStream().buffered()).use { input ->
                val storedKey = input.readUTF()
                // Two URLs sharing a hash: not ours
                if (storedKey != key) return null
                val at = input.readLong()
                at to input.readBytes()
            }
        } catch (e: Exception) {
            Timber.w(e, "Unreadable TMDB cache entry")
            file.delete()
            null
        }
    }

    open fun write(
        key: String,
        at: Long,
        body: ByteArray,
    ) {
        val file = file(key) ?: return
        try {
            file.parentFile?.mkdirs()
            val tmp = File(file.path + ".tmp")
            DataOutputStream(tmp.outputStream().buffered()).use { out ->
                out.writeUTF(key)
                out.writeLong(at)
                out.write(body)
            }
            if (!tmp.renameTo(file)) {
                file.delete()
                tmp.renameTo(file)
            }
            if (writes.incrementAndGet() % TRIM_EVERY == 0) trim()
        } catch (e: Exception) {
            Timber.w(e, "Could not write a TMDB cache entry")
        }
    }

    /** Removes the oldest entries until the cache fits in [maxBytes] */
    internal fun trim() {
        val files = dir?.listFiles()?.filter { it.isFile } ?: return
        var total = files.sumOf { it.length() }
        if (total <= maxBytes) return
        for (file in files.sortedBy { it.lastModified() }) {
            if (total <= maxBytes * 3 / 4) break
            total -= file.length()
            file.delete()
        }
    }

    private fun file(key: String): File? {
        val dir = dir ?: return null
        val digest = MessageDigest.getInstance("SHA-1").digest(key.toByteArray())
        return File(dir, digest.joinToString("") { "%02x".format(it) })
    }

    companion object {
        /** About a thousand list pages: every list of the home, the tabs and the recommendations, several times over */
        const val MAX_BYTES = 12L * 1024 * 1024
        private const val TRIM_EVERY = 50

        /** No disk (unit tests, or a client that must not keep anything) */
        val NONE = TmdbDiskCache(null)
    }
}

/**
 * The app's TMDB disk cache, in the cache directory (Android may clear it when storage runs low: it is only a cache)
 */
@Singleton
class AppTmdbDiskCache
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : TmdbDiskCache(File(context.cacheDir, "tmdb"))
