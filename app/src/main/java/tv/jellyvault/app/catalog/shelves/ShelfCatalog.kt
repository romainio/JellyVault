package tv.jellyvault.app.catalog.shelves

import androidx.annotation.StringRes
import tv.jellyvault.app.R
import tv.jellyvault.app.catalog.TasteKeywords
import tv.jellyvault.app.catalog.adultComedyQuery
import tv.jellyvault.app.catalog.tmdb.TmdbDiscoverQuery
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.catalog.tmdb.TmdbSort
import java.time.LocalDate

/**
 * Families of styles: two shelves of the same group are never shown side by side
 */
enum class ShelfGroup {
    FRENCH,
    ROMANCE,
    ACTION,
    COMEDY,
    CRIME,
    THRILLER,
    SCIFI,
    DRAMA,
    PRESTIGE,
    TRUE_STORY,
    FAMILY,
    DOCUMENTARY,
}

/**
 * One style of the varied home ("French films", "Action thrillers"…). A home plan is a list of shelf ids,
 * so a server can send the same plan later.
 */
class Shelf(
    val id: String,
    @param:StringRes val titleRes: Int,
    val mediaType: TmdbMediaType,
    val group: ShelfGroup,
    /** TMDB genres this style stands for, to match the user's taste */
    val genres: List<Int>,
    val baseWeight: Double = 1.0,
    /** One of these must be among the two main genres of a title, see [isAbout]; empty for any */
    val mainGenres: Set<Int> = emptySet(),
    /** None of these may be: no thriller among the comedies */
    val clashingGenres: Set<Int> = emptySet(),
    /** Votes that make a title known, fewer for the styles of one country */
    val knownVotes: Int = if (mediaType == TmdbMediaType.MOVIE) KNOWN_MOVIE_VOTES else KNOWN_SERIES_VOTES,
    /** The TMDB query, for [LocalDate] "today" (some styles are relative: recent gems, last 15 years) */
    val query: (LocalDate) -> TmdbDiscoverQuery,
)

private object G {
    const val ACTION = 28
    const val ADVENTURE = 12
    const val ANIMATION = 16
    const val COMEDY = 35
    const val CRIME = 80
    const val DOCUMENTARY = 99
    const val DRAMA = 18
    const val FAMILY = 10751
    const val FANTASY = 14
    const val HISTORY = 36
    const val HORROR = 27
    const val ROMANCE = 10749
    const val SCIENCE_FICTION = 878
    const val THRILLER = 53
    const val MYSTERY = 9648
    const val TV_SCIFI_FANTASY = 10765
    const val TV_ACTION_ADVENTURE = 10759
    const val TV_WAR_POLITICS = 10768
    const val WAR = 10752
}

private object K {
    const val TRUE_STORY = 9672
    const val SPY = 470
    const val HEIST = 10051
    const val SUPERHERO = 9715
    const val PSYCHOLOGICAL_THRILLER = 12565
}

/** Live-action styles: keyword and genre matches would bring cartoons (Cars 2 is a spy film, Zootopia a crime one) */
private val ADULT = listOf(G.ANIMATION, G.FAMILY)
private val NO_ANIMATION = listOf(G.ANIMATION)

private const val MOVIE_VOTES = 300
private const val TV_VOTES = 100

/** Below this a title is hardly known; a new one needs less, see [rankShelf] */
private const val KNOWN_MOVIE_VOTES = 1000
private const val KNOWN_SERIES_VOTES = 500
private const val KNOWN_FRENCH_MOVIE_VOTES = 300

/** A narrow subject has few very well known films */
private const val KNOWN_NICHE_MOVIE_VOTES = 300
private const val KNOWN_FRENCH_SERIES_VOTES = 100
private const val KNOWN_DOCUMENTARY_VOTES = 150

/** Talk shows, news, reality, soaps and kids' programmes: TMDB counts them as series, popular every single day */
private val NOT_A_SERIES = listOf(10767, 10763, 10764, 10766, 10762)

/** Superheroes have their own style, and would open every action, adventure and science fiction one */
private val SUPERHEROES = listOf(K.SUPERHERO)

private val UNREAL = setOf(G.SCIENCE_FICTION, G.FANTASY)
private val FRENCH = listOf("fr")
private const val TV_MINISERIES = 2

