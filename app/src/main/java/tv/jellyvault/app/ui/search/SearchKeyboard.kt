package tv.jellyvault.app.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import tv.jellyvault.app.R
import tv.jellyvault.app.ui.components.ExpandableFaButton
import tv.jellyvault.app.ui.ifElse
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.ui.theme.jv.JvShapes

private val KEY_ROWS = listOf("abcdef", "ghijkl", "mnopqr", "stuvwx", "yz1234", "567890")

/**
 * The keyboard is part of the search page: typing never goes through the system keyboard, which drops letters with
 * the TV remote. Space, erase and clear sit on the last line.
 */
@Composable
fun SearchKeyboard(
    onType: (Char) -> Unit,
    onErase: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    firstKeyFocusRequester: FocusRequester = FocusRequester(),
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(KeyGap),
        modifier = modifier.focusRestorer(firstKeyFocusRequester),
    ) {
        KEY_ROWS.forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
                row.forEachIndexed { index, c ->
                    Key(
                        onClick = { onType(c) },
                        modifier =
                            Modifier
                                .weight(1f)
                                .ifElse(rowIndex == 0 && index == 0, Modifier.focusRequester(firstKeyFocusRequester)),
                    ) {
                        Text(text = c.toString(), style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
            WideKey(stringResource(R.string.jv_key_space), null, { onType(' ') }, Modifier.weight(1f))
            WideKey(stringResource(R.string.jv_key_erase), null, onErase, Modifier.weight(1f))
            WideKey(stringResource(R.string.jv_key_clear), null, onClear, Modifier.weight(1f))
        }
    }
}

/**
 * Under the keyboard and as wide as it: how to type, and the view options
 */
@Composable
fun SearchKeyboardFooter(
    onClickViewOptions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(R.string.jv_search_keyboard_hint),
            style = MaterialTheme.typography.bodySmall,
            color = JvColors.TextMuted,
            modifier = Modifier.weight(1f),
        )
        ExpandableFaButton(
            title = R.string.view_options,
            iconStringRes = R.string.fa_sliders,
            onClick = onClickViewOptions,
        )
    }
}

private val KeyGap = 4.dp
private val KeyHeight = 36.dp

@Composable
private fun Key(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(JvShapes.Chip),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = JvColors.Glass,
                contentColor = JvColors.Text,
                focusedContainerColor = JvColors.Text,
                focusedContentColor = JvColors.Night,
                pressedContainerColor = JvColors.TextSecondary,
                pressedContentColor = JvColors.Night,
            ),
        modifier = modifier.height(KeyHeight),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) { content() }
    }
}

@Composable
private fun WideKey(
    label: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) = Key(onClick = onClick, modifier = modifier) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
        }
        Text(text = label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}
