package dev.meloda.fast.domain.util

import dev.meloda.fast.common.extensions.asInt
import dev.meloda.fast.common.extensions.asLong
import dev.meloda.fast.model.LongPollParsedEvent
import dev.meloda.fast.model.api.domain.VkReaction

private const val I_ADDED = 1
private const val SOMEBODY_ADDED = 2
private const val I_DELETED = 3
private const val SOMEBODY_DELETED = 4

/**
 * Long poll event 601: `[601, type, peerId, cmId, (myReactionId), count, reactions..., ...]`.
 *
 * `myReactionId` is there only when the current user has put a reaction.
 * Each reaction is `[length, reactionId, count, userIds...]`, where `length` is
 * the number of values after itself. The list holds every reaction the message has now.
 */
internal fun parseReactionsChanged(
    event: List<Any>
): LongPollParsedEvent.MessageReactionsChanged? {
    val type = event[1].asInt()
    if (type !in I_ADDED..SOMEBODY_DELETED) return null

    var index = 4
    val myReactionId = if (type == I_ADDED) event[index++].asInt() else null

    val reactions = List(event[index++].asInt()) {
        val length = event[index].asInt()
        val reaction = VkReaction(
            id = event[index + 1].asInt(),
            count = event[index + 2].asInt()
        )
        index += length + 1
        reaction
    }

    return LongPollParsedEvent.MessageReactionsChanged(
        peerId = event[2].asLong(),
        cmId = event[3].asLong(),
        reactions = reactions,
        isMyReactionChanged = type == I_ADDED || type == I_DELETED,
        myReactionId = myReactionId
    )
}
