package tv.jellyvault.app.catalog

import androidx.annotation.StringRes
import tv.jellyvault.app.R
import tv.jellyvault.app.catalog.tmdb.TmdbDiscoverQuery
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.ui.util.ResStringProvider
import tv.jellyvault.app.ui.util.StringProvider
import tv.jellyvault.app.ui.util.StringStringProvider

/**
 * The parts of a genre page, in page order; each has a shortcut at the top of the page
 */
enum class RowGroup(
    @param:StringRes val titleRes: Int,
) {
    HIGHLIGHTS(R.string.browse_group_highlights),
    THEMES(R.string.browse_group_themes),
    PLATFORMS(R.string.browse_group_platforms),
    STUDIOS(R.string.browse_group_studios),
    COUNTRIES(R.string.browse_group_countries),
    DECADES(R.string.browse_group_decades),
}

/**
 * How a row avoids repeating the rows above it. Two sets of titles are kept while the page loads: what the highlights
 * show (trending, new, top rated) and what the themes show.
 */
enum class RowDedupe {
    /** Repeats no highlight, and is one */
    HIGHLIGHT,

    /** Repeats no theme, and is one */
    THEME,

    /** Repeats no highlight */
    AFTER_HIGHLIGHTS,

    /** May repeat anything: a country, a platform or a studio is looked up for itself */
    NONE,
}

/**
 * A row only the genre pages have, from the genre's popular titles
 */
internal data class GenreExtraRow(
    val title: StringProvider,
    val query: TmdbDiscoverQuery,
    val group: RowGroup,
    val dedupe: RowDedupe,
)

/** TMDB keyword ids of the rows below, checked against the TMDB keyword search */
private object Kw {
    const val ADDICTION = 6782
    const val ADULT_ANIMATION = 161919
    const val AIRPLANE = 3800
    const val ALIEN_INVASION = 14909
    const val AMERICAN_FOOTBALL = 579
    const val AMNESIA = 1453
    const val ANCIENT_ROME = 5049
    const val ANCIENT_WORLD = 14704
    const val ANIMALS = 18165
    const val ANTHOLOGY = 9706
    const val ASSASSIN = 782
    const val BAND = 311916
    const val BASEBALL = 1480
    const val BASED_ON_COMIC = 9717
    const val BASED_ON_VIDEO_GAME = 41645
    const val BASKETBALL = 6496
    const val BIOGRAPHY = 5565
    const val BOUNTY_HUNTER = 801
    const val BOXING = 209476
    const val CANCER = 10163
    const val CASINO = 585
    const val CHRISTMAS = 207317
    const val COLD_CASE = 210662
    const val CONCERT = 6029
    const val CONSPIRACY = 10410
    const val COOKING = 1918
    const val CORRUPT_COP = 267608
    const val COURTROOM = 33519
    const val CYBERPUNK = 12190
    const val DANCE = 1691
    const val DANCING = 246
    const val DINOSAUR = 12616
    const val DISASTER = 10617
    const val DISASTER_MOVIE = 189411
    const val DOG = 15162
    const val DRUG_ADDICTION = 1803
    const val EROTIC_THRILLER = 207767
    const val ESPIONAGE = 5265
    const val EXTRAMARITAL_AFFAIR = 34094
    const val FAIRY_TALE = 3205
    const val FAMILY = 18035
    const val FEMALE_PROTAGONIST = 11322
    const val FIRST_LOVE = 157303
    const val FOOTBALL = 13042
    const val FORENSIC = 160313
    const val FRIENDSHIP = 6054
    const val GAMBLING = 395
    const val GANGSTER = 3149
    const val GHOST = 162846
    const val GLADIATOR = 1394
    const val GREEK_MYTHOLOGY = 2036
    const val HACKER = 2157
    const val HEIST = 10051
    const val HIGH_SCHOOL = 6270
    const val HIP_HOP = 898
    const val HITMAN = 2708
    const val HOME_INVASION = 14903
    const val HOSPITAL = 11612
    const val HOSTAGE = 1562
    const val ILLNESS = 40895
    const val IRAQ_WAR = 15087
    const val ISEKAI = 237451
    const val JAZZ = 1416
    const val JOURNALISM = 917
    const val JOURNALIST = 736
    const val JUNGLE = 10787
    const val KAIJU = 161791
    const val KUNG_FU = 780
    const val LAWYER = 10909
    const val LGBT = 158718
    const val LOVE_TRIANGLE = 128
    const val MAFIA = 10391
    const val MAGIC = 2343
    const val MARTIAL_ARTS = 779
    const val MECHA = 10046
    const val MILITARY = 162365
    const val MISSING_PERSON = 156091
    const val MONARCHY = 2471
    const val MONSTER = 1299
    const val MUSICAL = 4344
    const val MYTHOLOGY = 2035
    const val NATIVE_AMERICAN = 10322
    const val NATURE = 18330
    const val NATURE_DOCUMENTARY = 9902
    const val ONE_MAN_ARMY = 13116
    const val OUTLAW = 9503
    const val PARALLEL_UNIVERSE = 243230
    const val PARALLEL_WORLD = 33465
    const val PERIOD_DRAMA = 15060
    const val PIRATE = 12988
    const val POLICE_CORRUPTION = 11734
    const val POLICE_PROCEDURAL = 268067
    const val POLITICAL_THRILLER = 209817
    const val POLITICS = 6078
    const val PRISON = 378
    const val PSYCHOLOGICAL_THRILLER = 12565
    const val REVENGE = 9748
    const val ROAD_TRIP = 7312
    const val ROBOT = 14544
    const val ROCK_BAND = 18001
    const val ROCK_MUSIC = 11700
    const val ROYALTY = 9920
    const val SAMURAI = 1462
    const val SATIRE = 8201
    const val SCIENCE = 287067
    const val SEA = 658
    const val SHERIFF = 798
    const val SHOUNEN = 207826
    const val SITCOM = 193171
    const val SMALL_TOWN = 1415
    const val SNIPER = 1589
    const val SPACE = 9882
    const val SPACE_OPERA = 161176
    const val SPORTS = 6075
    const val SPY = 470
    const val STOP_MOTION = 10121
    const val SUBMARINE = 339
    const val SUMMER = 13088
    const val SUPERHERO = 9715
    const val SUPERHERO_TEAM = 155030
    const val SURVIVAL = 10349
    const val SWASHBUCKLER = 157186
    const val SWORD_AND_SORCERY = 234213
    const val TALKING_ANIMAL = 267848
    const val TEACHER = 10508
    const val TEEN_DRAMA = 193400
    const val TERRORISM = 13015
    const val TIME_LOOP = 10854
    const val TIME_TRAVEL = 4379
    const val TRAIN = 13008
    const val TRAVEL = 9935
    const val TREASURE_HUNT = 6956
    const val TRUE_STORY = 9672
    const val UNDERCOVER = 1568
    const val UNDERCOVER_COP = 11199
    const val VAMPIRE = 3133
    const val VIETNAM_WAR = 2957
    const val VIRTUAL_REALITY = 4563
    const val WEDDING = 13027
    const val WEREWOLF = 12564
    const val WHODUNIT = 12570
    const val WILDLIFE = 221355
    const val WITCH = 616
    const val WORKPLACE_COMEDY = 210605
    const val WORLD_WAR_I = 2504
    const val ZOMBIE = 12377
}

