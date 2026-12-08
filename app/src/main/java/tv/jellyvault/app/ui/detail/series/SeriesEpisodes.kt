package tv.jellyvault.app.ui.detail.series

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.extensions.ticks
import tv.jellyvault.app.R
import tv.jellyvault.app.data.model.BaseItem
import tv.jellyvault.app.ui.LocalImageUrlService
import tv.jellyvault.app.ui.formatDuration
import tv.jellyvault.app.ui.playback.isPlayKeyUp
import tv.jellyvault.app.ui.roundMinutes
import tv.jellyvault.app.ui.theme.jv.ArtGlow
import tv.jellyvault.app.ui.theme.jv.JvCard
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.ui.theme.jv.JvShapes
import tv.jellyvault.app.ui.theme.jv.shimmer
import tv.jellyvault.app.ui.tryRequestFocus
import java.util.UUID
import kotlin.time.Duration

/** Size of an episode card, 16:9 */
private val EpisodeCardWidth = 200.dp
private val EpisodeCardHeight = 112.dp

/** Glass group of the season switcher: rounder than its segments, a brighter top edge like the other glass */
private val SwitcherShape = RoundedCornerShape(12.dp)
private val GlassTopEdge = Brush.verticalGradient(listOf(JvColors.GlassEdge, Color.Transparent))

/**
 * Segmented season switcher (Season 1 | Season 2): the shown season in a brighter glass, the focused one white.
 * Moving onto a season shows its episodes (after a short pause, so sweeping across many seasons does not load each one);
 * OK shows it at once and a long press opens the season's menu.
 */
@Composable
fun SeasonSwitcher(
    seasons: List<BaseItem?>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onLongClick: (Int, BaseItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val requesters = remember(seasons.size) { List(seasons.size) { FocusRequester() } }
    val currentSelected by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)
    var focusedIndex by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(focusedIndex) {
        val index = focusedIndex ?: return@LaunchedEffect
        if (index != currentSelected) {
            delay(SEASON_FOCUS_DELAY_MS)
            currentOnSelect(index)
        }
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex.coerceAtLeast(0))
    LazyRow(
        state = listState,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        contentPadding = PaddingValues(4.dp),
        modifier =
            modifier
                .clip(SwitcherShape)
                .background(JvColors.Glass, SwitcherShape)
                .border(BorderStroke(1.dp, GlassTopEdge), SwitcherShape)
                .focusGroup()
                .focusProperties {
                    // Coming from the buttons or the episodes, land on the shown season
                    onEnter = { requesters.getOrNull(currentSelected)?.tryRequestFocus() }
                }.onFocusChanged { if (!it.hasFocus) focusedIndex = null },
    ) {
        itemsIndexed(seasons) { index, season ->
            SeasonTab(
                title = seasonTitle(season),
                selected = index == selectedIndex,
                onClick = {
                    focusedIndex = index
                    currentOnSelect(index)
                },
                onLongClick = { season?.let { onLongClick(index, it) } },
                modifier =
                    Modifier
                        .focusRequester(requesters[index])
                        .onFocusChanged { if (it.isFocused) focusedIndex = index }
                        .testTag("season_$index"),
            )
        }
    }
}

private const val SEASON_FOCUS_DELAY_MS = 250L

/** "Season 2" in the app's language; a season without a number (specials) keeps its own name */
@Composable
private fun seasonTitle(season: BaseItem?): String {
    val number = season?.indexNumber
    return if (number != null && number > 0) {
        stringResource(R.string.season_number, number)
    } else {
        season?.name ?: ""
    }
}

