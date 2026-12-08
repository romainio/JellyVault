package tv.jellyvault.app.util.profile

import android.app.Application
import android.util.Size
import androidx.media3.common.MimeTypes
import io.mockk.every
import io.mockk.mockk
import org.jellyfin.sdk.model.api.CodecType
import org.jellyfin.sdk.model.api.DeviceProfile
import org.jellyfin.sdk.model.api.DlnaProfileType
import org.jellyfin.sdk.model.api.ProfileConditionType
import org.jellyfin.sdk.model.api.ProfileConditionValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * What the server is told when the stereo sound option is on: direct play only what the TV can
 * really decode (no passthrough), any channel count (the TV down-mixes), and transcodes in 5.1 AAC
 * at most.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class StereoSoundDeviceProfileTest {
    private val mediaTest =
        mockk<MediaCodecCapabilitiesTest>(relaxed = true) {
            every { getMaxResolution(any()) } returns Size(3840, 2160)
        }

    /** A typical TV: AAC, Dolby (AC3/E-AC3), Opus, FLAC, MP3 decoders; no TrueHD or DTS decoder. */
    private val tvDecoders =
        setOf(
            MimeTypes.AUDIO_AAC,
            MimeTypes.AUDIO_AC3,
            MimeTypes.AUDIO_E_AC3,
            MimeTypes.AUDIO_OPUS,
            MimeTypes.AUDIO_FLAC,
            MimeTypes.AUDIO_MPEG,
        )

    private fun profile(
        stereo: Boolean,
        ac3: Boolean = true,
        decoders: Set<String> = tvDecoders,
    ) = createDeviceProfile(
        mediaTest = mediaTest,
        maxBitrate = 100_000_000,
        isAC3Enabled = ac3,
        downMixAudio = stereo,
        assDirectPlay = true,
        pgsDirectPlay = true,
        dolbyVisionELDirectPlay = false,
        decodeAv1 = false,
        jellyfinTenEleven = true,
        preferAc3ForSurround = false,
        canDecodeAudio = { it in decoders },
    )

    private fun DeviceProfile.videoDirectPlayAudio(): List<String> =
        directPlayProfiles
            .first { it.type == DlnaProfileType.VIDEO }
            .audioCodec
            .orEmpty()
            .split(",")

    private fun DeviceProfile.videoTranscoding() = transcodingProfiles.first { it.type == DlnaProfileType.VIDEO }

    private fun DeviceProfile.maxVideoAudioChannels(): Int =
        codecProfiles
            .filter { it.type == CodecType.VIDEO_AUDIO && it.codec == null }
            .flatMap { it.conditions }
            .first { it.property == ProfileConditionValue.AUDIO_CHANNELS }
            .also { assertEquals(ProfileConditionType.LESS_THAN_EQUAL, it.condition) }
            .value!!
            .toInt()

    @Test
    fun `stereo on direct plays only the codecs the TV decodes`() {
        val codecs = profile(stereo = true).videoDirectPlayAudio()
        listOf("aac", "ac3", "eac3", "opus", "flac", "mp3").forEach { assertTrue(it, it in codecs) }
        listOf("truehd", "dts", "dca", "mlp").forEach { assertFalse(it, it in codecs) }
    }

    @Test
    fun `stereo on keeps PCM, which needs no decoder`() {
        val codecs = profile(stereo = true, decoders = emptySet()).videoDirectPlayAudio()
        assertTrue("pcm_s24le" in codecs)
        assertTrue("pcm_s16le" in codecs)
    }

    @Test
    fun `stereo on direct plays TrueHD and DTS when the TV can decode them`() {
        val codecs =
            profile(
                stereo = true,
                decoders = tvDecoders + MimeTypes.AUDIO_TRUEHD + MimeTypes.AUDIO_DTS,
            ).videoDirectPlayAudio()
        assertTrue("truehd" in codecs)
        assertTrue("dts" in codecs)
    }

    @Test
    fun `stereo on allows 7_1 direct play since the TV folds it to stereo`() {
        assertEquals(8, profile(stereo = true).maxVideoAudioChannels())
    }

    @Test
    fun `stereo on asks for at most 5_1 AAC when the server transcodes`() {
        val transcoding = profile(stereo = true).videoTranscoding()
        assertEquals("6", transcoding.maxAudioChannels)
        assertEquals("aac", transcoding.audioCodec.split(",").first())
        assertFalse("truehd" in transcoding.audioCodec.split(","))
    }

    @Test
    fun `stereo on still honours AC3 being turned off`() {
        val codecs = profile(stereo = true, ac3 = false).videoDirectPlayAudio()
        assertFalse("ac3" in codecs)
        assertFalse("eac3" in codecs)
        assertTrue("aac" in codecs)
    }

    @Test
    fun `stereo off keeps every codec for passthrough and leaves the channel count alone`() {
        val profile = profile(stereo = false)
        val codecs = profile.videoDirectPlayAudio()
        listOf("truehd", "dts", "ac3", "eac3").forEach { assertTrue(it, it in codecs) }
        assertEquals(8, profile.maxVideoAudioChannels())
        assertNotEquals("6", profile.videoTranscoding().maxAudioChannels)
    }

    @Test
    fun `every Jellyfin codec we list either needs a decoder or is PCM`() {
        val pcm = supportedAudioCodecs.filter { it.startsWith("pcm_") }
        val withoutDecoder = supportedAudioCodecs.filterNot { it in audioCodecDecoderMimeTypes || it in pcm }
        // MLP has no ExoPlayer decoder at all, so it is never direct played with stereo sound on
        assertEquals(listOf(Codec.Audio.MLP), withoutDecoder)
    }
}
