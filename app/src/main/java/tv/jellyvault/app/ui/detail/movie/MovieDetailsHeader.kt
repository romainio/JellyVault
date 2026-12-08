package tv.jellyvault.app.ui.detail.movie

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.api.PersonKind
import tv.jellyvault.app.R
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.data.ChosenStreams
import tv.jellyvault.app.data.model.BaseItem
import tv.jellyvault.app.preferences.UserPreferences
import tv.jellyvault.app.ui.components.GenreText
import tv.jellyvault.app.ui.components.HeaderUtils
import tv.jellyvault.app.ui.components.OverviewText
import tv.jellyvault.app.ui.components.QuickDetails
import tv.jellyvault.app.ui.components.TitleOrLogo
import tv.jellyvault.app.ui.components.VideoStreamDetails
import tv.jellyvault.app.ui.detail.DETAIL_OVERVIEW_LINES
import tv.jellyvault.app.ui.detail.ExternalRatingsFor
import tv.jellyvault.app.ui.isNotNullOrBlank
import tv.jellyvault.app.ui.letNotEmpty
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.util.ExceptionHandler

@Composable
fun MovieDetailsHeader(
    preferences: UserPreferences,
    movie: BaseItem,
    chosenStreams: ChosenStreams?,
    bringIntoViewRequester: BringIntoViewRequester,
    overviewOnClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dto = movie.data
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier,
    ) {
        // Title
        TitleOrLogo(
            item = movie,
            showLogo = preferences.appPreferences.interfacePreferences.showLogos,
            modifier =
                Modifier
                    .fillMaxWidth(.75f)
                    .padding(start = HeaderUtils.startPadding),
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth(.60f),
        ) {
            // One line of details: year, runtime, rating chips, then the genres
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(start = HeaderUtils.startPadding, top = 10.dp, bottom = 6.dp),
            ) {
                QuickDetails(
                    movie.ui.quickDetails,
                    null,
                    textStyle = MaterialTheme.typography.bodyLarge,
                )
                ExternalRatingsFor(movie, TmdbMediaType.MOVIE, MaterialTheme.typography.bodyLarge)
                dto.genres?.letNotEmpty {
                    Text(
                        text = it.take(3).joinToString(", "),
                        style = MaterialTheme.typography.bodyLarge,
                        color = JvColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }

            // Description
            dto.overview?.let { overview ->
                OverviewText(
                    overview = overview,
                    maxLines = DETAIL_OVERVIEW_LINES,
                    onClick = overviewOnClick,
                    textBoxHeight = Dp.Unspecified,
                    modifier =
                        Modifier.onFocusChanged {
                            if (it.isFocused) {
                                scope.launch(ExceptionHandler()) {
                                    bringIntoViewRequester.bringIntoView()
                                }
                            }
                        },
                )
            }

            // Format chips (4K, Dolby Vision, Atmos, languages) under the overview
            VideoStreamDetails(
                chosenStreams = chosenStreams,
                numberOfVersions = movie.data.mediaSourceCount ?: 0,
                modifier = Modifier.padding(start = HeaderUtils.startPadding, top = 8.dp),
            )
        }
    }
}
