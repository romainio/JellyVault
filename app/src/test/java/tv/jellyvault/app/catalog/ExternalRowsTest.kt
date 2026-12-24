package tv.jellyvault.app.catalog

import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.jellyvault.app.R
import tv.jellyvault.app.catalog.external.ExternalSources
import tv.jellyvault.app.catalog.library.LibraryIndex
import tv.jellyvault.app.catalog.library.LibraryItemSource
import tv.jellyvault.app.catalog.library.TmdbKey
import tv.jellyvault.app.catalog.mdblist.MdbListRow
import tv.jellyvault.app.catalog.tmdb.TmdbClient
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.catalog.trakt.TraktListKind
import tv.jellyvault.app.data.model.HomePageSettings
import tv.jellyvault.app.data.model.HomeRowConfig
import tv.jellyvault.app.ui.discover.DiscoverRowKind
import tv.jellyvault.app.ui.discover.DiscoverViewModel
import tv.jellyvault.app.ui.util.ResStringProvider
import java.util.UUID

class ExternalRowsTest {
    private val tmdb = mockk<TmdbClient> { every { isConfigured } returns true }
    private val index = mockk<LibraryIndex> { coEvery { awaitIndex(any()) } returns emptyMap() }
    private val source = mockk<LibraryItemSource>()

    private class FakeSources(
        override val traktEnabled: Boolean = true,
        override val mdbListEnabled: Boolean = true,
        val trakt: List<TmdbItem> = emptyList(),
        val mdb: List<TmdbItem> = emptyList(),
    ) : ExternalSources {
        override suspend fun traktTitles(
            kind: TraktListKind,
            mediaType: TmdbMediaType,
        ) = if (traktEnabled) trakt else emptyList()

        override suspend fun mdbListTitles(list: MdbListRow) = if (mdbListEnabled) mdb else emptyList()
    }

    private fun repo(sources: ExternalSources) =
        CatalogRepository(
            tmdb,
            index,
            source,
            mockk(relaxed = true),
            SeenTitles {
                emptySet()
            },
            sources,
        )

    private fun item(
        id: Int,
        year: Int = 2020,
        language: String = "en",
        votes: Int = 5000,
    ) = TmdbItem(id, TmdbMediaType.MOVIE, "T$id", "text", "/p.jpg", null, "$year-05-01", 7.0, emptyList(), language, votes, 10.0)

    @After
    fun tearDown() {
        CatalogFilter.current = CatalogFilter()
    }

    @Test
    fun rows_are_empty_and_off_without_keys() =
        runTest {
            val repo = repo(ExternalSources.NONE)
            assertFalse(repo.traktEnabled)
            assertFalse(repo.mdbListEnabled)
            assertTrue(repo.traktRow(TraktListKind.TRENDING, TmdbMediaType.MOVIE).isEmpty())
            assertTrue(repo.mdbListRow(MdbListRow.IMDB_TOP_MOVIES).isEmpty())
        }

    @Test
    fun trakt_trending_drops_obscure_foreign_titles_but_anticipated_keeps_them() =
        runTest {
            val obscure = item(2, language = "ko", votes = 3)
            val repo = repo(FakeSources(trakt = listOf(item(1), obscure)))
            assertEquals(listOf(1), repo.traktRow(TraktListKind.TRENDING, TmdbMediaType.MOVIE).map { it.tmdb!!.tmdbId })
            assertEquals(listOf(1, 2), repo.traktRow(TraktListKind.ANTICIPATED, TmdbMediaType.MOVIE).map { it.tmdb!!.tmdbId })
        }

    @Test
    fun the_oldest_titles_setting_applies_to_outside_lists() =
        runTest {
            CatalogFilter.current = CatalogFilter(minYear = 2000)
            val repo = repo(FakeSources(trakt = listOf(item(1, 1994), item(2, 2010)), mdb = listOf(item(3, 1972), item(4, 2008))))
            assertEquals(listOf(2), repo.traktRow(TraktListKind.POPULAR, TmdbMediaType.MOVIE).map { it.tmdb!!.tmdbId })
            assertEquals(listOf(4), repo.mdbListRow(MdbListRow.IMDB_TOP_MOVIES).map { it.tmdb!!.tmdbId })
        }