/** Marvel Studios and Lucasfilm: their superhero and Star Wars series fill any miniseries row */
private val FRANCHISE_COMPANIES = listOf(420, 1)

private const val MINI_SERIES_TYPE = 2

/** The platforms of the series pages, HBO with HBO Max */
private val PLATFORMS =
    listOf(
        "Netflix" to listOf(213),
        "HBO" to listOf(49, 3186),
        "Apple TV" to listOf(2552),
        "Prime Video" to listOf(1024),
        "Disney+" to listOf(2739),
    )

/**
 * Builds rows on [base], the popular titles of a genre
 */
private class ExtraRows(
    private val base: TmdbDiscoverQuery,
) {
    /** Titles with any of [keywords]; in a genre that is itself a keyword (true stories), with both */
    fun keywords(
        @StringRes title: Int,
        vararg keywords: Int,
    ) = theme(
        title,
        if (base.keywordIds.isEmpty()) {
            base.copy(keywordIds = keywords.toList())
        } else {
            base.copy(keywordIds = emptyList(), allKeywordIds = listOf(base.keywordIds.first(), keywords.first()))
        },
        RowDedupe.THEME,
    )

    /** Titles that are also of the genre [id] */
    fun genre(
        @StringRes title: Int,
        id: Int,
    ) = theme(
        title,
        if (base.genreId == null) {
            base.copy(genreId = id, withoutGenreIds = base.withoutGenreIds - id)
        } else {
            base.copy(andGenreIds = listOf(id), withoutGenreIds = base.withoutGenreIds - id)
        },
        RowDedupe.AFTER_HIGHLIGHTS,
    )

    /** The page's keyword in another genre: animated superheroes */
    fun onlyGenre(
        @StringRes title: Int,
        id: Int,
    ) = theme(title, base.copy(genreId = id, withoutGenreIds = emptyList()), RowDedupe.NONE)

    fun miniSeries(
        @StringRes title: Int,
    ) = theme(title, base.copy(tvType = MINI_SERIES_TYPE, withoutCompanyIds = FRANCHISE_COMPANIES), RowDedupe.THEME)

    /** Titles from one of [countries] ("SE|DK|NO"): foreign on purpose, so the obscure foreign titles are not dropped */
    fun country(
        @StringRes title: Int,
        countries: String,
    ) = GenreExtraRow(
        ResStringProvider(title),
        base.copy(originCountry = countries, mainstreamOnly = false),
        RowGroup.COUNTRIES,
        RowDedupe.NONE,
    )

    fun studio(
        name: String,
        vararg companies: Int,
    ) = GenreExtraRow(StringStringProvider(name), base.copy(companyIds = companies.toList()), RowGroup.STUDIOS, RowDedupe.NONE)

    fun platforms() =
        PLATFORMS.map { (name, ids) ->
            GenreExtraRow(StringStringProvider(name), base.copy(networkIds = ids), RowGroup.PLATFORMS, RowDedupe.NONE)
        }

    private fun theme(
        @StringRes title: Int,
        query: TmdbDiscoverQuery,
        dedupe: RowDedupe,
    ) = GenreExtraRow(ResStringProvider(title), query, RowGroup.THEMES, dedupe)
}

/**
 * The themes, studios, platforms and countries of a genre page, besides [genreThemes]. Only rows that found enough
 * titles when they were chosen are listed; one that runs short later hides itself.
 */
internal fun genreExtraRows(
    genre: CatalogGenre,
    popular: TmdbDiscoverQuery,
): List<GenreExtraRow> {
    val rows = ExtraRows(popular)
    return if (popular.mediaType == TmdbMediaType.MOVIE) rows.movieRows(genre) else rows.seriesRows(genre) + rows.platforms()
}

