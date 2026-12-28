package dev.meloda.fast.messageshistory.presentation

import dev.meloda.fast.model.api.domain.VkVideoMessageDomain
import dev.meloda.fast.model.api.domain.VkStickerDomain
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import coil.imageLoader
import com.conena.nanokt.android.content.dpInPx
import dev.meloda.fast.model.api.domain.VkAttachment
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.model.vk.MessageUiItem
import kotlin.math.roundToInt

@Composable
fun IncomingMessageBubble(
    enableAnimations: Boolean,
    modifier: Modifier = Modifier,
    message: MessageUiItem.Message,
    offsetX: Float = 0f,
    onClick: (VkAttachment) -> Unit = {},
    onLongClick: (VkAttachment) -> Unit = {},
    onAuthorClick: (peerId: Long) -> Unit = {},
    onForwardLongClick: () -> Unit = {},
    onReplyClick: () -> Unit = {},
    onReactionClick: (reactionId: Int) -> Unit = {}
) {
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val currentOnReplyClick by rememberUpdatedState(onReplyClick)

    val nameColor = authorColor(message.fromId)
    // Stickers and round videos have no bubble to put the name in
    val isNameInBubble = !message.text.isNullOrEmpty() || message.forwards != null ||
            message.replyTitle != null ||
            message.attachments?.values?.firstOrNull().let {
                it !is VkStickerDomain && it !is VkVideoMessageDomain
            }

    val unreadContainerBackgroundAlpha by animateFloatAsState(if (!message.isRead) 0.75f else 0f)
    val containerUnreadColor =
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = unreadContainerBackgroundAlpha)

    Row(
        modifier = modifier
            .background(containerUnreadColor)
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .then(
                if (enableAnimations) Modifier.animateContentSize()
                else Modifier
            ),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Icon(
                painter = painterResource(R.drawable.ic_reply_round_24),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset { IntOffset(24.dpInPx + offsetX.roundToInt(), y = 0) }
            )

            Row(
                modifier = Modifier
                    .offset { IntOffset(offsetX.roundToInt(), 0) }
                    // The avatar takes its place from the margins, not from the bubble
                    .fillMaxWidth(if (message.isInChat) 0.93f else 0.85f)
                    .padding(start = if (message.isInChat) 6.dp else 16.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Start
            ) {
                if (message.isInChat) {
                    Image(
                        painter =
                            message.avatar.extractUrl()?.let { url ->
                                rememberAsyncImagePainter(
                                    model = url,
                                    imageLoader = LocalContext.current.imageLoader
                                )
                            } ?: painterResource(id = message.avatar.extractResId()),
                        contentDescription = null,
                        modifier = Modifier
                            .padding(bottom = 2.dp)
                            .size(34.dp)
                            .alpha(if (message.showAvatar) 1f else 0f)
                            .clip(CircleShape)
                            .clickable(enabled = message.showAvatar) {
                                onAuthorClick(message.fromId)
                            },
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }

                Column {
                    AnimatedVisibility(visible = message.showName && !isNameInBubble) {
                        Text(
                            modifier = Modifier
                                .padding(start = 12.dp)
                                .clickable(
                                    interactionSource = null,
                                    indication = null,
                                    onClick = { onAuthorClick(message.fromId) }
                                ),
                            text = message.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = nameColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    MessageBubble(
                        modifier = Modifier,
                        text = message.text,
                        isOut = false,
                        date = message.date,
                        isEdited = message.isEdited,
                        isRead = message.isRead,
                        sendingStatus = message.sendingStatus,
                        isPinned = message.isPinned,
                        isImportant = message.isImportant,
                        isSelected = message.isSelected,
                        attachments = message.attachments,
                        replyTitle = message.replyTitle,
                        replySummary = message.replySummary,
                        forwards = message.forwards,
                        authorName = message.name.takeIf { message.showName && isNameInBubble },
                        authorColor = nameColor,
                        onNameClick = { onAuthorClick(message.fromId) },
                        onClick = currentOnClick,
                        onLongClick = currentOnLongClick,
                        onAuthorClick = onAuthorClick,
                        onForwardLongClick = onForwardLongClick,
                        onReplyClick = currentOnReplyClick
                    )

                    MessageReactions(
                        reactions = message.reactions,
                        onClick = onReactionClick
                    )
                }
            }
            Spacer(modifier = Modifier.fillMaxWidth(0.25f))
        }
    }
}
