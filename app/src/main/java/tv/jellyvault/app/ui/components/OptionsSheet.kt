package tv.jellyvault.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.ui.theme.jv.JvIcons
import tv.jellyvault.app.ui.theme.jv.JvMotion
import tv.jellyvault.app.ui.theme.jv.JvShapes
import tv.jellyvault.app.ui.theme.jv.jvMillis
import tv.jellyvault.app.ui.theme.jv.rememberAnimatorScale
import tv.jellyvault.app.ui.tryRequestFocus

/** One line of an [OptionsSheet] */
sealed interface OptionEntry

/** A small muted heading between groups of rows ("Audio", "Subtitles") */
data class OptionHeader(
    val text: String,
) : OptionEntry

/**
 * A row of an [OptionsSheet]: icon, label, a muted value on the right, then a chevron when it opens a choice
 * or a tick when it is one of the choices.
 */
data class OptionRow(
    val label: String,
    val icon: ImageVector? = null,
    /** Current setting, muted, on the right ("2160p", "French") */
    val value: String? = null,
    /** Opens a sub-choice: chevron on the right */
    val opensChoice: Boolean = false,
    /** Non-null for the rows of a choice: true shows the accent tick */
    val selected: Boolean? = null,
    /** Destructive (delete): red, red background when focused */
    val danger: Boolean = false,
    /** Identifies the row to give it the focus back (after a sub-choice); the label by default */
    val key: String = label,
    val onClick: () -> Unit,
) : OptionEntry

object OptionsSheetDefaults {
    /** Minuit design: a glass panel 350 dp wide, 12 dp from the top, right and bottom edges */
    val PanelWidth = 350.dp
    val PanelMargin = 12.dp

    /** The page under the sheet is dimmed so the panel stands out */
    val Scrim = JvColors.Night.copy(alpha = 0.62f)

    /**
     * The design calls for a translucent panel over a blurred page. TVs cannot blur reliably, so the panel is more opaque
     * to keep the page behind from showing through the rows
     */
    val Panel = JvColors.SurfaceHigh.copy(alpha = 0.94f)

    internal val PanelEdge = Brush.verticalGradient(listOf(JvColors.GlassEdge, Color.Transparent))

    const val FOCUSED_ROW_SCALE = 1.02f

    val RowHeight = 36.dp
}

/**
 * The "More options" sheet of the title pages: a glass panel sliding in from the right over a dimmed page,
 * instead of a centred dialog. Back calls [onBack] (go back to the parent list) or closes the sheet,
 * and the focus then goes back to the button that opened it.
 *
 * @param pageKey change it to show another list in the same sheet (a sub-choice): the focus moves to its first row,
 * or to [focusKey]
 */
@Composable
fun OptionsSheet(
    title: String,
    caption: String?,
    entries: List<OptionEntry>,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    note: String? = null,
    pageKey: Any = Unit,
    focusKey: String? = null,
    onBack: (() -> Unit)? = null,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // The sheet draws its own scrim: no second dim from the dialog window
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        LaunchedEffect(window) { window?.setDimAmount(0f) }
        OptionsSheetLayout(
            title = title,
            caption = caption,
            entries = entries,
            note = note,
            pageKey = pageKey,
            focusKey = focusKey,
            onBack = onBack ?: onDismissRequest,
            modifier = modifier,
        )
    }
}

/**
 * The scrim and the panel, without the dialog window (so tests and previews can draw it over a fake page)
 */
@Composable
fun OptionsSheetLayout(
    title: String,
    caption: String?,
    entries: List<OptionEntry>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    note: String? = null,
    pageKey: Any = Unit,
    focusKey: String? = null,
) {
    val animatorScale = rememberAnimatorScale()
    val inspection = LocalInspectionMode.current
    // The scrim fades in quickly while the panel slides in a little from the right, more slowly
    val shown = remember { Animatable(if (inspection) 1f else 0f) }
    LaunchedEffect(Unit) {
        shown.animateTo(1f, tween(jvMillis(LONG_MILLIS, animatorScale), easing = JvMotion.Easing))
    }
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .onPreviewKeyEvent { event ->
                    // Back is handled here (not by the dialog) so it can go back to the parent list of a sub-choice
                    if (event.key == Key.Back || event.key == Key.Escape) {
                        if (event.type == KeyEventType.KeyUp) onBack()
                        true
                    } else {
                        false
                    }
                },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = (shown.value * 1.9f).coerceAtMost(1f) }
                .background(OptionsSheetDefaults.Scrim),
        )
        OptionsSheetPanel(
            title = title,
            caption = caption,
            entries = entries,
            note = note,
            pageKey = pageKey,
            focusKey = focusKey,
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(OptionsSheetDefaults.PanelMargin)
                    .graphicsLayer {
                        alpha = shown.value
                        translationX = (1f - shown.value) * 20.dp.toPx()
                    },
        )
    }
}

