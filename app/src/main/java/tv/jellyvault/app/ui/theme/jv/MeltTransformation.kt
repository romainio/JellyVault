package tv.jellyvault.app.ui.theme.jv

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import coil3.size.Size
import coil3.transform.Transformation

/**
 * Bakes the backdrop's fade into the picture's own alpha, once per picture: transparent toward the text side and the
 * bottom, so the ambient light shows through. Drawing that fade live needed a full-screen offscreen layer on every
 * frame, the most expensive effect on the TV's GPU (about 10 points of janky frames)
 *
 * @param leftFadeEnd fraction of the width where the text-side fade ends (fully opaque from there)
 * @param leftAlpha opacity kept at the text-side edge
 * @param bottomFadeStart fraction of the height where the bottom fade starts (transparent at the bottom)
 * @param rtl the text side is on the right
 */
class MeltTransformation(
    private val leftFadeEnd: Float,
    private val leftAlpha: Float,
    private val bottomFadeStart: Float,
    private val rtl: Boolean,
) : Transformation() {
    override val cacheKey: String = "melt_${leftFadeEnd}_${leftAlpha}_${bottomFadeStart}_$rtl"

    override suspend fun transform(
        input: Bitmap,
        size: Size,
    ): Bitmap {
        val out = if (input.isMutable && input.config == Bitmap.Config.ARGB_8888) input else input.copy(Bitmap.Config.ARGB_8888, true)
        out.setHasAlpha(true)
        val w = out.width.toFloat()
        val h = out.height.toFloat()
        val canvas = Canvas(out)
        val paint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
        val fadeEnd = w * leftFadeEnd
        val edge = (leftAlpha.coerceIn(0f, 1f) * 255).toInt() shl 24
        val opaque = 0xFF shl 24
        paint.shader =
            if (rtl) {
                LinearGradient(w, 0f, w - fadeEnd, 0f, edge, opaque, Shader.TileMode.CLAMP)
            } else {
                LinearGradient(0f, 0f, fadeEnd, 0f, edge, opaque, Shader.TileMode.CLAMP)
            }
        if (rtl) canvas.drawRect(w - fadeEnd, 0f, w, h, paint) else canvas.drawRect(0f, 0f, fadeEnd, h, paint)
        val fadeTop = h * bottomFadeStart
        paint.shader = LinearGradient(0f, fadeTop, 0f, h, opaque, 0, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, fadeTop, w, h, paint)
        return out
    }
}
