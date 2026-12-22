package dev.meloda.fast.messageshistory.model

import androidx.compose.runtime.Immutable
import dev.meloda.fast.common.share.AttachmentKind
import dev.meloda.fast.model.api.domain.VkAttachment

/** A photo, video or document picked for the next message, while it uploads and after. */
@Immutable
data class PendingAttachment(
    val key: Long,
    val uri: String,
    val name: String,
    val mimeType: String?,
    val kind: AttachmentKind,
    val uploaded: VkAttachment?,
    val isFailed: Boolean
) {
    val isUploading: Boolean get() = uploaded == null && !isFailed
}
