package tv.jellyvault.app.ui.theme.jv

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The line icons of the Minuit design (24-unit grid, 2-unit square-ended strokes), so title pages and
 * the options sheet draw crisp, consistent glyphs instead of the rounder Material ones.
 * Tint them like any icon: the stroke or fill color is replaced by the tint.
 */
object JvIcons {
    /** Three horizontal dots (the ⋯ More button): small filled squares, not the vertical Material dots */
    val More: ImageVector by lazy { filled("more", "M4.5 10.5h3v3h-3zM10.5 10.5h3v3h-3zM16.5 10.5h3v3h-3z") }

    val Check: ImageVector by lazy { stroked("check", "M4.5 12.5l5 5 10-11") }

    val Chevron: ImageVector by lazy { stroked("chev", "M9.5 5.5l6.5 6.5-6.5 6.5") }

    val Plus: ImageVector by lazy { stroked("plus", "M12 4v16M4 12h16") }

    val Film: ImageVector by lazy {
        stroked("film", "M3 5h18v14H3zM7 5v14M17 5v14M3 9.5h4M17 9.5h4M3 14.5h4M17 14.5h4")
    }

    /** Audio and subtitles */
    val Subtitles: ImageVector by lazy { stroked("subs", "M3 5h18v14H3zM6.5 11h4M12.5 11h5M6.5 15h7M15.5 15h2") }

    val Refresh: ImageVector by lazy {
        stroked("refresh", "M19.5 8A8 8 0 0 0 5 7.5M4.5 4v4h4M4.5 16a8 8 0 0 0 14.5.5M19.5 20v-4h-4")
    }

    val Trash: ImageVector by lazy {
        stroked("trash", "M4.5 6.5h15M9.5 6.5V4h5v2.5M6.5 6.5l1 13.5h9l1-13.5M10 10.5v6M14 10.5v6")
    }

    val Play: ImageVector by lazy { filled("play", "M7 4.5v15l12.5-7.5z") }

    // The ones below are drawn in the same line style for the app's other menu entries

    val Person: ImageVector by lazy { stroked("person", "M12 12.5a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4.5 20.5a7.5 7.5 0 0 1 15 0") }

    /** Add to a playlist: lines with a plus */
    val PlaylistAdd: ImageVector by lazy { stroked("playlist", "M4 6.5h11M4 12h11M4 17.5h7M17.5 14v7M14 17.5h7") }

    val Info: ImageVector by lazy { stroked("info", "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 10.5v6.5M12 7v1.5") }

    /** Go to another page (the series, the Jellyfin page) */
    val Arrow: ImageVector by lazy { stroked("arrow", "M4 12h15M13 6l6 6-6 6") }

    val Shuffle: ImageVector by lazy { stroked("shuffle", "M3 7h4l10 10h4M3 17h4l10-10h4M18 4l3 3-3 3M18 14l3 3-3 3") }

    /** Send a log to the server */
    val Upload: ImageVector by lazy { stroked("upload", "M12 20.5v-12M6.5 14l5.5-5.5 5.5 5.5M4 3.5h16") }

    /** Clear the chosen tracks */
    val Close: ImageVector by lazy { stroked("close", "M6 6l12 12M18 6L6 18") }

    /** A saga: stacked lines */
    val List: ImageVector by lazy { stroked("list", "M4 6.5h16M4 12h16M4 17.5h16") }

    /** A studio or a network */
    val Building: ImageVector by lazy { stroked("building", "M4 20.5V9l8-5 8 5v11.5M2.5 20.5h19M9.5 20.5v-6h5v6") }

    private fun stroked(
        name: String,
        path: String,
    ): ImageVector =
        ImageVector
            .Builder(name = "jv.$name", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(
                pathData = addPathNodes(path),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter,
            ).build()

    private fun filled(
        name: String,
        path: String,
    ): ImageVector =
        ImageVector
            .Builder(name = "jv.$name", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(pathData = addPathNodes(path), fill = SolidColor(Color.Black))
            .build()
}
