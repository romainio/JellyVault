package tv.jellyvault.app.ui.theme.jv

/**
 * Effect switches for measuring frame times on a TV: `adb shell setprop debug.jellyvault.fx <bits>` then restart the
 * app. Unset means every effect on. Bits: 1 ambient light, 2 picture melt (offscreen fade), 4 card halo,
 * 8 button glow, 16 top 10 numerals.
 */
object JvFx {
    private val bits: Int by lazy {
        runCatching {
            val sp = Class.forName("android.os.SystemProperties")
            (sp.getMethod("get", String::class.java).invoke(null, "debug.jellyvault.fx") as String).toIntOrNull()
        }.getOrNull() ?: ALL
    }

    val ambient get() = bits and 1 != 0
    val melt get() = bits and 2 != 0
    val cardHalo get() = bits and 4 != 0
    val buttonGlow get() = bits and 8 != 0
    val topNumbers get() = bits and 16 != 0

    private const val ALL = 31
}
