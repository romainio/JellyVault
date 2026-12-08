package tv.jellyvault.app.ui.components

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.serializer.toUUIDOrNull
import tv.jellyvault.app.R
import tv.jellyvault.app.data.model.BaseItem
import tv.jellyvault.app.data.model.ItemPlayback
import tv.jellyvault.app.data.model.TrackIndex
import tv.jellyvault.app.preferences.PlayerBackend
import tv.jellyvault.app.ui.formatBitrate
import tv.jellyvault.app.ui.isNotNullOrBlank
import tv.jellyvault.app.ui.nav.Destination
import tv.jellyvault.app.ui.playback.SimpleMediaStream
import tv.jellyvault.app.ui.theme.jv.JvIcons
import tv.jellyvault.app.util.languageName
import tv.jellyvault.app.util.supportedPlayableTypes
import tv.jellyvault.app.util.supportedShufflableTypes
import kotlin.time.Duration

private enum class TitleOptionsPage { MAIN, VERSION, TRACKS, PLAY_WITH }

private const val KEY_VERSION = "version"
private const val KEY_TRACKS = "tracks"
private const val KEY_PLAY_WITH = "play_with"

/**
 * The ⋯ More options of a movie, series or episode page in the options sheet: watched, favorite,
 * version, audio and subtitles first, then the app's other entries, delete last. Version, tracks and "Play with"
 * open their choice in the same sheet; Back goes back to the list.
 * Play, resume and restart are left out: they are the buttons right beside ⋯ More.
 */
