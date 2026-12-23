package tv.jellyvault.app.ui.detail

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tv.jellyvault.app.catalog.CatalogRepository
import tv.jellyvault.app.catalog.MediaCard
import tv.jellyvault.app.catalog.TitlePageRows
import tv.jellyvault.app.catalog.arr.RequestService
import tv.jellyvault.app.catalog.arr.RequestStatus
import tv.jellyvault.app.catalog.tmdb.TmdbClient
import tv.jellyvault.app.catalog.tmdb.TmdbDetails
import tv.jellyvault.app.catalog.tmdb.TmdbItem
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.data.model.BaseItem
import tv.jellyvault.app.preferences.AppPreferences
import tv.jellyvault.app.preferences.UserPreferences
import tv.jellyvault.app.services.ImageUrlService
import tv.jellyvault.app.ui.LocalImageUrlService
import tv.jellyvault.app.ui.detail.movie.MovieDetailsContent
import tv.jellyvault.app.ui.detail.movie.MovieState
import tv.jellyvault.app.ui.detail.tmdb.TmdbDetailPage
import tv.jellyvault.app.ui.detail.tmdb.TmdbDetailViewModel
import tv.jellyvault.app.ui.theme.JellyVaultTheme
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.util.DataLoadingState
import java.util.UUID

/**
 * Title pages with a five-line summary: Down from the buttons still reaches the first row, Up comes back to them
 */
@OptIn(ExperimentalTestApi::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
@RunWith(RobolectricTestRunner::class)
class TitlePageFocusTest {
    @get:Rule
    val rule = createComposeRule()

    private val longOverview = List(12) { "Une phrase de résumé assez longue pour remplir la ligne." }.joinToString(" ")

    @Composable
    private fun Screen(content: @Composable () -> Unit) {
        CompositionLocalProvider(
            LocalInspectionMode provides true,
            LocalImageUrlService provides mockk<ImageUrlService>(relaxed = true),
        ) {
            JellyVaultTheme {
                Box(Modifier.size(960.dp, 540.dp).background(JvColors.Night)) { content() }
            }
        }
    }

    @Test
    fun movie_page_buttons_and_first_row() {
        val movie =
            BaseItem(
                BaseItemDto(
                    id = UUID.randomUUID(),
                    type = BaseItemKind.MOVIE,
                    name = "Le Seigneur des anneaux : La Communauté de l'anneau",
                    productionYear = 2001,
                    genres = listOf("Aventure", "Fantastique"),
                    overview = longOverview,
                ),
            )
        val similar = (1..8).map { BaseItem(BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.MOVIE, name = "Titre $it")) }
        rule.setContent {
            Screen {
                MovieDetailsContent(
                    preferences = UserPreferences(AppPreferences.getDefaultInstance(), null),
                    movie = movie,
                    state = MovieState(loading = DataLoadingState.Success(movie), similar = similar),
                    playOnClick = {},
                    trailerOnClick = {},
                    overviewOnClick = {},
                    watchOnClick = {},
                    favoriteOnClick = {},
                    moreOnClick = {},
                    onClickItem = { _, _ -> },
                    onClickPerson = {},
                    onLongClickPerson = { _, _ -> },
                    onLongClickSimilar = { _, _ -> },
                    onClickExtra = { _, _ -> },
                    canDelete = false,
                    onConfirmDelete = {},
                    onChooseVersion = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        rule.mainClock.advanceTimeBy(1000)
        rule.onNode(hasText("Play") and isFocusable()).requestFocus()
        rule.assertDownReachesTheRowAndUpComesBack()
    }

    @Test
    fun tmdb_page_buttons_and_first_row() {
        val item =
            TmdbItem(120, TmdbMediaType.MOVIE, "Le Seigneur des anneaux", longOverview, "/p.jpg", "/b.jpg", "2001-12-19", 8.4, listOf(12))
        val details =
            TmdbDetails(
                item = item,
                runtimeMinutes = 178,
                seasons = emptyList(),
                genres = listOf("Aventure"),
                tagline = null,
                certification = "12",
                logoUrl = null,
                trailerKey = "yt",
                recommendations = emptyList(),
                tvdbId = null,
            )
        val tmdb = mockk<TmdbClient>()
        coEvery { tmdb.details(any(), any()) } returns details
        val requests = mockk<RequestService>(relaxed = true)
        every { requests.status(any(), any()) } returns flowOf(RequestStatus.NotRequested)
        val catalog = mockk<CatalogRepository>()
        coEvery { catalog.titleRows(any()) } returns
            TitlePageRows(similar = (1..8).map { MediaCard.Remote(item.copy(tmdbId = 1000 + it, title = "Titre $it")) })
        val viewModel =
            TmdbDetailViewModel(
                tmdb,
                requests,
                catalog,
                mockk(relaxed = true),
                mockk(relaxed = true),
                mockk(relaxed = true),
                mockk(relaxed = true),
            )
        rule.setContent {
            Screen {
                TmdbDetailPage(
                    item = item,
                    preferences = UserPreferences(AppPreferences.getDefaultInstance(), null),
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        rule.assertDownReachesTheRowAndUpComesBack()
    }

    /** From the focused first button, Down lands on a card under the buttons, Up on that button again */
    private fun ComposeContentTestRule.assertDownReachesTheRowAndUpComesBack() {
        mainClock.advanceTimeBy(1000)
        waitForIdle()
        val button = focusedBounds()

        pressOnFocused(Key.DirectionDown)
        val card = focusedBounds()
        assertTrue("Down should leave the buttons for the row below ($button -> $card)", card.top > button.bottom)
        // The row is scrolled into view, not left below the screen edge
        assertTrue("The focused card should be on screen ($card)", card.top < 540f)

        pressOnFocused(Key.DirectionUp)
        val back = focusedBounds()
        assertEquals("Up should come back to the same button", button.left, back.left, 1f)
        assertTrue("Up should come back to the buttons, not the summary ($back)", back.height < button.height * 1.5f)
    }

    private fun ComposeContentTestRule.focusedBounds(): Rect =
        onNode(isFocused()).getBoundsInRoot().let { Rect(it.left.value, it.top.value, it.right.value, it.bottom.value) }

    private fun ComposeContentTestRule.pressOnFocused(key: Key) {
        onNode(isFocused()).performKeyInput { pressKey(key) }
        mainClock.advanceTimeBy(500)
        waitForIdle()
    }
}
