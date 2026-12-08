package tv.jellyvault.app.ui.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import tv.jellyvault.app.R
import tv.jellyvault.app.data.model.JellyfinUser
import tv.jellyvault.app.ui.PreviewTvSpec
import tv.jellyvault.app.ui.components.Button
import tv.jellyvault.app.ui.components.DialogItem
import tv.jellyvault.app.ui.components.DialogPopup
import tv.jellyvault.app.ui.isNotNullOrBlank
import tv.jellyvault.app.ui.theme.JellyVaultTheme
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.ui.theme.jv.profileColor
import tv.jellyvault.app.ui.toServerString
import tv.jellyvault.app.ui.tryRequestFocus
import java.util.UUID

/**
 * "Who's watching?": the title, a row of profile tiles plus "Add", then the server and a button to switch servers.
 * The room lights up in the focused profile's colour.
 */
@Composable
fun UserList(
    users: List<JellyfinUserAndImage>,
    serverLabel: String,
    onSwitchUser: (JellyfinUser) -> Unit,
    onAddUser: () -> Unit,
    onRemoveUser: (JellyfinUser) -> Unit,
    onSwitchServer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDeleteDialog by remember { mutableStateOf<JellyfinUserAndImage?>(null) }
    val light = rememberRoomLightState()

    Box(modifier = modifier) {
        RoomLight(light)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            // Wide gaps between title, row and server line, less the row's own padding (room for the focus scale)
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.fillMaxWidth().align(Alignment.Center),
        ) {
            PickerTitle(stringResource(R.string.jv_who_is_watching))
            val focusRequester = remember { FocusRequester() }
            val firstFocusRequester = remember { FocusRequester() }
            if (users.isNotEmpty()) {
                LaunchedEffect(Unit) {
                    // The row composes its tiles while it is measured: wait one frame so there is a tile to focus
                    withFrameNanos { }
                    focusRequester.tryRequestFocus()
                }
            }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(ProfileTileDefaults.Gap),
                contentPadding = PaddingValues(horizontal = 48.dp, vertical = 16.dp),
                modifier =
                    Modifier
                        .wrapContentWidth()
                        .focusRestorer(firstFocusRequester)
                        .focusRequester(focusRequester),
            ) {
                itemsIndexed(users) { index, user ->
                    UserTile(
                        user = user,
                        lightState = light,
                        onClick = { onSwitchUser.invoke(user.user) },
                        onLongClick = { showDeleteDialog = user },
                        tileModifier =
                            Modifier
                                .testTag("user_tile_$index")
                                .then(if (index == 0) Modifier.focusRequester(firstFocusRequester) else Modifier),
                    )
                }
                // Add User tile - always rightmost
                item {
                    AddProfileTile(
                        label = stringResource(R.string.jv_add),
                        onClick = onAddUser,
                        lightState = light,
                        tileModifier = Modifier.testTag("add_user"),
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = serverLabel,
                    style = MaterialTheme.typography.bodyLarge,
                    color = JvColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 360.dp),
                )
                Button(
                    onClick = onSwitchServer,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    contentHeight = 34.dp,
                    modifier = Modifier.testTag("switch_server"),
                ) {
                    Text(text = stringResource(R.string.switch_servers))
                }
            }
        }
    }
    showDeleteDialog?.let { user ->
        DialogPopup(
            showDialog = true,
            title = user.user.name ?: user.user.id.toServerString(),
            dialogItems =
                buildList {
                    add(
                        DialogItem(
                            stringResource(R.string.switch_user),
                            R.string.fa_arrow_left_arrow_right,
                        ) {
                            onSwitchUser.invoke(user.user)
                        },
                    )
                    if (user.known) {
                        add(
                            DialogItem(
                                stringResource(R.string.delete),
                                Icons.Default.Delete,
                                JvColors.Danger,
                            ) {
                                onRemoveUser.invoke(user.user)
                            },
                        )
                    }
                },
            onDismissRequest = { showDeleteDialog = null },
            dismissOnClick = true,
            waitToLoad = true,
            properties = DialogProperties(),
        )
    }
}

/** A profile tile: the Jellyfin profile picture when there is one, over the profile colour and initial */
@Composable
private fun UserTile(
    user: JellyfinUserAndImage,
    lightState: RoomLightState,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    tileModifier: Modifier = Modifier,
) {
    val name = user.user.name ?: user.user.id.toString()
    ColorProfileTile(
        label = name,
        color = profileColor(user.user.id),
        onClick = onClick,
        onLongClick = onLongClick,
        lightState = lightState,
        tileModifier = tileModifier,
    ) {
        // The initial stays under the picture: it shows while the picture loads and if it fails
        TileInitial(remember(name) { name.firstOrNull()?.uppercase() ?: "?" })
        if (user.imageUrl.isNotNullOrBlank()) {
            AsyncImage(
                model = user.imageUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun UserIconCardImage(
    id: UUID,
    name: String?,
    imageUrl: String?,
    modifier: Modifier = Modifier,
    alpha: Float = 1f,
) {
    var imageError by remember { mutableStateOf(false) }
    // Same colour as the profile tile and the top bar avatar, as a small rounded square
    val userColor = profileColor(id).copy(alpha = alpha)
    Box(
        modifier =
            modifier.background(
                color = userColor,
                shape = SmallAvatarShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (imageUrl.isNotNullOrBlank() && !imageError) {
            AsyncImage(
                model = imageUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                onError = { imageError = true },
                modifier =
                    Modifier
                        .fillMaxSize()
                        .clip(SmallAvatarShape),
            )
        } else {
            val firstLetter =
                remember(id, name) {
                    (name ?: id.toString()).firstOrNull()?.uppercase() ?: "?"
                }
            Text(
                text = firstLetter,
                style = MaterialTheme.typography.bodyLarge,
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@PreviewTvSpec
@Composable
fun UserIconCardImagePreview() {
    JellyVaultTheme {
        UserIconCardImage(
            id = UUID.randomUUID(),
            name = "A smith",
            imageUrl = null,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** The drawer avatar: a small rounded square like the profile tiles, never a circle */
private val SmallAvatarShape = RoundedCornerShape(percent = 25)
