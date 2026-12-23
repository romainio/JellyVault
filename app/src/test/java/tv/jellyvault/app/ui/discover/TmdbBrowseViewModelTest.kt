package tv.jellyvault.app.ui.discover

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import tv.jellyvault.app.catalog.BrowseRowKind
import tv.jellyvault.app.catalog.BrowseTarget
import tv.jellyvault.app.catalog.CatalogGenre
import tv.jellyvault.app.catalog.CatalogRepository
import tv.jellyvault.app.catalog.CatalogSaga
import tv.jellyvault.app.catalog.CatalogStudio
import tv.jellyvault.app.catalog.LongRowCards
import tv.jellyvault.app.catalog.MediaCard
import tv.jellyvault.app.catalog.RowDedupe
import tv.jellyvault.app.catalog.RowGroup
import tv.jellyvault.app.catalog.library.TmdbKey
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.services.NavigationManager
import tv.jellyvault.app.ui.nav.Destination
import tv.jellyvault.app.ui.util.StringStringProvider
import tv.jellyvault.app.util.HomeRowLoadingState
import tv.jellyvault.app.util.JvDispatchers
import tv.jellyvault.app.util.configure
import tv.jellyvault.app.util.reset
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class TmdbBrowseViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val catalog = mockk<CatalogRepository>()

    private fun card(id: Int) = MediaCard.Remote(TmdbItem(id, TmdbMediaType.MOVIE, "T$id", null, "/p.jpg", null, null, null, emptyList()))

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        JvDispatchers.configure(dispatcher)
        coEvery { catalog.queryRow(any(), any(), any(), any()) } returns listOf(card(1))
        coEvery { catalog.longRow(any(), any()) } returns LongRowCards(listOf(card(1)), hasMore = false)
        coEvery { catalog.queryPage(any(), any()) } returns (listOf(card(2)) to 1)
        coEvery { catalog.sagaRow(any()) } returns listOf(card(3), card(4))
        coEvery { catalog.collectionRow(any()) } returns listOf(card(5))
        coEvery { catalog.collectionName(any()) } returns "Toy Story - Saga"
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        JvDispatchers.reset()
    }

    private fun vm() =
        TmdbBrowseViewModel(catalog, mockk(relaxed = true), mockk(relaxed = true)).also {
            it.today =
                { LocalDate.of(2026, 9, 27) }
        }

    @Test
    fun genre_page_loads_its_first_rows_then_the_next_ones_and_the_grid() {
        val vm = vm()
        vm.init(BrowseTarget.Genre(CatalogGenre.ANIMATION, TmdbMediaType.MOVIE))

        fun loaded() = vm.rows.value.count { it is HomeRowLoadingState.Success }
        assertTrue(vm.rows.value.size > 20)
        assertEquals(5, loaded())
        vm.onVisibleRow(8)
        assertEquals(12, loaded())
        assertEquals(
            1,
            vm.grid.value!!
                .items.value.size,
        )
    }

    @Test
    fun a_shortcut_starts_the_page_at_its_part_without_loading_the_rows_above() {
        val vm = vm()
        vm.init(BrowseTarget.Genre(CatalogGenre.DRAMA, TmdbMediaType.MOVIE))
        val all = vm.rows.value.size
        assertEquals(listOf(RowGroup.HIGHLIGHTS, RowGroup.THEMES, RowGroup.STUDIOS, RowGroup.COUNTRIES, RowGroup.DECADES), vm.groups.value)
        assertEquals(RowGroup.HIGHLIGHTS, vm.selectedGroup.value)
        vm.showGroup(RowGroup.DECADES)
        assertEquals(RowGroup.DECADES, vm.selectedGroup.value)
        assertEquals(5, vm.rows.value.size)
        assertTrue(vm.rows.value.all { it is HomeRowLoadingState.Success })
        coVerify(exactly = 10) { catalog.longRow(any(), any()) }
        vm.showGroup(RowGroup.HIGHLIGHTS)
        assertEquals(all, vm.rows.value.size)
    }

    @Test
    fun a_row_leaves_out_what_the_rows_of_its_kind_above_show() {
        val excluded = mutableListOf<Pair<RowDedupe, Set<Int>>>()
        var next = 0
        coEvery { catalog.longRow(any(), any()) } answers {
            excluded += firstArg<BrowseRowKind.LongRow>().dedupe to secondArg<Set<TmdbKey>>().map { it.tmdbId }.toSet()
            LongRowCards(listOf(card(++next)), hasMore = false)
        }
        val vm = vm()
        vm.init(BrowseTarget.Genre(CatalogGenre.DRAMA, TmdbMediaType.MOVIE))
        // Three highlights, then themes that only avoid each other
        assertEquals(listOf(emptySet(), setOf(1), setOf(1, 2), emptySet(), setOf(4)), excluded.map { it.second })
    }

    @Test
    fun a_failed_row_does_not_hold_the_next_ones() {
        var calls = 0
        coEvery { catalog.longRow(any(), any()) } answers {
            if (++calls == 1) throw IllegalStateException("down")
            LongRowCards(listOf(card(calls)), hasMore = false)
        }
        val vm = vm()
        vm.init(BrowseTarget.Genre(CatalogGenre.DRAMA, TmdbMediaType.MOVIE))
        assertTrue(vm.rows.value[0] is HomeRowLoadingState.Error)
        assertEquals(4, vm.rows.value.count { it is HomeRowLoadingState.Success })
    }

    @Test
    fun see_more_opens_the_row_on_screen_even_after_a_hidden_one() {
        var calls = 0
        coEvery { catalog.longRow(any(), any()) } answers {
            // The second row of the page is too short to show
            LongRowCards(if (++calls == 2) emptyList() else listOf(card(calls)), hasMore = calls != 2)
        }
        val navigation = mockk<NavigationManager>(relaxed = true)
        val vm = TmdbBrowseViewModel(catalog, navigation, mockk(relaxed = true)).also { it.today = { LocalDate.of(2026, 9, 27) } }
        vm.init(BrowseTarget.Genre(CatalogGenre.DRAMA, TmdbMediaType.MOVIE))
        assertTrue((vm.rows.value[1] as HomeRowLoadingState.Success).showViewMore)
        vm.openRow(1)
        verify { navigation.navigateTo(Destination.TmdbBrowse(BrowseTarget.GenreRow(CatalogGenre.DRAMA, TmdbMediaType.MOVIE, 2))) }
    }

    @Test
    fun see_more_is_a_grid_of_every_title_of_the_row() {
        coEvery { catalog.longRowPage(any(), any()) } returns (listOf(card(7), card(8)) to 1)
        val vm = vm()
        vm.init(BrowseTarget.GenreRow(CatalogGenre.DRAMA, TmdbMediaType.MOVIE, 3))
        assertTrue(vm.rows.value.isEmpty())
        assertTrue(vm.groups.value.isEmpty())
        assertEquals(
            2,
            vm.grid.value!!
                .items.value.size,
        )
    }

    @Test
    fun empty_rows_are_left_out_so_the_remote_can_move_past_them() {
        coEvery { catalog.queryRow(any(), any(), any(), any()) } returns emptyList()
        val vm = vm()
        vm.init(BrowseTarget.Studio(CatalogStudio.PIXAR))
        // The 4 query rows loaded empty: the first row on screen is the first saga
        val first = vm.rows.value.first() as HomeRowLoadingState.Success
        assertEquals(StringStringProvider("Toy Story"), first.title)
        assertEquals(5, vm.rows.value.size)
        // Row 1 on screen is spec 5: the rows after it start loading
        vm.onVisibleRow(1)
        assertEquals(5, vm.rows.value.count { it is HomeRowLoadingState.Success })
    }

    @Test
    fun saga_has_one_row_and_no_grid() {
        val vm = vm()
        vm.init(BrowseTarget.Saga(CatalogSaga.TOY_STORY))
        assertNull(vm.grid.value)
        assertEquals(2, (vm.rows.value.single() as HomeRowLoadingState.Success).items.size)
    }

    @Test
    fun init_twice_with_the_same_target_does_not_reload() {
        val vm = vm()
        val target = BrowseTarget.Studio(CatalogStudio.PIXAR)
        vm.init(target)
        vm.init(target)
        // Popular, new, top rated, classics, then the first saga
        coVerify(exactly = 4) { catalog.queryRow(any(), any(), any(), any()) }
        coVerify(exactly = 1) { catalog.collectionRow(10194) }
        assertNotNull(vm.grid.value)
    }

    @Test
    fun studio_saga_rows_take_the_tmdb_collection_name() {
        val vm = vm()
        vm.init(BrowseTarget.Studio(CatalogStudio.PIXAR))
        val saga = vm.rows.value[4] as HomeRowLoadingState.Success
        assertEquals(StringStringProvider("Toy Story"), saga.title)
        assertEquals(1, saga.items.size)
    }
}
