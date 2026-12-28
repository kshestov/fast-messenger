package dev.meloda.fast.ui.model.vk

import androidx.compose.runtime.Stable
import androidx.compose.ui.text.AnnotatedString
import dev.meloda.fast.common.model.UiImage
import dev.meloda.fast.model.api.domain.VkAttachment
import dev.meloda.fast.common.ImmutableList

@Stable
sealed class MessageUiItem(
    open val id: Long,
    open val cmId: Long,
    /** Unix time, 0 when unknown. */
    open val sentAtSeconds: Int
) {

    @Stable
    data class Message(
        override val id: Long,
        override val cmId: Long,
        val text: AnnotatedString?,
        val isOut: Boolean,
        val fromId: Long,
        val date: String,
        val randomId: Long,
        val isInChat: Boolean,
        val name: String,
        val showDate: Boolean,
        val showAvatar: Boolean,
        val showName: Boolean,
        val avatar: UiImage,
        val isEdited: Boolean,
        val isRead: Boolean,
        val sendingStatus: SendingStatus,
        val isSelected: Boolean,
        val isPinned: Boolean,
        val isImportant: Boolean,
        val attachments: ImmutableList<VkAttachment>?,
        val replyCmId: Long?,
        val replyTitle: String?,
        val replySummary: AnnotatedString?,
        val forwards: ImmutableList<UiForwardedMessage>? = null,
        val reactions: List<UiReaction> = emptyList(),
        override val sentAtSeconds: Int = 0
    ) : MessageUiItem(id, cmId, sentAtSeconds)

    @Stable
    data class ActionMessage(
        override val id: Long,
        override val cmId: Long,
        val text: AnnotatedString,
        val actionCmId: Long?,
        override val sentAtSeconds: Int = 0
    ) : MessageUiItem(id, cmId, sentAtSeconds)
}

/** A message forwarded inside another one, drawn at the top of its bubble. */
@Stable
data class UiForwardedMessage(
    /** The chat with the author: a user or a negative community id, null when unknown. */
    val authorPeerId: Long?,
    val name: String,
    val avatar: UiImage,
    val date: String,
    val text: AnnotatedString?,
    val attachments: ImmutableList<VkAttachment>?,
    /** The attachments in one line, for those that can't be drawn. */
    val attachmentsSummary: AnnotatedString?,
    /** Messages forwarded inside this one. */
    val forwards: ImmutableList<UiForwardedMessage>?
) {

    /** The attachments of this message and of everything forwarded in it, message by message. */
    fun attachmentGroups(): List<List<VkAttachment>> =
        listOf(attachments?.values.orEmpty()) +
                forwards?.values.orEmpty().flatMap(UiForwardedMessage::attachmentGroups)
}
