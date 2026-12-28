package dev.meloda.fast.messageshistory.presentation

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.AnnotatedString
import dev.meloda.fast.common.ImmutableList
import dev.meloda.fast.datastore.AppSettings
import dev.meloda.fast.messageshistory.model.MessagesHistoryScreenState
import dev.meloda.fast.ui.model.vk.MessageUiItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FocusMessageTest {

    @get:Rule
    val rule = createComposeRule()

    private var messages by mutableStateOf(emptyList<MessageUiItem>())
    private var messageToFocus by mutableStateOf<Long?>(null)
    private var newerPages = 0

    @Before
    fun setUp() {
        AppSettings.init(
            RuntimeEnvironment.getApplication().getSharedPreferences("test", Context.MODE_PRIVATE)
        )
        rule.setContent {
            MessagesHistoryScreen(
                screenState = MessagesHistoryScreenState.EMPTY.copy(isLoading = false),
                uiMessages = ImmutableList.copyOf(messages),
                hasNewerMessages = true,
                messageToFocus = messageToFocus,
                showKeyboard = false,
                onMessageFocused = { messageToFocus = null },
                onNewerPaginationConditionsMet = { newerPages++ },
                onKeyboardShown = {}
            )
        }
    }

    @Test
    fun `the found message is on the screen and nothing else loads`() {
        rule.runOnIdle {
            newerPages = 0
            messageToFocus = 50
            messages = (100L downTo 1L).map { id ->
                MessageUiItem.ActionMessage(
                    id = id, cmId = id, text = AnnotatedString("Сообщение $id"), actionCmId = null
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithText("Сообщение 50").assertIsDisplayed()
        assertNull(messageToFocus)
        assertEquals(0, newerPages)
    }
}