private fun movie(
    genreId: Int? = null,
    andGenres: List<Int> = emptyList(),
    anyGenres: List<Int> = emptyList(),
    keywords: List<Int> = emptyList(),
    country: String? = null,
    sort: TmdbSort = TmdbSort.POPULARITY,
    minVotes: Int = MOVIE_VOTES,
    minRating: Double? = null,
    after: LocalDate? = null,
    before: LocalDate? = null,
    without: List<Int> = emptyList(),
    withoutKeywords: List<Int> = emptyList(),
    languages: List<String> = emptyList(),
) = TmdbDiscoverQuery(
    TmdbMediaType.MOVIE,
    genreId = genreId,
    andGenreIds = andGenres,
    anyGenreIds = anyGenres,
    keywordIds = keywords,
    originCountry = country,
    sort = sort,
    minVotes = minVotes,
    minRating = minRating,
    releasedAfter = after,
    releasedBefore = before,
    mainstreamOnly = true,
    withoutGenreIds = without,
    withoutKeywordIds = withoutKeywords,
    originalLanguages = languages,
)

private fun tv(
    genreId: Int? = null,
    keywords: List<Int> = emptyList(),
    country: String? = null,
    sort: TmdbSort = TmdbSort.POPULARITY,
    minVotes: Int = TV_VOTES,
    minRating: Double? = null,
    tvType: Int? = null,
    after: LocalDate? = null,
    without: List<Int> = emptyList(),
    languages: List<String> = emptyList(),
) = TmdbDiscoverQuery(
    TmdbMediaType.TV,
    genreId = genreId,
    keywordIds = keywords,
    originCountry = country,
    sort = sort,
    minVotes = minVotes,
    minRating = minRating,
    tvType = tvType,
    releasedAfter = after,
    mainstreamOnly = true,
    withoutGenreIds = without + NOT_A_SERIES,
    originalLanguages = languages,
)

object ShelfCatalog {
    private val M = TmdbMediaType.MOVIE
    private val T = TmdbMediaType.TV

