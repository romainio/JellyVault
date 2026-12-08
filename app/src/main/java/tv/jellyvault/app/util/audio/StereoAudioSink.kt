package tv.jellyvault.app.util.audio

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioOutputProvider
import androidx.media3.exoplayer.audio.AudioTrackAudioOutputProvider
import androidx.media3.exoplayer.audio.DefaultAudioSink

/**
 * Builds ExoPlayer's audio sink with the stereo sound option wired in: the
 * [StereoOnlyAudioOutputProvider] stops passthrough/offload and the [StereoDownmixAudioProcessor]
 * folds multichannel PCM to stereo. With the option off it behaves like the stock sink.
 *
 * Float output stays as the renderers factory asks (off by default in this app): with float output
 * on, Media3 skips the audio processors for high resolution PCM, which would bypass the down-mix.
 */
@OptIn(UnstableApi::class)
fun buildStereoAwareAudioSink(
    context: Context,
    settings: StereoDownmixSettings,
    enableFloatOutput: Boolean,
    enableAudioOutputPlaybackParameters: Boolean,
    outputProvider: AudioOutputProvider = AudioTrackAudioOutputProvider.Builder(context).build(),
): DefaultAudioSink =
    DefaultAudioSink
        .Builder(context)
        .setEnableFloatOutput(enableFloatOutput)
        .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParameters)
        .setAudioProcessors(arrayOf(StereoDownmixAudioProcessor(settings)))
        .setAudioOutputProvider(
            StereoOnlyAudioOutputProvider(outputProvider, settings),
        ).build()
