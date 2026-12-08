package tv.jellyvault.app.util

import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.os.Trace
import android.util.Log
import tv.jellyvault.app.BuildConfig
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Launch timeline, to measure on the TV what the app does between the tap on its icon and a filled home.
 *
 * - Systrace / Perfetto: every step is a trace section (named `jv:<step>`), visible in a capture of the app.
 * - Logcat: one `JvStartup` line per step with the milliseconds since the process started. On in debug builds; in a
 *   release build `adb shell setprop debug.jellyvault.startuplog 1` then restart the app (same switch style as JvFx).
 *
 * Every call is cheap when the log is off (one boolean read), and safe in plain JVM unit tests (no Android framework
 * there: the calls do nothing).
 */
object JvStartup {
    const val TAG = "JvStartup"

    val logEnabled: Boolean by lazy {
        BuildConfig.DEBUG ||
            runCatching {
                val sp = Class.forName("android.os.SystemProperties")
                sp.getMethod("get", String::class.java).invoke(null, "debug.jellyvault.startuplog") as String == "1"
            }.getOrDefault(false)
    }

    /** False in JVM unit tests, where android.os stubs throw */
    private val android: Boolean by lazy { runCatching { SystemClock.uptimeMillis() }.isSuccess }

    private val processStart: Long by lazy {
        if (!android) 0L else runCatching { Process.getStartUptimeMillis() }.getOrDefault(SystemClock.uptimeMillis())
    }

    private val once = ConcurrentHashMap<String, Long>()
    private val cookies = AtomicInteger()

    /** Milliseconds since the process started (0 outside Android) */
    fun sinceStart(): Long = if (android) SystemClock.uptimeMillis() - processStart else 0L

    /**
     * A point on the timeline, logged once per process: later calls for the same [step] (a home reload, a second
     * activity) are ignored, so the log shows the launch only
     */
    fun mark(
        step: String,
        detail: String? = null,
    ) {
        if (!android) return
        val at = sinceStart()
        if (once.putIfAbsent(step, at) != null) return
        // A zero-length section is a marker in Perfetto (isEnabled is Android 10+; older systems just get the section)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Trace.isEnabled()) {
            Trace.beginSection("jv:$step")
            Trace.endSection()
        }
        if (logEnabled) Log.i(TAG, if (detail == null) "+${at}ms $step" else "+${at}ms $step ($detail)")
    }

    /** Whether [step] was already [mark]ed in this process */
    fun reached(step: String): Boolean = once.containsKey(step)

    /** Time between two marked steps, or null when one of them was not reached */
    fun between(
        from: String,
        to: String,
    ): Long? {
        val a = once[from] ?: return null
        val b = once[to] ?: return null
        return b - a
    }

    /**
     * A blocking piece of work on the current thread, as a trace section; logged with its duration during the first
     * [LOG_WINDOW_MS] of the process
     */
    inline fun <T> section(
        name: String,
        block: () -> T,
    ): T {
        val start = begin(name)
        try {
            return block()
        } finally {
            end(name, start)
        }
    }

    /**
     * Suspending work, which may hop threads: an async trace section (Android 10+) and one log line with its duration
     */
    suspend fun <T> trace(
        name: String,
        block: suspend () -> T,
    ): T {
        if (!android) return block()
        val cookie = cookies.incrementAndGet()
        val traced = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && Trace.isEnabled()
        if (traced) Trace.beginAsyncSection("jv:$name", cookie)
        val start = SystemClock.uptimeMillis()
        try {
            return block()
        } finally {
            if (traced) Trace.endAsyncSection("jv:$name", cookie)
            logDuration(name, start)
        }
    }

    @PublishedApi
    internal fun begin(name: String): Long {
        if (!android) return 0L
        Trace.beginSection("jv:$name")
        return SystemClock.uptimeMillis()
    }

    @PublishedApi
    internal fun end(
        name: String,
        start: Long,
    ) {
        if (!android) return
        Trace.endSection()
        logDuration(name, start)
    }

    private fun logDuration(
        name: String,
        start: Long,
    ) {
        if (logEnabled && sinceStart() < LOG_WINDOW_MS) {
            Log.i(TAG, "+${sinceStart()}ms $name took ${SystemClock.uptimeMillis() - start}ms")
        }
    }

    /** Past this, sections stop logging (they still trace): the log stays a launch timeline, even on a slow network */
    const val LOG_WINDOW_MS = 60_000L
}
