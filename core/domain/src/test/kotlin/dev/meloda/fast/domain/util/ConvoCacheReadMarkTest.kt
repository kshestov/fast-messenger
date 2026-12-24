package dev.meloda.fast.domain.util

import dev.meloda.fast.data.UserConfig
import dev.meloda.fast.data.VkMemoryCache
import dev.meloda.fast.model.api.domain.VkConvo
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class ConvoCacheReadMarkTest {

    @After
    fun tearDown() {
        UserConfig.userId = -1
    }

    @Test
    fun `a chat opened again is shown as read`() {
        VkMemoryCache.appendConvos(listOf(convo(id = 1)))
        VkMemoryCache.markIncomingRead(convoId = 1, cmId = 10)

        val cached = VkMemoryCache.getConvo(1)
        assertEquals(10L, cached?.inReadCmId)
        assertEquals(0, cached?.unreadCount)
    }

    @Test
    fun `an old answer saved after reading keeps the chat read`() {
        VkMemoryCache.markIncomingRead(convoId = 2, cmId = 10)
        VkMemoryCache.markIncomingRead(convoId = 2, cmId = 9)
        VkMemoryCache.appendConvos(listOf(convo(id = 2)))

        assertEquals(10L, VkMemoryCache.getConvo(2)?.inReadCmId)
    }

    @Test
    fun `messages read by the other person stay read`() {
        VkMemoryCache.appendConvos(listOf(convo(id = 3)))
        VkMemoryCache.markOutgoingRead(convoId = 3, cmId = 10)

        val cached = VkMemoryCache.getConvo(3)
        assertEquals(10L, cached?.outReadCmId)
        assertEquals(1, cached?.unreadCount)
    }

    @Test
    fun `read marks of one account do not touch another one`() {
        UserConfig.userId = 100
        VkMemoryCache.markIncomingRead(convoId = 4, cmId = 10)

        UserConfig.userId = 200
        VkMemoryCache.appendConvos(listOf(convo(id = 4)))
        assertEquals(9L, VkMemoryCache.getConvo(4)?.inReadCmId)
    }

    private fun convo(id: Long) = VkConvo.EMPTY.copy(
        id = id, lastCmId = 10, inReadCmId = 9, outReadCmId = 9, unreadCount = 1
    )
}
