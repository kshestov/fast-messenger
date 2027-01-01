package dev.meloda.fast.music

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MusicTrackRowTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `only the current track is marked, and the mark tells a pause`() {
        // The bars never stop, so the clock is moved by hand
        rule.mainClock.autoAdvance = false
        var isPlaying by mutableStateOf(true)
        rule.setContent {
            MaterialTheme {
                Column {
                    repeat(3) { index ->
                        MusicTrackRow(
                            title = "Track $index", artist = "", coverUrl = null, durationMs = 0,
                            isCurrent = index == 1, isPlaying = isPlaying, onClick = {}
                        )
                    }
                }
            }
        }
        rule.mainClock.advanceTimeBy(500)
        rule.onAllNodesWithContentDescription("Now playing").assertCountEquals(1)
        rule.onAllNodesWithContentDescription("Pause").assertCountEquals(0)

        isPlaying = false
        rule.mainClock.advanceTimeBy(500)
        rule.onAllNodesWithContentDescription("Now playing").assertCountEquals(0)
        rule.onAllNodesWithContentDescription("Pause").assertCountEquals(1)
    }
}
