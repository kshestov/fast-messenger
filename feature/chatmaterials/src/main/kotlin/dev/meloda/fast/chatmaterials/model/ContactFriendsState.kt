package dev.meloda.fast.chatmaterials.model

import androidx.compose.runtime.Immutable
import dev.meloda.fast.ui.model.vk.UiFriend

/** The friends of the one the card is about. */
@Immutable
data class ContactFriendsState(
    /** What [friends] are found by, can be older than the text in the search field. */
    val query: String = "",
    val friends: List<UiFriend> = emptyList(),
    /** Whether there is anyone to search among. */
    val hasFriends: Boolean = false,
    val isLoading: Boolean = true,
    val error: Error? = null
) {
    enum class Error {
        /** The profile is private or the list is hidden, so asking again does not help. */
        HIDDEN,
        FAILED
    }
}