private fun ExtraRows.movieRows(genre: CatalogGenre): List<GenreExtraRow> =
    when (genre) {
        CatalogGenre.THRILLER -> {
            listOf(
                keywords(R.string.row_hostages_and_home_invasions, Kw.HOME_INVASION, Kw.HOSTAGE),
                keywords(R.string.row_political_thrillers, Kw.POLITICAL_THRILLER, Kw.POLITICS),
                keywords(R.string.theme_revenge, Kw.REVENGE),
                keywords(R.string.row_hitmen, Kw.HITMAN, Kw.ASSASSIN),
                keywords(R.string.row_corrupt_cops, Kw.POLICE_CORRUPTION, Kw.CORRUPT_COP),
                keywords(R.string.theme_heist, Kw.HEIST),
                keywords(R.string.theme_survival, Kw.SURVIVAL),
                keywords(R.string.row_terrorism, Kw.TERRORISM),
                keywords(R.string.row_missing_persons, Kw.MISSING_PERSON),
                keywords(R.string.row_amnesia, Kw.AMNESIA),
                keywords(R.string.row_trials, Kw.COURTROOM, Kw.LAWYER),
                keywords(R.string.row_dangerous_affairs, Kw.EXTRAMARITAL_AFFAIR, Kw.EROTIC_THRILLER),
                genre(R.string.row_science_fiction_thrillers, 878),
                keywords(R.string.row_on_a_plane_or_a_train, Kw.AIRPLANE, Kw.TRAIN),
                country(R.string.row_french_thrillers, "FR"),
                country(R.string.row_british_thrillers, "GB"),
                country(R.string.row_korean_thrillers, "KR"),
            )
        }

        CatalogGenre.SCIENCE_FICTION -> {
            listOf(
                keywords(R.string.theme_superhero, Kw.SUPERHERO_TEAM, Kw.BASED_ON_COMIC),
                keywords(R.string.row_robots, Kw.ROBOT),
                keywords(R.string.row_cyberpunk_and_hackers, Kw.CYBERPUNK, Kw.VIRTUAL_REALITY, Kw.HACKER),
                keywords(R.string.row_parallel_universes, Kw.PARALLEL_UNIVERSE, Kw.PARALLEL_WORLD, Kw.TIME_LOOP),
                keywords(R.string.row_space_opera, Kw.SPACE_OPERA),
                keywords(R.string.row_giant_monsters, Kw.KAIJU, Kw.MONSTER),
                keywords(R.string.row_alien_invasions, Kw.ALIEN_INVASION),
                keywords(R.string.row_disasters, Kw.DISASTER),
                genre(R.string.row_science_fiction_comedies, 35),
                genre(R.string.row_science_fiction_romances, 10749),
                keywords(R.string.row_based_on_video_games, Kw.BASED_ON_VIDEO_GAME),
                country(R.string.row_british_science_fiction, "GB"),
                country(R.string.row_japanese_science_fiction, "JP"),
            )
        }

        CatalogGenre.CRIME -> {
            listOf(
                keywords(R.string.row_gangsters, Kw.GANGSTER),
                keywords(R.string.row_hitmen, Kw.HITMAN, Kw.ASSASSIN),
                keywords(R.string.row_corrupt_cops, Kw.POLICE_CORRUPTION, Kw.CORRUPT_COP),
                keywords(R.string.row_undercover, Kw.UNDERCOVER_COP, Kw.UNDERCOVER),
                keywords(R.string.theme_revenge, Kw.REVENGE),
                keywords(R.string.row_casinos_and_gambling, Kw.CASINO, Kw.GAMBLING),
                keywords(R.string.row_trials, Kw.COURTROOM, Kw.LAWYER),
                genre(R.string.row_crime_comedies, 35),
                keywords(R.string.row_whodunits, Kw.WHODUNIT),
                keywords(R.string.row_criminal_biopics, Kw.BIOGRAPHY),
                country(R.string.row_french_crime_films, "FR"),
                country(R.string.row_british_crime_films, "GB"),
                country(R.string.row_italian_crime_films, "IT"),
                country(R.string.row_korean_crime_films, "KR"),
            )
        }

        CatalogGenre.ACTION -> {
            listOf(
                keywords(R.string.row_hitmen, Kw.HITMAN, Kw.ASSASSIN),
                keywords(R.string.row_one_against_all, Kw.ONE_MAN_ARMY),
                keywords(R.string.row_disasters, Kw.DISASTER, Kw.DISASTER_MOVIE),
                keywords(R.string.row_pirates_and_swashbucklers, Kw.PIRATE, Kw.SWASHBUCKLER),
                keywords(R.string.row_kung_fu, Kw.KUNG_FU),
                genre(R.string.row_war, 10752),
                genre(R.string.row_action_and_science_fiction, 878),
                genre(R.string.row_action_and_fantasy, 14),
                keywords(R.string.row_terrorism, Kw.TERRORISM),
                keywords(R.string.row_military, Kw.MILITARY),
                keywords(R.string.row_based_on_video_games, Kw.BASED_ON_VIDEO_GAME),
                keywords(R.string.row_action_heroines, Kw.FEMALE_PROTAGONIST),
                genre(R.string.row_westerns, 37),
                country(R.string.row_french_action, "FR"),
                country(R.string.row_hong_kong_action, "HK"),
                country(R.string.row_korean_action, "KR"),
            )
        }

        CatalogGenre.COMEDY -> {
            listOf(
                genre(R.string.row_fantasy_comedies, 14),
                genre(R.string.row_science_fiction_comedies, 878),
                genre(R.string.row_crime_comedies, 80),
                keywords(R.string.row_road_trips, Kw.ROAD_TRIP),
                keywords(R.string.row_friendship, Kw.FRIENDSHIP),
                keywords(R.string.theme_weddings, Kw.WEDDING),
                keywords(R.string.theme_christmas, Kw.CHRISTMAS),
                keywords(R.string.theme_musicals, Kw.MUSICAL),
                keywords(R.string.row_love_triangles, Kw.LOVE_TRIANGLE),
                genre(R.string.row_comedy_dramas, 18),
                country(R.string.row_british_comedies, "GB"),
                country(R.string.row_italian_comedies, "IT"),
            )
        }

        CatalogGenre.DRAMA -> {
            listOf(
                keywords(R.string.row_politics, Kw.POLITICS),
                keywords(R.string.row_journalists, Kw.JOURNALIST, Kw.JOURNALISM),
                keywords(R.string.row_addiction, Kw.ADDICTION, Kw.DRUG_ADDICTION),
                keywords(R.string.row_prison, Kw.PRISON),
                keywords(R.string.row_mafia_and_gangsters, Kw.MAFIA, Kw.GANGSTER),
                genre(R.string.row_war, 10752),
                genre(R.string.row_music, 10402),
                keywords(R.string.row_teachers_and_students, Kw.TEACHER),
                keywords(R.string.row_illness, Kw.CANCER, Kw.ILLNESS),
                keywords(R.string.row_friendship, Kw.FRIENDSHIP),
                keywords(R.string.row_lgbt_films, Kw.LGBT),
                keywords(R.string.theme_revenge, Kw.REVENGE),
                keywords(R.string.row_period_dramas, Kw.PERIOD_DRAMA),
                country(R.string.theme_french_drama, "FR"),
                country(R.string.row_british_dramas, "GB"),
                country(R.string.row_italian_dramas, "IT"),
                country(R.string.row_japanese_dramas, "JP"),
                country(R.string.row_korean_dramas, "KR"),
            )
        }

        CatalogGenre.WAR -> {
            listOf(
                keywords(R.string.row_world_war_i, Kw.WORLD_WAR_I),
                keywords(R.string.row_vietnam, Kw.VIETNAM_WAR),
                keywords(R.string.row_iraq_and_modern_wars, Kw.IRAQ_WAR, Kw.TERRORISM),
                keywords(R.string.row_submarines, Kw.SUBMARINE),
                keywords(R.string.row_snipers_and_soldiers, Kw.SNIPER, Kw.MILITARY),
                genre(R.string.row_war_and_action, 28),
                genre(R.string.row_war_and_history, 36),
                genre(R.string.row_war_and_romance, 10749),
                genre(R.string.row_war_and_comedy, 35),
                country(R.string.row_french_war_films, "FR"),
                country(R.string.row_british_war_films, "GB"),
            )
        }

        CatalogGenre.MYSTERY -> {
            listOf(
                keywords(R.string.row_whodunits, Kw.WHODUNIT),
                keywords(R.string.row_missing_persons, Kw.MISSING_PERSON),
                keywords(R.string.row_amnesia, Kw.AMNESIA),
                keywords(R.string.row_small_towns, Kw.SMALL_TOWN),
                genre(R.string.row_science_fiction_mysteries, 878),
                genre(R.string.row_whodunit_comedies, 35),
                keywords(R.string.row_ghosts, Kw.GHOST),
                keywords(R.string.theme_psychological, Kw.PSYCHOLOGICAL_THRILLER),
                country(R.string.row_french_mysteries, "FR"),
                country(R.string.row_british_mysteries, "GB"),
            )
        }

        CatalogGenre.HISTORY -> {
            listOf(
                keywords(R.string.row_ancient_world, Kw.ANCIENT_ROME, Kw.ANCIENT_WORLD, Kw.GLADIATOR),
                keywords(R.string.row_politics, Kw.POLITICS),
                genre(R.string.row_war_films, 10752),
                genre(R.string.row_historical_action, 28),
                genre(R.string.row_historical_romances, 10749),
                country(R.string.row_french_history, "FR"),
                country(R.string.row_british_history, "GB"),
            )
        }

        CatalogGenre.TRUE_STORY -> {
            listOf(
                genre(R.string.row_true_crime, 80),
                genre(R.string.row_war, 10752),
                genre(R.string.row_history, 36),
                genre(R.string.row_thrillers, 53),
                genre(R.string.row_comedies, 35),
                genre(R.string.row_romances, 10749),
                genre(R.string.row_music, 10402),
                genre(R.string.row_adventure, 12),
                keywords(R.string.theme_biopic, Kw.BIOGRAPHY),
                keywords(R.string.row_sports, Kw.SPORTS),
                country(R.string.row_french_true_stories, "FR"),
                country(R.string.row_british_true_stories, "GB"),
            )
        }

        CatalogGenre.SPORTS -> {
            listOf(
                keywords(R.string.row_boxing, Kw.BOXING),
                keywords(R.string.row_football_soccer, Kw.FOOTBALL),
                keywords(R.string.row_american_football, Kw.AMERICAN_FOOTBALL),
                keywords(R.string.row_basketball, Kw.BASKETBALL),
                keywords(R.string.row_baseball, Kw.BASEBALL),
                genre(R.string.row_sports_comedies, 35),
                genre(R.string.row_sports_romances, 10749),
                keywords(R.string.theme_biopic, Kw.BIOGRAPHY),
                keywords(R.string.theme_true_story, Kw.TRUE_STORY),
                genre(R.string.row_family_films, 10751),
            )
        }

        CatalogGenre.ANIMATION -> {
            listOf(
                country(R.string.row_japanese_anime, "JP"),
                keywords(R.string.row_animals, Kw.TALKING_ANIMAL, Kw.ANIMALS),
                keywords(R.string.row_fairy_tales, Kw.FAIRY_TALE),
                keywords(R.string.theme_musicals, Kw.MUSICAL),
                keywords(R.string.theme_superhero, Kw.SUPERHERO, Kw.BASED_ON_COMIC),
                keywords(R.string.row_stop_motion, Kw.STOP_MOTION),
                genre(R.string.row_adventure, 12),
                genre(R.string.row_comedies, 35),
                genre(R.string.row_fantasy, 14),
                genre(R.string.row_science_fiction, 878),
                keywords(R.string.theme_magic, Kw.MAGIC),
                keywords(R.string.row_based_on_video_games, Kw.BASED_ON_VIDEO_GAME),
                country(R.string.row_french_animation, "FR"),
                studio("Walt Disney", 6125, 2),
                studio("Illumination", 6704),
            )
        }

        CatalogGenre.DOCUMENTARY -> {
            listOf(
                genre(R.string.row_music, 10402),
                genre(R.string.row_history, 36),
                genre(R.string.row_true_crime, 80),
                genre(R.string.row_war, 10752),
                keywords(R.string.row_politics, Kw.POLITICS),
                keywords(R.string.row_nature_and_animals, Kw.ANIMALS, Kw.SEA),
                genre(R.string.row_comedy, 35),
                country(R.string.row_french_documentaries, "FR"),
                country(R.string.row_british_documentaries, "GB"),
            )
        }

        CatalogGenre.FAMILY -> {
            listOf(
                keywords(R.string.row_animals_and_dogs, Kw.ANIMALS, Kw.DOG, Kw.TALKING_ANIMAL),
                genre(R.string.row_adventure, 12),
                genre(R.string.row_comedies, 35),
                genre(R.string.row_fantasy, 14),
                keywords(R.string.theme_magic, Kw.MAGIC),
                keywords(R.string.row_fairy_tales, Kw.FAIRY_TALE),
                keywords(R.string.theme_musicals, Kw.MUSICAL),
                keywords(R.string.row_dinosaurs_and_monsters, Kw.DINOSAUR, Kw.MONSTER),
                keywords(R.string.theme_superhero, Kw.SUPERHERO, Kw.BASED_ON_COMIC),
                genre(R.string.row_science_fiction, 878),
                keywords(R.string.row_friendship, Kw.FRIENDSHIP),
                country(R.string.row_french_family_films, "FR"),
                studio("Pixar", 3),
                studio("DreamWorks Animation", 521),
            )
        }

        CatalogGenre.SUPERHEROES -> {
            listOf(
                studio("Marvel Studios", 420),
                studio("DC", 429, 9993, 128064),
                keywords(R.string.row_superhero_teams, Kw.SUPERHERO_TEAM),
                genre(R.string.row_science_fiction, 878),
                genre(R.string.row_fantasy, 14),
                genre(R.string.row_comedies, 35),
                genre(R.string.row_thrillers, 53),
                genre(R.string.row_adventure, 12),
                onlyGenre(R.string.row_animation, 16),
            )
        }

        CatalogGenre.ADVENTURE -> {
            listOf(
                keywords(R.string.row_pirates, Kw.PIRATE, Kw.SWASHBUCKLER),
                keywords(R.string.row_treasure_hunts, Kw.TREASURE_HUNT),
                keywords(R.string.row_jungle, Kw.JUNGLE),
                keywords(R.string.row_dinosaurs_and_monsters, Kw.DINOSAUR, Kw.MONSTER),
                keywords(R.string.theme_space, Kw.SPACE),
                keywords(R.string.row_at_sea, Kw.SEA, Kw.SUBMARINE),
                keywords(R.string.row_swords_and_sorcery, Kw.SWORD_AND_SORCERY, Kw.MYTHOLOGY),
                genre(R.string.row_adventure_comedies, 35),
                genre(R.string.row_historical_adventure, 36),
                genre(R.string.row_science_fiction, 878),
                genre(R.string.row_family_adventure, 10751),
                country(R.string.row_french_adventure, "FR"),
                country(R.string.row_british_adventure, "GB"),
            )
        }

        CatalogGenre.FANTASY -> {
            listOf(
                keywords(R.string.row_vampires_and_werewolves, Kw.VAMPIRE, Kw.WEREWOLF),
                keywords(R.string.row_witches, Kw.WITCH),
                keywords(R.string.row_fairy_tales, Kw.FAIRY_TALE),
                keywords(R.string.row_mythology, Kw.MYTHOLOGY, Kw.GREEK_MYTHOLOGY),
                keywords(R.string.row_ghosts, Kw.GHOST),
                keywords(R.string.row_time_loops, Kw.TIME_LOOP, Kw.TIME_TRAVEL),
                keywords(R.string.row_swords_and_sorcery, Kw.SWORD_AND_SORCERY),
                genre(R.string.row_fantasy_romances, 10749),
                genre(R.string.row_fantasy_comedies, 35),
                genre(R.string.row_fantasy_action, 28),
                genre(R.string.row_family_fantasy, 10751),
                country(R.string.row_french_fantasy, "FR"),
                country(R.string.row_british_fantasy, "GB"),
            )
        }

        CatalogGenre.ROMANCE -> {
            listOf(
                keywords(R.string.row_first_love, Kw.FIRST_LOVE),
                keywords(R.string.row_love_triangles, Kw.LOVE_TRIANGLE),
                keywords(R.string.row_period_romances, Kw.PERIOD_DRAMA),
                keywords(R.string.row_summer_romances, Kw.SUMMER),
                genre(R.string.row_fantasy_romances, 14),
                genre(R.string.row_historical_romances, 36),
                genre(R.string.row_musical_romances, 10402),
                genre(R.string.row_science_fiction_romances, 878),
                keywords(R.string.row_affairs, Kw.EXTRAMARITAL_AFFAIR),
                keywords(R.string.row_lgbt_romances, Kw.LGBT),
                keywords(R.string.row_dance, Kw.DANCE, Kw.DANCING),
                country(R.string.row_french_romances, "FR"),
                country(R.string.row_british_romances, "GB"),
                country(R.string.row_japanese_romances, "JP"),
            )
        }

        CatalogGenre.WESTERN -> {
            listOf(
                keywords(R.string.row_outlaws, Kw.OUTLAW),
                keywords(R.string.row_sheriffs, Kw.SHERIFF),
                keywords(R.string.row_bounty_hunters, Kw.BOUNTY_HUNTER),
                keywords(R.string.row_native_americans, Kw.NATIVE_AMERICAN),
                genre(R.string.row_action_westerns, 28),
                genre(R.string.row_dramatic_westerns, 18),
                genre(R.string.row_western_comedies, 35),
                genre(R.string.row_adventure_westerns, 12),
                country(R.string.row_italian_westerns, "IT"),
            )
        }

        CatalogGenre.MUSIC -> {
            listOf(
                keywords(R.string.row_rock, Kw.ROCK_BAND, Kw.ROCK_MUSIC, Kw.BAND),
                keywords(R.string.row_dance, Kw.DANCE, Kw.DANCING),
                keywords(R.string.row_jazz_and_hip_hop, Kw.JAZZ, Kw.HIP_HOP),
                keywords(R.string.row_concerts, Kw.CONCERT),
                genre(R.string.row_comedies, 35),
                genre(R.string.row_romances, 10749),
                genre(R.string.row_dramas, 18),
                genre(R.string.row_documentaries, 99),
                genre(R.string.row_family_films, 10751),
                country(R.string.row_french_music, "FR"),
            )
        }

        CatalogGenre.STAND_UP -> {
            listOf(
                country(R.string.row_british_stand_up, "GB"),
            )
        }

        CatalogGenre.CARTOONS -> {
            listOf(
                studio("Pixar", 3),
                studio("Walt Disney", 6125),
                studio("DreamWorks Animation", 521),
                studio("Illumination", 6704),
                studio("Sony Pictures Animation", 2251),
                studio("Blue Sky", 9383),
                genre(R.string.row_comedies, 35),
                genre(R.string.row_adventure, 12),
                genre(R.string.row_fantasy, 14),
                genre(R.string.row_science_fiction, 878),
                keywords(R.string.theme_musicals, Kw.MUSICAL),
                keywords(R.string.row_animals, Kw.TALKING_ANIMAL, Kw.ANIMALS),
            )
        }

        // Series only, or not offered
        else -> {
            emptyList()
        }
    }

