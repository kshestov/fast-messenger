package dev.meloda.fast.domain.util

import dev.meloda.fast.model.api.domain.VkMessage
import dev.meloda.fast.model.api.domain.VkReaction
import dev.meloda.fast.model.api.domain.withMyReaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReactionsTest {

    // Numbers come from JSON as doubles.
    private fun event(vararg values: Int): List<Any> = values.map(Int::toDouble)

    @Test
    fun `my added reaction shifts the list by one`() {
        val parsed = parseReactionsChanged(
            event(601, 1, 100, 7, 5, 2, 4, 5, 2, 100, 200, 3, 1, 1, 300)
        )!!

        assertEquals(100L, parsed.peerId)
        assertEquals(7L, parsed.cmId)
        assertEquals(5, parsed.myReactionId)
        assertTrue(parsed.isMyReactionChanged)
        assertEquals(listOf(VkReaction(5, 2), VkReaction(1, 1)), parsed.reactions)
    }

    @Test
    fun `somebody's reaction does not touch mine`() {
        val parsed = parseReactionsChanged(event(601, 2, 100, 7, 1, 3, 2, 1, 200))!!

        assertFalse(parsed.isMyReactionChanged)
        assertEquals(listOf(VkReaction(2, 1)), parsed.reactions)
    }

    @Test
    fun `my deleted reaction leaves none`() {
        val parsed = parseReactionsChanged(event(601, 3, 100, 7, 0))!!

        assertTrue(parsed.isMyReactionChanged)
        assertNull(parsed.myReactionId)
        assertEquals(emptyList<VkReaction>(), parsed.reactions)
    }

    @Test
    fun `values after an empty list are ignored`() {
        val parsed = parseReactionsChanged(event(601, 2, 100, 7, 0, 1, 200, 0))!!

        assertEquals(emptyList<VkReaction>(), parsed.reactions)
    }

    @Test
    fun `unknown event type is skipped`() {
        assertNull(parseReactionsChanged(event(601, 9, 100, 7, 0)))
    }

    @Test
    fun `first reaction is added`() {
        val message = message().withMyReaction(3)

        assertEquals(listOf(VkReaction(3, 1)), message.reactions)
        assertEquals(3, message.myReactionId)
    }

    @Test
    fun `another reaction replaces mine`() {
        val message = message(listOf(VkReaction(1, 1), VkReaction(2, 4)), my = 1)
            .withMyReaction(2)

        assertEquals(listOf(VkReaction(2, 5)), message.reactions)
        assertEquals(2, message.myReactionId)
    }

    @Test
    fun `taking my reaction back keeps the others`() {
        val message = message(listOf(VkReaction(1, 3)), my = 1).withMyReaction(null)

        assertEquals(listOf(VkReaction(1, 2)), message.reactions)
        assertNull(message.myReactionId)
    }

    private fun message(reactions: List<VkReaction> = emptyList(), my: Int? = null) = VkMessage(
        id = 1,
        cmId = 7,
        text = null,
        isOut = false,
        peerId = 100,
        fromId = 100,
        date = 0,
        randomId = 0,
        action = null,
        actionMemberId = null,
        actionText = null,
        actionCmId = null,
        actionMessage = null,
        updateTime = null,
        pinnedAt = null,
        isPinned = false,
        isImportant = false,
        isSpam = false,
        forwards = null,
        attachments = null,
        replyMessage = null,
        formatData = null,
        geoType = null,
        user = null,
        group = null,
        actionUser = null,
        actionGroup = null,
        isDeleted = false,
        reactions = reactions,
        myReactionId = my
    )
}
