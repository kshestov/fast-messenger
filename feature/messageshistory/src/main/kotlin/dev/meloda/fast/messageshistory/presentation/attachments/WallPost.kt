package dev.meloda.fast.messageshistory.presentation.attachments

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.meloda.fast.common.ImmutableList.Companion.toImmutableList
import dev.meloda.fast.model.api.domain.VkAttachment
import dev.meloda.fast.model.api.domain.VkWallDomain
import dev.meloda.fast.ui.R

/**
 * A wall post shared in a message. A repost shows the original post nested
 * under the reposter's own text. A tap on the post itself opens it on VK.
 */
@Composable
fun WallPost(
    item: VkWallDomain,
    modifier: Modifier = Modifier,
    onClick: (VkAttachment) -> Unit = {},
    onLongClick: (VkAttachment) -> Unit = {}
) {
    val attachments = remember(item) { item.attachments.toImmutableList() }
    val avatarUrl = remember(item) { item.fromPhotoUrl(size = 100) }

    PostCard(
        modifier = modifier,
        avatarUrl = avatarUrl,
        title = item.fromName ?: stringResource(R.string.message_attachments_wall),
        text = item.text.trim(),
        attachments = attachments,
        onClick = onClick,
        onLongClick = onLongClick,
        onCardClick = { onClick(item) },
        onCardLongClick = { onLongClick(item) },
        footer = item.repost?.let { repost ->
            {
                WallPost(
                    item = repost,
                    onClick = onClick,
                    onLongClick = onLongClick
                )
            }
        }
    )
}
