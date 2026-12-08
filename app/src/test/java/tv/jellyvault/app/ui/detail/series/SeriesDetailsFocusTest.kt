package tv.jellyvault.app.ui.detail.series

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import io.mockk.mockk
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.UserItemDataDto
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tv.jellyvault.app.data.model.BaseItem
import tv.jellyvault.app.preferences.AppPreferences
import tv.jellyvault.app.preferences.UserPreferences
import tv.jellyvault.app.services.ImageUrlService
import tv.jellyvault.app.ui.LocalImageUrlService
import tv.jellyvault.app.ui.components.ContextMenuActions
import tv.jellyvault.app.ui.theme.JellyVaultTheme
import tv.jellyvault.app.ui.theme.jv.JvColors
import java.util.UUID

/**
 * D-pad on the series page: Down from the buttons reaches the season switcher, then the episode the play button names
 */
@OptIn(ExperimentalTestApi::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
@RunWith(RobolectricTestRunner::class)
class SeriesDetailsFocusTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun down_from_the_buttons_goes_to_the_seasons_then_to_the_starting_episode() {
        rule.setSeriesPage(startEpisode = 3)
        rule.onNodeWithTag("series_play").requestFocus()
        rule.waitForIdle()

        rule.pressOnFocused(Key.DirectionDown)
        rule.onNodeWithTag("season_0").assertIsFocused()

        rule.pressOnFocused(Key.DirectionDown)
        rule.onNodeWithTag("episode_3").assertIsFocused()

        rule.pressOnFocused(Key.DirectionUp)
        rule.onNodeWithTag("season_0").assertIsFocused()
    }

    @Test
    fun moving_onto_another_season_shows_its_episodes() {
        var selected = 0
        rule.setSeriesPage(startEpisode = 0, onSelectSeason = { selected = it })
        rule.onNodeWithTag("series_play").requestFocus()
        rule.waitForIdle()
        rule.pressOnFocused(Key.DirectionDown)
        rule.pressOnFocused(Key.DirectionRight)
        rule.onNodeWithTag("season_1").assertIsFocused()
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        assertEquals(1, selected)
    }

    private fun ComposeContentTestRule.pressOnFocused(key: Key) {
        onNode(isFocused()).performKeyInput { pressKey(key) }
        waitForIdle()
    }
}

internal object SeriesFixtures {
    val seriesId: UUID = UUID.randomUUID()

    val series =
        BaseItem(
            BaseItemDto(
                id = seriesId,
                type = BaseItemKind.SERIES,
                name = "Severance",
                productionYear = 2022,
                officialRating = "16+",
                communityRating = 8.4f,
                genres = listOf("Drame", "Science-fiction", "Mystère"),
                overview =
                    "Chez Lumon, les employés acceptent une opération qui sépare leurs souvenirs de travail de leur vie " +
                        "privée. Mark découvre ce que cache son étage.",
            ),
        )

