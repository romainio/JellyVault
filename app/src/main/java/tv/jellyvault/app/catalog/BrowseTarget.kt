package tv.jellyvault.app.catalog

import androidx.annotation.StringRes
import kotlinx.serialization.Serializable
import tv.jellyvault.app.R
import tv.jellyvault.app.catalog.tmdb.TmdbDiscoverQuery
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.catalog.tmdb.TmdbSort
import tv.jellyvault.app.ui.util.ResStringProvider
import tv.jellyvault.app.ui.util.StringProvider
import tv.jellyvault.app.ui.util.StringStringProvider
import java.time.LocalDate

/**
 * What a browse page shows: a genre, a studio, a network or a saga
 */
@Serializable
sealed interface BrowseTarget {
    val mediaType: TmdbMediaType

    @Serializable
    data class Genre(
        val genre: CatalogGenre,
        override val mediaType: TmdbMediaType,
    ) : BrowseTarget

    /** Every title of one row of a genre page: "See more" at the end of the row [index] of its [browseRows] */
    @Serializable
    data class GenreRow(
        val genre: CatalogGenre,
        override val mediaType: TmdbMediaType,
        val index: Int,
    ) : BrowseTarget

    @Serializable
    data class Studio(
        val studio: CatalogStudio,
    ) : BrowseTarget {
        override val mediaType: TmdbMediaType get() = TmdbMediaType.MOVIE
    }

    @Serializable
    data class Network(
        val network: CatalogNetwork,
    ) : BrowseTarget {
        override val mediaType: TmdbMediaType get() = TmdbMediaType.TV
    }

    @Serializable
    data class Saga(
        val saga: CatalogSaga,
    ) : BrowseTarget {
        override val mediaType: TmdbMediaType get() = TmdbMediaType.MOVIE
    }

    /** Any TMDB studio, e.g. opened from a detail page */
    @Serializable
    data class AnyCompany(
        val id: Int,
        val name: String,
    ) : BrowseTarget {
        override val mediaType: TmdbMediaType get() = TmdbMediaType.MOVIE
    }

    @Serializable
    data class AnyNetwork(
        val id: Int,
        val name: String,
    ) : BrowseTarget {
        override val mediaType: TmdbMediaType get() = TmdbMediaType.TV
    }

    @Serializable
    data class AnyCollection(
        val id: Int,
        val name: String,
    ) : BrowseTarget {
        override val mediaType: TmdbMediaType get() = TmdbMediaType.MOVIE
    }
}

sealed interface BrowseRowKind {
    data class CollectionParts(
        val collectionId: Int,
    ) : BrowseRowKind

    data class Query(
        val query: TmdbDiscoverQuery,
        /**
         * Rows shown above this one: their titles are left out, and the row is dropped when too few titles are left
         * (a studio's "top rated" is mostly its "popular" row again)
         */
        val exclude: List<TmdbDiscoverQuery> = emptyList(),
        /** TMDB pages of 20 titles: more for a row that must be complete (every Marvel film in order) */
        val pages: Int = 1,
        /** Only the first film of each saga (no "Part II" right after "Part I") */
        val onePerSaga: Boolean = false,
    ) : BrowseRowKind

    data class SagaParts(
        val saga: CatalogSaga,
    ) : BrowseRowKind

    /**
     * A row of a genre page: up to [LONG_ROW_SIZE] titles then "See more", hidden under [LONG_ROW_MIN] titles
     */
    data class LongRow(
        val query: TmdbDiscoverQuery,
        val dedupe: RowDedupe,
        /** Vote floor the row falls back to when it runs short */
        val fallbackVotes: Int = maxOf(LOWEST_VOTES, query.minVotes / 4),
        val onePerSaga: Boolean = false,
        /** Starts with what is trending in this genre, [query] only completes it */
        val trendingIn: CatalogGenre? = null,
    ) : BrowseRowKind
}

data class BrowseRowSpec(
    val kind: BrowseRowKind,
    val title: StringProvider,
    /** The row is named after its TMDB collection once loaded ("Avengers"), [title] until then */
    val titleFromCollection: Boolean = false,
    /** The part of the genre page the row is in, null on the other pages */
    val group: RowGroup? = null,
)

/** Titles of a genre page's row before "See more" */
const val LONG_ROW_SIZE = 25

/** A genre page's row with fewer titles is not shown */
const val LONG_ROW_MIN = 15

/** Under this many votes nobody knows the title */
private const val LOWEST_VOTES = 20

