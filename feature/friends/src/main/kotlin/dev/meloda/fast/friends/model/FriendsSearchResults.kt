package dev.meloda.fast.friends.model

import androidx.compose.runtime.Immutable
import dev.meloda.fast.ui.model.vk.UiFriend

@Immutable
data class FriendsSearchResults(
    /** What these results are for, can be older than the text in the search field. */
    val query: String,
    val friends: List<UiFriend>,
    /** Found among all people of VK, without the friends. */
    val people: List<UiFriend>,
    val isLoading: Boolean,
    /** Something failed to load, so the results are not complete. */
    val isFailed: Boolean
) {

    companion object {
        val EMPTY = FriendsSearchResults(
            query = "",
            friends = emptyList(),
            people = emptyList(),
            isLoading = true,
            isFailed = false
        )
    }
}
