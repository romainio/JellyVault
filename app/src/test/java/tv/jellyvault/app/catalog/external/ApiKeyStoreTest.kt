package tv.jellyvault.app.catalog.external

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ApiKeyStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun a_saved_key_is_read_back_on_the_next_launch() {
        val file = File(folder.root, "no_backup/trakt_key")
        TraktKeyStore(file).save("  abc123def456  ")
        val again = TraktKeyStore(file)
        assertEquals("abc123def456", again.key())
        assertTrue(again.isSet)
    }

    @Test
    fun saving_nothing_removes_the_key_and_its_file() {
        val file = File(folder.root, "mdblist_key")
        val store = MdbListKeyStore(file)
        store.save("abcdefghijklmnop")
        store.save("")
        assertFalse(file.exists())
        assertFalse(store.isSet)
        assertEquals("", store.changes.value)
    }

    @Test
    fun no_file_means_no_key() {
        assertFalse(TraktKeyStore(File(folder.root, "missing")).isSet)
    }

    @Test
    fun keys_mangled_by_the_keyboard_are_spotted() {
        assertTrue(ApiKeyStore.looksValid("0123456789abcdef0123456789abcdef"))
        assertFalse(ApiKeyStore.looksValid("0123 4567 89ab"))
        assertFalse(ApiKeyStore.looksValid("clé-très-longue"))
        assertFalse(ApiKeyStore.looksValid("short"))
    }
}
