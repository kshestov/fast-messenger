package dev.meloda.fast.messageshistory.presentation

import org.junit.Assert.assertTrue
import androidx.compose.ui.test.getBoundsInRoot
import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.AnnotatedString
import dev.meloda.fast.common.ImmutableList
import dev.meloda.fast.datastore.AppSettings
import dev.meloda.fast.messageshistory.model.MessagesHistoryScreenState
import dev.meloda.fast.ui.model.vk.MessageUiItem
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FloatingDateTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() =
        AppSettings.init(context.getSharedPreferences("test", Context.MODE_PRIVATE))

    private fun millis(year: Int, month: Int, day: Int, hour: Int) =
        Calendar.getInstance().apply { clear(); set(year, month - 1, day, hour, 0) }.timeInMillis

    @Test
    fun `the year is shown only when it is not this one`() {
        val now = millis(2027, 1, 1, 1)
        fun day(millis: Long) = formatDay(context.resources, millis, now)

        assertEquals("January 1", day(millis(2027, 1, 1, 0)))
        assertEquals("December 31, 2026", day(millis(2026, 12, 31, 23)))
        assertEquals("December 30, 2026", day(millis(2026, 12, 30, 23)))
        assertEquals("March 5", formatDay(context.resources, millis(2026, 3, 5, 1), millis(2026, 12, 1, 1)))
    }

    @Test
    @Config(qualifiers = "ru")
    fun `the month is in the right case in Russian`() {
        assertEquals(
            "5 марта",
            formatDay(context.resources, millis(2026, 3, 5, 1), millis(2026, 12, 1, 1))
        )
    }

    private fun action(id: Long, day: Int, hour: Int = 12) = MessageUiItem.ActionMessage(
        id = id, cmId = id, text = AnnotatedString("Message $id"), actionCmId = null,
        sentAtSeconds = (millis(2020, 3, day, hour) / 1000).toInt()
    )

    @Test
    fun `the first message of every day has the date`() {
        val messages = ImmutableList.of<MessageUiItem>(
            action(5, day = 7, hour = 0), action(4, day = 6, hour = 23), action(3, day = 6, hour = 0),
            action(2, day = 5, hour = 23), action(1, day = 5, hour = 1)
        )
        assertEquals(setOf(5L, 3L), messages.firstOfDayIds(isHistoryComplete = false))
        assertEquals(setOf(5L, 3L, 1L), messages.firstOfDayIds(isHistoryComplete = true))
    }

    @Test
    fun `the date stands between the days`() {
        val messages = listOf(action(3, day = 6), action(2, day = 6), action(1, day = 5))
        rule.setContent {
            MessagesHistoryScreen(
                screenState = MessagesHistoryScreenState.EMPTY.copy(isLoading = false),
                uiMessages = ImmutableList.copyOf(messages),
                showKeyboard = false,
                onKeyboardShown = {}
            )
        }
        val date = rule.onNodeWithText("March 6, 2020").assertIsDisplayed().getBoundsInRoot()
        val older = rule.onNodeWithText("Message 1").getBoundsInRoot()
        val newer = rule.onNodeWithText("Message 2").getBoundsInRoot()
        assertTrue(older.bottom <= date.top && date.bottom <= newer.top)
        rule.onNodeWithText("March 5, 2020").assertDoesNotExist()
    }

    @Test
    fun `the date comes with a scroll, changes and goes away`() {
        // The newest 40 messages are of March 6, the others of March 5
        val messages = (100L downTo 1L).map { id ->
            action(id, day = if (id > 60) 6 else 5)
        }
        rule.setContent {
            MessagesHistoryScreen(
                screenState = MessagesHistoryScreenState.EMPTY.copy(isLoading = false),
                uiMessages = ImmutableList.copyOf(messages),
                showKeyboard = false,
                onKeyboardShown = {}
            )
        }
        rule.onNodeWithText("March 6, 2020").assertDoesNotExist()

        fun drag(pixels: Float) = rule.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.3f))
            repeat(10) { moveBy(Offset(0f, pixels / 10)) }
        }

        rule.mainClock.autoAdvance = false
        drag(200f)
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("March 6, 2020").assertIsDisplayed()

        rule.onRoot().performTouchInput { up() }
        rule.mainClock.autoAdvance = true
        repeat(12) {
            drag(250f)
            rule.onRoot().performTouchInput { up() }
        }
        rule.mainClock.autoAdvance = false
        drag(100f)
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("March 5, 2020").assertIsDisplayed()

        rule.onRoot().performTouchInput { up() }
        rule.mainClock.advanceTimeBy(8000)
        rule.onNodeWithText("March 5, 2020").assertDoesNotExist()
    }
}
