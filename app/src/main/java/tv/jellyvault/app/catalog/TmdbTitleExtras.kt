package tv.jellyvault.app.catalog

import tv.jellyvault.app.catalog.tmdb.TmdbDetails
import tv.jellyvault.app.data.model.BaseItem

/**
 * What a library title page borrows from the title's TMDB details, which it already loads for its "More like this"
 * row: no request of its own
 */
data class TmdbTitleExtras(
    /** In the interface language (English when TMDB has no translation) */
    val overview: String?,
    /** Full-size backdrop without text, for a title Jellyfin has no backdrop for */
    val backdropUrl: String?,
) {
    companion object {
        fun of(details: TmdbDetails) = TmdbTitleExtras(details.item.overview, details.item.backdropUrl)
    }
}

/**
 * This title with TMDB's summary when its own is missing or much shorter, and TMDB's backdrop when Jellyfin has none.
 * The same instance when nothing changes, so the page does not redraw for nothing.
 */
fun BaseItem.withTmdbExtras(extras: TmdbTitleExtras?): BaseItem {
    if (extras == null) return this
    val overview = richerOverview(data.overview, extras.overview)
    val backdrop =
        backdropUrlOverride
            ?: extras.backdropUrl?.takeIf { data.backdropImageTags.isNullOrEmpty() && data.parentBackdropItemId == null }
    if (overview == data.overview && backdrop == backdropUrlOverride) return this
    return copy(data = if (overview == data.overview) data else data.copy(overview = overview), backdropUrlOverride = backdrop)
}

/**
 * The summary to show: the library's own (it may have been edited on the server) unless it is empty, or a stub of a
 * line while TMDB tells the story in at least half as many words again
 */
internal fun richerOverview(
    own: String?,
    tmdb: String?,
): String? {
    val mine = own?.trim().orEmpty()
    val theirs = tmdb?.trim().orEmpty()
    return when {
        theirs.isEmpty() -> own
        mine.isEmpty() -> theirs
        mine.length < SHORT_OVERVIEW && theirs.length >= mine.length * 3 / 2 -> theirs
        else -> own
    }
}

/** Under this many characters a summary is a stub: about one line of the title page */
internal const val SHORT_OVERVIEW = 100