private const val POPULAR_MIN_VOTES = 200
private const val POPULAR_MIN_RATING = 5.0
private const val TOP_MIN_VOTES = 1000
private const val TOP_MIN_VOTES_BRAND = 300

/** A studio or network rarely gets 200 votes on a title of the last 12 months */
private const val NEW_MIN_VOTES_BRAND = 50
private const val CLASSICS_MIN_VOTES_MOVIE = 500
private const val CLASSICS_MIN_VOTES_TV = 200
private val CLASSICS_BEFORE: LocalDate = LocalDate.of(1999, 12, 31)

/** A genre's "top rated" starts here: older films are its Classics */
private val TOP_SINCE: LocalDate = LocalDate.of(1990, 1, 1)

/** Animation has its own genre: kept out of the live-action genres (no anime among the dramas) */
private const val ANIMATION = 16

/** Genres whose pages may show cartoons */
private val CARTOON_GENRES = setOf(CatalogGenre.ANIMATION, CatalogGenre.CARTOONS, CatalogGenre.FAMILY, CatalogGenre.ANIME)

/** TMDB's news, reality and talk shows: they fill the popular series, except where they belong */
private val TV_SHOW_GENRES = listOf(10763, 10764, 10767)

/** Genres left out of every row of a genre page */
internal fun excludedGenres(
    genre: CatalogGenre,
    type: TmdbMediaType,
): List<Int> =
    (if (genre in CARTOON_GENRES) emptyList() else listOf(ANIMATION)) +
        if (type == TmdbMediaType.TV && genre != CatalogGenre.DOCUMENTARY) TV_SHOW_GENRES else emptyList()

/**
 * Every title of a genre for [type], null when the genre has no equivalent for it: its studios, its keywords (stand-up),
 * no cartoons in live-action genres
 */
fun CatalogGenre.discoverQuery(type: TmdbMediaType): TmdbDiscoverQuery? {
    if (!has(type)) return null
    if (type == TmdbMediaType.TV && series != null) {
        return TmdbDiscoverQuery(
            type,
            genreId = series.genreId,
            keywordIds = series.keywordIds,
            withoutGenreIds = excludedGenres(this, type) + series.withoutGenreIds,
            withoutCompanyIds = series.withoutCompanyIds,
            originalLanguages = series.originalLanguages,
            tvType = series.tvType,
        )
    }
    val id = if (type == TmdbMediaType.MOVIE) movieGenreId else tvGenreId
    return TmdbDiscoverQuery(
        type,
        genreId = id,
        companyIds = companyIds,
        keywordIds = keywordIds,
        withoutKeywordIds = withoutKeywordIds,
        withoutGenreIds = excludedGenres(this, type),
    )
}

/**
 * The query every row of [target] starts from, null if the target has nothing for its type (or is a saga)
 */
private fun baseQuery(target: BrowseTarget): TmdbDiscoverQuery? =
    when (target) {
        is BrowseTarget.Genre -> {
            target.genre.discoverQuery(target.mediaType)
        }

        is BrowseTarget.Studio -> {
            TmdbDiscoverQuery(TmdbMediaType.MOVIE, companyId = target.studio.companyId)
        }

        is BrowseTarget.Network -> {
            TmdbDiscoverQuery(TmdbMediaType.TV, networkId = target.network.networkId)
        }

        is BrowseTarget.AnyCompany -> {
            TmdbDiscoverQuery(TmdbMediaType.MOVIE, companyId = target.id)
        }

        is BrowseTarget.AnyNetwork -> {
            TmdbDiscoverQuery(TmdbMediaType.TV, networkId = target.id)
        }

        is BrowseTarget.Saga,
        is BrowseTarget.AnyCollection,
        is BrowseTarget.GenreRow,
        -> {
            null
        }
    }

private fun TmdbDiscoverQuery.popular(mainstream: Boolean = false) =
    copy(minVotes = POPULAR_MIN_VOTES, minRating = POPULAR_MIN_RATING, mainstreamOnly = mainstream)

/**
 * The full grid under the rows: the popular titles of [target]
 */
