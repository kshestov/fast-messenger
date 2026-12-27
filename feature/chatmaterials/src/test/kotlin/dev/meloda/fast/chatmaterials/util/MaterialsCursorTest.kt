package dev.meloda.fast.chatmaterials.util

import dev.meloda.fast.model.api.domain.VkAttachmentHistoryMessage
import dev.meloda.fast.model.api.domain.VkPollDomain
import org.junit.Assert.assertEquals
import org.junit.Test

class MaterialsCursorTest {

    /** 1000 attachments, one per message, the newest first. */
    private val all = (1000L downTo 1L).map(::item)

    private fun load(cursor: MaterialsCursor) =
        all.filter { it.cmId <= cursor.cmId }.drop(cursor.offset).take(100)

    @Test
    fun `scrolling to the end shows every attachment once`() {
        var cursor = MaterialsCursor(cmId = 1000)
        var shown = emptyList<VkAttachmentHistoryMessage>()

        do {
            val page = load(cursor)
            shown = shown.withNextPage(page)
            cursor = cursor.after(page)
        } while (page.size == 100)

        assertEquals(all, shown)
    }

    @Test
    fun `an empty page does not lose the place`() {
        val cursor = MaterialsCursor(cmId = 5, offset = 200)
        assertEquals(cursor, cursor.after(emptyList()))
    }

    @Test
    fun `different attachments of one message all stay`() {
        val page = listOf(item(7, id = 1), item(7, id = 2))
        assertEquals(page, emptyList<VkAttachmentHistoryMessage>().withNextPage(page))
    }

    private fun item(cmId: Long, id: Long = cmId) = VkAttachmentHistoryMessage(
        messageId = cmId, cmId = cmId, date = 0, fromId = 1, position = 0,
        attachment = VkPollDomain(id)
    )
}
