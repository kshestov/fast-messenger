package dev.meloda.fast.domain.util

import dev.meloda.fast.model.api.domain.VkMessage

/** VK forwards only delivered messages, and never service ones such as "joined the chat". */
fun VkMessage.canBeForwarded(): Boolean = id > 0 && cmId > 0 && action == null

/** The messages that can be forwarded, from the oldest to the newest. */
fun List<VkMessage>.toForward(): List<VkMessage> =
    filter(VkMessage::canBeForwarded).sortedBy(VkMessage::cmId)

/** "forward" parameter of messages.send. All the messages must be from one chat. */
fun List<VkMessage>.asForwardRequest(): String? = firstOrNull()?.let { first ->
    "{\"peer_id\":${first.peerId},\"conversation_message_ids\":[" +
            joinToString(separator = ",") { it.cmId.toString() } + "]}"
}
