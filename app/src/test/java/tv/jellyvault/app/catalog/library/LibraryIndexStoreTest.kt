package tv.jellyvault.app.catalog.library

import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import tv.jellyvault.app.catalog.tmdb.TmdbCredential
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.data.ServerRepository
import tv.jellyvault.app.data.model.JellyfinUser
import java.util.UUID
import kotlin.io.path.createTempDirectory

/**
 * Owned marks from the first second of a launch: the last index is read from disk while the library is listed again
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LibraryIndexStoreTest {
    private val dir = createTempDirectory("library-index").toFile()
    private val user = JellyfinUser(id = UUID.randomUUID(), name = "u", serverId = UUID.randomUUID(), accessToken = "t")

    @After
    fun tearDown() {
        dir.deleteRecursively()
    }

    @Test
    fun round_trip() {
        val store = LibraryIndexStore(dir)
        val index = mapOf(TmdbKey(TmdbMediaType.MOVIE, 1) to UUID.randomUUID(), TmdbKey(TmdbMediaType.TV, 1) to UUID.randomUUID())
        store.write(user.id, index)
        assertEquals(index, store.read(user.id))
        assertEquals(null, store.read(UUID.randomUUID()))
    }

    @Test
    fun the_stored_index_is_there_before_the_library_answers() =
        runTest {
            val movieId = UUID.randomUUID()
            val store = LibraryIndexStore(dir)
            store.write(user.id, mapOf(TmdbKey(TmdbMediaType.MOVIE, 7) to movieId))
            val gate = CompletableDeferred<Unit>()
            val fresh = BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.MOVIE, providerIds = mapOf("Tmdb" to "8"))
            val source =
                object : LibraryItemSource {
                    override suspend fun fetchProviderIdPage(
                        kind: BaseItemKind,
                        startIndex: Int,
                        limit: Int,
                    ): ProviderIdPage {
                        gate.await()
                        val items = if (kind == BaseItemKind.MOVIE) listOf(fresh) else emptyList()
                        return ProviderIdPage(items, items.size)
                    }

                    override suspend fun fetchItems(ids: List<UUID>): List<BaseItemDto> = emptyList()

                    override suspend fun requestLibraryScan(): Boolean = false
                }
            val repository = mockk<ServerRepository> { every { currentUserFlow } returns MutableStateFlow(user) }
            val index = LibraryIndex(source, repository, backgroundScope, TmdbCredential { "token" }, store)
            runCurrent()
            // The server has not answered yet
            assertEquals(mapOf(TmdbKey(TmdbMediaType.MOVIE, 7) to movieId), index.awaitIndex(timeoutMs = 10))

            gate.complete(Unit)
            runCurrent()
            assertEquals(mapOf(TmdbKey(TmdbMediaType.MOVIE, 8) to fresh.id), index.index.value)
            // Kept for the next launch
            assertEquals(index.index.value, store.read(user.id))
        }
}
