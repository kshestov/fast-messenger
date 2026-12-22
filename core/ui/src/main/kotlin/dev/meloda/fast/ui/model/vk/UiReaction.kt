package dev.meloda.fast.ui.model.vk

import androidx.compose.runtime.Immutable

@Immutable
data class UiReaction(
    val id: Int,
    val count: Int,
    /** Null until the pictures of the reactions are loaded. */
    val imageUrl: String?,
    val isMine: Boolean
)
