package tv.jellyvault.app.util.audio

import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioOutputProvider
import androidx.media3.exoplayer.audio.AudioOutputProvider.FormatConfig
import androidx.media3.exoplayer.audio.AudioOutputProvider.FormatSupport
import androidx.media3.exoplayer.audio.ForwardingAudioOutputProvider

/**
 * Hides the TV's passthrough and offload abilities while the stereo sound option is on.
 *
 * Android TVs report AC3/E-AC3 (and often DTS) as "direct playback" encodings even on their
 * built-in speakers, so by default ExoPlayer sends those bitstreams untouched to the TV's own
 * decoder, which then down-mixes them however it likes and our down-mix never runs. Claiming that
 * only PCM can be played makes ExoPlayer decode every track to PCM, where
 * [StereoDownmixAudioProcessor] folds it to stereo. Offload is refused too, because offloaded audio
 * skips the audio processors as well.
 *
 * When the option is off every call goes straight to the real provider.
 */
@OptIn(UnstableApi::class)
class StereoOnlyAudioOutputProvider(
    delegate: AudioOutputProvider,
    private val settings: StereoDownmixSettings,
) : ForwardingAudioOutputProvider(delegate) {
    override fun getFormatSupport(formatConfig: FormatConfig): FormatSupport {
        val support = super.getFormatSupport(formatConfig)
        if (!settings.enabled) return support
        return stereoOnly(formatConfig.format.sampleMimeType, support)
    }

    companion object {
        /** What the provider reports for a format while the stereo sound option is on. */
        fun stereoOnly(
            sampleMimeType: String?,
            support: FormatSupport,
        ): FormatSupport =
            if (sampleMimeType == MimeTypes.AUDIO_RAW) {
                FormatSupport
                    .Builder()
                    .setFormatSupportLevel(support.supportLevel)
                    .build()
            } else {
                FormatSupport.UNSUPPORTED
            }
    }
}
