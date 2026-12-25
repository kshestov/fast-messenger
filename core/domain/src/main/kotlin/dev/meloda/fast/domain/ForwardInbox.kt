package dev.meloda.fast.domain

import dev.meloda.fast.model.api.domain.VkMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate

/** Messages picked to forward, waiting for the user to pick a chat. */
object ForwardInbox {

    private val _messages = MutableStateFlow<List<VkMessage>>(emptyList())
    val messages: StateFlow<List<VkMessage>> = _messages.asStateFlow()

    fun offer(messages: List<VkMessage>) {
        _messages.value = messages
    }

    /** Hands the messages to the chat that was opened, once. */
    fun take(): List<VkMessage> = _messages.getAndUpdate { emptyList() }

    fun clear() {
        _messages.value = emptyList()
    }
}
