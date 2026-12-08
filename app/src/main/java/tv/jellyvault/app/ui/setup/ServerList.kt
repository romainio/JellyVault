package tv.jellyvault.app.ui.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import org.jellyfin.sdk.model.api.PublicSystemInfo
import tv.jellyvault.app.R
import tv.jellyvault.app.data.model.JellyfinServer
import tv.jellyvault.app.ui.components.CircularProgress
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.ui.theme.jv.profileColor
import java.util.UUID

sealed interface ServerConnectionStatus {
    data class Success(
        val systemInfo: PublicSystemInfo,
    ) : ServerConnectionStatus

    object Pending : ServerConnectionStatus

    data class Error(
        val message: String?,
    ) : ServerConnectionStatus
}

/**
 * Generate a consistent color for a UUID
 */
@Composable
fun rememberIdColor(
    id: UUID?,
    alpha: Float = 1f,
    nullColor: Color = MaterialTheme.colorScheme.surfaceVariant,
): Color =
    remember(id, alpha) {
        if (id == null) {
            return@remember nullColor
        }
        // Generate a color based on the server ID hash, fallback to URL hash
        val hash = id.hashCode()
        val hue = (hash % 360).toFloat()
        val saturation = 0.6f + ((hash / 360) % 40).toFloat() / 100f // 0.6-1.0
        val brightness = 0.4f + ((hash / 14400) % 30).toFloat() / 100f // 0.4-0.7 (darker colors)

        // Convert HSV to RGB
        val c = brightness * saturation
        val x = c * (1 - kotlin.math.abs((hue / 60f) % 2f - 1))
        val m = brightness - c

        val (r, g, b) =
            when {
                hue < 60 -> Triple(c, x, 0f)
                hue < 120 -> Triple(x, c, 0f)
                hue < 180 -> Triple(0f, c, x)
                hue < 240 -> Triple(0f, x, c)
                hue < 300 -> Triple(x, 0f, c)
                else -> Triple(c, 0f, x)
            }

        Color(
            red = (r + m).coerceIn(0f, 1f),
            green = (g + m).coerceIn(0f, 1f),
            blue = (b + m).coerceIn(0f, 1f),
            alpha = alpha,
        )
    }

/**
 * A server tile, like a profile tile: its colour and initial, a warning when it cannot be reached, a spinner while testing
 */
@Composable
fun ServerIconCard(
    server: JellyfinServer,
    serverVersionSupported: ServerVersionSupported,
    connectionStatus: ServerConnectionStatus,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    tileModifier: Modifier = Modifier,
    allowDelete: Boolean = false,
    lightState: RoomLightState? = null,
) {
    val displayText =
        remember(server) {
            (server.name ?: serverHost(server.url))
                .firstOrNull()
                ?.uppercase()
                ?: "?"
        }
    ColorProfileTile(
        label = server.name?.ifBlank { null } ?: serverHost(server.url),
        color = profileColor(server.id),
        onClick = onClick,
        onLongClick = if (allowDelete) onLongClick else null,
        lightState = lightState,
        modifier = modifier,
        tileModifier = tileModifier,
    ) {
        when {
            // Testing the connection: its version is not known yet either, so this comes before the warning
            connectionStatus == ServerConnectionStatus.Pending -> {
                CircularProgress(modifier = Modifier.size(40.dp))
            }

            connectionStatus is ServerConnectionStatus.Error || serverVersionSupported != ServerVersionSupported.SUPPORTED -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = (connectionStatus as? ServerConnectionStatus.Error)?.message,
                        tint = JvColors.Error,
                        modifier = Modifier.size(32.dp),
                    )
                    Text(
                        text = displayText,
                        style = MaterialTheme.typography.headlineSmall,
                        color = JvColors.Text,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            connectionStatus is ServerConnectionStatus.Success -> {
                TileInitial(displayText)
            }
        }
    }
}

/**
 * The glass "Add" tile of the server picker
 */
@Composable
fun AddServerCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    lightState: RoomLightState? = null,
) = AddProfileTile(
    label = stringResource(R.string.jv_add),
    onClick = onClick,
    lightState = lightState,
    modifier = modifier,
    tileModifier = Modifier.testTag("add_server"),
)
