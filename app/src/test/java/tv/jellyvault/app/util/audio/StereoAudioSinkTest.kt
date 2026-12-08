package tv.jellyvault.app.util.audio

import android.app.Application
import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.audio.AudioOutputProvider
import androidx.media3.exoplayer.audio.AudioOutputProvider.FormatConfig
import androidx.media3.exoplayer.audio.AudioOutputProvider.FormatSupport
import androidx.media3.exoplayer.audio.AudioSink
import androidx.test.core.app.ApplicationProvider
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The sink handed to the video player: with stereo sound on it must refuse every bitstream
 * (so the TV's decoder never gets one) and open the output as 2-channel PCM.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class StereoAudioSinkTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private val ac3 =
        Format
            .Builder()
            .setSampleMimeType(MimeTypes.AUDIO_AC3)
            .setChannelCount(6)
            .setSampleRate(48_000)
            .build()
    private val trueHd =
        ac3
            .buildUpon()
            .setSampleMimeType(MimeTypes.AUDIO_TRUEHD)
            .setChannelCount(8)
            .build()
    private val pcm51 =
        Format
            .Builder()
            .setSampleMimeType(MimeTypes.AUDIO_RAW)
            .setPcmEncoding(C.ENCODING_PCM_16BIT)
            .setChannelCount(6)
            .setSampleRate(48_000)
            .build()

    /** A TV that claims it can take AC3/TrueHD bitstreams and offload, like Android TVs do. */
    private val tvOutput =
        mockk<AudioOutputProvider>(relaxed = true) {
            every { getFormatSupport(any()) } returns
                FormatSupport
                    .Builder()
                    .setFormatSupportLevel(AudioOutputProvider.FORMAT_SUPPORTED_DIRECTLY)
                    .setIsFormatSupportedForOffload(true)
                    .build()
        }

    private fun sink(enabled: Boolean) =
        buildStereoAwareAudioSink(
            context = context,
            settings = StereoDownmixSettings(enabled = enabled),
            enableFloatOutput = false,
            enableAudioOutputPlaybackParameters = false,
            outputProvider = tvOutput,
        )

    @Test
    fun `stereo sound on refuses passthrough of every bitstream`() {
        val sink = sink(enabled = true)
        assertEquals(AudioSink.SINK_FORMAT_UNSUPPORTED, sink.getFormatSupport(ac3))
        assertEquals(AudioSink.SINK_FORMAT_UNSUPPORTED, sink.getFormatSupport(trueHd))
        assertFalse(sink.getFormatOffloadSupport(ac3).isFormatSupported)
    }

    @Test
    fun `stereo sound on still accepts multichannel PCM, without offload`() {
        val sink = sink(enabled = true)
        assertEquals(AudioSink.SINK_FORMAT_SUPPORTED_DIRECTLY, sink.getFormatSupport(pcm51))
        assertFalse(sink.getFormatOffloadSupport(pcm51).isFormatSupported)
    }

    @Test
    fun `stereo sound off keeps the TV's passthrough`() {
        val sink = sink(enabled = false)
        assertEquals(AudioSink.SINK_FORMAT_SUPPORTED_DIRECTLY, sink.getFormatSupport(ac3))
        assertTrue(sink.getFormatOffloadSupport(ac3).isFormatSupported)
    }

    private fun outputChannelsFor(
        enabled: Boolean,
        channels: Int,
    ): Int {
        val config = slot<FormatConfig>()
        every { tvOutput.getOutputConfig(capture(config)) } throws
            AudioOutputProvider.ConfigurationException("captured")
        val sink = sink(enabled)
        try {
            sink.configure(AudioSink.AudioSinkConfig.Builder(pcm51.buildUpon().setChannelCount(channels).build()).build())
        } catch (_: AudioSink.ConfigurationException) {
            // Expected: the fake output stops right after telling us what it was asked to open
        }
        return config.captured.format.channelCount
    }

    @Test
    fun `stereo sound on opens the output as stereo for 5_1 and 7_1`() {
        assertEquals(2, outputChannelsFor(enabled = true, channels = 6))
        assertEquals(2, outputChannelsFor(enabled = true, channels = 8))
    }

    @Test
    fun `stereo sound off leaves multichannel PCM as it is`() {
        assertEquals(6, outputChannelsFor(enabled = false, channels = 6))
    }
}
