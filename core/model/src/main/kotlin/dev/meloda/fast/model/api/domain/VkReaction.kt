package dev.meloda.fast.model.api.domain

import androidx.compose.runtime.Immutable

/** How many people have put the reaction [id] on a message. */
@Immutable
data class VkReaction(
    val id: Int,
    val count: Int
)

/** A reaction VK allows to send, or could have sent before, with its picture. */
@Immutable
data class VkReactionAsset(
    val id: Int,
    val imageUrl: String,
    val isAvailable: Boolean
)

/** The message after the current user picks [reactionId], or takes their reaction back with null. */
fun VkMessage.withMyReaction(reactionId: Int?): VkMessage {
    if (reactionId == myReactionId) return this

    val withoutMine = reactions.mapNotNull { reaction ->
        if (reaction.id != myReactionId) reaction
        else reaction.copy(count = reaction.count - 1).takeIf { it.count > 0 }
    }

    val newReactions = when {
        reactionId == null -> withoutMine

        withoutMine.any { it.id == reactionId } -> withoutMine.map { reaction ->
            if (reaction.id == reactionId) reaction.copy(count = reaction.count + 1)
            else reaction
        }

        else -> withoutMine + VkReaction(id = reactionId, count = 1)
    }

    return copy(reactions = newReactions, myReactionId = reactionId)
}
