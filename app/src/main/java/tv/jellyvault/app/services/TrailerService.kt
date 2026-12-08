package tv.jellyvault.app.services

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.userLibraryApi
import org.jellyfin.sdk.model.api.BaseItemKind
import timber.log.Timber
import tv.jellyvault.app.R
import tv.jellyvault.app.catalog.tmdb.TmdbClient
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.data.model.BaseItem
import tv.jellyvault.app.data.model.LocalTrailer
import tv.jellyvault.app.data.model.RemoteTrailer
import tv.jellyvault.app.data.model.Trailer
import tv.jellyvault.app.ui.nav.Destination
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

/**
 * Gets trailers for media
 */
@Singleton
class TrailerService
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val api: ApiClient,
        private val tmdb: TmdbClient,
    ) {
        fun getRemoteTrailers(item: BaseItem): List<Trailer> =
            item.data.remoteTrailers
                ?.mapNotNull { t ->
                    t.url?.let { url ->
                        val name =
                            t.name
                                // TODO would be nice to clean up the trailer name
//                                                ?.replace(item.name ?: "", "")
//                                                ?.removePrefix(" - ")
                                ?: context.resources.getQuantityString(R.plurals.trailers, 1)
                        val subtitle =
                            when (url.toUri().host) {
                                "youtube.com", "www.youtube.com" -> "YouTube"
                                else -> null
                            }
                        RemoteTrailer(name, url, subtitle)
                    }
                }.orEmpty()
                .sortedWith(
                    compareBy(
                        {
                            // Try to show official trailers first & teasers last
                            when {
                                it.name.contains("Official Trailer", true) -> 0
                                it.name.contains("Official Theatrical Trailer", true) -> 0
                                it.name.contains("Teaser", true) -> 10
                                it.name.contains("Trailer", true) -> 1
                                else -> 5
                            }
                        },
                        {
                            it.name
                        },
                    ),
                )

        suspend fun getLocalTrailers(item: BaseItem): List<Trailer> {
            val localTrailerCount = item.data.localTrailerCount ?: return emptyList()
            val localTrailers =
                if (localTrailerCount > 0) {
                    api.userLibraryApi.getLocalTrailers(item.id).content.map {
                        LocalTrailer(BaseItem.from(it, api))
                    }
                } else {
                    listOf()
                }
            return localTrailers
        }

        /**
         * The title's trailer on TMDB, for movies and series Jellyfin knows no trailer of (most series): the same
         * YouTube trailer the TMDB title page offers. Empty without a TMDB id, a TMDB key or a trailer
         */
        suspend fun getTmdbTrailers(item: BaseItem): List<Trailer> {
            val mediaType =
                when (item.type) {
                    BaseItemKind.MOVIE -> TmdbMediaType.MOVIE
                    BaseItemKind.SERIES -> TmdbMediaType.TV
                    else -> return emptyList()
                }
            val tmdbId =
                item.data.providerIds
                    ?.get("Tmdb")
                    ?.toIntOrNull() ?: return emptyList()
            if (!tmdb.isConfigured) return emptyList()
            return try {
                tmdb.details(mediaType, tmdbId).trailerUrl?.let { url ->
                    listOf(RemoteTrailer(context.resources.getQuantityString(R.plurals.trailers, 1), url, "YouTube"))
                } ?: emptyList()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "No TMDB trailer for %s", item.id)
                emptyList()
            }
        }

        /**
         * Jellyfin's trailers (local first), else TMDB's: what the Trailer button plays
         */
        suspend fun getTrailersWithFallback(
            item: BaseItem,
            remoteTrailers: List<Trailer>,
        ): List<Trailer> {
            val local =
                try {
                    getLocalTrailers(item)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Local trailers of %s", item.id)
                    emptyList()
                }
            return (local + remoteTrailers).ifEmpty { getTmdbTrailers(item) }
        }

        companion object {
            /**
             * Note: This is explicitly <b>not</b> a member function because the injected Context is not an Activity.
             * We want to start the intent without a new task which requires the Activity context
             *
             * This can be provided by LocalContext.current from Compose
             */
            fun onClick(
                context: Context,
                trailer: Trailer,
                navigateTo: (Destination) -> Unit,
            ) {
                when (trailer) {
                    is LocalTrailer -> {
                        navigateTo.invoke(
                            Destination.Playback(
                                itemId = trailer.baseItem.id,
                                positionMs = 0L,
                            ),
                        )
                    }

                    is RemoteTrailer -> {
                        val intent = Intent(Intent.ACTION_VIEW, trailer.url.toUri())
                        context.startActivity(intent)
                    }
                }
            }
        }
    }
