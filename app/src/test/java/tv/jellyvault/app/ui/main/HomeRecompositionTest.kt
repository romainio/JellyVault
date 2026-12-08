package tv.jellyvault.app.ui.main

import android.app.Application
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.SuccessResult
import io.mockk.mockk
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tv.jellyvault.app.data.model.BaseItem
import tv.jellyvault.app.services.ImageUrlService
import tv.jellyvault.app.ui.LocalImageUrlService
import tv.jellyvault.app.ui.data.RowColumn
import tv.jellyvault.app.ui.theme.JellyVaultTheme
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.ui.util.StringStringProvider
import tv.jellyvault.app.util.HomeRowLoadingState
import java.util.UUID

/**
 * Counts which composables run again when the remote moves along a home row
 */
@OptIn(ExperimentalTestApi::class, InternalComposeTracingApi::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
@RunWith(RobolectricTestRunner::class)
class HomeRecompositionTest {
    @get:Rule
    val rule = createComposeRule()

    private val calls = mutableListOf<String>()
    private var recording = false

    private val tracer =
        object : CompositionTracer {
            override fun isTraceInProgress() = recording

            override fun traceEventStart(
                key: Int,
                dirty1: Int,
                dirty2: Int,
                info: String,
            ) {
                calls += info.substringBefore(" (")
            }

            override fun traceEventEnd() {}
        }

    @Before
    fun setUp() {
        // Every picture loads at once, so the cards are drawn as on the TV (halo included)
        val context = ApplicationProvider.getApplicationContext<Application>()
        SingletonImageLoader.setUnsafe(
            ImageLoader
                .Builder(context)
                .components {
                    add(
                        Interceptor { chain ->
                            SuccessResult(
                                image = ColorDrawable(android.graphics.Color.RED).asImage(),
                                request = chain.request,
                                dataSource = DataSource.MEMORY_CACHE,
                            )
                        },
                    )
                }.build(),
        )
    }

    @After
    fun tearDown() {
        Composer.setTracer(null)
        SingletonImageLoader.reset()
    }

    @Test
    fun moving_right_recomposes_only_the_two_cards_and_the_header() {
        rule.setHome()
        rule.waitForIdle()
        rule.onAllNodes(isFocusable())[0].requestFocus()
        rule.waitForIdle()
        Composer.setTracer(tracer)
        rule.mainClock.autoAdvance = false
        repeat(MOVES) { move ->
            recording = true
            rule.onNode(isFocused()).performKeyInput { pressKey(Key.DirectionRight) }
            rule.mainClock.advanceTimeByFrame()
            val totalOnMove = calls.size
            val onMove = appCalls()
            // Then the focus animations (scale, halo fade, row scroll) play out
            rule.mainClock.advanceTimeBy(ANIMATION_MILLIS)
            val totalDuringAnimation = calls.size
            val duringAnimation = appCalls()
            recording = false
            println(
                "move ${move + 1}: $totalOnMove composables ran on the press, $totalDuringAnimation during the animation; " +
                    "app: $onMove, then $duringAnimation",
            )

            // The card that lost the focus and the one that took it, nothing else in the rows
            assertEquals(2, onMove[BANNER_CARD])
            assertTrue(onMove.keys.none { it.contains("ItemRow") || it.contains("HomePageCardContent") })
            assertTrue("header", (onMove["tv.jellyvault.app.ui.main.HomePageHeader"] ?: 0) > 0)
            // Fades and scales are read while drawing: no app composable runs again on their frames, except the old
            // card's halo leaving the composition once its fade-out ends
            assertEquals(emptySet<String>(), duringAnimation.keys - ART_GLOW)
            assertTrue("halo recomposed on each frame of its fade", (duringAnimation[ART_GLOW] ?: 0) <= 1)
            // Library composables included: the TV Material Card recomposed its surface on every frame of its
            // half-second focus animation (about 1,450 composables a move for the two cards); JvCard runs none
            assertTrue("$totalDuringAnimation composables ran during the animation", totalDuringAnimation < MAX_DURING_ANIMATION)
        }
    }

    /** App composables that ran since the last call, by name */
    private fun appCalls(): Map<String, Int> {
        val counts = calls.filter { it.startsWith("tv.jellyvault.app.") }.groupingBy { it }.eachCount()
        calls.clear()
        return counts
    }

    private fun ComposeContentTestRule.setHome() =
        setContent {
            var position by remember { mutableStateOf(RowColumn(0, 0)) }
            CompositionLocalProvider(
                LocalImageUrlService provides mockk<ImageUrlService>(relaxed = true),
            ) {
                JellyVaultTheme {
                    Box(Modifier.size(960.dp, 540.dp).background(JvColors.Night)) {
                        HomePageContent(
                            homeRows = rows,
                            position = position,
                            onFocusPosition = { position = it },
                            onClickItem = { _, _ -> },
                            onLongClickItem = { _, _ -> },
                            onClickPlay = { _, _ -> },
                            showClock = false,
                            onUpdateBackdrop = {},
                            showLogo = false,
                            showViewMore = true,
                        )
                    }
                }
            }
        }

    private companion object {
        const val MOVES = 4
        const val ANIMATION_MILLIS = 1_000L
        const val MAX_DURING_ANIMATION = 50
        const val BANNER_CARD = "tv.jellyvault.app.ui.cards.BannerCard"
        const val ART_GLOW = "tv.jellyvault.app.ui.theme.jv.ArtGlow"

        val rows: List<HomeRowLoadingState> =
            (0 until 3).map { r ->
                HomeRowLoadingState.Success(
                    title = StringStringProvider("Row $r"),
                    items =
                        (0 until 12).map { c ->
                            BaseItem(
                                BaseItemDto(
                                    id = UUID.randomUUID(),
                                    type = BaseItemKind.MOVIE,
                                    name = "Movie $r-$c",
                                    productionYear = 2000 + c,
                                    overview = "Overview of movie $r-$c",
                                    genres = listOf("Drame", "Thriller"),
                                ),
                            )
                        },
                )
            }
    }
}
