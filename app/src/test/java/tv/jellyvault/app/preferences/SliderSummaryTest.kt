package tv.jellyvault.app.preferences

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

/**
 * Slider summaries are written in the language of the context they are given (the settings screen's), not the
 * application's: with the app in English on a French TV, the slideshow duration reads "5 seconds", not "5,00 secondes".
 */
@Config(application = Application::class, sdk = [34])
@RunWith(RobolectricTestRunner::class)
class SliderSummaryTest {
    private fun context(locale: Locale): Context {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val config = Configuration(app.resources.configuration).apply { setLocale(locale) }
        return app.createConfigurationContext(config)
    }

    @Test
    fun `whole seconds read without decimals in the screen's language`() {
        assertEquals("5 seconds", AppPreference.SlideshowDuration.summary(context(Locale.ENGLISH), 5_000))
        assertEquals("5 secondes", AppPreference.SlideshowDuration.summary(context(Locale.FRENCH), 5_000))
        assertEquals("1 second", AppPreference.SlideshowDuration.summary(context(Locale.ENGLISH), 1_000))
    }

    @Test
    fun `fractions of a second keep their decimals with the language's separator`() {
        assertEquals("5.25 seconds", AppPreference.SlideshowDuration.summary(context(Locale.ENGLISH), 5_250))
        assertEquals("5,25 secondes", AppPreference.SlideshowDuration.summary(context(Locale.FRENCH), 5_250))
        assertEquals("0.50 seconds", AppPreference.ControllerTimeout.summary(context(Locale.ENGLISH), 500))
    }
}
