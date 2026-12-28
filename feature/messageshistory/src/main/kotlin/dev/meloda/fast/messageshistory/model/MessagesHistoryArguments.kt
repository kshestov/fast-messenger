package dev.meloda.fast.messageshistory.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable

@Parcelize
@Serializable
data class MessagesHistoryArguments(
    val convoId: Long,
    /** The message to open the chat at, null for the newest ones. */
    val messageId: Long? = null
) : Parcelable
