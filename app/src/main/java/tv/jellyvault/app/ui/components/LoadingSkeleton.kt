package tv.jellyvault.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tv.jellyvault.app.ui.AspectRatios
import tv.jellyvault.app.ui.Cards
import tv.jellyvault.app.ui.nav.LocalTopBarHeight
import tv.jellyvault.app.ui.theme.jv.JvShapes
import tv.jellyvault.app.ui.theme.jv.shimmer

/** Which placeholder a page shows while it loads */
enum class LoadingSkeleton {
    /** A spinner: players, setup and settings, where no layout is known yet */
    NONE,

    /** The home: a title and its summary lines, then a row of wide cards and a row of posters */
    HOME,

    /** Rows only (a library's recommended tab, a page of rows without a header) */
    ROWS,

    /** A title page: the title and its summary lines */
    TITLE,

    /** A wall of posters (a library, the favourites) */
    GRID,
}

/**
 * The page-shaped placeholder: glass blocks with the shared shimmer, at the size and place of what is coming, so the
 * page does not jump when it arrives.
 */
@Composable
fun LoadingSkeletonContent(
    skeleton: LoadingSkeleton,
    modifier: Modifier = Modifier,
) {
    when (skeleton) {
        LoadingSkeleton.NONE -> {}

        LoadingSkeleton.HOME -> {
            Box(modifier.fillMaxSize().clipToBounds()) {
                SkeletonHero(Modifier.padding(start = HeaderUtils.startPadding, top = headerTop()))
                // The rows start under the home header, where the real rows will be
                SkeletonRows(Modifier.padding(top = headerTop() + HeaderUtils.height + HeaderUtils.bottomPadding))
            }
        }

        LoadingSkeleton.ROWS -> {
            SkeletonRows(modifier.fillMaxSize().clipToBounds().padding(top = 16.dp))
        }

        LoadingSkeleton.TITLE -> {
            Box(modifier.fillMaxSize().clipToBounds()) {
                // Title pages open full screen: the placeholder title sits where the real title will appear
                SkeletonHero(Modifier.padding(start = HeaderUtils.startPadding, top = 100.dp))
            }
        }

        LoadingSkeleton.GRID -> {
            BoxWithConstraints(modifier.fillMaxSize().clipToBounds().padding(top = 16.dp, start = CARD_SPACING)) {
                // A grid shows whole posters only, as many as fit across
                val cardWidth = Cards.height2x3 * AspectRatios.TALL
                val perRow = ((maxWidth + CARD_SPACING) / (cardWidth + CARD_SPACING)).toInt().coerceAtLeast(1)
                Column(verticalArrangement = Arrangement.spacedBy(ROW_SPACING)) {
                    repeat(3) { SkeletonTrack(Cards.height2x3, AspectRatios.TALL, JvShapes.Poster, count = perRow) }
                }
            }
        }
    }
}

@Composable
private fun headerTop(): Dp = if (LocalTopBarHeight.current > 0.dp) 8.dp else HeaderUtils.topPadding

/** A title block then three summary lines, the middle one shorter */
@Composable
private fun SkeletonHero(modifier: Modifier = Modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        Block(Modifier.size(280.dp, 48.dp), JvShapes.Poster)
        Spacer(Modifier.height(8.dp))
        Block(Modifier.size(LINE_WIDTH, 14.dp), JvShapes.Poster)
        Block(Modifier.size(LINE_WIDTH * 0.6f, 14.dp), JvShapes.Poster)
        Block(Modifier.size(LINE_WIDTH, 14.dp), JvShapes.Poster)
    }
}

/** A row of wide cards then a row of posters, each under its title, laid out as the home rows */
@Composable
private fun SkeletonRows(modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        SkeletonRow(Cards.heightEpisode, AspectRatios.WIDE, JvShapes.Landscape, count = 5)
        SkeletonRow(Cards.height2x3, AspectRatios.TALL, JvShapes.Poster, count = 9)
    }
}

@Composable
private fun SkeletonRow(
    height: Dp,
    aspectRatio: Float,
    shape: Shape,
    count: Int,
) {
    // As ItemRow: title 8 dp in, cards 16 dp in with 8 dp above and below, then the home's 8 dp between rows
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
        Block(Modifier.padding(start = 8.dp).size(160.dp, 16.dp), JvShapes.Chip)
        SkeletonTrack(height, aspectRatio, shape, count, Modifier.padding(start = CARD_SPACING, top = 8.dp, bottom = 8.dp))
    }
}

@Composable
private fun SkeletonTrack(
    height: Dp,
    aspectRatio: Float,
    shape: Shape,
    count: Int,
    modifier: Modifier = Modifier,
) {
    // Wider than the screen on purpose: the row runs off the right edge like a real one
    Row(
        horizontalArrangement = Arrangement.spacedBy(CARD_SPACING),
        verticalAlignment = Alignment.Top,
        modifier = modifier.fillMaxWidth().wrapContentWidth(Alignment.Start, unbounded = true),
    ) {
        repeat(count) { Block(Modifier.size(height * aspectRatio, height), shape) }
    }
}

@Composable
private fun Block(
    modifier: Modifier,
    shape: Shape,
) = Box(modifier.shimmer(shape = shape))

private val LINE_WIDTH = 440.dp
private val CARD_SPACING = 16.dp
private val ROW_SPACING = 24.dp
