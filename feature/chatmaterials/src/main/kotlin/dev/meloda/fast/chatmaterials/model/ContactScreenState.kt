package dev.meloda.fast.chatmaterials.model

import androidx.compose.runtime.Immutable
import dev.meloda.fast.common.model.UiImage
import dev.meloda.fast.model.api.domain.FriendStatus
import dev.meloda.fast.ui.R

/** The header over the attachments: who or what the chat is with. */
@Immutable
data class ContactScreenState(
    val title: String = "",
    val avatar: UiImage = UiImage.Resource(R.drawable.ic_account_circle_fill_round_24),
    val screenName: String? = null,
    /** Online status of a user or the number of members. */
    val status: String? = null,
    val isOnline: Boolean = false,
    val phone: String? = null,
    /** The page on VK; group chats have none. */
    val profileUrl: String? = null,
    /** Null until it is known. */
    val isMuted: Boolean? = null,
    /** Null until it is known and for anyone but other users. */
    val isBlacklisted: Boolean? = null,
    /** Null until it is known and when there is nothing to offer. */
    val friendStatus: FriendStatus? = null,
    val isChatButtonVisible: Boolean = false,
    /** Only people have friends. */
    val areFriendsShown: Boolean = false
)
