package tv.jellyvault.app.util.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class StreamDecisionSummaryTest {
    private val url =
        "/videos/b615/master.m3u8?DeviceId=abc&MediaSourceId=b615&VideoCodec=hevc,h264&AudioCodec=aac" +
            "&AudioStreamIndex=1&VideoBitrate=99808000&AudioBitrate=192000&AudioChannels=2" +
            "&api_key=secret-token&TranscodeReasons=AudioCodecNotSupported,AudioChannelsNotSupported"

    @Test
    fun `keeps the codecs, channels and reasons`() {
        assertEquals(
            "VideoCodec=hevc,h264, AudioCodec=aac, AudioStreamIndex=1, AudioChannels=2, " +
                "TranscodeReasons=AudioCodecNotSupported,AudioChannelsNotSupported",
            transcodeUrlSummary(url),
        )
    }

    @Test
    fun `never logs the access token`() {
        assertFalse("secret-token" in transcodeUrlSummary(url))
        assertFalse("api_key" in transcodeUrlSummary(url))
    }

    @Test
    fun `direct play has no transcoding url`() {
        assertEquals("untouched", transcodeUrlSummary(null))
    }
}
