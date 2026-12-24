package tv.jellyvault.app.catalog.tmdb

/** Languages a viewer expects in "popular" rows, with the interface language */
private val HOME_LANGUAGES = setOf("fr", "en")

/**
 * Indian films are voted by a huge home audience, so votes do not tell that they are known elsewhere, and hardly any is
 * dubbed: never suggested, unless it is the interface language. Search still finds them.
 */
private val INDIAN_LANGUAGES = setOf("hi", "ta", "te", "ml", "kn", "bn", "pa", "mr", "gu", "ur", "or", "as")

private const val ANIMATION_GENRE_ID = 16
private const val HORROR_GENRE_ID = 27

/** Japanese animation has its own audience; a cartoon of another country needs a few votes */
private const val ANIME_LANGUAGE = "ja"
internal const val FOREIGN_ANIMATION_MIN_VOTES = 500

/** A foreign-language film needs this many votes... */
internal const val INTERNATIONAL_MIN_VOTES = 5000

/** Series collect fewer votes */
internal const val INTERNATIONAL_SERIES_MIN_VOTES = 3000

/** ...or this TMDB popularity (a fresh hit that has not had time to collect votes) with at least these votes */
internal const val INTERNATIONAL_MIN_POPULARITY = 250.0
internal const val INTERNATIONAL_HIT_MIN_VOTES = 1000

/**
 * Whether a title belongs in a suggestion row: French and English titles, Japanese animation, and other foreign-language
 * titles only when they are a real success with a text in the interface language. Keeps obscure Korean or Spanish
 * films out without hiding Parasite or Squid Game. Popularity alone is not enough: a daily soap of one country is
 * popular too.
 *
 * Horror films (horror is the first genre TMDB gives them) are not suggested either.
 *
 * @param trendingElsewhere also in another source's trending list, which counts like a high popularity
 * @param horror keep horror films, for the titles that go with one the user opened
 */
fun TmdbItem.isMainstream(
    trendingElsewhere: Boolean = false,
    horror: Boolean = false,
): Boolean {
    if (!horror && genreIds.firstOrNull() == HORROR_GENRE_ID) return false
    val language = originalLanguage ?: return true
    if (language in HOME_LANGUAGES || language == TmdbLanguage.current().code) return true
    // TMDB leaves the summary empty when nobody wrote one in the language asked for: not released there
    if (language in INDIAN_LANGUAGES || overview.isNullOrBlank()) return false
    if (ANIMATION_GENRE_ID in genreIds && (language == ANIME_LANGUAGE || voteCount >= FOREIGN_ANIMATION_MIN_VOTES)) return true
    val success = if (mediaType == TmdbMediaType.MOVIE) INTERNATIONAL_MIN_VOTES else INTERNATIONAL_SERIES_MIN_VOTES
    return voteCount >= success ||
        (voteCount >= INTERNATIONAL_HIT_MIN_VOTES && (trendingElsewhere || popularity >= INTERNATIONAL_MIN_POPULARITY))
}

fun List<TmdbItem>.mainstream(horror: Boolean = false): List<TmdbItem> = filter { it.isMainstream(horror = horror) }
