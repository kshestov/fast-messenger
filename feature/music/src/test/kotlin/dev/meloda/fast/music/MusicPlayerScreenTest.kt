package dev.meloda.fast.music

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class MusicPlayerScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val calls = mutableListOf<String>()
    private var state by mutableStateOf(
        MusicState(
            queue = listOf("First", "Second", "Third").mapIndexed { index, title ->
                MusicTrack("1_$index", title, "Artist $index", null, 280_000)
            },
            source = "My tracks"
        )
    )

    private fun show() = rule.setContent {
        MaterialTheme {
            MusicPlayerScreen(
                state = state,
                progress = MusicProgress(65_000, 120_000, 280_000),
                actions = MusicActions(
                    onClose = { calls += "close" },
                    onPlayingToggled = { calls += "toggle" },
                    onPrevious = { calls += "previous" },
                    onNext = { calls += "next" },
                    onTrackPicked = { calls += "pick $it" },
                    onShuffleToggled = { calls += "shuffle" },
                    onRepeatToggled = { calls += "repeat" },
                    onShare = { calls += "share ${it.key}" }
                )
            )
        }
    }

    @Test
    fun `the track, its time and the buttons are shown`() {
        show()
        listOf("First", "Artist 0", "My tracks", "1:05", "-3:35").forEach {
            rule.onNodeWithText(it).assertIsDisplayed()
        }
        listOf("Shuffle", "Previous track", "Play", "Next track", "Repeat", "Share the track")
            .forEach { rule.onNodeWithContentDescription(it).performClick() }
        rule.runOnIdle {
            assertEquals(
                listOf("shuffle", "previous", "toggle", "next", "repeat", "share 1_0"), calls
            )
        }
    }

    @Test
    fun `a swipe to the side picks the neighbour once`() {
        show()
        rule.onRoot().performTouchInput {
            swipeLeft(startX = width * 0.8f, endX = width * 0.2f)
        }
        rule.runOnIdle { assertEquals(listOf("pick 1"), calls) }
    }

    @Test
    fun `a track that changed on its own picks nothing`() {
        show()
        state = state.copy(currentIndex = 2)
        rule.onNodeWithText("Third").assertIsDisplayed()
        rule.runOnIdle { assertEquals(emptyList<String>(), calls) }
    }

    @Test
    fun `a swipe down closes the player`() {
        show()
        rule.onRoot().performTouchInput { swipeDown() }
        rule.runOnIdle { assertEquals(listOf("close"), calls) }
    }

    @Test
    fun `a track is picked from the queue`() {
        show()
        rule.onNodeWithText("Queue").performClick()
        rule.onNodeWithText("Third").performClick()
        rule.runOnIdle { assertEquals(listOf("pick 2"), calls) }
    }
}
