package dev.meloda.fast.messageshistory.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.TextFieldValue
import dev.meloda.fast.common.model.UiImage
import dev.meloda.fast.model.api.domain.VkConvo
import dev.meloda.fast.model.api.domain.VkMessage
import dev.meloda.fast.model.api.domain.VkReactionAsset

@Immutable
data class MessagesHistoryScreenState(
    val convoId: Long,
    val title: String,
    val status: String?,
    /** Who types here now; shown instead of the status. */
    val interaction: String? = null,
    val avatar: UiImage,
    val message: TextFieldValue,
    val attachments: List<PendingAttachment>,
    /** Messages that will be forwarded with the next sent one, from the oldest. */
    val forwards: List<VkMessage>,
    val isLoading: Boolean,
    val isPaginating: Boolean,
    /** An old message is looked for, to go to it. */
    val isLoadingOriginal: Boolean = false,
    val isPaginationExhausted: Boolean,
    val actionMode: ActionMode,
    val chatImageUrl: String?,
    val convo: VkConvo,
    val pinnedMessage: VkMessage?,
    val pinnedTitle: String?,
    val pinnedSummary: AnnotatedString?,
    val replyTitle: String?,
    val replyText: AnnotatedString?,
    val editCmId: Long?,
    val reactionAssets: List<VkReactionAsset> = emptyList(),
) {

    companion object {
        val EMPTY: MessagesHistoryScreenState = MessagesHistoryScreenState(
            convoId = -1,
            title = "",
            status = null,
            avatar = UiImage.Color(0),
            message = TextFieldValue(),
            attachments = emptyList(),
            forwards = emptyList(),
            isLoading = true,
            isPaginating = false,
            isPaginationExhausted = false,
            actionMode = ActionMode.RECORD_AUDIO,
            chatImageUrl = null,
            convo = VkConvo.EMPTY,
            pinnedMessage = null,
            pinnedTitle = null,
            pinnedSummary = null,
            replyTitle = null,
            replyText = null,
            editCmId = null,
        )
    }
}
