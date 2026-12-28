package dev.meloda.fast.convos.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.AnnotatedString
import dev.meloda.fast.common.model.UiImage

@Immutable
data class ConvosSearchState(
    /** Null while the search is closed. */
    val query: String? = null,
    /** What the results are for, can be older than [query]. */
    val resultsQuery: String = "",
    val chats: List<UiSearchResult> = emptyList(),
    val messages: List<UiSearchResult> = emptyList(),
    val isLoading: Boolean = false,
    /** Something failed to load, so the results are not complete. */
    val isFailed: Boolean = false,
    val canPaginate: Boolean = false
)

/** A found chat, or a found message when [messageId] is set. */
@Immutable
data class UiSearchResult(
    val convoId: Long,
    val messageId: Long?,
    val avatar: UiImage?,
    val isAccount: Boolean,
    val title: String,
    val text: AnnotatedString?,
    val date: String?
)
