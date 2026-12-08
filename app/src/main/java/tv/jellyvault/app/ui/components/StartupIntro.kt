package tv.jellyvault.app.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import tv.jellyvault.app.R
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.ui.theme.jv.JvMotion
import tv.jellyvault.app.ui.theme.jv.rememberAnimatorScale
import tv.jellyvault.app.util.JvStartup
import kotlin.math.cos
import kotlin.math.sin

/** The intro plays once per process: coming back to a running app goes straight to the content */
private object StartupIntroOnce {
    var played = false
}

/**
 * Launch screen drawn over the app while it starts: the vector JV logo lit from the inside, a band of light crossing it,
 * looping until [ready] (home rows and their posters loaded), then a fade into an app that is already filled. [quick]:
 * the home came from the last launch's snapshot and is filled already, the logo fades out as soon as it is [ready].
 * Bloom = blurred copies of the logo (RenderEffect, Android 12+); the sweep is drawn only on the logo pixels (SrcAtop)
 */
@Composable
fun StartupIntro(
    ready: Boolean,
    modifier: Modifier = Modifier,
    quick: Boolean = false,
) {
    val animatorScale = rememberAnimatorScale()
    var visible by remember { mutableStateOf(!StartupIntroOnce.played && animatorScale > 0f) }
    if (!visible && !StartupIntroOnce.played) StartupIntroOnce.played = true
    val currentReady by rememberUpdatedState(ready)
    val currentQuick by rememberUpdatedState(quick)

    val reveal = remember { Animatable(0f) }
    val sweep = remember { Animatable(-0.35f) }
    val bloom = remember { Animatable(0f) }

    // When the app became ready: the settle time counts from then, so a home ready early (shown from the last launch's
    // snapshot) is not held back by a fixed wait added after the logo's first pass
    var readyAt by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        if (!visible) return@LaunchedEffect
        snapshotFlow { currentReady }.first { it }
        readyAt = System.currentTimeMillis()
        JvStartup.mark("intro.ready")
    }

    // The logo's animations: reveal and bloom, then passes of light until the app is ready (at least one whole pass)
    suspend fun playIntro(start: Long) =
        coroutineScope {
            launch { reveal.animateTo(1f, tween(IntroTiming.REVEAL_MILLIS, easing = JvMotion.Easing)) }
            launch {
                bloom.animateTo(1f, tween(IntroTiming.BLOOM_RISE_MILLIS, easing = JvMotion.Easing))
                bloom.animateTo(IntroTiming.BLOOM_REST, tween(IntroTiming.BLOOM_SETTLE_MILLIS))
            }
            launch { delay(IntroTiming.MIN_MILLIS) }
            launch {
                delay(IntroTiming.SWEEP_DELAY_MILLIS)
                // A slow first pass, then another one every loop while the app is still starting
                while (true) {
                    sweep.snapTo(-0.35f)
                    sweep.animateTo(1.35f, tween(IntroTiming.SWEEP_MILLIS, easing = LinearEasing))
                    if (currentReady || System.currentTimeMillis() - start > IntroTiming.MAX_MILLIS) break
                    delay(IntroTiming.SWEEP_PAUSE_MILLIS)
                    // Ready during the pause: no new pass of light to wait for
                    if (currentReady) break
                }
            }
        }

    LaunchedEffect(Unit) {
        if (!visible) return@LaunchedEffect
        val start = System.currentTimeMillis()
        var played by mutableStateOf(false)
        val animations =
            launch {
                playIntro(start)
                played = true
            }
        // A home shown from the last launch's snapshot is there already: the logo only gets out of its way (a pass of
        // light still running fades out with it). Without a snapshot the whole intro plays while the home loads
        withTimeoutOrNull(IntroTiming.MAX_MILLIS) { snapshotFlow { played || (currentReady && currentQuick) }.first { it } }
        val settle = if (played) IntroTiming.SETTLE_MILLIS else IntroTiming.QUICK_SETTLE_MILLIS
        // Never keep the user waiting on the logo once the app is there; a stuck start does not trap them either
        val left = (IntroTiming.MAX_MILLIS - (System.currentTimeMillis() - start)).coerceAtLeast(0L)
        withTimeoutOrNull(left) {
            snapshotFlow { readyAt }.first { it > 0L }
            delay((readyAt + settle - System.currentTimeMillis()).coerceAtLeast(0L))
        }
        visible = false
        StartupIntroOnce.played = true
        JvStartup.mark("intro.hidden", if (played) "full" else "quick")
        // The light may finish under the fade, then everything stops
        delay(IntroTiming.FADE_OUT_MILLIS.toLong())
        animations.cancel()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(IntroTiming.FADE_OUT_MILLIS)),
        modifier = modifier,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(IntroColors.Night),
        ) {
            val art = painterResource(R.drawable.jv_logo_art)
            val shape = painterResource(R.drawable.jv_logo_shape)
            // Read while drawing only: reading the animations here recomposed the whole intro on every frame, on the
            // main thread the home is composing on underneath
            val pulse = { bloom.value * (1f + IntroTiming.PULSE_DEPTH * sin(sweep.value * Math.PI.toFloat())) }
            // Full-screen layer: a layer the size of the logo would cut the bloom off at its edges
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = reveal.value
                            val s = 0.94f + 0.06f * reveal.value
                            scaleX = s
                            scaleY = s
                        },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .width(IntroTiming.LOGO_WIDTH)
                            .aspectRatio(LOGO_RATIO),
                ) {
                    // Glow from the traced outline, tinted: wide deep azure, tighter azure, then a thin pale rim.
                    // The artwork's own colours would wash out towards white once blurred
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        GlowLayer(shape, IntroColors.Deep, 26.dp) { 0.55f * pulse() }
                        GlowLayer(shape, IntroColors.Azure, 8.dp) { 0.6f * pulse() }
                        GlowLayer(shape, IntroColors.Rim, 3.dp) { 0.5f * pulse() }
                    }
                    // The artwork keeps its glassy shading; the band of light only lights its pixels (SrcAtop).
                    // The asset is violet (it is also the launcher icon's art): a hue rotation turns it azure while drawing
                    Image(
                        painter = art,
                        contentDescription = null,
                        colorFilter = IntroColors.LogoFilter,
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                .drawWithContent {
                                    drawContent()
                                    val x = size.width * sweep.value
                                    val band = size.width * 0.22f
                                    drawRect(
                                        brush =
                                            Brush.linearGradient(
                                                0f to Color.Transparent,
                                                0.35f to IntroColors.Cool.copy(alpha = 0.25f),
                                                0.5f to Color.White.copy(alpha = 0.6f),
                                                0.65f to IntroColors.Pale.copy(alpha = 0.22f),
                                                1f to Color.Transparent,
                                                start = Offset(x - band, size.height * 0.1f),
                                                end = Offset(x + band, size.height * 0.9f),
                                            ),
                                        blendMode = BlendMode.SrcAtop,
                                    )
                                },
                    )
                }
            }
        }
    }
}

