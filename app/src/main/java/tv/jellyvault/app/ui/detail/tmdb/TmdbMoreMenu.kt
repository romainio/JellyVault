package tv.jellyvault.app.ui.detail.tmdb

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import tv.jellyvault.app.R
import tv.jellyvault.app.catalog.BrowseTarget
import tv.jellyvault.app.catalog.tmdb.TmdbDetails
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.data.model.BaseItem
import tv.jellyvault.app.ui.components.MoreButton
import tv.jellyvault.app.ui.components.OptionRow
import tv.jellyvault.app.ui.components.OptionsSheet
import tv.jellyvault.app.ui.components.ScrollableDialog
import tv.jellyvault.app.ui.formatDuration
import tv.jellyvault.app.ui.theme.jv.JvIcons
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

sealed interface TmdbMoreEntry {
    data object Cast : TmdbMoreEntry

    data class Saga(
        val target: BrowseTarget,
    ) : TmdbMoreEntry

    data class Studio(
        val target: BrowseTarget,
    ) : TmdbMoreEntry

    data object Info : TmdbMoreEntry

    /** The Jellyfin page of a title in the library (chapters, versions…) */
    data object JellyfinPage : TmdbMoreEntry
}

/**
 * Entries of the More menu of a TMDB detail page, empty parts left out
 */
fun tmdbMoreEntries(
    details: TmdbDetails,
    owned: Boolean = false,
): List<TmdbMoreEntry> =
    buildList {
        if (details.cast.isNotEmpty()) add(TmdbMoreEntry.Cast)
        details.collection?.let { add(TmdbMoreEntry.Saga(BrowseTarget.AnyCollection(it.id, it.name))) }
        if (details.item.mediaType == TmdbMediaType.MOVIE) {
            details.studio?.let { add(TmdbMoreEntry.Studio(BrowseTarget.AnyCompany(it.id, it.name))) }
        } else {
            details.network?.let { add(TmdbMoreEntry.Studio(BrowseTarget.AnyNetwork(it.id, it.name))) }
        }
        add(TmdbMoreEntry.Info)
        if (owned) add(TmdbMoreEntry.JellyfinPage)
    }

/** A TMDB date (yyyy-MM-dd) in the interface's short format, e.g. 14/10/2026 in French or 10/14/26 in English */
private fun localDate(raw: String): String =
    runCatching { LocalDate.parse(raw).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT)) }.getOrDefault(raw)

/**
 * Director or creators, dates, countries, runtime or seasons, budget
 */
@Composable
fun TmdbInfoDialog(
    details: TmdbDetails,
    onDismiss: () -> Unit,
) {
    val movie = details.item.mediaType == TmdbMediaType.MOVIE
    val rows =
        buildList<Pair<Int, String>> {
            if (details.makers.isNotEmpty()) {
                add((if (movie) R.string.tmdb_info_made_by else R.string.tmdb_info_created_by) to details.makers.joinToString(", "))
            }
            details.releaseDate?.let { add(R.string.tmdb_info_release to localDate(it)) }
            if (details.countries.isNotEmpty()) add(R.string.tmdb_info_countries to details.countries.joinToString(", "))
        }
    val resources = LocalResources.current
    val runtime = details.runtimeMinutes?.takeIf { it > 0 }?.let { resources.formatDuration(it.minutes) }
    val seasons =
        details.seasons.size.takeIf { !movie && it > 0 }?.let { count ->
            pluralStringResource(R.plurals.tmdb_seasons, count, count) + (details.episodeCount?.let { " · $it épisodes" } ?: "")
        }
    val budget =
        details.budget?.let { NumberFormat.getCurrencyInstance(Locale.US).apply { maximumFractionDigits = 0 }.format(it) }
    ScrollableDialog(onDismissRequest = onDismiss) {
        item {
            Text(
                stringResource(R.string.tmdb_info),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        rows.forEach { (label, value) -> item { InfoRow(label, value) } }
        runtime?.let { item { InfoRow(R.string.tmdb_info_runtime, it) } }
        seasons?.let { item { InfoRow(R.string.tmdb_info_seasons, it) } }
        budget?.let { item { InfoRow(R.string.tmdb_info_budget, it) } }
    }
}

@Composable
private fun InfoRow(
    @StringRes label: Int,
    value: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * ⋯ More button of the TMDB detail page: the same square button and options sheet as the Jellyfin title pages.
 * A title already in the library also gets its watched and favorite toggles there.
 */
@Composable
fun TmdbMoreButton(
    details: TmdbDetails,
    owned: Boolean,
    onOpenJellyfinPage: () -> Unit,
    onBrowse: (BrowseTarget) -> Unit,
    modifier: Modifier = Modifier,
    /** The library's movie or series, with its user data, when the title is in the library */
    ownedTitle: BaseItem? = null,
    onToggleWatched: () -> Unit = {},
    onToggleFavorite: () -> Unit = {},
    /** Line under the list (where a request goes) */
    note: String? = null,
) {
    var showMore by remember { mutableStateOf(false) }
    var showCast by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    val resources = LocalResources.current
    val movie = details.item.mediaType == TmdbMediaType.MOVIE
    MoreButton(
        title = stringResource(R.string.tmdb_more),
        onClick = { showMore = true },
        modifier = modifier,
    )
    if (showMore) {
        fun close(then: () -> Unit): () -> Unit =
            {
                showMore = false
                then()
            }
        val rows =
            buildList {
                ownedTitle?.let { title ->
                    add(
                        OptionRow(
                            resources.getString(if (title.played) R.string.mark_unwatched else R.string.mark_watched),
                            JvIcons.Check,
                            onClick = close(onToggleWatched),
                        ),
                    )
                    add(
                        OptionRow(
                            resources.getString(if (title.favorite) R.string.remove_favorite else R.string.add_favorite),
                            if (title.favorite) JvIcons.Check else JvIcons.Plus,
                            onClick = close(onToggleFavorite),
                        ),
                    )
                }
                tmdbMoreEntries(details, owned).forEach { entry ->
                    when (entry) {
                        TmdbMoreEntry.Cast -> {
                            add(OptionRow(resources.getString(R.string.tmdb_cast), JvIcons.Person, onClick = close { showCast = true }))
                        }

                        is TmdbMoreEntry.Saga -> {
                            add(
                                OptionRow(
                                    resources.getString(R.string.jv_options_saga),
                                    JvIcons.List,
                                    value = details.collection?.name,
                                    onClick = close { onBrowse(entry.target) },
                                ),
                            )
                        }

                        is TmdbMoreEntry.Studio -> {
                            add(
                                OptionRow(
                                    resources.getString(if (movie) R.string.jv_options_studio else R.string.jv_options_network),
                                    JvIcons.Building,
                                    value = if (movie) details.studio?.name else details.network?.name,
                                    onClick = close { onBrowse(entry.target) },
                                ),
                            )
                        }

                        TmdbMoreEntry.Info -> {
                            add(OptionRow(resources.getString(R.string.tmdb_info), JvIcons.Info, onClick = close { showInfo = true }))
                        }

                        TmdbMoreEntry.JellyfinPage -> {
                            add(OptionRow(resources.getString(R.string.tmdb_full_page), JvIcons.Arrow, onClick = close(onOpenJellyfinPage)))
                        }
                    }
                }
            }
        OptionsSheet(
            title = resources.getString(R.string.jv_options_title),
            caption = details.item.title,
            entries = rows,
            note = note,
            onDismissRequest = { showMore = false },
        )
    }
    if (showCast) TmdbCastDialog(details.cast) { showCast = false }
    if (showInfo) TmdbInfoDialog(details) { showInfo = false }
}
