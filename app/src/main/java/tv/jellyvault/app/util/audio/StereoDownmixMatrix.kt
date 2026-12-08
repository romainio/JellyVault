package tv.jellyvault.app.util.audio

/**
 * Down-mix matrices used to turn 3 to 8 channel PCM into stereo for TVs that only have their own
 * speakers.
 *
 * Why not the standard down-mix: the ITU-R BS.775 / Dolby Lo/Ro coefficients put the centre
 * channel (where almost all dialogue lives) at 0.707 (-3 dB) next to full-level front and
 * surround channels. On thin TV speakers that buries speech under music and effects, and some TV
 * audio stacks do worse (they keep only FL/FR of a multichannel stream, so voices vanish). These
 * matrices keep the centre as loud as the fronts and turn the surrounds down instead.
 *
 * Input channel order is Android's canonical order (AudioFormat channel mask bit order), which is
 * what MediaCodec decoders and Media3's channel mapping hand to the audio sink:
 * - 3 ch: FL, FR, FC
 * - 4 ch: FL, FR, BL, BR (quad)
 * - 5 ch: FL, FR, FC, BL, BR
 * - 6 ch: FL, FR, FC, LFE, BL, BR (5.1)
 * - 7 ch: FL, FR, FC, LFE, BL, BR, BC (6.1)
 * - 8 ch: FL, FR, FC, LFE, BL, BR, SL, SR (7.1)
 *
 * Gains are linear amplitudes. Every row (output left, output right) is
 * `GLOBAL_SCALE * relative gain`, with these relative gains:
 *
 * | channel            | normal | voices boosted | ITU / Dolby Lo/Ro for comparison |
 * |--------------------|--------|----------------|----------------------------------|
 * | front L/R (own side)| 1.0   | 0.5            | 1.0                              |
 * | centre (both sides)| 1.0    | 1.3            | 0.707                            |
 * | surround L/R (5.1 BL/BR, 7.1 SL/SR) | 0.5 | 0.25 | 0.707                     |
 * | 7.1 back L/R       | 0.35   | 0.18           | 0.707 (folded with the sides)    |
 * | 6.1 back centre (both sides) | 0.35 | 0.18   | 0.5                              |
 * | LFE                | 0      | 0              | 0                                |
 *
 * So in the normal mix speech sits 3 dB higher relative to the fronts than in the standard
 * down-mix and 6 dB higher relative to the surrounds; "voices boosted" (night mode) puts the centre
 * 8 dB above the fronts. LFE is dropped like in the Dolby and ITU down-mixes: TV speakers cannot
 * play below ~80 Hz, so the LFE would only eat headroom and make the limiter pump.
 *
 * [GLOBAL_SCALE] = 0.7 keeps a full-scale centre-only signal at 0.7 per side (about the level a
 * standard down-mix gives it) while leaving headroom; louder in-phase peaks are caught by the
 * limiter in [StereoDownmixAudioProcessor], so the output never clips.
 */
object StereoDownmixMatrix {
    const val GLOBAL_SCALE = 0.7f

    private const val FRONT = 1f
    private const val CENTRE = 1f
    private const val SURROUND = 0.5f
    private const val BACK = 0.35f

    private const val BOOST_FRONT = 0.5f
    private const val BOOST_CENTRE = 1.3f
    private const val BOOST_SURROUND = 0.25f
    private const val BOOST_BACK = 0.18f

    /** Smallest and largest input layouts we know how to fold. */
    const val MIN_INPUT_CHANNELS = 3
    const val MAX_INPUT_CHANNELS = 8

    /**
     * Returns the 2 x [inputChannelCount] matrix, row-major: the first [inputChannelCount] values
     * are the gains of each input channel into the left output, the next ones into the right
     * output. Returns null for layouts that are already stereo (or mono) or that we do not know.
     */
    fun forChannelCount(
        inputChannelCount: Int,
        voicesBoosted: Boolean,
    ): FloatArray? {
        val f = if (voicesBoosted) BOOST_FRONT else FRONT
        val c = if (voicesBoosted) BOOST_CENTRE else CENTRE
        val s = if (voicesBoosted) BOOST_SURROUND else SURROUND
        val b = if (voicesBoosted) BOOST_BACK else BACK
        // Left row then right row, one column per input channel (see the channel order above)
        val rows: Pair<FloatArray, FloatArray> =
            when (inputChannelCount) {
                // FL, FR, FC
                3 -> floatArrayOf(f, 0f, c) to floatArrayOf(0f, f, c)

                // FL, FR, BL, BR
                4 -> floatArrayOf(f, 0f, s, 0f) to floatArrayOf(0f, f, 0f, s)

                // FL, FR, FC, BL, BR
                5 -> floatArrayOf(f, 0f, c, s, 0f) to floatArrayOf(0f, f, c, 0f, s)

                // FL, FR, FC, LFE, BL, BR
                6 -> floatArrayOf(f, 0f, c, 0f, s, 0f) to floatArrayOf(0f, f, c, 0f, 0f, s)

                // FL, FR, FC, LFE, BL, BR, BC
                7 -> floatArrayOf(f, 0f, c, 0f, s, 0f, b) to floatArrayOf(0f, f, c, 0f, 0f, s, b)

                // FL, FR, FC, LFE, BL (back), BR (back), SL (side), SR (side)
                8 -> floatArrayOf(f, 0f, c, 0f, b, 0f, s, 0f) to floatArrayOf(0f, f, c, 0f, 0f, b, 0f, s)

                else -> return null
            }
        return (rows.first + rows.second).also { matrix ->
            for (i in matrix.indices) matrix[i] *= GLOBAL_SCALE
        }
    }
}
