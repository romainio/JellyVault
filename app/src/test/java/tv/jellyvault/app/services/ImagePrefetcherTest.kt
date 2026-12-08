package tv.jellyvault.app.services

import android.app.Application
import android.graphics.drawable.ColorDrawable
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import io.mockk.every
import io.mockk.mockk
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import tv.jellyvault.app.data.model.BaseItem
import tv.jellyvault.app.data.model.HomeRowViewOptions
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The home prefetch fills the disk cache without decoding the full-size pictures; only the tiny ambient light is
 * decoded (it goes to the memory cache, ready to show)
 */
@Config(application = Application::class, sdk = [34])
@RunWith(RobolectricTestRunner::class)
class ImagePrefetcherTest {
    private val requests = CopyOnWriteArrayList<ImageRequest>()

    @After
    fun tearDown() {
        SingletonImageLoader.reset()
    }

    @Test
    fun big_pictures_are_downloaded_without_being_decoded() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        SingletonImageLoader.setUnsafe(
            ImageLoader
                .Builder(context)
                .components {
                    add(
                        Interceptor { chain ->
                            requests += chain.request
                            SuccessResult(ColorDrawable().asImage(), chain.request, DataSource.NETWORK)
                        },
                    )
                }.build(),
        )
        val urls = mockk<ImageUrlService>()
        every { urls.getItemImageUrl(any<BaseItem>(), any(), any(), any(), any()) } answers {
            "https://server/${secondArg<ImageType>()}"
        }
        val item =
            BaseItem(
                BaseItemDto(
                    id = UUID.randomUUID(),
                    type = BaseItemKind.MOVIE,
                    imageTags = mapOf(ImageType.LOGO to "tag"),
                ),
            )

        ImagePrefetcher(context, urls).prefetchHome(listOf(ImagePrefetcher.Row(listOf(item), HomeRowViewOptions())))
        val deadline = System.currentTimeMillis() + 5_000
        while (requests.size < 4 && System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(10)
        }

        // Backdrop, logo and card picture to the disk only; the ambient light decoded
        assertEquals(4, requests.size)
        val (diskOnly, decoded) = requests.partition { it.memoryCachePolicy == CachePolicy.DISABLED }
        assertEquals(3, diskOnly.size)
        assertTrue(diskOnly.all { it.decoderFactory === ImagePrefetcher.SkipDecoding })
        assertEquals(1, decoded.size)
        assertNull(decoded.single().decoderFactory)
    }
}
