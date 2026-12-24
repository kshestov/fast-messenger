package dev.meloda.fast.domain.util

import dev.meloda.fast.model.api.domain.VkConvo
import dev.meloda.fast.model.api.domain.withIncomingReadUpTo
import org.junit.Assert.assertEquals
import org.junit.Test

class ConvoReadStateTest {

    private val unread = VkConvo.EMPTY.copy(lastCmId = 10, inReadCmId = 9, unreadCount = 1)

    @Test
    fun `a late answer does not make a read chat unread again`() {
        val convo = unread.withIncomingReadUpTo(10)

        assertEquals(10, convo.inReadCmId)
        assertEquals(0, convo.unreadCount)
    }

    @Test
    fun `messages newer than the read mark stay unread`() {
        val convo = unread.copy(lastCmId = 12, unreadCount = 3).withIncomingReadUpTo(10)

        assertEquals(10, convo.inReadCmId)
        assertEquals(2, convo.unreadCount)
    }

    @Test
    fun `an older or missing read mark changes nothing`() {
        assertEquals(unread, unread.withIncomingReadUpTo(8))
        assertEquals(unread, unread.withIncomingReadUpTo(null))
    }
}
