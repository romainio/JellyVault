package tv.jellyvault.app.ui.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import timber.log.Timber
import tv.jellyvault.app.catalog.BrowseRowKind
import tv.jellyvault.app.catalog.BrowseRowSpec
import tv.jellyvault.app.catalog.BrowseTarget
import tv.jellyvault.app.catalog.CatalogFilter
import tv.jellyvault.app.catalog.CatalogRepository
import tv.jellyvault.app.catalog.RowGroup
import tv.jellyvault.app.catalog.browseRow
import tv.jellyvault.app.catalog.browseRows
import tv.jellyvault.app.catalog.collectionRowName
import tv.jellyvault.app.catalog.gridQuery
import tv.jellyvault.app.catalog.key
import tv.jellyvault.app.catalog.toBaseItem
import tv.jellyvault.app.data.model.BaseItem
import tv.jellyvault.app.services.BackdropService
import tv.jellyvault.app.services.NavigationManager
import tv.jellyvault.app.ui.launchIO
import tv.jellyvault.app.ui.nav.Destination
import tv.jellyvault.app.ui.util.StringStringProvider
import tv.jellyvault.app.util.HomeRowLoadingState
import java.time.LocalDate
import javax.inject.Inject

/**
 * A genre, studio, network or saga page: themed rows loaded as the page scrolls, then the full grid
 */
