package tv.jellyvault.app.util.audio

/**
 * The stereo sound options as the audio pipeline sees them.
 *
 * One instance is shared by the player's audio sink pieces ([StereoDownmixAudioProcessor] and
 * [StereoOnlyAudioOutputProvider]). They read it each time the sink is (re)configured, which
 * happens on every new stream, so flipping these values and reloading the stream switches the
 * behaviour without rebuilding the player.
 */
class StereoDownmixSettings(
    enabled: Boolean = false,
    voicesBoosted: Boolean = false,
) {
    /** Down-mix everything to stereo PCM and never send a bitstream or multichannel PCM to the TV. */
    @Volatile
    var enabled: Boolean = enabled

    /** Use the night-mode matrix that pushes the centre (dialogue) channel further forward. */
    @Volatile
    var voicesBoosted: Boolean = voicesBoosted

    fun update(
        enabled: Boolean,
        voicesBoosted: Boolean,
    ) {
        this.enabled = enabled
        this.voicesBoosted = voicesBoosted
    }
}
