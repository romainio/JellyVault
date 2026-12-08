package tv.jellyvault.app.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import tv.jellyvault.app.R
import tv.jellyvault.app.data.model.JellyfinUser
import tv.jellyvault.app.ui.ifElse
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.ui.theme.jv.JvFocus
import tv.jellyvault.app.ui.theme.jv.profileBrush
import tv.jellyvault.app.ui.theme.jv.profileColor
import tv.jellyvault.app.ui.util.LocalClock

/** Height the top bar takes above the page, 0 when the page has none (title pages, players) */
val LocalTopBarHeight = compositionLocalOf { 0.dp }

object TopBarDefaults {
    val Height: Dp = 64.dp
    val SideMargin: Dp = 56.dp
    val TabHeight: Dp = 30.dp
    val TabShape = RoundedCornerShape(8.dp)
    val GroupShape = RoundedCornerShape(12.dp)
}

/** One entry of the top bar's tab group */
data class TopBarTab(
    val key: Any,
    val label: String,
    val icon: ImageVector? = null,
    val onClick: () -> Unit,
)

/**
 * The Minuit top bar: a glass group of tabs on the left (search, home, libraries), the clock then the profile avatar on
 * the right. The avatar opens the settings, where the profile can be switched.
 */
@Composable
fun TopBar(
    tabs: List<TopBarTab>,
    selectedKey: Any?,
    user: JellyfinUser,
    userImageUrl: String?,
    showClock: Boolean,
    onClickAvatar: () -> Unit,
    selectedFocusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier =
            modifier
                .fillMaxWidth()
                .height(TopBarDefaults.Height)
                .padding(start = TopBarDefaults.SideMargin, end = TopBarDefaults.SideMargin, top = 12.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .clip(TopBarDefaults.GroupShape)
                    .background(JvColors.Glass, TopBarDefaults.GroupShape)
                    .border(1.dp, JvColors.Glass, TopBarDefaults.GroupShape)
                    .padding(4.dp)
                    .focusProperties { onEnter = { selectedFocusRequester.requestFocus() } }
                    .focusGroup(),
        ) {
            tabs.forEach { tab ->
                val selected = tab.key == selectedKey
                TopBarTabItem(
                    tab = tab,
                    selected = selected,
                    modifier = Modifier.ifElse(selected, Modifier.focusRequester(selectedFocusRequester)),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        if (showClock) {
            val time by LocalClock.current.timeString
            Text(
                text = time,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = JvColors.Text,
            )
        }
        Avatar(user = user, imageUrl = userImageUrl, onClick = onClickAvatar)
    }
}

@Composable
private fun TopBarTabItem(
    tab: TopBarTab,
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = tab.onClick,
        shape = ClickableSurfaceDefaults.shape(TopBarDefaults.TabShape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = if (selected) JvColors.GlassStrong else Color.Transparent,
                contentColor = if (selected) JvColors.Text else JvColors.TextSecondary,
                focusedContainerColor = JvColors.Text,
                focusedContentColor = JvColors.Night,
                pressedContainerColor = JvColors.Text,
                pressedContentColor = JvColors.Night,
            ),
        modifier =
            modifier
                .height(TopBarDefaults.TabHeight)
                .ifElse(tab.icon != null, Modifier.semantics { contentDescription = tab.label }),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = if (tab.icon != null) 10.dp else 14.dp).height(TopBarDefaults.TabHeight),
        ) {
            if (tab.icon != null) {
                Icon(tab.icon, contentDescription = null, modifier = Modifier.size(18.dp))
            } else {
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun Avatar(
    user: JellyfinUser,
    imageUrl: String?,
    onClick: () -> Unit,
) {
    val label = stringResource(R.string.settings)
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(TopBarDefaults.TabShape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = JvFocus.BUTTON_SCALE),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = Color.Transparent,
                focusedContainerColor = Color.Transparent,
            ),
        border =
            ClickableSurfaceDefaults.border(
                focusedBorder =
                    androidx.tv.material3.Border(
                        androidx.compose.foundation.BorderStroke(2.dp, JvColors.Text),
                        shape = TopBarDefaults.TabShape,
                    ),
            ),
        modifier = Modifier.size(30.dp).semantics { contentDescription = label },
    ) {
        // Rounded square in the profile's colour (the same as its "Who's watching?" tile) with the initial;
        // the profile picture covers it when it loads
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .size(30.dp)
                    .clip(TopBarDefaults.TabShape)
                    .background(profileBrush(profileColor(user.id))),
        ) {
            Text(
                text = user.name?.firstOrNull()?.uppercase() ?: "",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = JvColors.Text,
            )
            if (imageUrl != null) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
    }
}

/** Search, then home, as the first two tabs */
@Composable
fun searchTab(onClick: () -> Unit) =
    TopBarTab(key = Destination.Search(), label = stringResource(R.string.search), icon = Icons.Default.Search, onClick = onClick)

@Composable
fun nowPlayingTab(onClick: () -> Unit) =
    TopBarTab(key = Destination.NowPlaying, label = stringResource(R.string.now_playing), icon = Icons.Default.PlayArrow, onClick = onClick)
