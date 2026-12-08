package tv.jellyvault.app.services

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import coil3.asImage
import coil3.decode.DecodeResult
import coil3.decode.Decoder
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.transformations
import dagger.hilt.android.qualifiers.ApplicationContext
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import timber.log.Timber
import tv.jellyvault.app.data.model.BaseItem
import tv.jellyvault.app.data.model.HomeRowViewOptions
import tv.jellyvault.app.ui.nav.BackdropGeometry
import tv.jellyvault.app.ui.theme.jv.SoftGlowTransformation
import tv.jellyvault.app.ui.theme.jv.tinyImageUrl
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Warms the image cache right after the home rows load, so pictures show at once when the remote moves:
 * header backdrops and logos land in the disk cache (no wait on the server resizing them), the tiny ambient-light
 * decodes and the posters just past the screen edge are ready too.
 */
@Singleton
class ImagePrefetcher
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val imageUrlService: ImageUrlService,
    ) {
        /** One row of the home page: its items and how its cards are drawn */
        data class Row(
            val items: List<BaseItem?>,
            val viewOptions: HomeRowViewOptions,
        )

        fun prefetchHome(rows: List<Row>) {
            val loader = context.imageLoader
            val density = context.resources.displayMetrics.density
            var count = 0
            rows.take(ROWS).forEach { row ->
                val items = row.items.filterNotNull().take(ITEMS_PER_ROW)
                val cardHeightPx = (row.viewOptions.heightDp * density).roundToInt()
                items.forEach { item ->
                    // Header picture (same URL as BackdropService) and its ambient light
                    backdropUrl(item)?.let { url ->
                        loader.enqueue(diskOnly(url))
                        loader.enqueue(
                            ImageRequest
                                .Builder(context)
                                .data(tinyImageUrl(url, BackdropGeometry.AMBIENT_WIDTH))
                                .size(BackdropGeometry.AMBIENT_WIDTH, BackdropGeometry.AMBIENT_HEIGHT)
                                .transformations(
                                    SoftGlowTransformation(
                                        padding = 0,
                                        radius = BackdropGeometry.AMBIENT_BLUR,
                                        saturation = 1.6f,
                                        brightness = 0.8f,
                                    ),
                                ).build(),
                        )
                        count++
                    }
                    logoUrl(item)?.let { loader.enqueue(diskOnly(it)) }
                    // The card picture, with the exact URL the card asks for
                    val imageType =
                        if (item.type ==
                            BaseItemKind.EPISODE
                        ) {
                            row.viewOptions.episodeImageType.imageType
                        } else {
                            row.viewOptions.imageType.imageType
                        }
                    val cardUrl =
                        item.imageUrlOverride
                            ?: imageUrlService.getItemImageUrl(
                                item,
                                imageType,
                                fillWidth = null,
                                fillHeight = cardHeightPx,
                                useSeriesForPrimary = row.viewOptions.useSeries,
                            )
                    cardUrl?.let { loader.enqueue(diskOnly(it)) }
                }
            }
            Timber.d("Prefetching images for %s titles", count)
        }

        private fun diskOnly(url: String) =
            ImageRequest
                .Builder(context)
                .data(url)
                .memoryCachePolicy(CachePolicy.DISABLED)
                // Downloaded into the disk cache, never decoded: Coil decodes every request otherwise, and decoding
                // dozens of full-screen backdrops costs hundreds of MB of bitmaps and keeps the decoder threads and GPU
                // busy while the home page is already in use
                .decoderFactory(SkipDecoding)
                .build()

        private fun backdropUrl(item: BaseItem): String? =
            when {
                item.backdropUrlOverride != null -> item.backdropUrlOverride
                item.type == BaseItemKind.GENRE -> item.imageUrlOverride
                else -> imageUrlService.getItemImageUrl(item, ImageType.BACKDROP, fillWidth = BackdropService.BACKDROP_FILL_WIDTH)
            }

        private fun logoUrl(item: BaseItem): String? =
            when {
                item.isRemote -> {
                    null
                }

                item.type == BaseItemKind.EPISODE && item.data.seriesId != null && item.data.parentLogoImageTag != null -> {
                    imageUrlService.getItemImageUrl(item.data.seriesId!!, ImageType.LOGO)
                }

                ImageType.LOGO in item.data.imageTags.orEmpty() -> {
                    imageUrlService.getItemImageUrl(item, ImageType.LOGO)
                }

                else -> {
                    null
                }
            }

        internal companion object {
            const val ROWS = 6
            const val ITEMS_PER_ROW = 12

            /** Stands in for the real decoder: the fetched bytes are already in the disk cache when it runs */
            val SkipDecoding =
                Decoder.Factory { _, _, _ ->
                    object : Decoder {
                        override suspend fun decode() = DecodeResult(ColorDrawable(Color.TRANSPARENT).asImage(), isSampled = false)
                    }
                }
        }
    }
