package dev.meloda.fast.domain.util

import dev.meloda.fast.model.api.domain.VkMessage

/**
 * Puts the newest [page] from VK in place of the shown messages, keeping those that are
 * only on the phone: still being sent or failed.
 *
 * With [keepOlder] the messages loaded before by scrolling up stay too, unless there is a
 * gap between them and [page]. The result is not sorted.
 */
fun List<VkMessage>.withNewestPage(page: List<VkMessage>, keepOlder: Boolean): List<VkMessage> {
    val deliveredRandomIds = page.filter { it.isOut }.map(VkMessage::randomId).toSet() - 0L
    val local = filter { it.id <= 0 && it.randomId !in deliveredRandomIds }

    val oldestCmId = page.minOfOrNull(VkMessage::cmId)
    val older = if (keepOlder && oldestCmId != null &&
        any { it.id > 0 && it.cmId >= oldestCmId }
    ) {
        filter { it.id > 0 && it.cmId < oldestCmId }
    } else {
        emptyList()
    }

    return local + page + older
}

/**
 * Replaces the local copy of a sent message, found by its random id, with [result].
 * When the list already has the message from VK, the local copy just goes away.
 */
fun List<VkMessage>.withSendResult(result: VkMessage): List<VkMessage> {
    val isLocalCopy = { message: VkMessage ->
        message.id <= 0 && message.randomId == result.randomId
    }

    return if (any { it.id == result.id }) filterNot(isLocalCopy)
    else map { if (isLocalCopy(it)) result else it }
}