@Composable
private fun GlowLayer(
    shape: Painter,
    color: Color,
    radius: Dp,
    strength: () -> Float,
) {
    Image(
        painter = shape,
        contentDescription = null,
        colorFilter = ColorFilter.tint(color),
        modifier =
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = strength().coerceIn(0f, 1f)
                    // Per-draw alpha: an offscreen buffer the size of the logo would clip the blur
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }.blur(radius, BlurredEdgeTreatment.Unbounded),
    )
}

private object IntroColors {
    /** Midnight stage, the same colour as the system splash before it (themes.xml) and the app after it */
    val Night = JvColors.Night
    val Deep = JvColors.AccentDeep
    val Azure = JvColors.Accent
    val Rim = Color(0xFFD2EEFC)
    val Cool = Color(0xFFB8E2F8)
    val Pale = Color(0xFFEAF6FF)

    /**
     * Violet logo (~265 degrees) to the azure accent (~200): -65 degrees of hue, a touch less saturation so it sits as
     * calm as the rest of the app. Hue rotation keeps each pixel's lightness, so the glassy shading and the white play
     * triangle stay as they are
     */
    val LogoFilter = ColorFilter.colorMatrix(logoHueShift(degrees = -65f, saturation = 0.9f))
}

/**
 * Hue rotation then saturation, as in the SVG/CSS `hue-rotate` and `saturate` filters (Rec. 709 luma weights, so the
 * lightness of every pixel is kept). Alpha is untouched
 */
