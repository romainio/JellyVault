package tv.jellyvault.app.ui.theme.jv

import android.graphics.Bitmap
import android.graphics.Canvas
import coil3.size.Size
import coil3.transform.Transformation
import kotlin.math.max
import kotlin.math.min

/**
 * Blurs a small decode on the CPU, optionally inside a transparent margin, so it can be stretched into a soft light:
 * the ambient light behind the page and the halo around a focused card. Works on every TV (no RenderEffect), and
 * costs a few thousand pixels.
 *
 * @param padding transparent margin added on each side, in pixels of the small bitmap (gives the halo its soft edge)
 * @param radius box blur radius in pixels of the small bitmap, applied three times (close to a gaussian)
 */
class SoftGlowTransformation(
    private val padding: Int,
    private val radius: Int,
    /** Colour saturation applied once here, instead of a colour filter on every frame */
    private val saturation: Float = 1f,
    /** Brightness multiplier (1 = as is, below 1 darkens toward black) */
    private val brightness: Float = 1f,
) : Transformation() {
    override val cacheKey: String = "soft_glow_${padding}_${radius}_${saturation}_$brightness"

    override suspend fun transform(
        input: Bitmap,
        size: Size,
    ): Bitmap {
        val w = input.width + padding * 2
        val h = input.height + padding * 2
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(input.copy(Bitmap.Config.ARGB_8888, false), padding.toFloat(), padding.toFloat(), null)
        val pixels = IntArray(w * h)
        out.getPixels(pixels, 0, w, 0, 0, w, h)
        // The source is opaque and the margin is zero: blurring these values is a premultiplied blur
        repeat(PASSES) { boxBlur(pixels, w, h, radius) }
        // setPixels takes unpremultiplied colours: bring them back, or the edges would turn grey
        for (i in pixels.indices) {
            val p = pixels[i]
            val a = p ushr 24
            if (a in 1..254) {
                val r = min(255, ((p shr 16) and 0xFF) * 255 / a)
                val g = min(255, ((p shr 8) and 0xFF) * 255 / a)
                val b = min(255, (p and 0xFF) * 255 / a)
                pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        if (saturation != 1f || brightness != 1f) {
            for (i in pixels.indices) {
                val p = pixels[i]
                val a = p ushr 24
                if (a == 0) continue
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                val l = 0.2126f * r + 0.7152f * g + 0.0722f * b

                fun ch(c: Int) = ((l + (c - l) * saturation) * brightness).toInt().coerceIn(0, 255)
                pixels[i] = (a shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
            }
        }
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    private companion object {
        const val PASSES = 3

        /** Horizontal then vertical running-sum blur on premultiplied ARGB */
        fun boxBlur(
            px: IntArray,
            w: Int,
            h: Int,
            r: Int,
        ) {
            if (r <= 0) return
            val tmp = IntArray(px.size)
            blurPass(px, tmp, w, h, r, horizontal = true)
            blurPass(tmp, px, w, h, r, horizontal = false)
        }

        fun blurPass(
            src: IntArray,
            dst: IntArray,
            w: Int,
            h: Int,
            r: Int,
            horizontal: Boolean,
        ) {
            val lines = if (horizontal) h else w
            val len = if (horizontal) w else h
            val div = r * 2 + 1
            for (line in 0 until lines) {
                fun at(i: Int): Int {
                    val c = min(max(i, -1), len)
                    // Outside the bitmap is transparent: the light fades out at the edges
                    if (c < 0 || c >= len) return 0
                    return if (horizontal) src[line * w + c] else src[c * w + line]
                }
                var a = 0
                var rr = 0
                var g = 0
                var b = 0
                for (i in -r..r) {
                    val p = at(i)
                    a += p ushr 24
                    rr += (p shr 16) and 0xFF
                    g += (p shr 8) and 0xFF
                    b += p and 0xFF
                }
                for (i in 0 until len) {
                    val idx = if (horizontal) line * w + i else i * w + line
                    dst[idx] = ((a / div) shl 24) or ((rr / div) shl 16) or ((g / div) shl 8) or (b / div)
                    val outP = at(i - r)
                    val inP = at(i + r + 1)
                    a += (inP ushr 24) - (outP ushr 24)
                    rr += ((inP shr 16) and 0xFF) - ((outP shr 16) and 0xFF)
                    g += ((inP shr 8) and 0xFF) - ((outP shr 8) and 0xFF)
                    b += (inP and 0xFF) - (outP and 0xFF)
                }
            }
        }
    }
}

/**
 * The same picture, asked small from its server (Jellyfin resizes, TMDB has small sizes): the soft lights need a few
 * dozen pixels, and decoding a full-size picture on a TV's CPU for that costs frames.
 */
fun tinyImageUrl(
    url: String,
    width: Int,
): String =
    when {
        "image.tmdb.org" in url -> {
            url.replace(Regex("/t/p/[a-z0-9_]+/"), "/t/p/w92/")
        }

        "fillWidth=" in url || "fillHeight=" in url -> {
            url
                .replace(Regex("fillHeight=\\d+&?"), "")
                .replace(Regex("fillWidth=\\d+"), "fillWidth=$width")
                .let { if ("fillWidth=" in it) it else it + (if ('?' in it) "&" else "?") + "fillWidth=$width" }
                .replace("&&", "&")
                .removeSuffix("&")
        }

        else -> {
            url
        }
    }
