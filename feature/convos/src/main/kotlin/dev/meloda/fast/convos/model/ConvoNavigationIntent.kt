package dev.meloda.fast.convos.model

sealed class ConvoNavigationIntent {

    data object Back : ConvoNavigationIntent()
    data class MessagesHistory(
        val convoId: Long,
        /** The message to open the chat at, null for the newest ones. */
        val messageId: Long? = null
    ) : ConvoNavigationIntent()
    data object CreateChat : ConvoNavigationIntent()
    data object Archive : ConvoNavigationIntent()
}
