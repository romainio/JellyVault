package tv.jellyvault.app.ui.detail.series

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.PersonKind
import tv.jellyvault.app.R
import tv.jellyvault.app.data.model.BaseItem
import tv.jellyvault.app.data.model.Person
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.ui.theme.jv.JvShapes
import tv.jellyvault.app.util.languageName

/** One line of the facts panel: "Starring" and the names */
data class Fact(
    val label: String,
    val value: String,
)

/**
 * The facts under a series page: who made it, the first four actors, and the audio and subtitle
 * languages of its episodes' file. Lines without data are left out.
 */
@Composable
fun rememberSeriesFacts(
    people: List<Person>,
    episode: BaseItem?,
): List<Fact> {
    val resources = LocalResources.current
    return remember(people, episode, resources) {
        buildList {
            val creators = people.namesOf(PersonKind.CREATOR)
            val directors = people.namesOf(PersonKind.DIRECTOR)
            when {
                creators.isNotEmpty() -> {
                    add(Fact(resources.getString(R.string.jv_facts_created_by), creators.take(3).joinToString(", ")))
                }

                directors.isNotEmpty() -> {
                    add(
                        Fact(resources.getString(R.string.jv_facts_directed_by), directors.take(3).joinToString(", ")),
                    )
                }
            }
            people.namesOf(PersonKind.ACTOR).take(4).takeIf { it.isNotEmpty() }?.let {
                add(Fact(resources.getString(R.string.jv_facts_starring), it.joinToString(", ")))
            }
            val streams =
                episode
                    ?.data
                    ?.mediaSources
                    ?.firstOrNull()
                    ?.mediaStreams
                    .orEmpty()
            languagesOf(streams.filter { it.type == MediaStreamType.AUDIO }.map { it.language })?.let {
                add(Fact(resources.getString(R.string.audio), it))
            }
            languagesOf(streams.filter { it.type == MediaStreamType.SUBTITLE }.map { it.language })?.let {
                add(Fact(resources.getString(R.string.subtitles), it))
            }
        }
    }
}

private fun List<Person>.namesOf(kind: PersonKind): List<String> =
    filter {
        it.type == kind
    }.mapNotNull { it.name?.takeIf(String::isNotBlank) }.distinct()

/** "French, english": named in the device's language, the first one capitalised, unknown ones left out */
internal fun languagesOf(codes: List<String?>): String? =
    codes
        .filterNotNull()
        .filter { it.isNotBlank() && it != "und" }
        .map { languageName(it) }
        .distinct()
        .takeIf { it.isNotEmpty() }
        ?.joinToString(", ")
        ?.replaceFirstChar { it.titlecase() }

/** Glass panel of label / value lines, separated by fine rules */
@Composable
fun FactsPanel(
    facts: List<Fact>,
    modifier: Modifier = Modifier,
) {
    if (facts.isEmpty()) return
    Column(
        modifier =
            modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth()
                .background(JvColors.Glass, JvShapes.Panel)
                .border(BorderStroke(1.dp, PanelTopEdge), JvShapes.Panel)
                .padding(horizontal = 20.dp, vertical = 6.dp),
    ) {
        facts.forEachIndexed { index, fact ->
            if (index > 0) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(JvColors.GlassStrong),
                )
            }
            Row(modifier = Modifier.padding(vertical = 8.dp)) {
                Text(
                    text = fact.label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = JvColors.TextMuted,
                    maxLines = 1,
                    modifier = Modifier.width(130.dp),
                )
                Text(
                    text = fact.value,
                    style = MaterialTheme.typography.bodyLarge,
                    color = JvColors.Text,
                    maxLines = 2,
                )
            }
        }
    }
}

private val PanelTopEdge = Brush.verticalGradient(listOf(JvColors.GlassEdge, Color.Transparent))
