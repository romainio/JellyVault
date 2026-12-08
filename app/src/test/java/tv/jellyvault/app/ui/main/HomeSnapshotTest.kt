package tv.jellyvault.app.ui.main

import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.jellyvault.app.R
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.data.model.BaseItem
import tv.jellyvault.app.data.model.HomeRowConfig
import tv.jellyvault.app.data.model.HomeRowViewOptions
import tv.jellyvault.app.ui.nav.Destination
import tv.jellyvault.app.ui.util.ResStringProvider
import tv.jellyvault.app.ui.util.StringStringProvider
import tv.jellyvault.app.util.HomeRowLoadingState
import java.io.File
import java.util.UUID
import kotlin.io.path.createTempDirectory

/**
 * The home snapshot shown at launch: what it keeps, and when it is not used
 */
class HomeSnapshotTest {
    private val dir: File = createTempDirectory("home-snapshot").toFile()
    private var build = "100-1"
    private var time = 10_000_000_000L
    private val files = HomeSnapshotFiles(dir, appBuild = { build }, now = { time })
    private val server = UUID.randomUUID()
    private val user = UUID.randomUUID()

    @After
    fun tearDown() {
        dir.deleteRecursively()
    }

    private fun movie(n: Int) =
        BaseItem(BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.MOVIE, name = "Movie $n", productionYear = 2000 + n))

    private fun remote(n: Int): BaseItem {
        val tmdb = TmdbItem(n, TmdbMediaType.MOVIE, "Remote $n", "Overview", "/p$n.jpg", "/b$n.jpg", "2020-01-01", 7.0, listOf(18))
        return BaseItem(
            BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.MOVIE, name = tmdb.title),
            imageUrlOverride = tmdb.posterUrl,
            backdropUrlOverride = tmdb.backdropUrl,
            destinationOverride = Destination.TmdbDetail(tmdb),
        )
    }

    private val keys: List<HomeRowConfig> =
        listOf(
            HomeRowConfig.TmdbTrending(TmdbMediaType.MOVIE),
            HomeRowConfig.ContinueWatching(),
            HomeRowConfig.TmdbForYou(TmdbMediaType.MOVIE),
        )

    private val rows: List<HomeRowLoadingState> =
        listOf(
            HomeRowLoadingState.Success(
                StringStringProvider("Tendances"),
                (1..30).map(::remote),
                HomeRowViewOptions(heightDp = 120),
                rowType = keys[0],
                showViewMore = false,
            ),
            HomeRowLoadingState.Success(ResStringProvider(R.string.continue_watching), (1..3).map(::movie), rowType = keys[1]),
            HomeRowLoadingState.Pending(StringStringProvider("Pour toi")),
        )

    private fun save() = files.write(files.snapshot(server, user, "fr-FR", snapshotRows(keys, rows)))

    @Test
    fun round_trip_keeps_rows_titles_cards_and_destinations() {
        save()
        val read = files.read(server, user)
        assertNotNull(read)
        read!!
        assertEquals("fr-FR", read.language)
        assertEquals(keys, read.rows.map { it.key })
        val restored = read.homeRows()
        val trending = restored[0] as HomeRowLoadingState.Success
        assertEquals(StringStringProvider("Tendances"), trending.title)
        // Only the first screen and a little more
        assertEquals(SNAPSHOT_ITEMS_PER_ROW, trending.items.size)
        assertEquals((rows[0] as HomeRowLoadingState.Success).items.take(SNAPSHOT_ITEMS_PER_ROW), trending.items)
        assertEquals(120, trending.viewOptions.heightDp)
        assertFalse(trending.showViewMore)
        assertTrue(trending.items[0]!!.destinationOverride is Destination.TmdbDetail)
        assertEquals(ResStringProvider(R.string.continue_watching), restored[1].title)
        // A row that had not loaded comes back as a placeholder, at its place
        assertTrue(restored[2] is HomeRowLoadingState.Pending)
        assertEquals(3, restored.size)
    }

    @Test
    fun another_user_or_server_has_no_snapshot() {
        save()
        assertNull(files.read(server, UUID.randomUUID()))
        assertNull(files.read(UUID.randomUUID(), user))
        assertNotNull(files.read(server, user))
    }

    @Test
    fun another_app_build_drops_it() {
        save()
        build = "101-2"
        assertNull(files.read(server, user))
        build = "100-1"
        assertNull("deleted", files.read(server, user))
    }

    @Test
    fun older_than_a_week_is_not_used() {
        save()
        time += SNAPSHOT_MAX_AGE_MS
        assertNotNull(files.read(server, user))
        time += 1
        assertNull(files.read(server, user))
    }

    @Test
    fun a_clock_set_back_does_not_use_it() {
        save()
        time -= 1
        assertNull(files.read(server, user))
    }

    @Test
    fun a_damaged_file_is_ignored() {
        save()
        dir.listFiles()!!.single().writeText("{not json")
        assertNull(files.read(server, user))
    }

    @Test
    fun error_rows_are_saved_as_placeholders() {
        val saved = snapshotRows(listOf(keys[0]), listOf(HomeRowLoadingState.Error(StringStringProvider("X"), "boom")))
        assertNull(saved.single().items)
    }
}
