package tv.jellyvault.app.preferences

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.jellyvault.app.R

class StereoSoundPreferenceTest {
    /** Preferences as saved by a version that only had "Always downmix to stereo" switched on. */
    private val savedByOldVersion: ByteArray =
        AppPreferences
            .getDefaultInstance()
            .updatePlaybackOverrides {
                ac3Supported = true
                downmixStereo = true
            }.toByteArray()

    @Test
    fun `the old downmix switch carries over to stereo sound`() {
        val prefs = AppPreferences.parseFrom(savedByOldVersion)
        assertTrue(AppPreference.DownMixStereo.getter(prefs))
        assertFalse(AppPreference.DialogueBoost.getter(prefs))
    }

    @Test
    fun `stereo sound is off by default and voices boost too`() {
        assertFalse(AppPreference.DownMixStereo.defaultValue)
        assertFalse(AppPreference.DialogueBoost.defaultValue)
        assertFalse(AppPreference.DownMixStereo.getter(AppPreferences.getDefaultInstance()))
    }

    @Test
    fun `turning stereo sound on switches off prefer AC3 for surround`() {
        val prefs =
            AppPreferences
                .getDefaultInstance()
                .updateExperimentalPreferences { preferAc3Surround = true }
        val on = AppPreference.DownMixStereo.setter(prefs, true)
        assertTrue(on.playbackPreferences.overrides.downmixStereo)
        assertFalse(on.experimentalPreferences.preferAc3Surround)
    }

    @Test
    fun `turning stereo sound off keeps voices boost for next time`() {
        val prefs =
            AppPreferences
                .getDefaultInstance()
                .withStereoSound(true)
                .updatePlaybackOverrides { dialogueBoost = true }
        val off = prefs.withStereoSound(false)
        assertFalse(off.playbackPreferences.overrides.downmixStereo)
        assertTrue(off.playbackPreferences.overrides.dialogueBoost)
    }

    @Test
    fun `stereo sound sits in the main playback settings with voices boost under it`() {
        val playback = basicPreferences.first { it.title == R.string.playback }
        assertTrue(AppPreference.DownMixStereo in playback.preferences)
        val boost = playback.conditionalPreferences.single { AppPreference.DialogueBoost in it.preferences }
        assertFalse(boost.condition(AppPreferences.getDefaultInstance()))
        assertTrue(boost.condition(AppPreferences.getDefaultInstance().withStereoSound(true)))
        // Not repeated in the ExoPlayer options any more
        assertEquals(
            0,
            ExoPlayerPreferences.flatMap { it.preferences }.count { it == AppPreference.DownMixStereo },
        )
    }
}
