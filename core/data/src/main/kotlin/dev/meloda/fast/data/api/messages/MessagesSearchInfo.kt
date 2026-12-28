package dev.meloda.fast.data.api.messages

import dev.meloda.fast.model.api.domain.VkConvo
import dev.meloda.fast.model.api.domain.VkMessage

data class MessagesSearchInfo(
    /** How many messages there are in total, not only on this page. */
    val count: Int,
    val messages: List<VkMessage>,
    /** Chats of [messages]. */
    val convos: List<VkConvo>
)
