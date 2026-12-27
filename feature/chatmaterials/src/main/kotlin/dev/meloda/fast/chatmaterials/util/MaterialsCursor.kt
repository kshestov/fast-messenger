package dev.meloda.fast.chatmaterials.util

import dev.meloda.fast.model.api.domain.VkAttachmentHistoryMessage

/** Where the next page of attachments starts: [offset] attachments back from message [cmId]. */
internal data class MaterialsCursor(
    val cmId: Long,
    val offset: Int = 0
) {

    /** VK does not go far back by an offset, so from time to time the count starts anew. */
    fun after(page: List<VkAttachmentHistoryMessage>): MaterialsCursor {
        val nextOffset = offset + page.size
        val last = page.lastOrNull()

        return if (nextOffset > MAX_OFFSET && last != null) MaterialsCursor(last.cmId)
        else copy(offset = nextOffset)
    }

    private companion object {
        const val MAX_OFFSET = 200
    }
}

/** Adds the next [page]; it may begin with the attachments the previous one ended with. */
internal fun List<VkAttachmentHistoryMessage>.withNextPage(
    page: List<VkAttachmentHistoryMessage>
): List<VkAttachmentHistoryMessage> =
    (this + page).distinctBy { it.cmId to it.attachment.toString() }
