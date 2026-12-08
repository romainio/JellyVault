package tv.jellyvault.app.catalog.tmdb

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * `GET /movie/{id}` or `/tv/{id}` without anything appended: what a card needs of a title known only by its id (the
 * titles of Trakt and MDBList lists). Genres come as objects here, not as the ids of list results.
 */
@Serializable
internal data class TmdbRawTitle(
    val id: Int,
    val title: String? = null,
    val name: String? = null,
    val overview: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    val genres: List<TmdbRawGenre> = emptyList(),
    @SerialName("original_language") val originalLanguage: String? = null,
    @SerialName("vote_count") val voteCount: Int = 0,
    val popularity: Double = 0.0,
) {
    fun toItem(mediaType: TmdbMediaType): TmdbItem? =
        TmdbRawItem(
            id = id,
            title = title,
            name = name,
            overview = overview,
            posterPath = posterPath,
            backdropPath = backdropPath,
            releaseDate = releaseDate,
            firstAirDate = firstAirDate,
            voteAverage = voteAverage,
            genreIds = genres.map { it.id }.filter { it > 0 },
            originalLanguage = originalLanguage,
            voteCount = voteCount,
            popularity = popularity,
        ).toItem(mediaType)
}