fun gridQuery(target: BrowseTarget): TmdbDiscoverQuery? {
    val base = baseQuery(target) ?: return null
    // Stand-up shows collect few votes
    if (target is BrowseTarget.Genre && target.genre.fewVotes) return base.copy(minVotes = KEYWORD_GENRE_GRID_MIN_VOTES)
    val popular = base.popular(mainstream = target is BrowseTarget.Genre)
    // A narrow kind of series (medical) has few titles with many votes
    val narrow = target is BrowseTarget.Genre && target.mediaType == TmdbMediaType.TV && target.genre.series != null
    return if (narrow) popular.copy(minVotes = GENRE_POPULAR_MIN_VOTES_TV) else popular
}

/** The row of the genre page [target] shows in full, null when that page has no such row anymore */
fun browseRow(
    target: BrowseTarget.GenreRow,
    today: LocalDate,
): BrowseRowSpec? = browseRows(BrowseTarget.Genre(target.genre, target.mediaType), today).getOrNull(target.index)

/**
 * Themed rows of a browse page, streaming-service style
 */
fun browseRows(
    target: BrowseTarget,
    today: LocalDate,
): List<BrowseRowSpec> {
    if (target is BrowseTarget.AnyCollection) {
        return listOf(BrowseRowSpec(BrowseRowKind.CollectionParts(target.id), ResStringProvider(R.string.browse_saga_all)))
    }
    if (target is BrowseTarget.Saga) {
        return listOf(BrowseRowSpec(BrowseRowKind.SagaParts(target.saga), ResStringProvider(R.string.browse_saga_all)))
    }
    // Its titles are all in the grid
    if (target is BrowseTarget.GenreRow) return emptyList()
    val base = baseQuery(target) ?: return emptyList()
    if (target is BrowseTarget.Genre) return genreRows(target, base, today)
    val sagas = studioSagas(base.companyId).map(::sagaRow)
    return when (base.companyId) {
        DISNEY_COMPANY -> {
            disneyRows(base) + sagas
        }

        // What is popular, each saga, then every film in release order
        MARVEL_COMPANY -> {
            listOf(row(R.string.discover_popular, base.popular())) + sagas +
                row(
                    R.string.browse_release_order,
                    base.copy(
                        sort = TmdbSort.RELEASE_ASC,
                        releasedAfter = MCU_START,
                        minVotes = MCU_MIN_VOTES,
                        withoutGenreIds = listOf(ANIMATION),
                    ),
                    pages = RELEASE_ORDER_PAGES,
                )
        }

        else -> {
            brandRows(base, today) + sagas
        }
    }
}

private fun row(
    title: StringProvider,
    query: TmdbDiscoverQuery,
    exclude: List<TmdbDiscoverQuery> = emptyList(),
    pages: Int = 1,
) = BrowseRowSpec(BrowseRowKind.Query(query, exclude, pages), title)

private fun row(
    @StringRes title: Int,
    query: TmdbDiscoverQuery,
    exclude: List<TmdbDiscoverQuery> = emptyList(),
    pages: Int = 1,
) = row(ResStringProvider(title), query, exclude, pages)

private fun sagaRow(saga: StudioSaga) =
    BrowseRowSpec(BrowseRowKind.CollectionParts(saga.collectionId), StringStringProvider(saga.name), titleFromCollection = true)

/** The popular titles of a genre page, which its themes, countries and decades are picked from */
private fun genrePopular(
    genre: CatalogGenre,
    base: TmdbDiscoverQuery,
) = base.copy(
    minVotes =
        when {
            genre.fewVotes || genre == CatalogGenre.DOCUMENTARY -> KEYWORD_GENRE_POPULAR_MIN_VOTES
            base.mediaType == TmdbMediaType.MOVIE -> POPULAR_MIN_VOTES
            else -> GENRE_POPULAR_MIN_VOTES_TV
        },
    minRating = POPULAR_MIN_RATING,
    mainstreamOnly = true,
)

