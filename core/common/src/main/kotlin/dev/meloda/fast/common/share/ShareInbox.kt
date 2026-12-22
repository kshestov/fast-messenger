package dev.meloda.fast.common.share

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update

/** Files and text another app shared to Fast, waiting for the user to pick a chat. */
data class SharedContent(
    val files: List<SharedFile>,
    val text: String?
) {
    data class SharedFile(val uri: String, val mimeType: String?) {
        /** VK takes these as photos; everything else goes as a document. */
        val isPhoto: Boolean
            get() = mimeType in PHOTO_MIME_TYPES
    }

    private companion object {
        val PHOTO_MIME_TYPES = setOf("image/jpeg", "image/png", "image/gif", "image/webp")
    }
}

object ShareInbox {

    private val _content = MutableStateFlow<SharedContent?>(null)
    val content: StateFlow<SharedContent?> = _content.asStateFlow()

    fun offer(content: SharedContent) {
        _content.update { content }
    }

    /** Hands the shared content to the chat that was opened, once. */
    fun take(): SharedContent? = _content.getAndUpdate { null }

    fun clear() {
        _content.update { null }
    }
}
