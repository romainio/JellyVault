package tv.jellyvault.app.ui.theme.jv

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The shared shimmer clock ticks only while a shimmer is on screen: loaded pictures cost no frames */
@Config(application = Application::class, sdk = [34])
@RunWith(RobolectricTestRunner::class)
class ShimmerClockTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun the_clock_runs_while_a_shimmer_shows_and_stops_after() {
        rule.mainClock.autoAdvance = false
        var loading by mutableStateOf(true)
        var clock: ShimmerClock? = null
        rule.setContent {
            ProvideShimmerClock {
                clock = LocalShimmerClock.current
                Box(Modifier.size(100.dp).shimmer(active = loading))
            }
        }
        rule.mainClock.advanceTimeBy(100)
        val start = clock!!.phase
        rule.mainClock.advanceTimeBy(400)
        assertNotEquals(start, clock!!.phase)

        loading = false
        rule.mainClock.advanceTimeBy(100)
        val stopped = clock!!.phase
        rule.mainClock.advanceTimeBy(400)
        assertEquals(stopped, clock!!.phase)
    }
}
