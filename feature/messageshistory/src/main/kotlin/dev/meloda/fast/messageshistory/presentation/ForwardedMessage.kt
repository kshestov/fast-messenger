package dev.meloda.fast.messageshistory.presentation

import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import coil.imageLoader
import dev.meloda.fast.common.ImmutableList.Companion.toImmutableList
import dev.meloda.fast.messageshistory.presentation.attachments.Attachments
import dev.meloda.fast.messageshistory.presentation.attachments.isDrawable
import dev.meloda.fast.model.api.domain.VkAttachment
import dev.meloda.fast.model.api.domain.VkFileDomain
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.model.vk.UiForwardedMessage

/**
 * A forwarded message at the top of a bubble: an accent bar, the author with the time,
 * the full text and the attachments. Attachments that can't be drawn are named in one line,
 * messages forwarded inside this one open on a tap.
 */
@Composable
fun ForwardedMessage(
    forward: UiForwardedMessage,
    isOut: Boolean,
    accentColor: Color,
    summaryColor: Color,
    modifier: Modifier = Modifier,
    onClick: (VkAttachment) -> Unit = {},
    onLongClick: (VkAttachment) -> Unit = {},
    onAuthorClick: (peerId: Long) -> Unit = {},
    onForwardLongClick: () -> Unit = {}
) {
    val attachments = remember(forward) {
        forward.attachments?.values.orEmpty().filter(VkAttachment::isDrawable).toImmutableList()
    }
    val isSummaryNeeded =
        attachments.values.size < (forward.attachments?.values?.size ?: 0)

    // The bar is drawn behind the column along its whole height. Intrinsic height is not
    // used: attachments contain SubcomposeLayout, which does not support it.
    Column(
        modifier = modifier
            .drawBehind {
                val barWidth = 2.dp.toPx()
                drawRoundRect(
                    color = accentColor,
                    size = Size(barWidth, size.height),
                    cornerRadius = CornerRadius(barWidth / 2f)
                )
            }
            .padding(start = 10.dp)
    ) {
        val authorPeerId = forward.authorPeerId
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .then(
                    if (authorPeerId != null) {
                        Modifier.combinedClickable(
                            onClick = { onAuthorClick(authorPeerId) },
                            onLongClick = onForwardLongClick
                        )
                    } else Modifier
                )
                .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = forward.avatar.extractUrl()?.let { url ->
                    rememberAsyncImagePainter(
                        model = url,
                        imageLoader = LocalContext.current.imageLoader
                    )
                } ?: painterResource(forward.avatar.extractResId()),
                contentDescription = null,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = forward.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = forward.date,
                    style = MaterialTheme.typography.labelMedium,
                    color = summaryColor.copy(alpha = 0.7f),
                    maxLines = 1
                )
            }
        }

        forward.text?.takeIf { it.isNotEmpty() }?.let { text ->
            MessageText(
                modifier = Modifier.padding(top = 4.dp),
                text = text,
                isOut = isOut
            )
        }

        if (attachments.values.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    // File rows have their own side padding: line them up with the text
                    .offset(x = if (attachments.values.all { it is VkFileDomain }) (-8).dp else 0.dp)
                    .clip(RoundedCornerShape(10.dp))
            ) {
                Attachments(
                    withText = true,
                    withReply = true,
                    attachments = attachments,
                    onClick = onClick,
                    onLongClick = onLongClick
                )
            }
        }

        if (isSummaryNeeded) {
            forward.attachmentsSummary?.let { summary ->
                Text(
                    text = summary,
                    modifier = Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = summaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        forward.forwards?.values?.let { nested ->
            var isExpanded by rememberSaveable { mutableStateOf(false) }

            if (isExpanded) {
                nested.forEach { item ->
                    ForwardedMessage(
                        modifier = Modifier.padding(top = 8.dp),
                        forward = item,
                        isOut = isOut,
                        accentColor = accentColor,
                        summaryColor = summaryColor,
                        onClick = onClick,
                        onLongClick = onLongClick,
                        onAuthorClick = onAuthorClick,
                        onForwardLongClick = onForwardLongClick
                    )
                }
            }

            Text(
                text = stringResource(
                    if (isExpanded) R.string.forwarded_show_less else R.string.forwarded_show_more
                ),
                modifier = Modifier
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .combinedClickable(
                        onClick = { isExpanded = !isExpanded },
                        onLongClick = onForwardLongClick
                    )
                    .padding(vertical = 4.dp),
                style = MaterialTheme.typography.labelLarge,
                color = accentColor
            )
        }
    }
}
