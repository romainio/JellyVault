package tv.jellyvault.app.catalog

import androidx.annotation.StringRes
import kotlinx.serialization.Serializable
import tv.jellyvault.app.R
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType

@Serializable
enum class CatalogMediaType {
    MOVIE,
    TV,
    BOTH,
}

/**
 * Genres available for catalog rows. TMDB uses different genre IDs for movies and series, null means no series equivalent.
 */
@Serializable
enum class CatalogGenre(
    val movieGenreId: Int,
    val tvGenreId: Int?,
    @param:StringRes val titleRes: Int,
    /** Only titles from one of these studios (TMDB company ids, "or"), e.g. feature cartoons */
    val companyIds: List<Int> = emptyList(),
    /** Only titles with one of these TMDB keywords: a genre TMDB does not have, e.g. stand-up shows */
    val keywordIds: List<Int> = emptyList(),
    /** Never titles with these keywords: stand-up shows are their own genre, not comedies */
    val withoutKeywordIds: List<Int> = emptyList(),
    /** Titles with few votes (stand-up shows): pages with lower vote floors */
    val fewVotes: Boolean = false,
    /** What stands for this genre in series when TMDB has no series genre for it */
    val series: SeriesStyle? = null,
    /** A genre of series alone: [movieGenreId] is then the closest movie genre, which the user's taste is read from */
    val seriesOnly: Boolean = false,
    /** Not offered; kept so that a home saved with its row still loads */
    val retired: Boolean = false,
) {
    ACTION(28, 10759, R.string.catalog_genre_action),
    SUPERHEROES(28, 10759, R.string.catalog_genre_superheroes, keywordIds = listOf(SUPERHERO)),
    ADVENTURE(12, null, R.string.catalog_genre_adventure),
    COMEDY(35, 35, R.string.catalog_genre_comedy, withoutKeywordIds = STAND_UP_KEYWORDS),
    THRILLER(53, 9648, R.string.catalog_genre_thriller),
    MYSTERY(9648, null, R.string.catalog_genre_mystery),
    SCIENCE_FICTION(878, 10765, R.string.catalog_genre_science_fiction),
    ANIMATION(16, 16, R.string.catalog_genre_animation),
    CARTOONS(16, null, R.string.catalog_genre_cartoons, listOf(6125, 3, 10342, 521, 6704, 2251, 9383, 11537, 297)),
    DRAMA(18, 18, R.string.catalog_genre_drama),
    TRUE_STORY(18, 18, R.string.catalog_genre_true_story, keywordIds = listOf(TRUE_STORY_KEYWORD)),
    DOCUMENTARY(99, 99, R.string.catalog_genre_documentary),
    STAND_UP(35, null, R.string.catalog_genre_stand_up, keywordIds = STAND_UP_KEYWORDS, fewVotes = true),
    HORROR(27, null, R.string.catalog_genre_horror, retired = true),
    ROMANCE(10749, null, R.string.catalog_genre_romance, series = SeriesStyles.ROMANCE),
    CRIME(80, 80, R.string.catalog_genre_crime),
    FAMILY(10751, 10751, R.string.catalog_genre_family),
    FANTASY(14, 10765, R.string.catalog_genre_fantasy),
    HISTORY(36, null, R.string.catalog_genre_history, series = SeriesStyles.HISTORY),
    WAR(10752, 10768, R.string.catalog_genre_war),
    SPORTS(18, null, R.string.catalog_genre_sports, keywordIds = listOf(SPORTS_KEYWORD)),
    MUSIC(10402, null, R.string.catalog_genre_music),
    WESTERN(37, 37, R.string.catalog_genre_western),
    MINISERIES(18, null, R.string.row_miniseries, series = SeriesStyles.MINISERIES, seriesOnly = true),
    MAFIA(80, null, R.string.catalog_genre_mafia, series = SeriesStyles.MAFIA, seriesOnly = true),
    SPIES(53, null, R.string.theme_spy, series = SeriesStyles.SPIES, seriesOnly = true),
    SITCOMS(35, null, R.string.row_sitcoms, series = SeriesStyles.SITCOMS, seriesOnly = true),
    SURVIVAL(878, null, R.string.catalog_genre_survival, series = SeriesStyles.SURVIVAL, seriesOnly = true),
    LAWYERS(80, null, R.string.row_lawyers_and_trials, series = SeriesStyles.LAWYERS, seriesOnly = true),
    MEDICAL(18, null, R.string.row_medical_dramas, series = SeriesStyles.MEDICAL, seriesOnly = true),
    ANIME(16, null, R.string.row_japanese_anime, series = SeriesStyles.ANIME, seriesOnly = true),
    ;

    /** Whether TMDB can list titles of this genre for [type] */
    fun has(type: TmdbMediaType) = if (type == TmdbMediaType.MOVIE) !seriesOnly else tvGenreId != null || series != null

    companion object {
        /** The genres to choose from */
        val OFFERED: List<CatalogGenre> get() = entries.filterNot { it.retired }

        val DEFAULTS = listOf(ACTION, COMEDY, THRILLER, SCIENCE_FICTION, ANIMATION, DRAMA, DOCUMENTARY)
    }
}

