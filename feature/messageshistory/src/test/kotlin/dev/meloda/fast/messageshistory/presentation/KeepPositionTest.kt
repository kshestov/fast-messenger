package dev.meloda.fast.messageshistory.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import dev.meloda.fast.common.ImmutableList
import dev.meloda.fast.ui.model.vk.MessageUiItem
import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KeepPositionTest {

    @get:Rule
    val rule = createComposeRule()

    private val listState = LazyListState()
    private var messages by mutableStateOf(messages(1L..30L))
    private var hasNewer by mutableStateOf(true)

    private fun messages(ids: LongRange): List<MessageUiItem> = ids.reversed().map { id ->
        MessageUiItem.ActionMessage(id = id, cmId = id, text = AnnotatedString(""), actionCmId = null)
    }

    @Before
    fun setUp() {
        rule.setContent {
            KeepPositionOnNewerMessages(ImmutableList.copyOf(messages), hasNewer, listState)
            LazyColumn(
                state = listState,
                reverseLayout = true,
                modifier = Modifier.fillMaxWidth().height(400.dp)
            ) {
                item { Box(Modifier.fillMaxWidth().height(70.dp)) }
                items(messages, key = MessageUiItem::id) { item ->
                    Box(Modifier.fillMaxWidth().height(50.dp).testTag("${item.id}"))
                }
            }
        }
    }

    private fun top(id: Long) = rule.onNodeWithTag("$id").getUnclippedBoundsInRoot().top.value

    private fun assertStays(change: () -> Unit) {
        val before = top(30)
        rule.runOnIdle(change)
        rule.waitForIdle()
        assertEquals(before, top(30), 1f)
    }

    @Test
    fun `newer messages do not move the lowest one`() = assertStays { messages = messages(1L..60L) }

    @Test
    fun `the newest messages do not move the lowest one`() = assertStays {
        messages = messages(1L..60L)
        hasNewer = false
    }

    @Test
    fun `the position inside the spacer is kept`() {
        rule.runOnIdle { listState.dispatchRawDelta(40f) }
        rule.waitForIdle()
        assertStays { messages = messages(1L..60L) }
    }

    @Test
    fun `at the newest message the list follows new ones`() {
        rule.runOnIdle { hasNewer = false }
        rule.waitForIdle()
        rule.runOnIdle { messages = messages(1L..31L) }
        rule.waitForIdle()
        assertEquals(0, listState.firstVisibleItemIndex)
    }
}
