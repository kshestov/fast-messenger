package dev.meloda.fast.domain.util

import dev.meloda.fast.model.api.domain.VkMessage
import org.junit.Assert.assertEquals
import org.junit.Test

class MessagesMergeTest {

    private val sending = message(id = -1, randomId = 77)

    @Test
    fun `a message being sent survives the reload and gets its answer`() {
        val reloaded = listOf(sending, message(5)).withNewestPage(listOf(message(6), message(5)), false)
        assertEquals(listOf(-1L, 6L, 5L), reloaded.map { it.id })

        val sent = reloaded.withSendResult(sending.copy(id = 7, cmId = 7))
        assertEquals(listOf(7L, 6L, 5L), sent.map { it.id })
    }

    @Test
    fun `a message that already came from VK is not shown twice`() {
        val page = listOf(message(7, randomId = 77), message(6))
        assertEquals(listOf(7L, 6L), listOf(sending).withNewestPage(page, false).map { it.id })

        // VK did not return the random id: the answer drops the local copy
        val list = listOf(sending, message(7)).withSendResult(sending.copy(id = 7, cmId = 7))
        assertEquals(listOf(7L), list.map { it.id })
    }

    @Test
    fun `the answer for a message no longer in the list changes nothing`() {
        val list = listOf(message(5))
        assertEquals(list, list.withSendResult(sending.copy(id = 7)))
    }

    @Test
    fun `older messages stay only when asked and without a gap`() {
        val shown = listOf(message(5), message(4), message(3))

        assertEquals(
            listOf(6L, 5L, 4L, 3L),
            shown.withNewestPage(listOf(message(6), message(5)), true).map { it.id }
        )
        assertEquals(
            listOf(6L, 5L),
            shown.withNewestPage(listOf(message(6), message(5)), false).map { it.id }
        )
        assertEquals(
            listOf(9L, 8L),
            shown.withNewestPage(listOf(message(9), message(8)), true).map { it.id }
        )
    }

    private fun message(id: Long, randomId: Long = 0) = VkMessage(
        id = id, cmId = id, text = "", isOut = randomId != 0L, peerId = 1, fromId = 1, date = 0,
        randomId = randomId, action = null, actionMemberId = null, actionText = null,
        actionCmId = null, actionMessage = null, updateTime = null, pinnedAt = null,
        isPinned = false, isImportant = false, isSpam = false, forwards = null,
        attachments = null, replyMessage = null, formatData = null, geoType = null, user = null,
        group = null, actionUser = null, actionGroup = null, isDeleted = false
    )
}
