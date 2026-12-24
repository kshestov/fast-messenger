package dev.meloda.fast.model.api.domain

/**
 * Applies the read mark [cmId] that is already known to a chat that came from the server:
 * the answer could have been prepared before the chat was read. Only the messages after
 * the mark can still be unread.
 */
fun VkConvo.withIncomingReadUpTo(cmId: Long?): VkConvo =
    if (cmId == null || cmId <= inReadCmId) this
    else copy(
        inReadCmId = cmId,
        unreadCount = unreadCount.toLong()
            .coerceAtMost((lastCmId - cmId).coerceAtLeast(0))
            .toInt()
    )