    val ALL: List<Shelf> =
        listOf(
            Shelf("fr_films", R.string.shelf_french_films, M, ShelfGroup.FRENCH, emptyList(), knownVotes = KNOWN_FRENCH_MOVIE_VOTES) {
                movie(country = "FR", languages = FRENCH)
            },
            Shelf(
                "fr_comedies",
                R.string.shelf_french_comedies,
                M,
                ShelfGroup.FRENCH,
                listOf(G.COMEDY),
                mainGenres = setOf(G.COMEDY),
                knownVotes = KNOWN_FRENCH_MOVIE_VOTES,
            ) { movie(G.COMEDY, country = "FR", languages = FRENCH, without = NO_ANIMATION) },
            Shelf(
                "romance",
                R.string.shelf_romance,
                M,
                ShelfGroup.ROMANCE,
                listOf(G.ROMANCE),
                mainGenres = setOf(G.ROMANCE),
                clashingGenres = setOf(G.THRILLER, G.HORROR, G.WAR, G.ACTION),
            ) {
                movie(G.ROMANCE, without = NO_ANIMATION)
            },
            Shelf(
                "emotion",
                R.string.shelf_emotion,
                M,
                ShelfGroup.DRAMA,
                listOf(G.DRAMA, G.ROMANCE),
                mainGenres = setOf(G.DRAMA),
                clashingGenres = setOf(G.COMEDY, G.SCIENCE_FICTION, G.ACTION, G.THRILLER, G.HORROR),
            ) {
                movie(G.DRAMA, andGenres = listOf(G.ROMANCE), minRating = 7.0, without = ADULT)
            },
            Shelf(
                "scifi_fantasy",
                R.string.shelf_scifi_fantasy,
                M,
                ShelfGroup.SCIFI,
                listOf(G.SCIENCE_FICTION, G.FANTASY),
                mainGenres = setOf(G.SCIENCE_FICTION, G.FANTASY),
                clashingGenres = setOf(G.COMEDY),
            ) {
                movie(anyGenres = listOf(G.SCIENCE_FICTION, G.FANTASY), without = NO_ANIMATION, withoutKeywords = SUPERHEROES)
            },
            Shelf(
                "crime",
                R.string.shelf_crime,
                M,
                ShelfGroup.CRIME,
                listOf(G.CRIME),
                mainGenres = setOf(G.CRIME),
                clashingGenres = UNREAL,
            ) {
                movie(G.CRIME, without = ADULT)
            },
            Shelf("heists", R.string.theme_heist, M, ShelfGroup.CRIME, listOf(G.CRIME, G.THRILLER), clashingGenres = UNREAL) {
                movie(keywords = listOf(K.HEIST), without = ADULT)
            },
            Shelf(
                "true_story",
                R.string.theme_true_story,
                M,
                ShelfGroup.TRUE_STORY,
                listOf(G.DRAMA, G.HISTORY),
                clashingGenres = UNREAL + G.HORROR,
            ) {
                movie(keywords = listOf(K.TRUE_STORY), without = ADULT)
            },
            Shelf("blockbusters", R.string.shelf_blockbusters, M, ShelfGroup.ACTION, listOf(G.ACTION, G.ADVENTURE, G.SCIENCE_FICTION)) {
                movie(country = "US", sort = TmdbSort.REVENUE, minVotes = 2000, after = it.minusYears(15))
            },
            Shelf(
                "action_adventure",
                R.string.shelf_action_adventure,
                M,
                ShelfGroup.ACTION,
                listOf(G.ACTION, G.ADVENTURE),
                mainGenres = setOf(G.ACTION, G.ADVENTURE),
                clashingGenres = setOf(G.COMEDY),
            ) {
                movie(G.ACTION, andGenres = listOf(G.ADVENTURE), without = NO_ANIMATION, withoutKeywords = SUPERHEROES)
            },
            Shelf(
                "action_thrillers",
                R.string.shelf_action_thrillers,
                M,
                ShelfGroup.THRILLER,
                listOf(G.ACTION, G.THRILLER),
                mainGenres = setOf(G.ACTION, G.THRILLER),
                clashingGenres = UNREAL + G.COMEDY + G.HORROR,
            ) {
                movie(G.ACTION, andGenres = listOf(G.THRILLER), without = ADULT, withoutKeywords = SUPERHEROES)
            },
            Shelf("adventure", R.string.shelf_adventure, M, ShelfGroup.ACTION, listOf(G.ADVENTURE), mainGenres = setOf(G.ADVENTURE)) {
                movie(G.ADVENTURE, withoutKeywords = SUPERHEROES)
            },
            Shelf("superheroes", R.string.theme_superhero, M, ShelfGroup.ACTION, listOf(G.ACTION, G.SCIENCE_FICTION)) {
                movie(keywords = listOf(K.SUPERHERO), without = listOf(G.FAMILY))
            },
            Shelf("spies", R.string.theme_spy, M, ShelfGroup.THRILLER, listOf(G.ACTION, G.THRILLER), clashingGenres = UNREAL) {
                movie(anyGenres = listOf(G.ACTION, G.THRILLER), keywords = listOf(K.SPY), without = ADULT)
            },
            Shelf(
                "psychological",
                R.string.theme_psychological,
                M,
                ShelfGroup.THRILLER,
                listOf(G.THRILLER, G.MYSTERY),
                mainGenres = setOf(G.THRILLER, G.MYSTERY, G.DRAMA, G.HORROR),
                clashingGenres = setOf(G.ROMANCE, G.COMEDY, G.SCIENCE_FICTION),
            ) {
                movie(keywords = listOf(K.PSYCHOLOGICAL_THRILLER), without = ADULT)
            },
            Shelf(
                "comedies",
                R.string.shelf_comedies,
                M,
                ShelfGroup.COMEDY,
                listOf(G.COMEDY),
                mainGenres = setOf(G.COMEDY),
                clashingGenres = setOf(G.DRAMA, G.THRILLER, G.CRIME, G.HORROR, G.WAR, G.SCIENCE_FICTION),
            ) {
                movie(G.COMEDY, without = NO_ANIMATION)
            },
            Shelf("adult_comedies", R.string.theme_adult_comedy, M, ShelfGroup.COMEDY, listOf(G.COMEDY), mainGenres = setOf(G.COMEDY)) {
                adultComedyQuery()
            },
            Shelf(
                "scams",
                R.string.theme_scams,
                M,
                ShelfGroup.CRIME,
                listOf(G.CRIME, G.DRAMA, G.COMEDY),
                clashingGenres = UNREAL + setOf(G.WAR, G.HORROR, G.ADVENTURE),
            ) {
                movie(keywords = TasteKeywords.SCAMS, without = ADULT)
            },
            Shelf("twists", R.string.theme_twists, M, ShelfGroup.THRILLER, listOf(G.THRILLER, G.MYSTERY, G.SCIENCE_FICTION)) {
                movie(anyGenres = listOf(G.THRILLER, G.MYSTERY, G.SCIENCE_FICTION), keywords = TasteKeywords.TWISTS, without = ADULT)
            },
            Shelf(
                "cartels",
                R.string.theme_cartels,
                M,
                ShelfGroup.CRIME,
                listOf(G.CRIME, G.ACTION, G.THRILLER),
                clashingGenres = UNREAL + G.HORROR,
            ) {
                movie(keywords = TasteKeywords.CARTELS, without = ADULT)
            },
            Shelf("racing", R.string.theme_racing, M, ShelfGroup.ACTION, listOf(G.ACTION, G.DRAMA), clashingGenres = UNREAL + G.HORROR) {
                movie(keywords = TasteKeywords.RACING, without = ADULT)
            },
            Shelf(
                "special_forces",
                R.string.theme_special_forces,
                M,
                ShelfGroup.ACTION,
                listOf(G.ACTION, G.WAR),
                clashingGenres = UNREAL + G.HORROR,
            ) {
                movie(keywords = TasteKeywords.SPECIAL_FORCES, without = ADULT)
            },
            Shelf(
                "geniuses",
                R.string.theme_geniuses,
                M,
                ShelfGroup.TRUE_STORY,
                listOf(G.DRAMA, G.HISTORY),
                clashingGenres = setOf(G.ACTION, G.ADVENTURE, G.FANTASY, G.HORROR),
                knownVotes = KNOWN_NICHE_MOVIE_VOTES,
            ) {
                movie(G.DRAMA, keywords = TasteKeywords.GENIUSES, without = ADULT)
            },
            Shelf("recent_gems", R.string.shelf_recent_gems, M, ShelfGroup.PRESTIGE, emptyList()) {
                movie(minRating = 7.0, after = it.minusYears(2))
            },
            Shelf("masterpieces", R.string.theme_masterpieces, M, ShelfGroup.PRESTIGE, emptyList(), baseWeight = 0.8) {
                movie(sort = TmdbSort.RATING, minVotes = 5000, minRating = 8.0, without = NO_ANIMATION)
            },
            Shelf("cult_90s_2000s", R.string.shelf_cult_90s_2000s, M, ShelfGroup.PRESTIGE, emptyList()) {
                movie(minVotes = 3000, after = LocalDate.of(1990, 1, 1), before = LocalDate.of(2009, 12, 31), without = NO_ANIMATION)
            },
            Shelf(
                "animation",
                R.string.shelf_animation,
                M,
                ShelfGroup.FAMILY,
                listOf(G.ANIMATION, G.FAMILY),
                mainGenres = setOf(G.ANIMATION),
            ) {
                movie(G.ANIMATION)
            },
            Shelf(
                "documentaries",
                R.string.shelf_documentaries,
                M,
                ShelfGroup.DOCUMENTARY,
                listOf(G.DOCUMENTARY),
                baseWeight = 0.6,
                mainGenres = setOf(G.DOCUMENTARY),
                knownVotes = KNOWN_DOCUMENTARY_VOTES,
            ) {
                movie(G.DOCUMENTARY, minVotes = 150)
            },
            Shelf("tv_crime", R.string.shelf_tv_crime, T, ShelfGroup.CRIME, listOf(G.CRIME), mainGenres = setOf(G.CRIME)) {
                tv(G.CRIME, without = NO_ANIMATION)
            },
            Shelf("tv_french", R.string.theme_french_series, T, ShelfGroup.FRENCH, emptyList(), knownVotes = KNOWN_FRENCH_SERIES_VOTES) {
                tv(country = "FR", languages = FRENCH, without = NO_ANIMATION)
            },
            Shelf(
                "tv_comedy",
                R.string.shelf_tv_comedy,
                T,
                ShelfGroup.COMEDY,
                listOf(G.COMEDY),
                mainGenres = setOf(G.COMEDY),
                clashingGenres = setOf(G.CRIME, G.MYSTERY, G.TV_SCIFI_FANTASY, G.TV_ACTION_ADVENTURE),
            ) {
                tv(G.COMEDY, without = NO_ANIMATION)
            },
            Shelf("tv_miniseries", R.string.shelf_tv_miniseries, T, ShelfGroup.DRAMA, listOf(G.DRAMA)) { tv(tvType = TV_MINISERIES) },
            Shelf(
                "tv_scifi",
                R.string.shelf_tv_scifi,
                T,
                ShelfGroup.SCIFI,
                listOf(G.SCIENCE_FICTION, G.FANTASY),
                mainGenres = setOf(G.TV_SCIFI_FANTASY),
            ) { tv(G.TV_SCIFI_FANTASY, without = NO_ANIMATION) },
            Shelf("tv_true_story", R.string.shelf_tv_true_story, T, ShelfGroup.TRUE_STORY, listOf(G.DRAMA, G.CRIME)) {
                tv(keywords = listOf(K.TRUE_STORY), without = NO_ANIMATION)
            },
            Shelf(
                "tv_drama",
                R.string.shelf_tv_drama,
                T,
                ShelfGroup.DRAMA,
                listOf(G.DRAMA),
                mainGenres = setOf(G.DRAMA),
            ) { tv(G.DRAMA, minVotes = 300, without = NO_ANIMATION) },
            Shelf(
                "tv_mystery",
                R.string.shelf_tv_mystery,
                T,
                ShelfGroup.THRILLER,
                listOf(G.MYSTERY, G.THRILLER),
                mainGenres = setOf(G.MYSTERY),
            ) {
                tv(G.MYSTERY, without = NO_ANIMATION)
            },
            Shelf(
                "tv_action",
                R.string.shelf_tv_action,
                T,
                ShelfGroup.ACTION,
                listOf(G.ACTION, G.ADVENTURE),
                mainGenres = setOf(G.TV_ACTION_ADVENTURE),
            ) {
                tv(G.TV_ACTION_ADVENTURE, without = NO_ANIMATION)
            },
            Shelf("tv_animation", R.string.shelf_tv_animation, T, ShelfGroup.FAMILY, listOf(G.ANIMATION), mainGenres = setOf(G.ANIMATION)) {
                tv(G.ANIMATION)
            },
            Shelf(
                "tv_documentaries",
                R.string.shelf_tv_documentaries,
                T,
                ShelfGroup.DOCUMENTARY,
                listOf(G.DOCUMENTARY),
                baseWeight = 0.6,
                mainGenres = setOf(G.DOCUMENTARY),
                knownVotes = KNOWN_DOCUMENTARY_VOTES,
            ) {
                tv(G.DOCUMENTARY)
            },
            Shelf("tv_british", R.string.shelf_tv_british, T, ShelfGroup.DRAMA, listOf(G.DRAMA, G.CRIME)) {
                tv(country = "GB", without = NO_ANIMATION)
            },
            Shelf(
                "tv_war_politics",
                R.string.shelf_tv_war_politics,
                T,
                ShelfGroup.TRUE_STORY,
                listOf(G.WAR, G.HISTORY),
                baseWeight = 0.7,
                mainGenres = setOf(G.TV_WAR_POLITICS),
            ) {
                tv(G.TV_WAR_POLITICS)
            },
            Shelf("tv_recent_gems", R.string.shelf_tv_recent_gems, T, ShelfGroup.PRESTIGE, emptyList()) {
                tv(minRating = 7.5, after = it.minusYears(2))
            },
            Shelf("tv_cult", R.string.theme_cult_series, T, ShelfGroup.PRESTIGE, emptyList()) {
                tv(sort = TmdbSort.RATING, minVotes = 2000, minRating = 8.3, without = NO_ANIMATION)
            },
        )

    private val byId = ALL.associateBy { it.id }

    fun byId(id: String): Shelf? = byId[id]
}