    @Test
    fun outside_titles_already_in_the_library_are_owned_cards() =
        runTest {
            val owned = UUID.randomUUID()
            coEvery { index.awaitIndex(any()) } returns mapOf(TmdbKey(TmdbMediaType.MOVIE, 1) to owned)
            coEvery { source.fetchItems(listOf(owned)) } returns listOf(BaseItemDto(id = owned, type = BaseItemKind.MOVIE, name = "Mine"))
            val cards = repo(FakeSources(mdb = listOf(item(1), item(2)))).mdbListRow(MdbListRow.IMDB_TOP_MOVIES)
            assertTrue(cards[0] is MediaCard.Owned)
            assertTrue(cards[1] is MediaCard.Remote)
        }

    @Test
    fun trending_mixes_trakt_in_and_what_both_agree_on_comes_first() =
        runTest {
            coEvery { tmdb.trending(TmdbMediaType.MOVIE, any()) } returns emptyList()
            coEvery { tmdb.trending(TmdbMediaType.MOVIE) } returns listOf(item(1), item(2), item(3))
            // 9 is foreign and little known, but trending on both sides of the world
            val repo =
                repo(FakeSources(trakt = listOf(item(3), item(9, language = "ko", votes = 1400), item(8, language = "ko", votes = 3))))
            assertEquals(listOf(3, 1, 2, 9), repo.trendingRow(TmdbMediaType.MOVIE).map { it.tmdb!!.tmdbId })
        }

    @Test
    fun the_default_home_has_no_trakt_row_as_the_trending_rows_mix_it_in() {
        assertTrue(defaultCatalogRows(isConfigured = true).none { it is HomeRowConfig.TraktList })
        assertTrue(defaultCatalogRows(isConfigured = false).isEmpty())
    }

    @Test
    fun the_row_editor_offers_only_the_sources_with_a_key() {
        assertTrue(externalRowOptions(traktEnabled = false, mdbListEnabled = false).isEmpty())
        val trakt = externalRowOptions(traktEnabled = true, mdbListEnabled = false)
        assertEquals(6, trakt.size)
        assertTrue(trakt.all { it is HomeRowConfig.TraktList })
        assertEquals(
            listOf(HomeRowConfig.MdbList(MdbListRow.IMDB_TOP_MOVIES), HomeRowConfig.MdbList(MdbListRow.IMDB_TOP_SHOWS)),
            externalRowOptions(traktEnabled = false, mdbListEnabled = true),
        )
    }

    @Test
    fun outside_rows_have_titles() {
        assertEquals(
            ResStringProvider(R.string.catalog_trakt_trending_movies),
            catalogRowTitle(HomeRowConfig.TraktList(TraktListKind.TRENDING, TmdbMediaType.MOVIE)),
        )
        assertEquals(
            ResStringProvider(R.string.catalog_trakt_anticipated_series),
            catalogRowTitle(HomeRowConfig.TraktList(TraktListKind.ANTICIPATED, TmdbMediaType.TV)),
        )
        assertEquals(ResStringProvider(R.string.catalog_imdb_top_series), catalogRowTitle(HomeRowConfig.MdbList(MdbListRow.IMDB_TOP_SHOWS)))
    }

    @Test
    fun saved_homes_keep_the_new_rows() {
        val json = Json { ignoreUnknownKeys = true }
        val settings =
            HomePageSettings(
                rows =
                    listOf(
                        HomeRowConfig.TraktList(TraktListKind.ANTICIPATED, TmdbMediaType.TV),
                        HomeRowConfig.MdbList(MdbListRow.IMDB_TOP_MOVIES),
                    ),
                version = 1,
            )
        val text = json.encodeToString(HomePageSettings.serializer(), settings)
        assertTrue("TraktList" in text && "MdbList" in text)
        assertEquals(settings, json.decodeFromString(HomePageSettings.serializer(), text))
    }

    @Test
    fun films_and_series_tabs_show_what_trakt_users_wait_for_right_after_trending_only_with_a_key() {
        TmdbMediaType.entries.forEach { type ->
            val with = DiscoverViewModel.specsFor(type, tmdbConfigured = true, traktEnabled = true).map { it.kind }
            val after = with.indexOf(DiscoverRowKind.Trending) + 1
            assertEquals(DiscoverRowKind.Trakt(TraktListKind.ANTICIPATED), with[after])
            // Trakt's trending list is mixed into the trending row
            assertEquals(1, with.count { it is DiscoverRowKind.Trakt })
            val without = DiscoverViewModel.specsFor(type, tmdbConfigured = true).map { it.kind }
            assertTrue(without.none { it is DiscoverRowKind.Trakt })
        }
    }
}
