package dev.meloda.fast.photoviewer.presentation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ZoomableImageTest {

    @get:Rule
    val rule = createComposeRule()

    private val pagerState = PagerState(currentPage = 1) { 3 }

    @Before
    fun setUp() {
        rule.setContent {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize().testTag("pager")
            ) { page ->
                ZoomableImage(model = "", isCurrentPage = page == pagerState.settledPage)
            }
        }
    }

    private fun touch(block: TouchInjectionScope.() -> Unit) {
        rule.onNodeWithTag("pager").performTouchInput(block)
        rule.waitForIdle()
    }

    /** Spreads two fingers, moving the first one far to the left. */
    private fun TouchInjectionScope.pinch() {
        down(0, center - Offset(20f, 0f))
        down(1, center + Offset(20f, 0f))
        repeat(10) {
            updatePointerBy(0, Offset(-10f, 0f))
            updatePointerBy(1, Offset(2f, 0f))
            move()
        }
    }

    @Test
    fun `a pinch does not turn the page`() {
        touch { doubleClick() }
        touch {
            pinch()
            up(0)
            moveBy(1, Offset(-3f, 0f))
            up(1)
        }

        assertEquals(1, pagerState.currentPage)
    }

    /** The pager takes over a gesture as soon as it sees touches that nobody has consumed. */
    @Test
    fun `a pinch with an accidental touch does not turn the page`() {
        touch { doubleClick() }
        touch {
            pinch()
            down(2, center + Offset(0f, 100f))
            moveBy(1, Offset(2f, 0f))
            moveBy(1, Offset(2f, 0f))
            up(2)
            up(0)
            up(1)
        }

        assertEquals(1, pagerState.currentPage)
    }

    @Test
    fun `a swipe of a zoomed picture turns the page only from its edge`() {
        touch { doubleClick() }
        touch { swipeLeft(startX = centerX + 50f, endX = centerX - 50f) }
        assertEquals(1, pagerState.currentPage)

        repeat(3) { touch { swipeLeft() } }
        assertEquals(2, pagerState.currentPage)
    }

    @Test
    fun `a swipe still turns the page`() {
        touch { swipeLeft() }

        assertEquals(2, pagerState.currentPage)
    }
}