@HiltViewModel
class TmdbBrowseViewModel
    @Inject
    constructor(
        private val catalogRepository: CatalogRepository,
        val navigationManager: NavigationManager,
        private val backdropService: BackdropService,
    ) : ViewModel() {
        /** One state per row spec, empty rows included */
        private val _rows = MutableStateFlow<List<HomeRowLoadingState>>(emptyList())

        /** The spec of the first row on the page: a shortcut at the top of a genre page starts it at another part */
        private val firstSpec = MutableStateFlow(0)

        /**
         * The rows on screen: a row that loaded empty (a studio's "top rated" that only repeated its popular titles) is left
         * out, as a zero-height row in the list stopped the remote from moving down past it
         */
        val rows: StateFlow<List<HomeRowLoadingState>> =
            combine(_rows, firstSpec) { states, first -> states.drop(first).filterNot { it.isEmptyRow() } }
                .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

        private val _groups = MutableStateFlow<List<RowGroup>>(emptyList())

        /** The parts of a genre page, empty on the other pages */
        val groups: StateFlow<List<RowGroup>> = _groups

        private val _selectedGroup = MutableStateFlow<RowGroup?>(null)

        /** The part the page starts at */
        val selectedGroup: StateFlow<RowGroup?> = _selectedGroup

        private val _grid = MutableStateFlow<TmdbGridPager?>(null)

        /** The full grid under the rows, null for a saga */
        val grid: StateFlow<TmdbGridPager?> = _grid

        internal var today: () -> LocalDate = LocalDate::now

        private var target: BrowseTarget? = null
        private var specs: List<BrowseRowSpec> = emptyList()
        private val loader = LazyRowLoader()
        private val semaphore = Semaphore(DiscoverViewModel.MAX_CONCURRENT_ROWS)
        private var lastVisible = 0

        /** Bumped on every reload so rows loaded with the previous settings are never written into the new list */
        private var generation = 0

        /** What each loaded row of a genre page shows, for the rows that must not repeat it */
        private var shownTitles = ShownTitles()

        /** The catalog limits the rows were loaded with: coming back after changing them reloads the page */
        private var loadedWith: CatalogFilter? = null

        fun init(target: BrowseTarget) {
            if (this.target == target && loadedWith == CatalogFilter.current) return
            this.target = target
            loadedWith = CatalogFilter.current
            generation++
            loader.reset()
            lastVisible = 0
            shownTitles = ShownTitles()
            specs = browseRows(target, today())
            firstSpec.value = 0
            _groups.value = specs.mapNotNull { it.group }.distinct()
            _selectedGroup.value = _groups.value.firstOrNull()
            _rows.value = specs.map { HomeRowLoadingState.Pending(it.title) }
            _grid.value = gridPager(target)?.also { it.start() }
            loadVisible()
        }

        private fun gridPager(target: BrowseTarget): TmdbGridPager? {
            if (target is BrowseTarget.GenreRow) {
                val row = browseRow(target, today())?.kind as? BrowseRowKind.LongRow ?: return null
                return TmdbGridPager(viewModelScope) { page -> catalogRepository.longRowPage(row, page) }
            }
            return gridQuery(target)?.let { query ->
                TmdbGridPager(viewModelScope) { page -> catalogRepository.queryPage(query, page) }
            }
        }

        /**
         * Start the page at [group]: the rows above it leave the page, so nothing has to load before its first row
         */
        fun showGroup(group: RowGroup) {
            val first = specs.indexOfFirst { it.group == group }
            if (first < 0 || first == firstSpec.value) return
            _selectedGroup.value = group
            firstSpec.value = first
            lastVisible = first
            loadVisible()
        }

        /** "See more" of the row [index] on screen */
        fun openRow(index: Int) {
            val target = target as? BrowseTarget.Genre ?: return
            val spec = shownSpecs().getOrNull(index) ?: return
            navigationManager.navigateTo(Destination.TmdbBrowse(BrowseTarget.GenreRow(target.genre, target.mediaType, spec)))
        }

        /** The specs of the rows on screen, in order */
        private fun shownSpecs() = _rows.value.indices.filter { it >= firstSpec.value && !_rows.value[it].isEmptyRow() }

        /**
         * The page shows rows up to [index]: load the ones coming next
         */
        fun onVisibleRow(index: Int) {
            // [index] counts the rows on screen: find its spec, past the empty rows left out
            lastVisible = maxOf(lastVisible, shownSpecs().getOrElse(index) { specs.lastIndex })
            loadVisible()
        }

        /**
         * Reload the rows that failed, and the grid page that failed
         */
        fun retry() {
            specs.indices.filter { _rows.value.getOrNull(it) is HomeRowLoadingState.Error }.forEach(::launchRow)
            _grid.value?.let { if (it.error.value != null) it.retry() }
        }

        fun updateBackdrop(item: BaseItem) {
            viewModelScope.launch { backdropService.submit(item) }
        }

        private fun loadVisible() = loader.next(lastVisible, specs.size, firstSpec.value).forEach(::launchRow)

        private fun launchRow(index: Int) {
            val spec = specs[index]
            val loading = generation
            _rows.update { rows -> rows.toMutableList().also { it[index] = HomeRowLoadingState.Loading(spec.title) } }
            val kind = spec.kind
            // Registered before the row loads: the rows launched after it wait for its titles
            val turn = (kind as? BrowseRowKind.LongRow)?.let { shownTitles.turn(index, it.dedupe) }
            viewModelScope.launchIO {
                // Outside the semaphore: a waiting row must not take the place of the one it waits for
                val alreadyShown = turn?.alreadyShown().orEmpty()
                var hasMore = false
                val state =
                    semaphore.withPermit {
                        try {
                            val cards =
                                when (kind) {
                                    is BrowseRowKind.LongRow -> {
                                        val row = catalogRepository.longRow(kind, alreadyShown)
                                        hasMore = row.hasMore
                                        turn?.shows(row.cards.mapNotNull { it.tmdb?.key })
                                        row.cards
                                    }

                                    is BrowseRowKind.Query -> {
                                        catalogRepository.queryRow(
                                            kind.query,
                                            kind.exclude,
                                            kind.pages,
                                            kind.onePerSaga,
                                        )
                                    }

                                    is BrowseRowKind.SagaParts -> {
                                        catalogRepository.sagaRow(kind.saga)
                                    }

                                    is BrowseRowKind.CollectionParts -> {
                                        catalogRepository.collectionRow(kind.collectionId)
                                    }
                                }
                            val title =
                                (spec.kind as? BrowseRowKind.CollectionParts)
                                    ?.takeIf { spec.titleFromCollection }
                                    ?.let { StringStringProvider(collectionRowName(catalogRepository.collectionName(it.collectionId))) }
                                    ?: spec.title
                            HomeRowLoadingState.Success(title, cards.map { it.toBaseItem() }, showViewMore = hasMore)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.w(e, "Browse row failed: %s", spec.kind)
                            HomeRowLoadingState.Error(spec.title, exception = e)
                        } finally {
                            // Failed or not: the rows after it stop waiting
                            turn?.done()
                        }
                    }
                if (loading == generation) _rows.update { rows -> rows.toMutableList().also { it[index] = state } }
            }
        }
    }

private fun HomeRowLoadingState.isEmptyRow() = this is HomeRowLoadingState.Success && items.isEmpty()