internal fun logoHueShift(
    degrees: Float,
    saturation: Float,
): ColorMatrix {
    val c = cos(Math.toRadians(degrees.toDouble())).toFloat()
    val s = sin(Math.toRadians(degrees.toDouble())).toFloat()
    val lr = 0.213f
    val lg = 0.715f
    val lb = 0.072f
    // Both 3 x 3 matrices row by row (red, green, blue rows), multiplied into the RGB part of a 4 x 5 colour matrix
    val hue =
        floatArrayOf(
            lr + c * (1 - lr) - s * lr,
            lg - c * lg - s * lg,
            lb - c * lb + s * (1 - lb),
            lr - c * lr + s * 0.143f,
            lg + c * (1 - lg) + s * 0.140f,
            lb - c * lb - s * 0.283f,
            lr - c * lr - s * (1 - lr),
            lg - c * lg + s * lg,
            lb + c * (1 - lb) + s * lb,
        )
    val k = 1 - saturation
    val sat =
        floatArrayOf(
            lr * k + saturation,
            lg * k,
            lb * k,
            lr * k,
            lg * k + saturation,
            lb * k,
            lr * k,
            lg * k,
            lb * k + saturation,
        )
    val values = FloatArray(20)
    for (row in 0..2) {
        for (col in 0..2) {
            values[row * 5 + col] = (0..2).sumOf { (sat[row * 3 + it] * hue[it * 3 + col]).toDouble() }.toFloat()
        }
    }
    values[18] = 1f
    return ColorMatrix(values)
}

private object IntroTiming {
    /** 224 dp of the 960 dp screen: at 400 then 280 dp the logo still took too much of the screen */
    val LOGO_WIDTH = 224.dp
    const val REVEAL_MILLIS = 900
    const val BLOOM_RISE_MILLIS = 1300
    const val BLOOM_SETTLE_MILLIS = 900
    const val BLOOM_REST = 0.75f
    const val SWEEP_DELAY_MILLIS = 500L
    const val SWEEP_MILLIS = 1800
    const val SWEEP_PAUSE_MILLIS = 700L

    /**
     * Shortest intro: the logo's reveal and one whole pass of the band of light, so it reads as a moment and not a
     * flash. Longer (4 s) only made a home that was already there wait
     */
    const val MIN_MILLIS = SWEEP_DELAY_MILLIS + SWEEP_MILLIS

    /**
     * Once the home is loaded, the logo stays until this long after that moment: the home draws its first frames and
     * decodes its posters behind it, so the remote moves smoothly from the first press. Counted from when it was ready,
     * not added after the logo's last pass
     */
    const val SETTLE_MILLIS = 1_500L

    /**
     * Home shown from the last launch's snapshot: the logo leaves this long after the home is filled (its first frames
     * drawn behind it), without waiting for a pass of light
     */
    const val QUICK_SETTLE_MILLIS = 100L

    /** Longest wait for the home: past it the app shows anyway */
    const val MAX_MILLIS = 15_000L
    const val PULSE_DEPTH = 0.25f
    const val FADE_OUT_MILLIS = 600
}

/** jv_logo_art and jv_logo_shape share the same 960 x 638 crop */
private const val LOGO_RATIO = 960f / 638f