/** Every row is hidden when it runs short: see [BrowseRowKind.LongRow] */
private fun genreRows(
    target: BrowseTarget.Genre,
    base: TmdbDiscoverQuery,
    today: LocalDate,
): List<BrowseRowSpec> {
    val genre = target.genre
    val movie = target.mediaType == TmdbMediaType.MOVIE
    val popular = genrePopular(genre, base)
    // TMDB's trending list does not say which titles are about superheroes or are miniseries: only real TMDB genres have trends
    val hasTrends = base.keywordIds.isEmpty() && base.companyIds.isEmpty() && (movie || genre.series == null)

    fun row(
        title: StringProvider,
        query: TmdbDiscoverQuery,
        group: RowGroup,
        dedupe: RowDedupe,
        onePerSaga: Boolean = false,
    ) = BrowseRowSpec(BrowseRowKind.LongRow(query, dedupe, onePerSaga = onePerSaga), title, group = group)

    val highlights =
        buildList {
            add(
                BrowseRowSpec(
                    BrowseRowKind.LongRow(popular, RowDedupe.HIGHLIGHT, trendingIn = genre.takeIf { hasTrends }),
                    ResStringProvider(if (hasTrends) R.string.browse_trending else R.string.discover_popular),
                    group = RowGroup.HIGHLIGHTS,
                ),
            )
            add(
                BrowseRowSpec(
                    BrowseRowKind.LongRow(
                        base.copy(
                            releasedAfter = today.minusYears(1),
                            minVotes =
                                if (genre.fewVotes) {
                                    KEYWORD_GENRE_FEW_VOTES
                                } else if (movie) {
                                    NEW_MIN_VOTES
                                } else {
                                    NEW_MIN_VOTES_TV
                                },
                            mainstreamOnly = true,
                        ),
                        RowDedupe.HIGHLIGHT,
                        fallbackVotes =
                            if (genre.fewVotes) {
                                KEYWORD_GENRE_FEW_VOTES
                            } else if (movie) {
                                NEW_MIN_VOTES_TV
                            } else {
                                LOWEST_VOTES
                            },
                    ),
                    ResStringProvider(R.string.browse_new),
                    group = RowGroup.HIGHLIGHTS,
                ),
            )
            add(
                row(
                    ResStringProvider(R.string.discover_top_rated),
                    // Older films have the Classics row, at the end
                    base.copy(
                        sort = TmdbSort.RATING,
                        minVotes = if (genre.fewVotes) KEYWORD_GENRE_TOP_MIN_VOTES else TOP_MIN_VOTES,
                        releasedAfter = TOP_SINCE.takeUnless { genre.fewVotes },
                        mainstreamOnly = true,
                    ),
                    RowGroup.HIGHLIGHTS,
                    RowDedupe.HIGHLIGHT,
                    onePerSaga = true,
                ),
            )
        }
    val themes =
        genreThemes(genre, target.mediaType).map {
            val title = ResStringProvider(it.titleRes)
            if (it.query.originCountry != null) {
                row(title, it.query, RowGroup.COUNTRIES, RowDedupe.NONE)
            } else {
                row(title, it.query, RowGroup.THEMES, RowDedupe.THEME)
            }
        }
    val extra = genreExtraRows(genre, popular).map { row(it.title, it.query, it.group, it.dedupe) }
    val frenchStandUp =
        row(
            ResStringProvider(R.string.theme_french_stand_up),
            base.copy(originalLanguages = listOf("fr"), minVotes = KEYWORD_GENRE_FEW_VOTES),
            RowGroup.COUNTRIES,
            RowDedupe.NONE,
        ).takeIf { genre.fewVotes }
    val studios =
        if (movie) {
            relatedStudios(genre).map { studio ->
                row(
                    StringStringProvider(studio.displayName),
                    base.copy(companyId = studio.companyId).popular(),
                    RowGroup.STUDIOS,
                    RowDedupe.NONE,
                )
            }
        } else {
            emptyList()
        }
    val decades =
        DECADES.map { (title, first) ->
            val from = LocalDate.of(first, 1, 1)
            row(
                ResStringProvider(title),
                popular.copy(releasedAfter = from, releasedBefore = from.plusYears(DECADE).minusDays(1)),
                RowGroup.DECADES,
                RowDedupe.AFTER_HIGHLIGHTS,
            )
        } +
            row(
                ResStringProvider(R.string.browse_classics),
                base.copy(
                    releasedBefore = CLASSICS_BEFORE,
                    minVotes = if (movie) CLASSICS_MIN_VOTES_MOVIE else CLASSICS_MIN_VOTES_TV,
                ),
                RowGroup.DECADES,
                RowDedupe.AFTER_HIGHLIGHTS,
            )
    // Stable sort: the order above within each part of the page
    return (highlights + themes + listOfNotNull(frenchStandUp) + studios + extra + decades).sortedBy { it.group }
}

private const val NEW_MIN_VOTES = 200
private const val NEW_MIN_VOTES_TV = 50
private const val GENRE_POPULAR_MIN_VOTES_TV = 80
private const val DECADE = 10L
private val DECADES =
    listOf(
        R.string.browse_decade_2020 to 2020,
        R.string.browse_decade_2010 to 2010,
        R.string.browse_decade_2000 to 2000,
        R.string.browse_decade_1990 to 1990,
    )

