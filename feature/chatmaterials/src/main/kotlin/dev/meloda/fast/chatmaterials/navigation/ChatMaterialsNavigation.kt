package dev.meloda.fast.chatmaterials.navigation

import androidx.lifecycle.SavedStateHandle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import dev.meloda.fast.chatmaterials.presentation.ChatMaterialsRoute
import kotlinx.serialization.Serializable

@Serializable
data class ChatMaterials(
    val peerId: Long,
    /** The newest message to look for attachments from, 0 when unknown. */
    val cmId: Long,
    /** Opened from the chat itself, so there is no need for a button to it. */
    val isFromChat: Boolean
) {
    companion object {
        fun from(savedStateHandle: SavedStateHandle) =
            savedStateHandle.toRoute<ChatMaterials>()
    }
}

fun NavGraphBuilder.chatMaterialsScreen(
    onBack: () -> Unit,
    onPhotoClicked: (urls: List<String>, index: Int) -> Unit,
    onNavigateToChat: (peerId: Long) -> Unit,
    onNavigateToContact: (peerId: Long) -> Unit
) {
    composable<ChatMaterials> {
        ChatMaterialsRoute(
            onBack = onBack,
            onPhotoClicked = onPhotoClicked,
            onNavigateToChat = onNavigateToChat,
            onNavigateToContact = onNavigateToContact
        )
    }
}

fun NavController.navigateToChatMaterials(peerId: Long, cmId: Long, isFromChat: Boolean) {
    this.navigate(
        ChatMaterials(
            peerId = peerId,
            cmId = cmId,
            isFromChat = isFromChat
        )
    )
}
