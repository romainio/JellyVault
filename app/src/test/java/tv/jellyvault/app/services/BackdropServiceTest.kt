package tv.jellyvault.app.services

import android.app.Application
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tv.jellyvault.app.util.JvDispatchers
import tv.jellyvault.app.util.configure
import tv.jellyvault.app.util.reset

/**
 * The backdrop follows the focus only once it settles: moving along a home row must not redraw it on every press
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Config(application = Application::class, sdk = [34])
@RunWith(RobolectricTestRunner::class)
class BackdropServiceTest {
    private val dispatcher = StandardTestDispatcher()
    private val service = BackdropService(mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true))

    @Before
    fun setUp() {
        JvDispatchers.configure(dispatcher)
    }

    @After
    fun tearDown() {
        JvDispatchers.reset()
    }

    @Test
    fun fast_moves_emit_once_with_the_last_picture() =
        runTest(dispatcher) {
            val emitted = mutableListOf<String?>()
            val collector = launch { service.backdropFlow.collect { emitted += it.imageUrl } }
            runCurrent()
            (1..5).forEach { i ->
                launch { service.submit("item$i", "url$i") }
                advanceTimeBy(50)
            }
            advanceUntilIdle()
            assertEquals(listOf(null, "url5"), emitted)
            collector.cancel()
        }

    @Test
    fun coming_back_to_the_shown_title_keeps_its_picture() =
        runTest(dispatcher) {
            launch { service.submit("a", "urlA") }
            advanceUntilIdle()
            launch { service.submit("b", "urlB") }
            advanceTimeBy(50)
            launch { service.submit("a", "urlA") }
            advanceUntilIdle()
            assertEquals("urlA", service.backdropFlow.value.imageUrl)
        }

    @Test
    fun a_clear_cancels_the_pending_picture() =
        runTest(dispatcher) {
            launch { service.submit("a", "urlA") }
            advanceTimeBy(50)
            service.clearBackdrop()
            advanceUntilIdle()
            assertEquals(BackdropResult.NONE, service.backdropFlow.value)
        }
}