@Composable
fun TitleOptionsSheet(
    onDismissRequest: () -> Unit,
    contextMenu: ContextMenu.ForBaseItem,
    getMediaSource: ((dto: BaseItemDto, itemPlayback: ItemPlayback?) -> MediaSourceInfo?)?,
    preferredSubtitleLanguage: String?,
) {
    val item = contextMenu.item
    val actions = contextMenu.actions
    val chosenStreams = contextMenu.chosenStreams
    val resources = LocalResources.current
    var page by remember { mutableStateOf(TitleOptionsPage.MAIN) }
    var focusKey by remember { mutableStateOf<String?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    // The version that will play: the chosen one, else the one the app would pick
    val source =
        remember(item, chosenStreams) {
            if (!contextMenu.showStreamChoices) {
                null
            } else {
                getMediaSource?.invoke(item.data, chosenStreams?.itemPlayback)
                    ?: chosenStreams?.source
                    ?: item.data.mediaSources?.firstOrNull()
            }
        }
    val streams = source?.mediaStreams.orEmpty()
    val audioStreams = streams.filter { it.type == MediaStreamType.AUDIO }
    val subtitleStreams = streams.filter { it.type == MediaStreamType.SUBTITLE }
    val sources =
        item.data.mediaSources
            .orEmpty()
            .filter { it.id.isNotNullOrBlank() }

    fun open(
        target: TitleOptionsPage,
        key: String,
    ) {
        focusKey = key
        page = target
    }

    fun close(then: () -> Unit) {
        onDismissRequest()
        then()
    }

    val backToList = { page = TitleOptionsPage.MAIN }
    // One sheet (one dialog window) for every page: a sub-choice replaces the rows instead of opening a new window
    val (sheetTitle, entries) =
        when (page) {
            TitleOptionsPage.MAIN -> {
                resources.getString(R.string.jv_options_title) to
                    titleOptionRows(
                        resources = resources,
                        contextMenu = contextMenu,
                        versionValue = source?.let { sourceName(it) }.takeIf { contextMenu.showStreamChoices && sources.size > 1 },
                        tracksValue =
                            if (contextMenu.showStreamChoices && (audioStreams.size > 1 || subtitleStreams.isNotEmpty())) {
                                (chosenStreams?.audioStream ?: audioStreams.firstOrNull { it.isDefault } ?: audioStreams.firstOrNull())
                                    ?.let { languageLabel(resources, it) }
                                    .orEmpty()
                            } else {
                                null
                            },
                        onOpen = ::open,
                        onClose = ::close,
                        onDelete = { showDeleteDialog = true },
                    )
            }

            TitleOptionsPage.VERSION -> {
                val selectedId = (chosenStreams?.source ?: source)?.id?.toUUIDOrNull()
                resources.getString(R.string.version) to
                    sources.map { s ->
                        OptionRow(
                            label = sourceName(s),
                            value =
                                listOfNotNull(
                                    s.mediaStreams?.firstOrNull { it.type == MediaStreamType.VIDEO }?.displayTitle,
                                    s.bitrate?.let(::formatBitrate),
                                ).joinToString(", ").ifBlank { null },
                            selected = s.id?.toUUIDOrNull() == selectedId,
                            key = s.id.orEmpty(),
                        ) { close { actions.onChooseVersion(item, s) } }
                    }
            }

            TitleOptionsPage.TRACKS -> {
                resources.getString(R.string.jv_options_audio_subtitles) to
                    trackRows(
                        resources = resources,
                        audioStreams = audioStreams,
                        subtitleStreams = subtitleStreams,
                        audioIndex = chosenStreams?.audioStream?.index,
                        subtitleIndex = chosenStreams?.subtitleStream?.index,
                        preferredSubtitleLanguage = preferredSubtitleLanguage,
                    ) { type, index ->
                        // Saved at once, as before: the next choice starts from the saved one
                        close { actions.onChooseTracks(ChosenTrackResult(item, type, index, chosenStreams?.itemPlayback)) }
                    }
            }

            TitleOptionsPage.PLAY_WITH -> {
                fun play(
                    transcode: Boolean,
                    backend: PlayerBackend?,
                ) = close {
                    actions.navigateTo(
                        Destination.Playback(
                            itemId = item.id,
                            positionMs = item.resumeMs,
                            forceTranscoding = transcode,
                            backend = backend,
                        ),
                    )
                }
                resources.getString(R.string.play_with) to
                    playWithBackends(resources).map { (backend, name) ->
                        OptionRow(name) { play(false, backend) }
                    } + OptionRow(resources.getString(R.string.transcoding)) { play(true, null) }
            }
        }
    OptionsSheet(
        title = sheetTitle,
        caption = item.title,
        entries = entries,
        onDismissRequest = onDismissRequest,
        pageKey = page,
        focusKey = focusKey.takeIf { page == TitleOptionsPage.MAIN },
        onBack = backToList.takeIf { page != TitleOptionsPage.MAIN },
    )
    if (showDeleteDialog) {
        // The same confirmation as before: nothing is deleted from one press
        ConfirmDeleteDialog(
            itemTitle = item.title ?: "",
            onCancel = { showDeleteDialog = false },
            onConfirm = {
                showDeleteDialog = false
                close { actions.onDeleteItem(item) }
            },
            elevation = 3.dp,
        )
    }
}

/**
 * The rows of the main list. [versionValue] and [tracksValue] are null when that choice is not offered
 */
private fun titleOptionRows(
    resources: Resources,
    contextMenu: ContextMenu.ForBaseItem,
    versionValue: String?,
    tracksValue: String?,
    onOpen: (TitleOptionsPage, String) -> Unit,
    onClose: (() -> Unit) -> Unit,
    onDelete: () -> Unit,
): List<OptionEntry> {
    val item = contextMenu.item
    val actions = contextMenu.actions
    val watched = item.played
    val favorite = item.favorite
    val chosenStreams = contextMenu.chosenStreams
    return buildList {
        add(
            OptionRow(
                resources.getString(if (watched) R.string.mark_unwatched else R.string.mark_watched),
                JvIcons.Check,
                key = "watched",
            ) { onClose { actions.onClickWatch(item.id, !watched) } },
        )
        add(
            OptionRow(
                resources.getString(if (favorite) R.string.remove_favorite else R.string.add_favorite),
                if (favorite) JvIcons.Check else JvIcons.Plus,
                key = "favorite",
            ) { onClose { actions.onClickFavorite(item.id, !favorite) } },
        )
        versionValue?.let {
            add(
                OptionRow(resources.getString(R.string.version), JvIcons.Film, value = it, opensChoice = true, key = KEY_VERSION) {
                    onOpen(TitleOptionsPage.VERSION, KEY_VERSION)
                },
            )
        }
        tracksValue?.let {
            add(
                OptionRow(
                    resources.getString(R.string.jv_options_audio_subtitles),
                    JvIcons.Subtitles,
                    value = it.ifBlank { null },
                    opensChoice = true,
                    key = KEY_TRACKS,
                ) { onOpen(TitleOptionsPage.TRACKS, KEY_TRACKS) },
            )
        }
        actions.onShowCast
            ?.takeIf { actions.castForItemId == null || actions.castForItemId == item.id }
            ?.let { show ->
                add(OptionRow(resources.getString(R.string.tmdb_cast), JvIcons.Person, key = "cast") { onClose { show(item) } })
            }
        if (item.type in supportedShufflableTypes) {
            add(
                OptionRow(resources.getString(R.string.shuffle), JvIcons.Shuffle, key = "shuffle") {
                    onClose { actions.navigateTo(Destination.PlaybackList(itemId = item.id, shuffle = true)) }
                },
            )
        }
        if (contextMenu.showGoTo && item.type != BaseItemKind.AUDIO) {
            add(OptionRow(resources.getString(R.string.go_to), JvIcons.Arrow, key = "go_to") { onClose { actions.onClickGoTo(item) } })
        }
        item.data.seriesId?.let { seriesId ->
            add(
                OptionRow(resources.getString(R.string.go_to_series), JvIcons.Arrow, key = "series") {
                    onClose { actions.navigateTo(Destination.MediaItem(seriesId, BaseItemKind.SERIES, null)) }
                },
            )
        }
        if (contextMenu.showRemoveFromPlaylist) {
            add(
                OptionRow(resources.getString(R.string.remove_from_playlist), JvIcons.Close, key = "playlist_remove") {
                    onClose { actions.onRemoveFromPlaylist(contextMenu.index, item.id) }
                },
            )
        }
        add(
            OptionRow(resources.getString(R.string.add_to_playlist), JvIcons.PlaylistAdd, key = "playlist") {
                onClose { actions.onClickAddPlaylist(item.id) }
            },
        )
        if (item.data.mediaSources?.isNotEmpty() == true) {
            add(
                OptionRow(resources.getString(R.string.media_information), JvIcons.Info, key = "info") {
                    onClose { actions.onShowOverview(item) }
                },
            )
        }
        if (contextMenu.showStreamChoices && (chosenStreams?.itemPlayback != null || chosenStreams?.plc != null)) {
            add(
                OptionRow(resources.getString(R.string.clear_track_choices), JvIcons.Close, key = "clear_tracks") {
                    onClose { actions.onClearChosenStreams(chosenStreams) }
                },
            )
        }
        if (contextMenu.canRemoveContinueWatching && !watched && item.playbackPosition > Duration.ZERO) {
            add(
                OptionRow(resources.getString(R.string.remove_continue_watching), JvIcons.Close, key = "continue") {
                    onClose { actions.onClickWatch(item.id, false) }
                },
            )
        }
        if (contextMenu.canRemoveNextUp && item.type == BaseItemKind.EPISODE && item.data.seriesId != null) {
            add(
                OptionRow(resources.getString(R.string.remove_next_up), JvIcons.Close, key = "next_up") {
                    onClose { actions.onClickRemoveFromNextUp(item) }
                },
            )
        }
        if (item.type in supportedPlayableTypes) {
            add(
                OptionRow(resources.getString(R.string.play_with), JvIcons.Play, opensChoice = true, key = KEY_PLAY_WITH) {
                    onOpen(TitleOptionsPage.PLAY_WITH, KEY_PLAY_WITH)
                },
            )
        }
        if (item.data.mediaSources?.isNotEmpty() == true) {
            add(
                OptionRow(resources.getString(R.string.send_media_info_log_to_server), JvIcons.Upload, key = "send_log") {
                    onClose { actions.onSendMediaInfo(item.id) }
                },
            )
        }
        if (contextMenu.canDelete) {
            add(
                OptionRow(
                    resources.getString(R.string.jv_options_delete),
                    JvIcons.Trash,
                    danger = true,
                    key = "delete",
                    onClick = onDelete,
                ),
            )
        }
    }
}

private fun sourceName(source: MediaSourceInfo): String = source.name ?: source.path ?: source.id ?: ""

/**
 * The audio tracks, then "None", "Only forced" and the subtitles (the preferred language first)
 */
private fun trackRows(
    resources: Resources,
    audioStreams: List<MediaStream>,
    subtitleStreams: List<MediaStream>,
    audioIndex: Int?,
    subtitleIndex: Int?,
    preferredSubtitleLanguage: String?,
    choose: (MediaStreamType, Int) -> Unit,
): List<OptionEntry> =
    buildList {
        if (audioStreams.size > 1) {
            add(OptionHeader(resources.getString(R.string.audio)))
            audioStreams.forEach { s ->
                add(trackRow(resources, s, s.index == audioIndex) { choose(MediaStreamType.AUDIO, s.index) })
            }
        }
        if (subtitleStreams.isNotEmpty()) {
            add(OptionHeader(resources.getString(R.string.subtitles)))
            add(
                OptionRow(resources.getString(R.string.none), selected = subtitleIndex == null, key = "sub_none") {
                    choose(MediaStreamType.SUBTITLE, TrackIndex.DISABLED)
                },
            )
            add(
                OptionRow(
                    resources.getString(R.string.only_forced_subtitles),
                    selected = subtitleIndex == TrackIndex.ONLY_FORCED,
                    key = "sub_forced",
                ) { choose(MediaStreamType.SUBTITLE, TrackIndex.ONLY_FORCED) },
            )
            val sorted =
                if (preferredSubtitleLanguage.isNotNullOrBlank()) {
                    subtitleStreams.sortedByDescending { it.language != null && it.language == preferredSubtitleLanguage }
                } else {
                    subtitleStreams
                }
            sorted.forEach { s ->
                add(trackRow(resources, s, s.index == subtitleIndex) { choose(MediaStreamType.SUBTITLE, s.index) })
            }
        }
    }

/** "French" for the value of the row, the full track title when it has no language */
private fun languageLabel(
    resources: Resources,
    stream: MediaStream,
): String =
    stream.language?.let(::languageName)?.takeIf { it.isNotBlank() }
        ?: SimpleMediaStream.from(resources, stream, false).displayTitle

/**
 * A track row: the language as label, the rest (codec, channels, forced…) as the muted value
 */
private fun trackRow(
    resources: Resources,
    stream: MediaStream,
    selected: Boolean,
    onClick: () -> Unit,
): OptionRow {
    val simple = SimpleMediaStream.from(resources, stream, true)
    val language = stream.language?.let(::languageName)?.takeIf { it.isNotBlank() }
    val label = simple.streamTitle ?: language ?: simple.displayTitle
    val value =
        if (simple.streamTitle != null) {
            simple.displayTitle
        } else if (language != null) {
            simple.displayTitle
                .removePrefix(language)
                .trim()
                .ifBlank { null }
        } else {
            null
        }
    return OptionRow(label = label, value = value, selected = selected, key = "track_${stream.index}", onClick = onClick)
}
