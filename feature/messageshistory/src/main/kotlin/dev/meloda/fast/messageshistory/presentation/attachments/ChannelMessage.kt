package dev.meloda.fast.messageshistory.presentation.attachments

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import dev.meloda.fast.common.ImmutableList.Companion.toImmutableList
import dev.meloda.fast.model.api.domain.VkAttachment
import dev.meloda.fast.model.api.domain.VkChannelMessage
import dev.meloda.fast.ui.R
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import dev.meloda.fast.common.ImmutableList

/**
 * A post forwarded from a VK channel: the channel avatar and title, the post text
 * and the post's own attachments, with an accent bar along the left edge.
 */
@Composable
fun ChannelMessage(
    item: VkChannelMessage,
    modifier: Modifier = Modifier,
    onClick: (VkAttachment) -> Unit = {},
    onLongClick: (VkAttachment) -> Unit = {}
) {
    val avatarUrl = remember(item) { item.channelInfo.photoUrl(size = 100) }
    val attachments = remember(item) { item.attachments.orEmpty().toImmutableList() }

    PostCard(
        modifier = modifier,
        avatarUrl = avatarUrl,
        title = item.channelInfo.title,
        text = item.text?.trim().orEmpty(),
        attachments = attachments,
        onClick = onClick,
        onLongClick = onLongClick
    )
}

/**
 * Shared look of a post inside a message: author avatar and name, text and the
 * post's own attachments, with an accent bar along the left edge. [footer] goes
 * under the attachments, [onCardClick] reacts to a tap on the post itself.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PostCard(
    avatarUrl: String?,
    title: String,
    text: String,
    attachments: ImmutableList<VkAttachment>,
    modifier: Modifier = Modifier,
    onClick: (VkAttachment) -> Unit = {},
    onLongClick: (VkAttachment) -> Unit = {},
    onCardClick: (() -> Unit)? = null,
    onCardLongClick: () -> Unit = {},
    footer: (@Composable () -> Unit)? = null
) {
    val typography = MaterialTheme.typography

    val titleStyle = remember(typography) {
        typography.titleSmall.merge(
            TextStyle(
                fontSize = 15.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        )
    }
    val textStyle = remember(typography) {
        typography.bodyLarge.merge(
            TextStyle(fontSize = 17.sp, lineHeight = 20.sp)
        )
    }

    val accentColor = MaterialTheme.colorScheme.primary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onCardClick != null) {
                    Modifier.combinedClickable(onClick = onCardClick, onLongClick = onCardLongClick)
                } else Modifier
            )
            .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 8.dp)
    ) {
        // The accent bar is drawn behind the column along its whole height.
        // Intrinsic height is not used: nested attachments contain SubcomposeLayout,
        // which does not support intrinsic measurements.
        Column(
            modifier = Modifier
                .weight(1f)
                .drawBehind {
                    val barWidth = 3.dp.toPx()
                    drawRoundRect(
                        color = accentColor,
                        size = Size(barWidth, size.height),
                        cornerRadius = CornerRadius(barWidth / 2f)
                    )
                }
                .padding(start = 11.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop,
                    placeholder = painterResource(R.drawable.ic_account_circle_fill_round_24),
                    error = painterResource(R.drawable.ic_account_circle_fill_round_24)
                )

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = title,
                    style = titleStyle,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (text.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = text, style = textStyle)
            }

            if (attachments.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Box(modifier = Modifier.clip(RoundedCornerShape(10.dp))) {
                    // Inside a post previews take the whole card width
                    Attachments(
                        withText = true,
                        withReply = true,
                        attachments = attachments,
                        minPreviewWidth = Dp.Infinity,
                        onClick = onClick,
                        onLongClick = onLongClick
                    )
                }
            }

            footer?.invoke()
        }
    }
}
