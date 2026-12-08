package tv.jellyvault.app.catalog.tmdb

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What a "because you watched X" row needs to know about X, from [TmdbClient.seedProfile]
 */
data class TmdbSeedProfile(
    /** Most important genre first, as TMDB lists them */
    val genreIds: List<Int>,
    val keywordIds: List<Int>,
    /** The saga the title belongs to, e.g. "The Dark Knight Collection" */
    val collectionId: Int?,
    /** Directors of a movie, creators of a series */
    val makerIds: List<Int>,
    /** TMDB's similar titles (same genres and keywords), page 1 */
    val similar: List<TmdbItem>,
)

@Serializable
internal data class TmdbRawKeywords(
    /** Movies call the list "keywords"... */
    val keywords: List<TmdbRawNamed> = emptyList(),
    /** ...series call it "results" */
    val results: List<TmdbRawNamed> = emptyList(),
)

/** The crew alone: the cast is skipped while parsing instead of being kept in memory */
@Serializable
internal data class TmdbRawCrewOnly(
    val crew: List<TmdbRawCrew> = emptyList(),
)

@Serializable
internal data class TmdbRawSeedProfile(
    val genres: List<TmdbRawGenre> = emptyList(),
    val keywords: TmdbRawKeywords = TmdbRawKeywords(),
    @SerialName("belongs_to_collection") val collection: TmdbRawNamed? = null,
    @SerialName("created_by") val createdBy: List<TmdbRawCreator> = emptyList(),
    val credits: TmdbRawCrewOnly = TmdbRawCrewOnly(),
    val similar: TmdbPage = TmdbPage(),
) {
    fun toProfile(mediaType: TmdbMediaType) =
        TmdbSeedProfile(
            genreIds = genres.map { it.id }.filter { it > 0 },
            keywordIds = (keywords.keywords + keywords.results).map { it.id }.filter { it > 0 }.distinct(),
            collectionId = collection?.id?.takeIf { it > 0 },
            makerIds =
                if (mediaType == TmdbMediaType.MOVIE) {
                    credits.crew
                        .filter { it.job == "Director" && it.id > 0 }
                        .map { it.id }
                        .distinct()
                } else {
                    createdBy.map { it.id }.filter { it > 0 }
                },
            similar = similar.results.mapNotNull { it.toItem(mediaType) },
        )
}
