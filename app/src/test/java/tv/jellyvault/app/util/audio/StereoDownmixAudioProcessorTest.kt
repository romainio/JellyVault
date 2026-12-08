package tv.jellyvault.app.util.audio

import android.app.Application
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.StreamMetadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class StereoDownmixAudioProcessorTest {
    // Channel positions in Android's order
    private val fl = 0
    private val fr = 1
    private val fc = 2
    private val lfe = 3
    private val bl = 4
    private val br = 5
    private val sl = 6
    private val sr = 7

    private fun matrix(
        channels: Int,
        boosted: Boolean = false,
    ) = StereoDownmixMatrix.forChannelCount(channels, boosted)!!

    private fun gain(
        m: FloatArray,
        channels: Int,
        output: Int,
        input: Int,
    ) = m[output * channels + input]

    // --- Matrices ---

    @Test
    fun `5_1 centre reaches both sides at the documented gain`() {
        val m = matrix(6)
        assertEquals(0.7f, gain(m, 6, 0, fc), 1e-6f)
        assertEquals(0.7f, gain(m, 6, 1, fc), 1e-6f)
    }

    @Test
    fun `5_1 centre is as loud as the fronts, 3 dB above the ITU down-mix`() {
        val m = matrix(6)
        assertEquals(gain(m, 6, 0, fl), gain(m, 6, 0, fc), 1e-6f)
        // ITU puts the centre at 0.707 of the fronts
        assertTrue(gain(m, 6, 0, fc) / gain(m, 6, 0, fl) > 0.707f * 1.4f)
    }

    @Test
    fun `5_1 surrounds are turned down and stay on their side`() {
        val m = matrix(6)
        assertEquals(0.35f, gain(m, 6, 0, bl), 1e-6f)
        assertEquals(0f, gain(m, 6, 1, bl), 0f)
        assertEquals(0.35f, gain(m, 6, 1, br), 1e-6f)
        assertEquals(0f, gain(m, 6, 0, br), 0f)
        assertEquals(0f, gain(m, 6, 1, fl), 0f)
        assertEquals(0f, gain(m, 6, 0, fr), 0f)
    }

    @Test
    fun `LFE is dropped in every layout that has one`() {
        for (channels in 6..8) {
            for (boosted in listOf(false, true)) {
                val m = matrix(channels, boosted)
                assertEquals(0f, gain(m, channels, 0, lfe), 0f)
                assertEquals(0f, gain(m, channels, 1, lfe), 0f)
            }
        }
    }

    @Test
    fun `7_1 centre at the documented gain, sides above backs`() {
        val m = matrix(8)
        assertEquals(0.7f, gain(m, 8, 0, fc), 1e-6f)
        assertEquals(0.7f, gain(m, 8, 1, fc), 1e-6f)
        assertEquals(0.35f, gain(m, 8, 0, sl), 1e-6f)
        assertEquals(0.35f, gain(m, 8, 1, sr), 1e-6f)
        assertEquals(0.245f, gain(m, 8, 0, bl), 1e-6f)
        assertEquals(0.245f, gain(m, 8, 1, br), 1e-6f)
        assertEquals(0f, gain(m, 8, 1, sl), 0f)
        assertEquals(0f, gain(m, 8, 0, sr), 0f)
    }

    @Test
    fun `boosted voices put the centre 8 dB above the fronts`() {
        val m = matrix(6, boosted = true)
        val ratio = gain(m, 6, 0, fc) / gain(m, 6, 0, fl)
        assertEquals(2.6f, ratio, 1e-4f)
        assertTrue(gain(m, 6, 0, fc) > matrix(6)[fc])
    }

    @Test
    fun `stereo, mono and unknown layouts have no matrix`() {
        assertNull(StereoDownmixMatrix.forChannelCount(1, false))
        assertNull(StereoDownmixMatrix.forChannelCount(2, false))
        assertNull(StereoDownmixMatrix.forChannelCount(10, false))
        for (channels in 3..8) assertNotNull(StereoDownmixMatrix.forChannelCount(channels, false))
    }

    // --- Processor ---

    private fun processor(
        enabled: Boolean = true,
        boosted: Boolean = false,
    ) = StereoDownmixAudioProcessor(StereoDownmixSettings(enabled, boosted))

    private fun StereoDownmixAudioProcessor.start(
        channels: Int,
        encoding: Int = C.ENCODING_PCM_16BIT,
    ): AudioFormat {
        val out = configure(AudioFormat(48_000, channels, encoding))
        flush(StreamMetadata.DEFAULT)
        return out
    }

    private fun pcm16(frames: List<FloatArray>): ByteBuffer {
        val channels = frames.first().size
        val buffer = ByteBuffer.allocateDirect(frames.size * channels * 2).order(ByteOrder.nativeOrder())
        frames.forEach { frame -> frame.forEach { buffer.putShort((it * 32767f).toInt().toShort()) } }
        buffer.flip()
        return buffer
    }

    private fun StereoDownmixAudioProcessor.run16(frames: List<FloatArray>): List<Pair<Int, Int>> {
        queueInput(pcm16(frames))
        val out = getOutput().order(ByteOrder.nativeOrder())
        return buildList {
            while (out.remaining() >= 4) add(out.getShort().toInt() to out.getShort().toInt())
        }
    }

    private fun frame(
        channels: Int,
        vararg values: Pair<Int, Float>,
    ) = FloatArray(channels).also { f -> values.forEach { (ch, v) -> f[ch] = v } }

    @Test
    fun `inactive for stereo input`() {
        val p = processor()
        assertEquals(AudioFormat.NOT_SET, p.start(2))
        assertFalse(p.isActive)
    }

    @Test
    fun `inactive when the option is off`() {
        val p = processor(enabled = false)
        assertEquals(AudioFormat.NOT_SET, p.start(6))
        assertFalse(p.isActive)
    }

    @Test
    fun `turns 6 and 8 channels into 16-bit stereo`() {
        for (channels in listOf(6, 8)) {
            val p = processor()
            val out = p.start(channels)
            assertTrue(p.isActive)
            assertEquals(2, out.channelCount)
            assertEquals(48_000, out.sampleRate)
            assertEquals(C.ENCODING_PCM_16BIT, out.encoding)
        }
    }

    @Test
    fun `5_1 dialogue lands in both speakers`() {
        val p = processor()
        p.start(6)
        val (left, right) = p.run16(listOf(frame(6, fc to 0.5f))).single()
        val expected = (0.5f * 0.7f * 32768f).toInt()
        assertEquals(expected.toDouble(), left.toDouble(), 3.0)
        assertEquals(expected.toDouble(), right.toDouble(), 3.0)
    }

    @Test
    fun `7_1 dialogue lands in both speakers`() {
        val p = processor()
        p.start(8)
        val (left, right) = p.run16(listOf(frame(8, fc to 0.5f))).single()
        val expected = (0.5f * 0.7f * 32768f).toInt()
        assertEquals(expected.toDouble(), left.toDouble(), 3.0)
        assertEquals(expected.toDouble(), right.toDouble(), 3.0)
    }

    @Test
    fun `front left stays left, LFE alone is silent`() {
        val p = processor()
        p.start(6)
        val out = p.run16(listOf(frame(6, fl to 0.5f), frame(6, lfe to 1f)))
        assertTrue(out[0].first > 10_000)
        assertEquals(0, out[0].second)
        assertEquals(0 to 0, out[1])
    }

    @Test
    fun `full-scale input on every channel never clips`() {
        for (channels in listOf(6, 8)) {
            for (sign in listOf(1f, -1f)) {
                val p = processor()
                p.start(channels)
                val loud = List(4_800) { FloatArray(channels) { sign } }
                val out = p.run16(loud)
                assertEquals(4_800, out.size)
                val ceiling = StereoDownmixAudioProcessor.LIMITER_CEILING * 32768f + 1
                out.forEach { (l, r) ->
                    assertTrue("$l exceeds the ceiling", abs(l) <= ceiling)
                    assertTrue("$r exceeds the ceiling", abs(r) <= ceiling)
                    // No wrap-around: a positive input never comes out negative
                    assertEquals(sign > 0, l > 0)
                    assertEquals(sign > 0, r > 0)
                }
            }
        }
    }

    @Test
    fun `quiet passages are not touched by the limiter`() {
        val p = processor()
        p.start(6)
        // Loud burst, then 1 s later a quiet line of dialogue at its normal level
        val burst = List(480) { FloatArray(6) { 1f } }
        val silence = List(48_000) { FloatArray(6) }
        val dialogue = listOf(frame(6, fc to 0.2f))
        val out = p.run16(burst + silence + dialogue)
        val expected = 0.2f * 0.7f * 32768f
        assertEquals(expected.toDouble(), out.last().first.toDouble(), expected * 0.01)
    }

    @Test
    fun `float PCM is mixed too`() {
        val p = processor()
        val out = p.start(6, C.ENCODING_PCM_FLOAT)
        assertEquals(C.ENCODING_PCM_FLOAT, out.encoding)
        val input = ByteBuffer.allocateDirect(6 * 4).order(ByteOrder.nativeOrder())
        floatArrayOf(0f, 0f, 0.5f, 0f, 0f, 0f).forEach { input.putFloat(it) }
        input.flip()
        p.queueInput(input)
        val output = p.getOutput().order(ByteOrder.nativeOrder())
        assertEquals(0.35f, output.getFloat(), 1e-5f)
        assertEquals(0.35f, output.getFloat(), 1e-5f)
    }

    @Test
    fun `follows the setting at the next configure`() {
        val settings = StereoDownmixSettings(enabled = false)
        val p = StereoDownmixAudioProcessor(settings)
        assertEquals(AudioFormat.NOT_SET, p.configure(AudioFormat(48_000, 6, C.ENCODING_PCM_16BIT)))
        settings.update(enabled = true, voicesBoosted = true)
        assertEquals(2, p.configure(AudioFormat(48_000, 6, C.ENCODING_PCM_16BIT)).channelCount)
        p.flush(StreamMetadata.DEFAULT)
        val (left, _) = p.run16(listOf(frame(6, fc to 0.5f))).single()
        assertEquals((0.5f * 0.91f * 32768f).toDouble(), left.toDouble(), 3.0)
    }
}