@Composable
fun OptionsSheetPanel(
    title: String,
    caption: String?,
    entries: List<OptionEntry>,
    modifier: Modifier = Modifier,
    note: String? = null,
    pageKey: Any = Unit,
    focusKey: String? = null,
) {
    val rows = entries.filterIsInstance<OptionRow>()
    val focusRequesters = remember(pageKey, rows.size) { List(rows.size) { FocusRequester() } }
    LaunchedEffect(pageKey) {
        // The focus starts on the selected choice, else the first row
        val index =
            rows.indexOfFirst { it.key == focusKey }.takeIf { it >= 0 }
                ?: rows.indexOfFirst { it.selected == true }.takeIf { it >= 0 }
                ?: 0
        focusRequesters.getOrNull(index)?.tryRequestFocus()
    }
    Column(
        modifier =
            modifier
                .width(OptionsSheetDefaults.PanelWidth)
                .fillMaxHeight()
                .background(OptionsSheetDefaults.Panel, JvShapes.Panel)
                // Glass: a brighter top edge, like light on a pane
                .border(BorderStroke(1.dp, OptionsSheetDefaults.PanelEdge), JvShapes.Panel)
                .padding(start = 20.dp, end = 20.dp, top = 32.dp, bottom = 20.dp)
                .testTag("options_sheet"),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = JvColors.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!caption.isNullOrBlank()) {
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = JvColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Spacer(Modifier.size(12.dp))
        OptionList(entries, rows, focusRequesters)
        if (!note.isNullOrBlank()) {
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = JvColors.TextMuted,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

@Composable
private fun ColumnScope.OptionList(
    entries: List<OptionEntry>,
    rows: List<OptionRow>,
    focusRequesters: List<FocusRequester>,
) {
    // A plain scrolling column (a dozen rows at most): every row exists, so any of them can take the focus at once
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier =
            Modifier
                .weight(1f, fill = true)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
    ) {
        entries.forEach { entry ->
            when (entry) {
                is OptionHeader -> {
                    Text(
                        text = entry.text,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = JvColors.TextMuted,
                        modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 2.dp),
                    )
                }

                is OptionRow -> {
                    val index = rows.indexOf(entry)
                    OptionRowItem(
                        row = entry,
                        modifier =
                            Modifier
                                .focusRequester(focusRequesters[index])
                                .testTag("option_$index"),
                    )
                }
            }
        }
    }
}

@Composable
fun OptionRowItem(
    row: OptionRow,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    // Focused row: white with dark text (red with dark text for a destructive one)
    val base = if (row.danger) JvColors.Error else JvColors.Text
    val iconColor =
        if (focused) {
            JvColors.Night
        } else if (row.danger) {
            JvColors.Error
        } else {
            JvColors.TextSecondary
        }
    val muted = if (focused) JvColors.Night else JvColors.TextMuted
    Surface(
        onClick = row.onClick,
        interactionSource = interactionSource,
        shape = ClickableSurfaceDefaults.shape(JvShapes.Button),
        scale = ClickableSurfaceDefaults.scale(focusedScale = OptionsSheetDefaults.FOCUSED_ROW_SCALE),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = Color.Transparent,
                contentColor = base,
                focusedContainerColor = base,
                focusedContentColor = JvColors.Night,
                pressedContainerColor = base,
                pressedContentColor = JvColors.Night,
            ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .heightIn(min = OptionsSheetDefaults.RowHeight)
                    .padding(horizontal = 8.dp),
        ) {
            row.icon?.let {
                Icon(imageVector = it, contentDescription = null, tint = iconColor, modifier = Modifier.size(14.dp))
            }
            Text(
                text = row.label,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(vertical = 4.dp),
            )
            row.value?.let {
                // The label keeps the room it needs: a long value is cut, not the label
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 140.dp),
                )
            }
            when {
                row.selected != null -> {
                    Icon(
                        imageVector = JvIcons.Check,
                        contentDescription = null,
                        tint =
                            if (!row.selected) {
                                Color.Transparent
                            } else if (focused) {
                                JvColors.Night
                            } else {
                                JvColors.Accent
                            },
                        modifier = Modifier.size(14.dp),
                    )
                }

                row.opensChoice -> {
                    Icon(imageVector = JvIcons.Chevron, contentDescription = null, tint = muted, modifier = Modifier.size(12.dp))
                }
            }
        }
    }
}

private const val LONG_MILLIS = 420
