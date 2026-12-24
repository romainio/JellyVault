package tv.jellyvault.app.catalog

import tv.jellyvault.app.catalog.tmdb.TmdbMediaType

/**
 * What a genre page opens for series. TMDB merges some genres for series ("Sci-Fi & Fantasy" is one id), so two genres
 * with the same target would open the same page twice.
 */
private fun CatalogGenre.seriesTarget() = Triple(tvGenreId, keywordIds, series)

/**
 * Genres TMDB can browse for this kind of title: for series, one per series page (Science fiction stands for Fantasy too)
 */
fun browsableGenres(mediaType: TmdbMediaType): List<CatalogGenre> =
    CatalogGenre.OFFERED.filter { it.has(mediaType) }.let { genres ->
        if (mediaType == TmdbMediaType.TV) genres.distinctBy { it.seriesTarget() } else genres
    }

/** A genre that is a TMDB genre narrowed by keywords or studios (Stand-up is Comedy with a keyword) */
private fun CatalogGenre.isNarrow() = keywordIds.isNotEmpty() || companyIds.isNotEmpty() || seriesOnly

/** How much of its broad genre's taste score a narrower genre gets */
internal const val NARROW_GENRE_WEIGHT = 0.6

/**
 * Order of the genres when the user's taste is unknown: the big genres people look for first, then the narrower ones.
 * Each narrower genre comes after the broad one it belongs to (Superheroes after Action, Stand-up after Comedy), so equal
 * taste scores keep them in that order too.
 */
val GENRE_FIXED_ORDER =
    listOf(
        CatalogGenre.THRILLER,
        CatalogGenre.SCIENCE_FICTION,
        CatalogGenre.CRIME,
        CatalogGenre.ACTION,
        CatalogGenre.COMEDY,
        CatalogGenre.DRAMA,
        CatalogGenre.WAR,
        CatalogGenre.MINISERIES,
        CatalogGenre.MAFIA,
        CatalogGenre.SPIES,
        CatalogGenre.MYSTERY,
        CatalogGenre.HISTORY,
        CatalogGenre.TRUE_STORY,
        CatalogGenre.SPORTS,
        CatalogGenre.ANIMATION,
        CatalogGenre.DOCUMENTARY,
        CatalogGenre.FAMILY,
        CatalogGenre.SUPERHEROES,
        CatalogGenre.SITCOMS,
        CatalogGenre.SURVIVAL,
        CatalogGenre.ADVENTURE,
        CatalogGenre.FANTASY,
        CatalogGenre.ROMANCE,
        CatalogGenre.LAWYERS,
        CatalogGenre.MEDICAL,
        CatalogGenre.ANIME,
        CatalogGenre.WESTERN,
        CatalogGenre.MUSIC,
        CatalogGenre.STAND_UP,
        CatalogGenre.CARTOONS,
    )

/**
 * The genres offered for [mediaType], the user's favourites first. [affinity] is the saved taste: the share of each TMDB
 * movie genre in what the user liked (1 for the top one, see `genreAffinity`). Genres with a score come by score, the
 * others after them in [GENRE_FIXED_ORDER]; with no taste at all (no TMDB account yet) the order is simply the fixed one.
 * For series, a genre standing for two (Science fiction and Fantasy) takes the better score of the two.
 *
 * The taste only knows TMDB genres, so a narrower genre (Stand-up, Superheroes, True stories...) borrows the score of
 * the broad one it narrows, lowered by [NARROW_GENRE_WEIGHT]: someone who loves comedies sees Comedy first and Stand-up a
 * little later, not right behind it ahead of their other favourite genres.
 */
fun genresByTaste(
    mediaType: TmdbMediaType,
    affinity: Map<Int, Double>,
): List<CatalogGenre> {
    val genres = browsableGenres(mediaType)
    val score =
        genres.associateWith { genre ->
            val sameTarget =
                if (mediaType == TmdbMediaType.TV) {
                    CatalogGenre.OFFERED.filter { it.has(mediaType) && it.seriesTarget() == genre.seriesTarget() }
                } else {
                    listOf(genre)
                }
            sameTarget
                .mapNotNull { g -> affinity[g.movieGenreId]?.let { if (g.isNarrow()) it * NARROW_GENRE_WEIGHT else it } }
                .filter { it > 0.0 }
                .maxOrNull()
        }
    val fixed = genres.sortedBy { GENRE_FIXED_ORDER.indexOf(it).let { i -> if (i < 0) Int.MAX_VALUE else i } }
    val (liked, unknown) = fixed.partition { score[it] != null }
    // sortedByDescending is stable: equal scores keep the fixed order
    return liked.sortedByDescending { score[it] } + unknown
}
