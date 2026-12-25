package dev.meloda.fast.domain.util

import dev.meloda.fast.domain.ForwardInbox
import dev.meloda.fast.model.api.domain.VkMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForwardTest {

    @Test
    fun `messages go in the order they were written`() {
        // The list on screen goes from the newest, a selection goes in the order of taps
        val picked = listOf(message(7), message(3), message(5)).toForward()

        assertEquals(
            """{"peer_id":2000000001,"conversation_message_ids":[3,5,7]}""",
            picked.asForwardRequest()
        )
    }

    @Test
    fun `unsent and service messages are not forwarded`() {
        val sending = message(-1)
        val failed = message(-1).copy(id = -500_000)
        val service = message(4).copy(action = VkMessage.Action.CHAT_CREATE)

        assertEquals(listOf(5L), listOf(sending, failed, service, message(5)).toForward().map { it.id })
        assertNull(listOf(sending, service).toForward().asForwardRequest())
    }

    @Test
    fun `a chat takes the messages once`() {
        ForwardInbox.offer(listOf(message(1)))

        assertEquals(1, ForwardInbox.take().size)
        assertTrue(ForwardInbox.take().isEmpty())
    }

    private fun message(id: Long) = VkMessage(
        id = id, cmId = id, text = "text", isOut = false, peerId = 2_000_000_001, fromId = 1,
        date = 0, randomId = 0, action = null, actionMemberId = null, actionText = null,
        actionCmId = null, actionMessage = null, updateTime = null, pinnedAt = null,
        isPinned = false, isImportant = false, isSpam = false, forwards = null,
        attachments = null, replyMessage = null, formatData = null, geoType = null, user = null,
        group = null, actionUser = null, actionGroup = null, isDeleted = false
    )
}