private fun ExtraRows.seriesRows(genre: CatalogGenre): List<GenreExtraRow> =
    when (genre) {
        CatalogGenre.THRILLER -> {
            listOf(
                keywords(R.string.row_missing_persons, Kw.MISSING_PERSON),
                keywords(R.string.theme_conspiracy, Kw.CONSPIRACY),
                keywords(R.string.row_small_towns, Kw.SMALL_TOWN),
                genre(R.string.row_mystery_and_crime, 80),
                genre(R.string.row_dramatic_mysteries, 18),
                keywords(R.string.row_ghosts_and_the_supernatural, Kw.GHOST, Kw.WITCH),
                country(R.string.row_french_mysteries, "FR"),
                country(R.string.row_korean_mysteries, "KR"),
                country(R.string.row_spanish_mysteries, "ES"),
                miniSeries(R.string.row_miniseries),
                genre(R.string.row_fantasy_mysteries, 10765),
                country(R.string.row_british_series, "GB"),
            )
        }

        CatalogGenre.SCIENCE_FICTION,
        CatalogGenre.FANTASY,
        -> {
            listOf(
                keywords(R.string.row_vampires_and_werewolves, Kw.VAMPIRE, Kw.WEREWOLF),
                keywords(R.string.row_magic_and_witches, Kw.MAGIC, Kw.WITCH),
                keywords(R.string.row_mythology, Kw.MYTHOLOGY, Kw.GREEK_MYTHOLOGY),
                keywords(R.string.theme_superhero, Kw.SUPERHERO),
                genre(R.string.row_fantasy_comedies, 35),
                genre(R.string.row_fantasy_mysteries, 9648),
                country(R.string.row_british_science_fiction, "GB"),
                country(R.string.row_korean_fantasy, "KR"),
                miniSeries(R.string.row_miniseries),
            )
        }

        CatalogGenre.CRIME -> {
            listOf(
                keywords(R.string.row_lawyers_and_trials, Kw.LAWYER, Kw.COURTROOM),
                keywords(R.string.row_police_procedurals, Kw.POLICE_PROCEDURAL),
                keywords(R.string.row_gangs_and_mafia, Kw.GANGSTER, Kw.MAFIA),
                keywords(R.string.theme_spy, Kw.SPY, Kw.ESPIONAGE),
                keywords(R.string.row_undercover, Kw.UNDERCOVER, Kw.UNDERCOVER_COP),
                keywords(R.string.row_cold_cases, Kw.COLD_CASE, Kw.FORENSIC),
                genre(R.string.row_crime_comedies, 35),
                genre(R.string.row_action_and_crime, 10759),
                country(R.string.row_scandinavian_crime_series, "SE|DK|NO"),
                country(R.string.row_spanish_crime_series, "ES"),
                country(R.string.row_german_crime_series, "DE"),
                country(R.string.row_korean_crime_series, "KR"),
                miniSeries(R.string.row_miniseries),
                country(R.string.row_french_crime_series, "FR"),
                country(R.string.row_british_crime_series, "GB"),
            )
        }

        CatalogGenre.ACTION -> {
            listOf(
                keywords(R.string.row_military_and_war, Kw.MILITARY),
                keywords(R.string.row_martial_arts_and_samurai, Kw.MARTIAL_ARTS, Kw.SAMURAI),
                keywords(R.string.row_zombies_and_survival, Kw.ZOMBIE, Kw.SURVIVAL),
                genre(R.string.theme_action_comedy, 35),
                keywords(R.string.row_based_on_comics, Kw.BASED_ON_COMIC),
                country(R.string.row_british_action, "GB"),
                country(R.string.row_korean_action, "KR"),
                country(R.string.row_japanese_action, "JP"),
                genre(R.string.row_action_and_fantasy, 10765),
                genre(R.string.row_action_and_crime, 80),
                miniSeries(R.string.row_miniseries),
            )
        }

        CatalogGenre.COMEDY -> {
            listOf(
                genre(R.string.row_comedy_dramas, 18),
                genre(R.string.row_fantasy_comedies, 10765),
                keywords(R.string.theme_family_comedy, Kw.FAMILY),
                keywords(R.string.row_friendship, Kw.FRIENDSHIP),
                keywords(R.string.row_teen_comedies, Kw.HIGH_SCHOOL),
                genre(R.string.row_mystery_comedies, 9648),
                keywords(R.string.row_lgbt_comedies, Kw.LGBT),
                country(R.string.row_canadian_and_australian_comedies, "CA|AU"),
                country(R.string.row_korean_comedies, "KR"),
                keywords(R.string.row_sitcoms, Kw.SITCOM),
                keywords(R.string.row_workplace_comedies, Kw.WORKPLACE_COMEDY),
                keywords(R.string.theme_dark_comedy, Kw.SATIRE),
                genre(R.string.row_crime_comedies, 80),
                country(R.string.row_british_comedies, "GB"),
                miniSeries(R.string.row_miniseries),
            )
        }

        CatalogGenre.DRAMA -> {
            listOf(
                keywords(R.string.row_period_dramas, Kw.PERIOD_DRAMA),
                keywords(R.string.row_lawyers, Kw.LAWYER),
                keywords(R.string.row_teen_dramas, Kw.TEEN_DRAMA, Kw.HIGH_SCHOOL),
                keywords(R.string.theme_family_drama, Kw.FAMILY),
                keywords(R.string.row_kings_and_queens, Kw.ROYALTY, Kw.MONARCHY),
                keywords(R.string.row_anthologies, Kw.ANTHOLOGY),
                keywords(R.string.theme_revenge, Kw.REVENGE),
                keywords(R.string.row_sports, Kw.SPORTS),
                keywords(R.string.row_journalists, Kw.JOURNALIST, Kw.JOURNALISM),
                keywords(R.string.row_lgbt_dramas, Kw.LGBT),
                keywords(R.string.theme_romantic_drama, Kw.LOVE_TRIANGLE, Kw.FIRST_LOVE),
                genre(R.string.row_mystery_dramas, 9648),
                genre(R.string.row_fantasy_dramas, 10765),
                country(R.string.row_spanish_dramas, "ES"),
                country(R.string.row_korean_dramas, "KR"),
                country(R.string.row_scandinavian_dramas, "SE|DK|NO"),
                country(R.string.row_turkish_dramas, "TR"),
                miniSeries(R.string.row_miniseries),
                keywords(R.string.row_medical_dramas, Kw.HOSPITAL),
                keywords(R.string.row_power_and_politics, Kw.POLITICS),
                country(R.string.row_british_dramas, "GB"),
            )
        }

        CatalogGenre.WAR -> {
            listOf(
                keywords(R.string.row_politics, Kw.POLITICS),
                keywords(R.string.row_kings_and_queens, Kw.ROYALTY, Kw.MONARCHY, Kw.PERIOD_DRAMA),
                genre(R.string.row_war_and_action, 10759),
                genre(R.string.row_war_and_drama, 18),
                country(R.string.row_british_series, "GB"),
                miniSeries(R.string.row_miniseries),
            )
        }

        CatalogGenre.TRUE_STORY -> {
            listOf(
                genre(R.string.row_true_crime, 80),
                country(R.string.row_british_series, "GB"),
                country(R.string.row_american_series, "US"),
                miniSeries(R.string.row_miniseries),
            )
        }

        CatalogGenre.ANIMATION -> {
            listOf(
                keywords(R.string.row_shonen, Kw.SHOUNEN),
                keywords(R.string.row_isekai, Kw.ISEKAI),
                keywords(R.string.row_mecha_and_robots, Kw.MECHA, Kw.ROBOT),
                keywords(R.string.theme_superhero, Kw.SUPERHERO, Kw.BASED_ON_COMIC),
                keywords(R.string.theme_magic, Kw.MAGIC),
                genre(R.string.row_animated_comedies, 35),
                genre(R.string.row_action_and_adventure, 10759),
                genre(R.string.row_science_fiction_and_fantasy, 10765),
                genre(R.string.row_family_animation, 10751),
                genre(R.string.row_kids_animation, 10762),
                keywords(R.string.row_romantic_animation, Kw.FIRST_LOVE, Kw.LOVE_TRIANGLE),
                keywords(R.string.row_sports, Kw.SPORTS),
                keywords(R.string.row_based_on_video_games, Kw.BASED_ON_VIDEO_GAME),
                country(R.string.row_french_animation, "FR"),
                country(R.string.row_american_animation, "US"),
                country(R.string.row_japanese_anime, "JP"),
                keywords(R.string.row_adult_animation, Kw.ADULT_ANIMATION),
            )
        }

        CatalogGenre.DOCUMENTARY -> {
            listOf(
                genre(R.string.row_history_and_war, 10768),
                keywords(R.string.row_science, Kw.SCIENCE, Kw.SPACE),
                keywords(R.string.row_food_and_travel, Kw.COOKING, Kw.TRAVEL),
                genre(R.string.row_reality_documentaries, 10764),
                country(R.string.row_british_documentaries, "GB"),
                country(R.string.row_french_documentaries, "FR"),
                miniSeries(R.string.row_miniseries),
                genre(R.string.row_true_crime, 80),
                keywords(R.string.row_nature, Kw.NATURE, Kw.WILDLIFE, Kw.NATURE_DOCUMENTARY),
            )
        }

        CatalogGenre.FAMILY -> {
            listOf(
                genre(R.string.theme_family_comedy, 35),
                genre(R.string.row_animation, 16),
                genre(R.string.row_fantasy, 10765),
                genre(R.string.theme_family_drama, 18),
                genre(R.string.row_adventure, 10759),
                genre(R.string.row_kids, 10762),
                keywords(R.string.row_families_on_screen, Kw.FAMILY),
                country(R.string.row_british_series, "GB"),
            )
        }

        CatalogGenre.SUPERHEROES -> {
            listOf(
                onlyGenre(R.string.row_animation, 16),
                genre(R.string.row_science_fiction_and_fantasy, 10765),
            )
        }

        CatalogGenre.ROMANCE -> {
            listOf(
                genre(R.string.theme_romcom, 35),
                genre(R.string.theme_romantic_drama, 18),
                genre(R.string.row_fantasy_romances, 10765),
                miniSeries(R.string.row_miniseries),
                country(R.string.row_american_series, "US"),
                country(R.string.row_british_series, "GB"),
                country(R.string.row_korean_dramas, "KR"),
                country(R.string.row_spanish_series, "ES"),
            )
        }

        CatalogGenre.HISTORY -> {
            listOf(
                genre(R.string.row_period_dramas, 18),
                genre(R.string.row_history_and_war, 10768),
                genre(R.string.row_historical_action, 10759),
                genre(R.string.row_crime_series, 80),
                miniSeries(R.string.row_miniseries),
                country(R.string.row_american_series, "US"),
                country(R.string.row_british_series, "GB"),
                country(R.string.row_korean_dramas, "KR"),
                country(R.string.row_french_series, "FR"),
            )
        }

        CatalogGenre.MINISERIES -> {
            listOf(
                genre(R.string.row_crime_series, 80),
                genre(R.string.row_dramas, 18),
                genre(R.string.row_mysteries, 9648),
                genre(R.string.row_comedies, 35),
                genre(R.string.row_history_and_war, 10768),
                genre(R.string.row_science_fiction_and_fantasy, 10765),
                genre(R.string.row_action_and_adventure, 10759),
                keywords(R.string.theme_true_story, Kw.TRUE_STORY),
                keywords(R.string.row_period_dramas, Kw.PERIOD_DRAMA),
                country(R.string.row_american_series, "US"),
                country(R.string.row_british_series, "GB"),
                country(R.string.row_french_series, "FR"),
                country(R.string.row_spanish_series, "ES"),
                country(R.string.row_korean_dramas, "KR"),
            )
        }

        CatalogGenre.MAFIA -> {
            listOf(
                genre(R.string.row_dramas, 18),
                genre(R.string.row_action_and_crime, 10759),
                miniSeries(R.string.row_miniseries),
                country(R.string.row_american_series, "US"),
                country(R.string.row_british_series, "GB"),
                country(R.string.row_spanish_series, "ES"),
                country(R.string.row_italian_series, "IT"),
                country(R.string.row_french_series, "FR"),
            )
        }

        CatalogGenre.SPIES -> {
            listOf(
                genre(R.string.row_action_and_adventure, 10759),
                genre(R.string.row_dramas, 18),
                genre(R.string.row_crime_series, 80),
                genre(R.string.row_politics, 10768),
                genre(R.string.row_mysteries, 9648),
                miniSeries(R.string.row_miniseries),
                country(R.string.row_american_series, "US"),
                country(R.string.row_british_series, "GB"),
                country(R.string.row_french_series, "FR"),
            )
        }

        CatalogGenre.SITCOMS -> {
            listOf(
                genre(R.string.row_comedy_dramas, 18),
                genre(R.string.row_family, 10751),
                country(R.string.row_american_series, "US"),
                country(R.string.row_british_series, "GB"),
                country(R.string.row_french_series, "FR"),
            )
        }

        CatalogGenre.SURVIVAL -> {
            listOf(
                genre(R.string.row_science_fiction_and_fantasy, 10765),
                genre(R.string.row_action_and_adventure, 10759),
                genre(R.string.row_dramas, 18),
                genre(R.string.row_mysteries, 9648),
                miniSeries(R.string.row_miniseries),
                country(R.string.row_american_series, "US"),
                country(R.string.row_british_series, "GB"),
                country(R.string.row_korean_dramas, "KR"),
            )
        }

        CatalogGenre.LAWYERS -> {
            listOf(
                genre(R.string.row_dramas, 18),
                genre(R.string.row_crime_series, 80),
                genre(R.string.row_comedy, 35),
                miniSeries(R.string.row_miniseries),
                country(R.string.row_american_series, "US"),
                country(R.string.row_british_series, "GB"),
                country(R.string.row_korean_dramas, "KR"),
            )
        }

        CatalogGenre.MEDICAL -> {
            listOf(
                genre(R.string.row_dramas, 18),
                genre(R.string.row_comedy, 35),
                country(R.string.row_american_series, "US"),
                country(R.string.row_korean_dramas, "KR"),
            )
        }

        CatalogGenre.ANIME -> {
            listOf(
                keywords(R.string.row_shonen, Kw.SHOUNEN),
                keywords(R.string.row_isekai, Kw.ISEKAI),
                keywords(R.string.row_mecha_and_robots, Kw.MECHA, Kw.ROBOT),
                keywords(R.string.theme_magic, Kw.MAGIC),
                keywords(R.string.row_martial_arts_and_samurai, Kw.MARTIAL_ARTS, Kw.SAMURAI),
                genre(R.string.row_animated_comedies, 35),
                genre(R.string.row_action_and_adventure, 10759),
                genre(R.string.row_science_fiction_and_fantasy, 10765),
                genre(R.string.row_dramas, 18),
                genre(R.string.row_mysteries, 9648),
                keywords(R.string.row_romantic_animation, Kw.FIRST_LOVE, Kw.LOVE_TRIANGLE),
                keywords(R.string.row_sports, Kw.SPORTS),
            )
        }

        CatalogGenre.WESTERN -> {
            listOf(
                genre(R.string.row_dramatic_westerns, 18),
                genre(R.string.row_action_westerns, 10759),
                miniSeries(R.string.row_miniseries),
            )
        }

        else -> {
            emptyList()
        }
    }