@Composable
private fun SeasonTab(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        shape = ClickableSurfaceDefaults.shape(JvShapes.Button),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = if (selected) JvColors.GlassStrong else Color.Transparent,
                contentColor = if (selected) JvColors.Text else JvColors.TextSecondary,
                focusedContainerColor = JvColors.Text,
                focusedContentColor = JvColors.Night,
                pressedContainerColor = JvColors.Text,
                pressedContentColor = JvColors.Night,
            ),
        // A segment changes colour only: it sits inside the glass group and must not spill out of it
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
        modifier = modifier.height(28.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
            Text(text = title, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

/**
 * What the episode row shows. Kept apart from [EpisodeList] so the row only needs a list (the server pager is one)
 */
sealed interface EpisodeRowState {
    data object Loading : EpisodeRowState

    data object Error : EpisodeRowState

    /** [episodes] is read lazily: items still loading are null and fill in as their page arrives */
    class Loaded(
        val seasonId: UUID,
        val episodes: List<BaseItem?>,
        val initialIndex: Int = 0,
    ) : EpisodeRowState
}

fun EpisodeList.toRowState(): EpisodeRowState =
    when (this) {
        EpisodeList.Loading -> EpisodeRowState.Loading
        is EpisodeList.Error -> EpisodeRowState.Error
        is EpisodeList.Success -> EpisodeRowState.Loaded(seasonId, episodes, initialEpisodeIndex)
    }

/**
 * The shown season's episodes as 16:9 cards. Opens scrolled to the starting episode (the one the play button names),
 * and focus comes back to the last episode focused in the row.
 */
@Composable
fun EpisodeRow(
    episodes: EpisodeRowState,
    startIndex: Int,
    onFocus: (Int) -> Unit,
    onClick: (Int, BaseItem) -> Unit,
    onLongClick: (Int, BaseItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (episodes) {
        // Same height as the loaded row, so the page does not jump while a season loads
        EpisodeRowState.Loading -> {
            Box(modifier.fillMaxWidth().height(EpisodeRowHeight))
        }

        EpisodeRowState.Error -> {
            Box(modifier.fillMaxWidth().height(EpisodeRowHeight).padding(start = 16.dp)) {
                Text(
                    text = stringResource(R.string.jv_error_title_network),
                    style = MaterialTheme.typography.bodyMedium,
                    color = JvColors.TextMuted,
                )
            }
        }

        is EpisodeRowState.Loaded -> {
            key(episodes.seasonId) {
                EpisodeRowContent(episodes, startIndex, onFocus, onClick, onLongClick, modifier)
            }
        }
    }
}

/** Card, two lines of title, the duration and two lines of synopsis */
private val EpisodeRowHeight = 230.dp

@Composable
private fun EpisodeRowContent(
    episodes: EpisodeRowState.Loaded,
    startIndex: Int,
    onFocus: (Int) -> Unit,
    onClick: (Int, BaseItem) -> Unit,
    onLongClick: (Int, BaseItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pager = episodes.episodes
    // The starting episode, or the one last focused when coming back from the player
    val start = remember { startIndex.coerceIn(0, (pager.size - 1).coerceAtLeast(0)) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = start)
    var position by remember { mutableIntStateOf(start) }
    val currentOnFocus by rememberUpdatedState(onFocus)
    val positionRequester = remember { FocusRequester() }
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    LazyRow(
        state = listState,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp),
        modifier =
            modifier
                .fillMaxWidth()
                // Entering the row lands on the starting episode, then on the last one focused
                .focusGroup()
                .focusRestorer(positionRequester),
    ) {
        itemsIndexed(pager) { index, episode ->
            EpisodeCard(
                episode = episode,
                onClick = {
                    position = index
                    if (episode != null) currentOnClick(index, episode)
                },
                onLongClick = {
                    position = index
                    if (episode != null) currentOnLongClick(index, episode)
                },
                onFocus = {
                    position = index
                    currentOnFocus(index)
                },
                modifier =
                    Modifier
                        .then(if (index == position) Modifier.focusRequester(positionRequester) else Modifier)
                        .testTag("episode_$index"),
            )
        }
    }
}

/**
 * One episode: a 16:9 still with its number large in the top left, a check once watched and
 * the progress inset at the bottom; under it the title, the duration and, on the focused card only, the synopsis.
 */
@Composable
fun EpisodeCard(
    episode: BaseItem?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onFocus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val imageUrlService = LocalImageUrlService.current
    val fillHeight = with(LocalDensity.current) { EpisodeCardHeight.roundToPx() }
    val imageUrl =
        remember(episode, fillHeight) {
            episode?.let {
                val seriesId = it.data.seriesId
                when {
                    it.imageUrlOverride != null -> {
                        it.imageUrlOverride
                    }

                    ImageType.PRIMARY in it.data.imageTags.orEmpty() || seriesId == null -> {
                        imageUrlService.getItemImageUrl(it, ImageType.PRIMARY, fillHeight = fillHeight, useSeriesForPrimary = false)
                    }

                    // No still for this episode on the server: the series' own picture, rather than an empty card
                    else -> {
                        imageUrlService.getItemImageUrl(seriesId, ImageType.BACKDROP, maxWidth = EPISODE_FALLBACK_WIDTH)
                    }
                }
            }
        }
    val resources = LocalResources.current
    val duration =
        remember(episode) {
            episode
                ?.data
                ?.runTimeTicks
                ?.ticks
                ?.roundMinutes
                ?.takeIf { it > Duration.ZERO }
                ?.let { resources.formatDuration(it) }
        }
    EpisodeCardContent(
        number = episode?.indexNumber,
        title = episode?.name,
        duration = duration,
        synopsis = episode?.data?.overview,
        imageUrl = imageUrl,
        played = episode?.played ?: false,
        playPercent = episode?.data?.userData?.playedPercentage ?: 0.0,
        onClick = onClick,
        onLongClick = onLongClick,
        onFocus = onFocus,
        modifier = modifier,
    )
}

@Composable
fun EpisodeCardContent(
    number: Int?,
    title: String?,
    duration: String?,
    synopsis: String?,
    imageUrl: String?,
    played: Boolean,
    playPercent: Double,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onFocus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    var imageError by remember(imageUrl) { mutableStateOf(false) }
    var imageLoaded by remember(imageUrl) { mutableStateOf(false) }
    val currentOnClick by rememberUpdatedState(onClick)
    Column(modifier = Modifier.width(EpisodeCardWidth)) {
        Box {
            ArtGlow(imageUrl = imageUrl.takeIf { !imageError }, visible = focused)
            // Same look as a TV Material Card, without recomposing on each frame of its focus animation
            JvCard(
                onClick = onClick,
                onLongClick = onLongClick,
                interactionSource = source,
                shape = JvShapes.Landscape,
                containerColor = JvColors.SurfaceHigh,
                modifier =
                    modifier
                        .size(EpisodeCardWidth, EpisodeCardHeight)
                        .onFocusChanged { if (it.isFocused) onFocus() }
                        // The remote's play key plays the episode too
                        .onKeyEvent {
                            if (isPlayKeyUp(it)) {
                                currentOnClick()
                                true
                            } else {
                                false
                            }
                        },
            ) {
                // The shimmer shows while the still is on its way
                Box(Modifier.fillMaxSize().shimmer(active = imageUrl != null && !imageError && !imageLoaded)) {
                    if (imageUrl != null && !imageError) {
                        AsyncImage(
                            model = imageUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            onSuccess = { imageLoaded = true },
                            onError = { imageError = true },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (number != null) {
                        Text(
                            text = number.toString(),
                            style =
                                MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    // Readable on a bright still: a deep soft shadow
                                    shadow = Shadow(JvColors.Night.copy(alpha = 0.85f), Offset(0f, 2f), blurRadius = 20f),
                                ),
                            color = JvColors.Text,
                            modifier = Modifier.align(Alignment.TopStart).padding(start = 8.dp, top = 5.dp),
                        )
                    }
                    if (played && (playPercent <= 0 || playPercent >= 100)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier =
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(21.dp)
                                    .background(JvColors.Chip, JvShapes.Chip)
                                    .border(BorderStroke(1.dp, GlassTopEdge), JvShapes.Chip),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = JvColors.Accent,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    // Sheen across the focused card, light coming from the top left (as on the other cards)
                    if (focused) {
                        Box(Modifier.matchParentSize().background(EpisodeSheen))
                    }
                    // Progress inset from the card's edges, white on a dark track (same as the wide cards)
                    if (playPercent > 0 && playPercent < 100) {
                        Box(
                            modifier =
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(8.dp)
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(JvShapes.Chip)
                                    .background(JvColors.Night.copy(alpha = 0.55f)),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth((playPercent / 100).toFloat())
                                    .height(3.dp)
                                    .background(JvColors.Text),
                            )
                        }
                    }
                }
            }
        }
        Text(
            text = title ?: "",
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = JvColors.Text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 10.dp),
        )
        if (duration != null) {
            Text(
                text = duration,
                style = MaterialTheme.typography.bodySmall,
                color = JvColors.TextMuted,
                maxLines = 1,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        // The synopsis keeps its place on every card but shows on the focused one only, so nothing jumps
        if (!synopsis.isNullOrBlank()) {
            Text(
                text = synopsis,
                style = MaterialTheme.typography.bodySmall,
                color = JvColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .padding(top = 4.dp)
                        .alpha(if (focused) 1f else 0f),
            )
        }
    }
}

private val EpisodeSheen =
    Brush.linearGradient(
        0f to JvColors.Text.copy(alpha = 0.28f),
        0.34f to Color.Transparent,
    )

/** Width asked for the series picture shown on episodes without a still */
private const val EPISODE_FALLBACK_WIDTH = 480
