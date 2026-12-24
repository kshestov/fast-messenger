package dev.meloda.fast.domain.util

import dev.meloda.fast.model.api.domain.VkConvo
import dev.meloda.fast.model.api.domain.VkMessage

/** An edit changes the chat list only when the edited [message] is the last one there. */
fun VkConvo.withEditedMessage(message: VkMessage): VkConvo =
    if (message.cmId < lastCmId) this
    else copy(
        lastMessage = message,
        lastMessageId = message.id,
        lastCmId = message.cmId
    )
