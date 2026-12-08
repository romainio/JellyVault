package tv.jellyvault.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import tv.jellyvault.app.R
import tv.jellyvault.app.catalog.mdblist.TitleRatings
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.ui.theme.jv.JvShapes
import java.util.Locale

/** Rotten Tomatoes' own line between a fresh and a rotten tomato */
private const val FRESH_MIN_PERCENT = 60

/** Metacritic's own colour bands: green from 61, yellow from 40, red below */
private const val METACRITIC_GOOD = 61
private const val METACRITIC_MIXED = 40

/** The sites' own marks, so a chip reads without a long label: IMDb's yellow, Metacritic's bands, Letterboxd's dots */
private val ImdbYellow = Color(0xFFF5C518)
private val MetacriticGreen = Color(0xFF66CC33)
private val MetacriticYellow = Color(0xFFFFCC33)
private val MetacriticRed = Color(0xFFFF0000)
private val LetterboxdDots = listOf(Color(0xFFFF8000), Color(0xFF00E054), Color(0xFF40BCF4))

/**
 * IMDb, Rotten Tomatoes, Metacritic and Letterboxd ratings as the same dark chips as the TMDB rating of [QuickDetails],
 * to sit right after it on a title page. Chips that do not fit on the line are left out whole (never cut), in that
 * order of importance. [skipTomatoes] when the page already shows Jellyfin's Rotten Tomatoes chip.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExternalRatingChips(
    ratings: TitleRatings?,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = MaterialTheme.typography.titleSmall,
    skipTomatoes: Boolean = false,
) {
    if (ratings == null || ratings.isEmpty) return
    val inlineContentMap = rememberQuickDetailsContentMap(textStyle)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
        maxLines = 1,
        modifier = modifier,
    ) {
        ratings.imdb?.let { value ->
            RatingChip {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.background(ImdbYellow, RoundedCornerShape(3.dp)).padding(horizontal = 4.dp),
                ) {
                    Text("IMDb", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black, color = Color.Black)
                }
                ChipText(decimal(value), textStyle)
            }
        }
        ratings.tomatoes?.takeUnless { skipTomatoes }?.let { percent ->
            RatingChip {
                val text = stringResource(R.string.rating_tomatoes, percent)
                QuickDetailsText(
                    buildAnnotatedString {
                        appendInlineContent(if (percent >= FRESH_MIN_PERCENT) "fresh" else "rotten")
                        append(" ")
                        append(text)
                    },
                    Modifier,
                    textStyle,
                    inlineContentMap,
                )
            }
        }
        ratings.metacritic?.let { score ->
            // Metacritic's mark is the score in its coloured square
            val (background, ink) =
                when {
                    score >= METACRITIC_GOOD -> MetacriticGreen to Color.White
                    score >= METACRITIC_MIXED -> MetacriticYellow to Color.Black
                    else -> MetacriticRed to Color.White
                }
            Box(modifier = Modifier.background(background, JvShapes.Chip).padding(horizontal = 6.dp, vertical = 1.dp)) {
                Text(score.toString(), style = textStyle, fontWeight = FontWeight.Bold, color = ink, maxLines = 1)
            }
        }
        ratings.letterboxd?.let { value ->
            RatingChip {
                LetterboxdMark()
                ChipText(decimal(value), textStyle)
            }
        }
    }
}

private fun decimal(value: Double) = String.format(Locale.getDefault(), "%.1f", value)

@Composable
private fun RatingChip(content: @Composable RowScope.() -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .background(JvColors.Chip, JvShapes.Chip)
                .border(1.dp, JvColors.Glass, JvShapes.Chip)
                .padding(horizontal = 6.dp, vertical = 1.dp),
        content = content,
    )
}

@Composable
private fun ChipText(
    text: String,
    textStyle: TextStyle,
) = Text(text = text, style = textStyle, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)

/** Letterboxd's three overlapping dots */
@Composable
private fun LetterboxdMark() {
    Canvas(Modifier.size(width = 17.dp, height = 7.dp)) {
        val radius = size.height / 2
        val step = (size.width - 2 * radius) / (LetterboxdDots.size - 1)
        LetterboxdDots.forEachIndexed { i, color ->
            drawCircle(color, radius, Offset(radius + i * step, radius))
        }
    }
}