private const val KEYWORD_GENRE_FEW_VOTES = 5
private const val KEYWORD_GENRE_POPULAR_MIN_VOTES = 30
private const val KEYWORD_GENRE_TOP_MIN_VOTES = 100
private const val KEYWORD_GENRE_GRID_MIN_VOTES = 20

/**
 * A studio or network: popular, new, then top rated and classics without the titles already shown above
 */
private fun brandRows(
    base: TmdbDiscoverQuery,
    today: LocalDate,
): List<BrowseRowSpec> {
    val movie = base.mediaType == TmdbMediaType.MOVIE
    val popular = base.popular()
    val top = base.copy(sort = TmdbSort.RATING, minVotes = TOP_MIN_VOTES_BRAND)
    val classics =
        base.copy(releasedBefore = CLASSICS_BEFORE, minVotes = if (movie) CLASSICS_MIN_VOTES_MOVIE else CLASSICS_MIN_VOTES_TV)
    return listOf(
        row(R.string.discover_popular, popular),
        row(R.string.browse_new, base.copy(releasedAfter = today.minusYears(1), minVotes = NEW_MIN_VOTES_BRAND)),
        row(R.string.discover_top_rated, top, exclude = listOf(popular)),
        row(R.string.browse_classics, classics, exclude = listOf(popular, top)),
    )
}

/**
 * Walt Disney Pictures: one row per kind of Disney film rather than popular / top rated of everything
 */
private fun disneyRows(base: TmdbDiscoverQuery): List<BrowseRowSpec> {
    val disney = listOf(DISNEY_COMPANY, DISNEY_ANIMATION_COMPANY, DISNEY_PRODUCTIONS_COMPANY)
    val animation = TmdbDiscoverQuery(TmdbMediaType.MOVIE, genreId = ANIMATION, minVotes = DISNEY_MIN_VOTES)
    val liveAction = base.copy(withoutGenreIds = listOf(ANIMATION), minVotes = DISNEY_MIN_VOTES)
    return listOf(
        row(R.string.discover_popular, base.popular()),
        row(R.string.disney_animated_classics, animation.copy(companyIds = disney, releasedBefore = DISNEY_RENEWAL)),
        row(
            R.string.disney_recent_animation,
            animation.copy(companyIds = listOf(DISNEY_ANIMATION_COMPANY), releasedAfter = DISNEY_RENEWAL.plusDays(1)),
        ),
        row(StringStringProvider("Pixar"), TmdbDiscoverQuery(TmdbMediaType.MOVIE, companyId = PIXAR_COMPANY).popular()),
        row(
            R.string.disney_princesses,
            TmdbDiscoverQuery(
                TmdbMediaType.MOVIE,
                companyIds = disney,
                keywordIds = DISNEY_FAIRY_TALE_KEYWORDS,
                minVotes = DISNEY_MIN_VOTES,
            ),
        ),
        row(R.string.disney_live_remakes, liveAction.copy(keywordIds = DISNEY_REMAKE_KEYWORDS)),
        row(R.string.disney_live_adventures, liveAction.copy(withoutKeywordIds = DISNEY_REMAKE_KEYWORDS)),
    )
}

private const val DISNEY_COMPANY = 2
private const val DISNEY_ANIMATION_COMPANY = 6125

/** Walt Disney Productions: the studio's name until 1986, where Snow White and Cinderella are filed */
private const val DISNEY_PRODUCTIONS_COMPANY = 3166
private const val PIXAR_COMPANY = 3
private const val MARVEL_COMPANY = 420

/** The MCU: from Iron Man, without the cartoons, shorts and older co-productions also filed under Marvel Studios */
private val MCU_START: LocalDate = LocalDate.of(2008, 1, 1)
private const val MCU_MIN_VOTES = 1000

/** About 40 Marvel Studios films so far: 3 pages leave room for the next ones */
private const val RELEASE_ORDER_PAGES = 3
private const val DISNEY_MIN_VOTES = 300

/** Up to Chicken Little: the hand-drawn era */
private val DISNEY_RENEWAL: LocalDate = LocalDate.of(2005, 12, 31)

/** princess, fairy tale, based on fairy tale */
private val DISNEY_FAIRY_TALE_KEYWORDS = listOf(7376, 3205, 179411)

/** live action remake, remake */
private val DISNEY_REMAKE_KEYWORDS = listOf(245230, 9714)