/** TMDB keywords "stand-up comedy" and "stand-up special" */
private val STAND_UP_KEYWORDS = listOf(9716, 376694)

/** TMDB keywords "superhero", "based on a true story", "sports" */
private const val SUPERHERO = 9715
private const val TRUE_STORY_KEYWORD = 9672
private const val SPORTS_KEYWORD = 6075

/**
 * A kind of series TMDB has no genre for (it has 16 of them, against 19 for movies, and merges several): found by keywords,
 * format or language
 */
data class SeriesStyle(
    val genreId: Int? = null,
    /** Any of these TMDB keywords */
    val keywordIds: List<Int> = emptyList(),
    /** The keyword is a detail in these: Better Call Saul is tagged "romance" */
    val withoutGenreIds: List<Int> = emptyList(),
    val withoutCompanyIds: List<Int> = emptyList(),
    val originalLanguages: List<String> = emptyList(),
    /** TMDB series type */
    val tvType: Int? = null,
)

/** The numbers are TMDB genre, keyword and company ids */
internal object SeriesStyles {
    private const val COMEDY = 35
    private const val CRIME = 80
    private const val ANIMATION = 16
    private const val MYSTERY = 9648
    private const val ACTION_ADVENTURE = 10759
    private const val SCIENCE_FICTION_FANTASY = 10765

    val ROMANCE = SeriesStyle(keywordIds = listOf(9840), withoutGenreIds = listOf(CRIME, MYSTERY, ACTION_ADVENTURE))

    /** Period drama, historical drama, historical fiction */
    val HISTORY = SeriesStyle(keywordIds = listOf(15060, 192772, 12995), withoutGenreIds = listOf(SCIENCE_FICTION_FANTASY))

    /** Marvel and Star Wars have their own pages and would fill this one */
    val MINISERIES = SeriesStyle(tvType = 2, withoutCompanyIds = listOf(420, 1))

    /** Mafia, gangster, organized crime, drug cartel, drug trafficking */
    val MAFIA =
        SeriesStyle(keywordIds = listOf(10391, 3149, 10291) + TasteKeywords.CARTELS, withoutGenreIds = listOf(SCIENCE_FICTION_FANTASY))

    /** Spy, espionage, conspiracy */
    val SPIES = SeriesStyle(keywordIds = listOf(470, 5265, 10410), withoutGenreIds = listOf(SCIENCE_FICTION_FANTASY))

    /** Sitcom, workplace comedy */
    val SITCOMS = SeriesStyle(genreId = COMEDY, keywordIds = listOf(193171, 210605))

    /** Survival, post-apocalyptic future, dystopia */
    val SURVIVAL = SeriesStyle(keywordIds = listOf(10349, 4458, 4565))

    /** Lawyer, courtroom, legal drama */
    val LAWYERS = SeriesStyle(keywordIds = listOf(10909, 33519, 222517), withoutGenreIds = listOf(SCIENCE_FICTION_FANTASY))

    /** Hospital, medical drama */
    val MEDICAL = SeriesStyle(keywordIds = listOf(11612, 208788), withoutGenreIds = listOf(SCIENCE_FICTION_FANTASY, MYSTERY))

    val ANIME = SeriesStyle(genreId = ANIMATION, originalLanguages = listOf("ja"))
}
