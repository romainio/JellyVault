package tv.jellyvault.app.catalog.arr

import kotlinx.serialization.Serializable

enum class ArrService {
    RADARR,
    SONARR,
}

@Serializable
data class SystemStatus(
    val version: String = "",
)

@Serializable
data class QualityProfile(
    val id: Int,
    val name: String,
)

@Serializable
data class RootFolder(
    val path: String,
    val freeSpace: Long? = null,
)

@Serializable
data class QueueStatusMessage(
    val title: String? = null,
    val messages: List<String> = emptyList(),
)

@Serializable
data class QueueRecord(
    val movieId: Int? = null,
    val seriesId: Int? = null,
    val seasonNumber: Int? = null,
    val size: Double = 0.0,
    val sizeleft: Double = 0.0,
    val status: String? = null,
    val trackedDownloadStatus: String? = null,
    val trackedDownloadState: String? = null,
    val errorMessage: String? = null,
    val statusMessages: List<QueueStatusMessage> = emptyList(),
    /** Release name, and "hh:mm:ss" left as Radarr/Sonarr estimate it */
    val title: String? = null,
    val timeleft: String? = null,
    /** Filled because the queue is asked with includeMovie / includeSeries */
    val movie: QueueMedia? = null,
    val series: QueueMedia? = null,
)

@Serializable
data class QueueMedia(
    val title: String? = null,
    val year: Int? = null,
    val tmdbId: Int? = null,
    val images: List<ArrImage> = emptyList(),
)

@Serializable
data class ArrImage(
    val coverType: String? = null,
    val remoteUrl: String? = null,
)

@Serializable
internal data class QueuePage(
    val records: List<QueueRecord> = emptyList(),
)

@Serializable
data class RadarrMovie(
    val id: Int,
    val tmdbId: Int,
    val hasFile: Boolean = false,
    val monitored: Boolean = false,
)

@Serializable
data class SonarrSeasonStatistics(
    val episodeFileCount: Int = 0,
    val episodeCount: Int = 0,
    val totalEpisodeCount: Int = 0,
    val percentOfEpisodes: Double = 0.0,
)

@Serializable
data class SonarrSeason(
    val seasonNumber: Int,
    val monitored: Boolean = false,
    val statistics: SonarrSeasonStatistics? = null,
)

@Serializable
data class SonarrSeries(
    val id: Int,
    val tvdbId: Int,
    val monitored: Boolean = false,
    val seasons: List<SonarrSeason> = emptyList(),
)

@Serializable
internal data class SonarrLookup(
    val seasons: List<SonarrSeason> = emptyList(),
)
