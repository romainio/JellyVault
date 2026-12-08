package tv.jellyvault.app.ui.preferences.external

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tv.jellyvault.app.R
import tv.jellyvault.app.catalog.external.KeyCheck
import tv.jellyvault.app.catalog.external.TraktKeyStore
import tv.jellyvault.app.preferences.AppPreference
import tv.jellyvault.app.preferences.advancedPreferences
import tv.jellyvault.app.util.JvDispatchers
import tv.jellyvault.app.util.configure
import tv.jellyvault.app.util.reset

@OptIn(ExperimentalCoroutinesApi::class)
class ExternalKeyControllerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = JvDispatchers.configure(testDispatcher)

    @After
    fun tearDown() = JvDispatchers.reset()

    private val store by lazy { TraktKeyStore(folder.newFile()) }
    private val checked = mutableListOf<String>()
    private var answer = KeyCheck.OK

    private fun TestScope.controller() =
        ExternalKeyController(
            store,
            {
                checked += it
                answer
            },
            this,
        )

    @Test
    fun a_new_key_is_saved_then_checked() =
        runTest(testDispatcher) {
            val controller = controller()
            controller.save("  0123456789abcdef0123  ")
            advanceUntilIdle()
            assertEquals("0123456789abcdef0123", store.key())
            assertEquals(listOf("0123456789abcdef0123"), checked)
            assertEquals(ExternalKeyState("•••• 0123", KeyStatus.CONNECTED), controller.state.value)
        }

    @Test
    fun a_refused_or_unreachable_key_says_so_and_stays_saved() =
        runTest(testDispatcher) {
            val controller = controller()
            answer = KeyCheck.REJECTED
            controller.save("0123456789abcdef0123")
            advanceUntilIdle()
            assertEquals(KeyStatus.REJECTED, controller.state.value.status)
            answer = KeyCheck.UNREACHABLE
            controller.start()
            advanceUntilIdle()
            assertEquals(KeyStatus.UNREACHABLE, controller.state.value.status)
            assertTrue(store.isSet)
        }

    @Test
    fun a_mistyped_key_is_not_saved_and_the_old_one_stays() =
        runTest(testDispatcher) {
            store.save("0123456789abcdef0123")
            val controller = controller()
            controller.save("0123 456789")
            advanceUntilIdle()
            assertEquals(KeyStatus.MALFORMED, controller.state.value.status)
            assertEquals("0123456789abcdef0123", store.key())
            assertTrue(checked.isEmpty())
        }

    @Test
    fun removing_the_key_turns_the_source_off_without_a_request() =
        runTest(testDispatcher) {
            store.save("0123456789abcdef0123")
            val controller = controller()
            controller.remove()
            advanceUntilIdle()
            assertEquals(ExternalKeyState(), controller.state.value)
            assertTrue(!store.isSet && checked.isEmpty())
        }

    @Test
    fun opening_settings_checks_a_saved_key_and_nothing_without_one() =
        runTest(testDispatcher) {
            val empty = controller()
            empty.start()
            advanceUntilIdle()
            assertEquals(ExternalKeyState(), empty.state.value)
            assertTrue(checked.isEmpty())
            store.save("0123456789abcdef0123")
            val saved = controller()
            saved.start()
            advanceUntilIdle()
            assertEquals(KeyStatus.CONNECTED, saved.state.value.status)
        }

    @Test
    fun both_keys_are_in_settings_catalog() {
        val catalog = advancedPreferences.first { it.title == R.string.catalog_settings }.preferences
        assertTrue(AppPreference.TraktKey in catalog)
        assertTrue(AppPreference.MdbListKey in catalog)
        assertEquals(R.string.trakt_key, ExternalSource.TRAKT.title)
        assertEquals(R.string.mdblist_key_explain, ExternalSource.MDBLIST.explain)
    }
}
