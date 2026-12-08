package tv.jellyvault.app.catalog.external

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * A key the user pastes for an optional source (Trakt, MDBList), kept in no-backup storage like the TMDB and
 * Radarr/Sonarr keys: it never leaves the device and is never logged. Blank means the source is off.
 */
open class ApiKeyStore(
    private val file: File,
) {
    private val state = MutableStateFlow<String?>(null)

    /** The key, read from disk once, then from memory */
    @Synchronized
    fun key(): String =
        state.value ?: (if (file.exists()) runCatching { file.readText().trim() }.getOrDefault("") else "").also { state.value = it }

    val isSet: Boolean get() = key().isNotBlank()

    /** The key as it changes, so pages can show or hide what depends on it */
    val changes: StateFlow<String?> get() = state.asStateFlow()

    /** An empty value removes the key */
    @Synchronized
    fun save(value: String) {
        val key = value.trim()
        if (key.isEmpty()) {
            file.delete()
        } else {
            file.parentFile?.mkdirs()
            file.writeText(key)
        }
        state.value = key
    }

    companion object {
        /**
         * Whether [value] can be a key at all: printable ASCII without spaces. Anything else was mangled by the on-screen
         * keyboard (a smart quote, a space), and OkHttp would refuse it in a header.
         */
        fun looksValid(value: String): Boolean {
            val key = value.trim()
            return key.length >= MIN_KEY_LENGTH && key.all { it in '!'..'~' }
        }

        private const val MIN_KEY_LENGTH = 8
    }
}

/** The Trakt Client ID of the user's own Trakt app */
class TraktKeyStore(
    file: File,
) : ApiKeyStore(file)

/** The user's MDBList API key */
class MdbListKeyStore(
    file: File,
) : ApiKeyStore(file)
