package dev.meloda.fast.domain.util

import dev.meloda.fast.model.api.domain.VkMessage
import org.junit.Assert.assertEquals
import org.junit.Test

class MessageTitleTest {

    @Test
    fun `a service message without an author gets a placeholder`() {
        assertEquals("...", message(fromId = 0).extractTitle())
    }

    @Test
    fun `a reply to a service message gets a placeholder`() {
        val reply = message(fromId = 1).copy(replyMessage = message(fromId = 0))
        assertEquals("...", reply.extractReplyTitle())
    }

    private fun message(fromId: Long) = VkMessage(
        id = 1, cmId = 1, text = "text", isOut = false, peerId = 1, fromId = fromId, date = 0,
        randomId = 0, action = null, actionMemberId = null, actionText = null,
        actionCmId = null, actionMessage = null, updateTime = null, pinnedAt = null,
        isPinned = false, isImportant = false, isSpam = false, forwards = null,
        attachments = null, replyMessage = null, formatData = null, geoType = null, user = null,
        group = null, actionUser = null, actionGroup = null, isDeleted = false
    )
}
