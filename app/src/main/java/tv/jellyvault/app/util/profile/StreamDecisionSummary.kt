package tv.jellyvault.app.util.profile

import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.MediaStreamType
import java.net.URLDecoder

/**
 * The parts of a server transcoding URL worth logging to understand what the server will send
 * (which codecs, how many audio channels, and why it is transcoding at all).
 */
private val loggedTranscodeParameters =
    listOf(
        "VideoCodec",
        "AudioCodec",
        "AudioChannels",
        "MaxAudioChannels",
        "TranscodingMaxAudioChannels",
        "AudioStreamIndex",
        "TranscodeReasons",
    )

/**
 * One log line describing the server's playback decision: the chosen audio track as stored and,
 * for a transcode, the target codecs, channels and reasons. Only whitelisted parameters are kept,
 * so tokens such as `api_key` never reach the logs.
 */
fun streamDecisionSummary(
    source: MediaSourceInfo,
    audioIndex: Int?,
): String {
    val audio =
        source.mediaStreams
            ?.firstOrNull { it.type == MediaStreamType.AUDIO && (audioIndex == null || it.index == audioIndex) }
            ?.let { "${it.codec} ${it.channels ?: "?"}ch ${it.channelLayout.orEmpty()}".trim() }
            ?: "none"
    return "source audio: $audio; server stream: ${transcodeUrlSummary(source.transcodingUrl)}"
}

fun transcodeUrlSummary(url: String?): String {
    val query = url?.substringAfter('?', "")?.takeIf { it.isNotEmpty() } ?: return "untouched"
    return query
        .split('&')
        .mapNotNull { pair ->
            val key = pair.substringBefore('=')
            loggedTranscodeParameters
                .firstOrNull { it.equals(key, ignoreCase = true) }
                ?.let { "$it=${URLDecoder.decode(pair.substringAfter('=', ""), "UTF-8")}" }
        }.joinToString(", ")
        .ifEmpty { "no codec details" }
}
