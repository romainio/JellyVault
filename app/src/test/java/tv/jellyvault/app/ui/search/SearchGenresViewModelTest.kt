package tv.jellyvault.app.ui.search

import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tv.jellyvault.app.catalog.CatalogGenre
import tv.jellyvault.app.catalog.GENRE_FIXED_ORDER
import tv.jellyvault.app.catalog.GenreArt
import tv.jellyvault.app.catalog.taste.TasteAffinityStore
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.data.ServerRepository
import tv.jellyvault.app.data.model.JellyfinUser
import tv.jellyvault.app.util.JvDispatchers
import tv.jellyvault.app.util.configure
import tv.jellyvault.app.util.reset
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class SearchGenresViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()
    private val userId = UUID.randomUUID()
    private val servers = mockk<ServerRepository>()
    private val art = GenreArt(fetch = { emptyList() }, now = { 0L })

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        JvDispatchers.configure(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        JvDispatchers.reset()
    }

    private fun signedIn() {
        every { servers.currentUser } returns JellyfinUser(id = userId, name = "u", serverId = UUID.randomUUID(), accessToken = "t")
    }

    @Test
    fun the_saved_taste_puts_favourite_genres_first() =
        runTest(dispatcher) {
            signedIn()
            val store = TasteAffinityStore(folder.root)
            store.save(userId, mapOf(10752 to 1.0, 80 to 0.6))
            val viewModel = SearchGenresViewModel(art, SearchGenreKind(), store, servers)
            assertEquals(listOf(CatalogGenre.WAR, CatalogGenre.CRIME), viewModel.genres.value!!.take(2))
            assertEquals(22, viewModel.genres.value!!.size)
        }

    @Test
    fun no_taste_keeps_the_fixed_order() =
        runTest(dispatcher) {
            every { servers.currentUser } returns null
            val viewModel = SearchGenresViewModel(art, SearchGenreKind(), TasteAffinityStore(folder.root), servers)
            assertEquals(GENRE_FIXED_ORDER.filterNot { it.seriesOnly }, viewModel.genres.value)
        }

    @Test
    fun the_kind_switches_the_genres_and_is_remembered_for_the_next_visit() =
        runTest(dispatcher) {
            signedIn()
            val store = TasteAffinityStore(folder.root)
            val memory = SearchGenreKind()
            val first = SearchGenresViewModel(art, memory, store, servers)
            first.setKind(TmdbMediaType.TV)
            assertEquals(23, first.genres.value!!.size)
            // Back on the search page later in the session: still series
            val second = SearchGenresViewModel(art, memory, store, servers)
            assertEquals(TmdbMediaType.TV, second.kind.value)
            assertEquals(23, second.genres.value!!.size)
        }
}
