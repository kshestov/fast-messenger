package dev.meloda.fast.messageshistory

import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Opens a chat at an old message. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OpenAtMessageTest : ChatTest() {

    @Test
    fun `without a message the newest ones are shown`() {
        val viewModel = open(null)

        assertEquals(ids(171..200), viewModel.ids())
        assertFalse(viewModel.hasNewerMessages.value)
        assertEquals(listOf(200L), markedAsRead)
    }

    @Test
    fun `shows the messages around and does not read the chat`() {
        val viewModel = open(100)

        assertEquals(ids(86..115), viewModel.ids())
        assertTrue(viewModel.hasNewerMessages.value)
        assertEquals(emptyList<Long>(), markedAsRead)
    }

    @Test
    fun `loads both ways without gaps down to the newest message`() {
        val viewModel = open(100)

        viewModel.onPaginationConditionsMet()
        settle()
        assertEquals(ids(57..115), viewModel.ids())

        repeat(3) {
            viewModel.onNewerPaginationConditionsMet()
            settle()
        }
        assertEquals(ids(57..200), viewModel.ids())
        assertFalse(viewModel.hasNewerMessages.value)
        assertEquals(listOf(200L), markedAsRead)

        // The usual paging goes on from here
        viewModel.onPaginationConditionsMet()
        settle()
        assertEquals(ids(27..200), viewModel.ids())
    }

    @Test
    fun `opens at one of the newest messages`() {
        val viewModel = open(195)

        assertEquals(200L, viewModel.ids().first())
        assertTrue(195L in viewModel.ids())
        assertEquals(viewModel.ids().sortedDescending(), viewModel.ids())
        assertFalse(viewModel.hasNewerMessages.value)
    }

    @Test
    fun `opens at the first message`() {
        val viewModel = open(1)

        assertEquals(1L, viewModel.ids().last())
        assertTrue(viewModel.hasNewerMessages.value)
    }

    @Test
    fun `a new message waits until the user gets to it`() {
        val viewModel = open(100)

        receive(message(201))
        longPoll.onPollingStarted()
        longPoll.onPollingStarted()
        settle()
        assertEquals(ids(86..115), viewModel.ids())

        viewModel.onReturnToNewestClicked()
        settle()
        assertEquals(ids(172..201), viewModel.ids())
        assertEquals(0, viewModel.isNeedToScrollToIndex.value)
    }

    @Test
    fun `a new message is added to the newest ones`() {
        val viewModel = open(null)
        receive(message(201))

        assertEquals(ids(171..201), viewModel.ids())
    }

    @Test
    fun `sending a message goes to the newest ones`() {
        val viewModel = open(100)

        viewModel.onMessageInputChanged(TextFieldValue("Привет"))
        viewModel.onActionButtonClicked()
        settle()

        assertEquals(ids(172..201), viewModel.ids())
        assertFalse(viewModel.hasNewerMessages.value)
    }

    @Test
    fun `leaving for the newest messages drops the page being loaded`() {
        val viewModel = open(100)

        viewModel.onPaginationConditionsMet()
        viewModel.onNewerPaginationConditionsMet()
        viewModel.onReturnToNewestClicked()
        settle()

        assertEquals(ids(171..200), viewModel.ids())
        assertFalse(viewModel.screenState.value.isPaginating)
        assertNull(viewModel.baseError.value)
    }
}
