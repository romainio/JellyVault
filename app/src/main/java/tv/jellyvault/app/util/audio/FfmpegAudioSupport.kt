package tv.jellyvault.app.util.audio

import timber.log.Timber

/**
 * Asks the optional Media3 FFmpeg module, when it is bundled in the build, whether it can decode an
 * audio format. Looked up by reflection because most builds ship without it.
 */
object FfmpegAudioSupport {
    private val library: Class<*>? by lazy {
        try {
            Class.forName("androidx.media3.decoder.ffmpeg.FfmpegLibrary")
        } catch (_: ClassNotFoundException) {
            null
        }
    }

    fun canDecode(mime: String): Boolean {
        val clazz = library ?: return false
        return try {
            clazz.getMethod("isAvailable").invoke(null) == true &&
                clazz.getMethod("supportsFormat", String::class.java).invoke(null, mime) == true
        } catch (e: ReflectiveOperationException) {
            Timber.w(e, "Could not query the FFmpeg module")
            false
        } catch (e: LinkageError) {
            Timber.w(e, "Could not load the FFmpeg module")
            false
        }
    }
}
