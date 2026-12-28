package dev.meloda.fast.messageshistory

import android.net.Uri
import android.os.Bundle
import androidx.compose.ui.text.input.TextFieldValue
import dev.meloda.fast.messageshistory.model.MessageDialog
import dev.meloda.fast.messageshistory.model.MessageNavigation
import dev.meloda.fast.messageshistory.model.MessagesHistoryScreenState
import dev.meloda.fast.model.BaseError
import dev.meloda.fast.model.api.domain.VkFileDomain
import dev.meloda.fast.model.api.domain.VkMessage
import dev.meloda.fast.ui.model.vk.MessageUiItem
import kotlinx.coroutines.flow.StateFlow

interface MessagesHistoryViewModel {

    val screenState: StateFlow<MessagesHistoryScreenState>
    val navigation: StateFlow<MessageNavigation?>
    val messages: StateFlow<List<VkMessage>>
    val uiMessages: StateFlow<List<MessageUiItem>>
    val dialog: StateFlow<MessageDialog?>
    val selectedMessages: StateFlow<List<VkMessage>>

    val showKeyboard: StateFlow<Boolean>

    val isNeedToScrollToIndex: StateFlow<Int?>

    val baseError: StateFlow<BaseError?>
    val imagesToPreload: StateFlow<List<String>>

    val currentOffset: StateFlow<Int>
    val canPaginate: StateFlow<Boolean>

    fun onNavigationConsumed()

    fun onTopBarClicked()

    fun onDialogConfirmed(dialog: MessageDialog, bundle: Bundle)
    fun onDialogDismissed(dialog: MessageDialog)
    fun onDialogItemPicked(dialog: MessageDialog, bundle: Bundle)

    fun onScrolledToIndex()

    fun onCloseButtonClicked()
    fun onRefresh()
    fun onMediaPicked(uris: List<Uri>)
    fun onFilesPicked(uris: List<Uri>)
    fun onPendingAttachmentClicked(key: Long)
    fun onPendingAttachmentRemoved(key: Long)
    fun onMessageInputChanged(newText: TextFieldValue)
    fun onEmojiButtonLongClicked()
    fun onActionButtonClicked()

    fun onPaginationConditionsMet()

    /**
     * The chat was opened at an old message and the newest ones are not loaded yet:
     * [messages] end before them.
     */
    val hasNewerMessages: StateFlow<Boolean>

    /** The message to show and highlight once it is in the list. */
    val messageToFocus: StateFlow<Long?>

    fun onNewerPaginationConditionsMet()
    fun onMessageFocused()

    /** Leaves the old messages the chat was opened at. */
    fun onReturnToNewestClicked()

    fun onMessageClicked(messageId: Long)
    fun onMessageLongClicked(messageId: Long)

    fun onPinnedMessageClicked(messageId: Long)
    fun onUnpinMessageClicked()

    fun onEditSelectedMessageClicked()
    fun onDeleteSelectedMessagesClicked()

    /** Lets the user pick a chat for the selected messages. */
    fun onForwardSelectedMessagesClicked()

    /** Attaches the selected messages to the next message in this chat. */
    fun onForwardSelectedMessagesHereClicked()

    fun onBoldClicked()
    fun onItalicClicked()
    fun onUnderlineClicked()
    fun onLinkClicked()
    fun onRegularClicked()

    fun onReplyCloseClicked()

    fun onRequestReplyToMessage(cmId: Long)

    fun onKeyboardShown()

    /** Puts the reaction on the message, or takes it back when it is already the user's own. */
    fun onReactionClicked(cmId: Long, reactionId: Int)

    /** Downloads the document and offers the apps that can open it. */
    fun onFileClicked(file: VkFileDomain)

    /** The chat is on screen (resumed) or not; incoming messages are read only while it is. */
    fun onScreenVisibilityChanged(isVisible: Boolean)

    suspend fun loadMessageReadPeers(peerId: Long, cmId: Long): Int
}
