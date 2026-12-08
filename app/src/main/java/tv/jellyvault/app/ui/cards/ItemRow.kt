package tv.jellyvault.app.ui.cards

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import tv.jellyvault.app.ui.rememberInt
import tv.jellyvault.app.ui.tryRequestFocus

@Composable
fun <T> ItemRow(
    title: String,
    items: List<T?>,
    onClickItem: (Int, T) -> Unit,
    onLongClickItem: (Int, T) -> Unit,
    cardContent: @Composable (
        index: Int,
        item: T?,
        modifier: Modifier,
        onClick: () -> Unit,
        onLongClick: () -> Unit,
    ) -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 16.dp,
    showViewMore: Boolean = false,
    viewMoreCardContent: @Composable (Modifier) -> Unit = {},
    /**
     * How far the row may run past its own bounds, to the screen edges: the page's side margins. The cards keep their
     * place, but they slide out at the screen edge and the focused card's halo is not cut at the page margin.
     */
    bleedStart: Dp = 0.dp,
    bleedEnd: Dp = 0.dp,
) {
    val state = rememberLazyListState()
    val firstFocus = remember { FocusRequester() }
    val focusRequester = remember { FocusRequester() }
    var position by rememberInt()

    val currentOnClickItem by rememberUpdatedState(onClickItem)
    val currentOnLongClickItem by rememberUpdatedState(onLongClickItem)

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier =
            modifier.focusProperties {
                onEnter = {
                    focusRequester.tryRequestFocus()
                }
            },
    ) {
        ItemRowTitle(title)

        LazyRow(
            state = state,
            horizontalArrangement = Arrangement.spacedBy(horizontalPadding),
            contentPadding =
                PaddingValues(
                    start = bleedStart + horizontalPadding,
                    // A row running to the screen edge stops its last card at the safe margin, so the focused
                    // last card keeps its whole halo on screen
                    end = if (bleedEnd > 0.dp) maxOf(bleedEnd + horizontalPadding, RowEdgeSafe) else horizontalPadding,
                    top = 8.dp + GlowRoomTop,
                    bottom = 8.dp + GlowRoomBottom,
                ),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .glowRoom(bleedStart, bleedEnd)
                    .focusGroup()
                    .focusRestorer(firstFocus)
                    .focusRequester(focusRequester),
        ) {
            itemsIndexed(items) { index, item ->
                val cardModifier =
                    remember(index, position) {
                        if (index == position) {
                            Modifier.focusRequester(firstFocus)
                        } else {
                            Modifier
                        }
                    }

                val onClick =
                    remember(index, item) {
                        {
                            position = index
                            if (item != null) currentOnClickItem(index, item)
                        }
                    }

                val onLongClick =
                    remember(index, item) {
                        {
                            position = index
                            if (item != null) currentOnLongClickItem(index, item)
                        }
                    }

                cardContent.invoke(
                    index,
                    item,
                    cardModifier,
                    onClick,
                    onLongClick,
                )
            }
            if (showViewMore) {
                item {
                    val cardModifier =
                        remember(items.size, position) {
                            if (position == items.size) {
                                Modifier.focusRequester(firstFocus)
                            } else {
                                Modifier
                            }
                        }
                    viewMoreCardContent.invoke(cardModifier)
                }
            }
        }
    }
}

/**
 * A lazy row clips its content to its bounds (plus a little above and below): the focused card's halo was cut under the
 * card and at the page margins. The row is measured bigger (the halo's room above and below, the page margins on the
 * sides) but takes its usual place: the room overlaps its neighbours, which draw over the halo's faint end.
 */
private fun Modifier.glowRoom(
    bleedStart: Dp,
    bleedEnd: Dp,
): Modifier =
    layout { measurable, constraints ->
        val start = if (constraints.hasBoundedWidth) bleedStart.roundToPx() else 0
        val end = if (constraints.hasBoundedWidth) bleedEnd.roundToPx() else 0
        val top = GlowRoomTop.roundToPx()
        val bottom = GlowRoomBottom.roundToPx()
        val width = constraints.maxWidth + start + end
        val placeable =
            measurable.measure(
                if (constraints.hasBoundedWidth) constraints.copy(minWidth = width, maxWidth = width) else constraints,
            )
        val height = (placeable.height - top - bottom).coerceAtLeast(0)
        layout(placeable.width - start - end, height) {
            placeable.placeRelative(-start, -top)
        }
    }

/** Extra room for the focused card's halo, above and below the cards (the halo hangs lower than it rises) */
private val GlowRoomTop = 16.dp
private val GlowRoomBottom = 32.dp

/** The last card stops this far from the screen's right edge (the TV safe area) */
private val RowEdgeSafe = 60.dp

@Composable
@NonRestartableComposable
fun ItemRowTitle(
    title: String,
    modifier: Modifier = Modifier,
) = Text(
    text = title,
    style = MaterialTheme.typography.titleLarge,
    color = MaterialTheme.colorScheme.onBackground,
    modifier = modifier.padding(start = 8.dp),
)
