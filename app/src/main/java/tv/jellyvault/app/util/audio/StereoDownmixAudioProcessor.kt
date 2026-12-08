package tv.jellyvault.app.util.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.StreamMetadata
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import timber.log.Timber
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Folds 3 to 8 channel PCM down to stereo with [StereoDownmixMatrix] when the stereo sound option
 * is on, then runs a peak limiter so the sum of several loud channels can never clip.
 *
 * It sits in ExoPlayer's [androidx.media3.exoplayer.audio.DefaultAudioSink] chain, after the
 * sink's own conversion to 16-bit PCM, so it sees every decoded stream (MediaCodec or FFmpeg)
 * and the AudioTrack it feeds is always opened as plain stereo.
 *
 * Stereo and mono input, or the option being off, leave the processor inactive (zero cost).
 */
@OptIn(UnstableApi::class)
class StereoDownmixAudioProcessor(
    private val settings: StereoDownmixSettings,
) : BaseAudioProcessor() {
    private var matrix: FloatArray = FloatArray(0)
    private var inputChannels = 0

    // Limiter state: the gain applied to the current frame, 1 = untouched
    private var limiterGain = 1f
    private var releaseCoefficient = 0f

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        val channels = inputAudioFormat.channelCount
        if (!settings.enabled ||
            channels < StereoDownmixMatrix.MIN_INPUT_CHANNELS ||
            channels > StereoDownmixMatrix.MAX_INPUT_CHANNELS
        ) {
            return AudioFormat.NOT_SET
        }
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            // The sink converts to 16-bit before us unless float output is on, which we never enable
            Timber.w("Stereo down-mix skipped, unexpected PCM encoding %s", inputAudioFormat.encoding)
            return AudioFormat.NOT_SET
        }
        val voicesBoosted = settings.voicesBoosted
        matrix = StereoDownmixMatrix.forChannelCount(channels, voicesBoosted) ?: return AudioFormat.NOT_SET
        inputChannels = channels
        releaseCoefficient = releaseCoefficient(inputAudioFormat.sampleRate)
        Timber.i(
            "Stereo down-mix: %d ch -> 2 ch at %d Hz (voices boosted=%s)",
            channels,
            inputAudioFormat.sampleRate,
            voicesBoosted,
        )
        return AudioFormat(inputAudioFormat.sampleRate, 2, inputAudioFormat.encoding)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val float = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        // Media3 hands PCM over in native order (little endian on Android); make sure we read it so
        inputBuffer.order(ByteOrder.nativeOrder())
        val inBytesPerFrame = inputAudioFormat.bytesPerFrame
        val frames = inputBuffer.remaining() / inBytesPerFrame
        val output = replaceOutputBuffer(frames * outputAudioFormat.bytesPerFrame)
        val channels = inputChannels
        val matrix = matrix
        val samples = FloatArray(channels)
        var gain = limiterGain
        repeat(frames) {
            for (ch in 0 until channels) {
                samples[ch] =
                    if (float) inputBuffer.getFloat() else inputBuffer.getShort() / SHORT_SCALE
            }
            var left = 0f
            var right = 0f
            for (ch in 0 until channels) {
                left += samples[ch] * matrix[ch]
                right += samples[ch] * matrix[channels + ch]
            }
            // Peak limiter: instant attack (the gain drops on the very frame that would exceed the
            // ceiling, so nothing ever goes above it), smooth release so it does not pump.
            val peak = max(abs(left), abs(right))
            val target = if (peak > LIMITER_CEILING) LIMITER_CEILING / peak else 1f
            gain =
                if (target < gain) {
                    target
                } else {
                    gain + (target - gain) * releaseCoefficient
                }
            left *= gain
            right *= gain
            if (float) {
                output.putFloat(left)
                output.putFloat(right)
            } else {
                output.putShort(toShort(left))
                output.putShort(toShort(right))
            }
        }
        limiterGain = gain
        output.flip()
    }

    override fun onFlush(streamMetadata: StreamMetadata) {
        limiterGain = 1f
    }

    override fun onReset() {
        limiterGain = 1f
        matrix = FloatArray(0)
        inputChannels = 0
    }

    companion object {
        /** Ceiling of the limiter, just under full scale (about -0.3 dBFS). */
        const val LIMITER_CEILING = 0.966f

        /** How fast the limiter lets the gain come back after a peak. */
        private const val RELEASE_SECONDS = 0.15

        private const val SHORT_SCALE = 32768f

        private fun releaseCoefficient(sampleRate: Int): Float = (1.0 - exp(-1.0 / (RELEASE_SECONDS * sampleRate))).toFloat()

        private fun toShort(value: Float): Short =
            (value * SHORT_SCALE).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
}