    val seasons =
        (1..2).map { n ->
            BaseItem(
                BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.SEASON, name = "Season $n", indexNumber = n, seriesId = seriesId),
            )
        }

    private val titles =
        listOf(
            "Good News About Hell",
            "Half Loop",
            "In Perpetuity",
            "The You You Are",
            "The Grim Barbarity of Optics and Design",
            "Hide and Seek",
            "Defiant Jazz",
            "What’s for Dinner?",
            "The We We Are",
        )
    private val synopses =
        listOf(
            "Le premier jour d’Helly au département du raffinement des macrodonnées ne se passe pas comme prévu.",
            "Mark forme Helly, qui cherche déjà un moyen de partir. Dehors, un inconnu suit Mark.",
            "L’équipe visite l’aile du Perpétuel. Helly tente un coup d’éclat.",
            "Irving et Burt se rapprochent. Mark reçoit un livre qui bouscule ses certitudes.",
            "Le département découvre une autre équipe et une salle qui n’aurait pas dû exister.",
            "Helly rencontre son moi extérieur par vidéo. Irving fait une découverte.",
            "Mark et Helly fêtent un objectif atteint. Irving s’inquiète pour Burt.",
            "Une soirée de gala et un plan risqué pour faire passer un message dehors.",
            "Les employés se réveillent hors de Lumon, chacun dans une vie qu’il ne connaît pas.",
        )

    /** Episodes of season 1, with durations only when [runtimeMinutes] is given (showing them needs app resources) */
    fun episodes(runtimeMinutes: List<Int>? = null): List<BaseItem?> =
        titles.mapIndexed { i, title ->
            val id = UUID.randomUUID()
            val percent =
                if (i < 3) {
                    100.0
                } else if (i == 3) {
                    62.0
                } else {
                    0.0
                }
            BaseItem(
                BaseItemDto(
                    id = id,
                    type = BaseItemKind.EPISODE,
                    name = title,
                    indexNumber = i + 1,
                    parentIndexNumber = 1,
                    seriesId = seriesId,
                    overview = synopses[i],
                    runTimeTicks = runtimeMinutes?.get(i)?.let { it * 60L * 10_000_000L },
                    userData =
                        UserItemDataDto(
                            playbackPositionTicks = if (i == 3) 29L * 60 * 10_000_000 else 0,
                            playedPercentage = percent.takeIf { it in 1.0..99.0 },
                            playCount = if (i < 3) 1 else 0,
                            isFavorite = false,
                            played = i < 3,
                            key = "k$i",
                            itemId = id,
                        ),
                ),
            )
        }

    val actions =
        ContextMenuActions(
            navigateTo = {},
            onShowOverview = {},
            onClickWatch = { _, _ -> },
            onClickFavorite = { _, _ -> },
            onClickAddPlaylist = {},
            onSendMediaInfo = {},
            onDeleteItem = {},
            onChooseVersion = { _, _ -> },
            onChooseTracks = {},
            onClearChosenStreams = {},
        )
}

/** The series page with fake data, as the focus tests draw it (no server, no backdrop service) */
@Composable
internal fun FakeSeriesPage(
    episodes: List<BaseItem?>,
    startEpisode: Int,
    onSelectSeason: (Int) -> Unit = {},
    similar: List<BaseItem> = emptyList(),
    people: List<tv.jellyvault.app.data.model.Person> = emptyList(),
    nextUp: BaseItem? = null,
) {
    var selected by androidx.compose.runtime.remember { mutableIntStateOf(0) }
    CompositionLocalProvider(
        LocalInspectionMode provides true,
        LocalImageUrlService provides mockk<ImageUrlService>(relaxed = true),
    ) {
        JellyVaultTheme {
            Box(Modifier.size(960.dp, 540.dp).background(JvColors.Night)) {
                SeriesDetailsContent(
                    preferences = UserPreferences(AppPreferences.getDefaultInstance(), null),
                    series = SeriesFixtures.series,
                    seasons = SeriesFixtures.seasons,
                    episodes = EpisodeRowState.Loaded(SeriesFixtures.seasons[0].id, episodes, startEpisode),
                    selectedSeasonIndex = selected,
                    episodeIndex = startEpisode,
                    similar = similar,
                    trailers = emptyList(),
                    extras = emptyList(),
                    people = people,
                    canDelete = false,
                    onClickItem = { _, _ -> },
                    onLongClickItem = { _, _ -> },
                    onSelectSeason = {
                        selected = it
                        onSelectSeason(it)
                    },
                    onFocusEpisode = {},
                    onClickEpisode = { _, _ -> },
                    onLongClickEpisode = { _, _ -> },
                    overviewOnClick = {},
                    playOnClick = {},
                    trailerOnClick = {},
                    onClickExtra = { _, _ -> },
                    onShowContextMenu = {},
                    actions = SeriesFixtures.actions,
                    nextUp = nextUp,
                )
            }
        }
    }
}

private fun ComposeContentTestRule.setSeriesPage(
    startEpisode: Int,
    onSelectSeason: (Int) -> Unit = {},
) = setContent {
    FakeSeriesPage(SeriesFixtures.episodes(), startEpisode, onSelectSeason)
}
