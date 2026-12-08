package tv.jellyvault.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.ProvideTextStyle
import androidx.tv.material3.Text
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.MediaStream
import tv.jellyvault.app.R
import tv.jellyvault.app.data.ChosenStreams
import tv.jellyvault.app.preferences.AppThemeColors
import tv.jellyvault.app.ui.FontAwesome
import tv.jellyvault.app.ui.PreviewTvSpec
import tv.jellyvault.app.ui.playback.audioStreamCount
import tv.jellyvault.app.ui.playback.embeddedSubtitleCount
import tv.jellyvault.app.ui.playback.externalSubtitlesCount
import tv.jellyvault.app.ui.theme.JellyVaultTheme
import tv.jellyvault.app.ui.theme.jv.Figtree
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.ui.theme.jv.JvShapes
import tv.jellyvault.app.ui.util.StreamFormatting.concatWithSpace
import tv.jellyvault.app.ui.util.StreamFormatting.formatAudioCodec
import tv.jellyvault.app.ui.util.StreamFormatting.formatSubtitleCodec
import tv.jellyvault.app.ui.util.StreamFormatting.formatVideoRange
import tv.jellyvault.app.ui.util.StreamFormatting.resolutionString
import tv.jellyvault.app.util.languageName

@Composable
@NonRestartableComposable
fun VideoStreamDetails(
    chosenStreams: ChosenStreams?,
    numberOfVersions: Int,
    modifier: Modifier = Modifier,
) = VideoStreamDetails(
    chosenStreams?.source,
    chosenStreams?.videoStream,
    chosenStreams?.audioStream,
    chosenStreams?.subtitleStream,
    numberOfVersions,
    modifier,
)

@Composable
fun VideoStreamDetails(
    source: MediaSourceInfo?,
    videoStream: MediaStream?,
    audioStream: MediaStream?,
    subtitleStream: MediaStream?,
    numberOfVersions: Int = 0,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier,
    ) {
        val video =
            remember(videoStream) {
                videoStream
                    ?.let {
                        val width = it.width
                        val height = it.height
                        val resName =
                            if (width != null && height != null) {
                                resolutionString(
                                    width,
                                    height,
                                    videoStream.isInterlaced,
                                )
                            } else {
                                null
                            }
                        val range =
                            formatVideoRange(
                                resources,
                                it.videoRange,
                                it.videoRangeType,
                                it.videoDoViTitle,
                            )
                        resName.concatWithSpace(range)
                    }
            }
        video?.let {
            StreamLabel(
                text = it,
                count = numberOfVersions,
            )
        }
        videoStream?.codec?.uppercase()?.let {
            StreamLabel(it)
        }

        val audioCount = remember(source) { source?.audioStreamCount ?: 0 }
        val audio =
            remember(audioCount, audioStream) {
                if (audioCount == 0 || audioStream == null) {
                    resources.getString(R.string.none)
                } else {
                    listOfNotNull(
                        languageName(audioStream.language),
                        formatAudioCodec(resources, audioStream.codec, audioStream.profile),
                        audioStream.channelLayout,
                    ).joinToString(" ")
                }
            }
        StreamLabel(
            text = audio,
            count = audioCount,
            icon = R.string.fa_volume_high,
            modifier = Modifier.widthIn(max = 200.dp),
        )

        val subtitleCount =
            remember(source) {
                (source?.embeddedSubtitleCount ?: 0) + (source?.externalSubtitlesCount ?: 0)
            }
        var disabled by remember { mutableStateOf(false) }
        val subtitle =
            remember(subtitleCount, subtitleStream) {
                if (subtitleCount > 0 && subtitleStream == null) {
                    disabled = true
                    resources.getString(R.string.none)
                } else if (subtitleCount == 0 || subtitleStream == null) {
                    null
                } else {
                    disabled = false
                    listOfNotNull(
                        languageName(subtitleStream.language),
                        "SDH".takeIf { subtitleStream.isHearingImpaired },
                        formatSubtitleCodec(subtitleStream.codec),
                    ).joinToString(" ")
                }
            }
        subtitle?.let {
            StreamLabel(
                text = it,
                count = subtitleCount,
                icon = R.string.fa_closed_captioning,
                modifier = Modifier.widthIn(max = 160.dp),
                disabled = disabled,
            )
        }
    }
}

@Composable
fun StreamLabel(
    text: String,
    modifier: Modifier = Modifier,
    @StringRes icon: Int? = null,
    count: Int = 0,
    disabled: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier =
            modifier
                .background(JvColors.Chip, shape = JvShapes.Chip)
                .border(1.dp, JvColors.Glass, JvShapes.Chip)
                .padding(vertical = 3.dp, horizontal = 7.dp),
    ) {
        ProvideTextStyle(
            TextStyle(
                color = JvColors.Text,
                fontFamily = Figtree,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            ),
        ) {
            if (icon != null) {
                Text(
                    text = stringResource(icon),
                    fontFamily = FontAwesome,
                    modifier = Modifier,
                )
            }
            val string =
                remember(text, disabled, count) {
                    val countToUse = if (disabled) count else count - 1
                    if (countToUse > 0) {
                        "$text (+$countToUse)"
                    } else {
                        text
                    }
                }
            Text(
                text = string,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier,
            )
        }
    }
}

@PreviewTvSpec
@Composable
private fun StreamLabelPreview() {
    JellyVaultTheme(appThemeColors = AppThemeColors.PURPLE) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier =
                    Modifier
                        .background(MaterialTheme.colorScheme.background)
                        .padding(8.dp),
            ) {
                StreamLabel("1080p")
                StreamLabel("HDR")
                StreamLabel("H264")
                StreamLabel("AC3 5.1", icon = R.string.fa_volume_high, count = 2)

                StreamLabel("PGS", count = 1)
                StreamLabel("PGS", count = 1, disabled = true)
                StreamLabel("PGS", count = 2)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier =
                    Modifier
                        .background(MaterialTheme.colorScheme.background)
                        .padding(8.dp)
                        .fillMaxWidth(.7f),
            ) {
                StreamLabel("1080p")
                StreamLabel("HDR")
                StreamLabel("English Dolby Atmos 5.1", icon = R.string.fa_volume_high, count = 2)
                StreamLabel("English SDH SRT", icon = R.string.fa_closed_captioning, count = 35)
            }
        }
    }
}
