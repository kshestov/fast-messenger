package dev.meloda.fast.domain.util

import dev.meloda.fast.model.api.domain.VkConvo
import dev.meloda.fast.model.api.domain.VkMessage
import org.junit.Assert.assertEquals
import org.junit.Test

class ConvoLastMessageTest {

    private val last = message(9, "last")
    private val convo = VkConvo.EMPTY.copy(lastMessage = last, lastMessageId = 9, lastCmId = 9)

    @Test
    fun `editing an older message leaves the last one in the list`() {
        assertEquals(convo, convo.withEditedMessage(message(5, "")))
    }

    @Test
    fun `editing the last message updates the list`() {
        val edited = convo.withEditedMessage(message(9, "edited"))
        assertEquals("edited", edited.lastMessage?.text)
    }

    private fun message(id: Long, text: String) = VkMessage(
        id = id, cmId = id, text = text, isOut = true, peerId = 1, fromId = 1, date = 0,
        randomId = 0, action = null, actionMemberId = null, actionText = null,
        actionCmId = null, actionMessage = null, updateTime = null, pinnedAt = null,
        isPinned = false, isImportant = false, isSpam = false, forwards = null,
        attachments = null, replyMessage = null, formatData = null, geoType = null, user = null,
        group = null, actionUser = null, actionGroup = null, isDeleted = false
    )
}
