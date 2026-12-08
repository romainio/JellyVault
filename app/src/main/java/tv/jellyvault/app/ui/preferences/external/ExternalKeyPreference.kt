package tv.jellyvault.app.ui.preferences.external

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.tv.material3.Text
import tv.jellyvault.app.R
import tv.jellyvault.app.ui.components.DialogItem
import tv.jellyvault.app.ui.components.DialogPopup
import tv.jellyvault.app.ui.preferences.ClickPreference
import tv.jellyvault.app.ui.preferences.StringInput
import tv.jellyvault.app.ui.preferences.StringInputDialog

/**
 * "Trakt key" / "MDBList key" in Settings › Catalog: without a key, what the source adds and where to get the key;
 * with one, the masked key and whether the service accepts it. Pressing it enters a key, or offers to change or remove
 * the saved one.
 */
@Composable
fun ExternalKeyPreference(
    source: ExternalSource,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    viewModel: ExternalKeysViewModel = hiltViewModel(),
) {
    val state by viewModel.state(source).collectAsState()
    var editing by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }
    ClickPreference(
        title = stringResource(source.title),
        summary = externalKeySummary(source, state),
        onClick = { if (state.maskedKey == null) editing = true else choosing = true },
        modifier = modifier,
        interactionSource = interactionSource,
    )
    DialogPopup(
        showDialog = choosing,
        title = stringResource(source.title),
        dialogItems =
            listOf(
                DialogItem(headlineContent = { Text(stringResource(R.string.external_key_change)) }, onClick = { editing = true }),
                DialogItem(
                    headlineContent = { Text(stringResource(R.string.external_key_remove)) },
                    onClick = { viewModel.remove(source) },
                ),
            ),
        onDismissRequest = { choosing = false },
        waitToLoad = false,
    )
    if (editing) {
        val onSave = { text: String ->
            viewModel.save(source, text)
            editing = false
        }
        StringInputDialog(
            input =
                StringInput(
                    title = stringResource(source.title),
                    value = "",
                    // The remote cannot always leave the text field: the keyboard ✓ (or Enter) saves
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
                    onSubmit = onSave,
                    // Readable while typing: a long key entered blind with a remote is error-prone
                    isPassword = false,
                ),
            onSave = onSave,
            onDismissRequest = { editing = false },
        )
    }
}

@Composable
internal fun externalKeySummary(
    source: ExternalSource,
    state: ExternalKeyState,
): String {
    val masked = state.maskedKey
    return when {
        state.status == KeyStatus.MALFORMED -> stringResource(R.string.external_key_malformed)
        masked == null -> stringResource(source.explain)
        state.status == KeyStatus.CONNECTED -> stringResource(R.string.external_key_connected, masked)
        state.status == KeyStatus.REJECTED -> stringResource(R.string.external_key_rejected, masked)
        state.status == KeyStatus.UNREACHABLE -> stringResource(R.string.external_key_unreachable, masked)
        else -> stringResource(R.string.external_key_checking, masked)
    }
}
