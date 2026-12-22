package dev.meloda.fast.messageshistory.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import dev.meloda.fast.messageshistory.model.PendingAttachment
import dev.meloda.fast.ui.R

private val ItemSize = 72.dp
private val ItemShape = RoundedCornerShape(12.dp)

/** Picked photos and files above the input bar, with upload state and a remove button. */
@Composable
fun PendingAttachmentsRow(
    modifier: Modifier = Modifier,
    attachments: List<PendingAttachment>,
    onAttachmentClicked: (key: Long) -> Unit,
    onRemoveClicked: (key: Long) -> Unit
) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(items = attachments, key = PendingAttachment::key) { attachment ->
            PendingAttachmentItem(
                attachment = attachment,
                onClick = { onAttachmentClicked(attachment.key) },
                onRemoveClick = { onRemoveClicked(attachment.key) }
            )
        }
    }
}

@Composable
private fun PendingAttachmentItem(
    attachment: PendingAttachment,
    onClick: () -> Unit,
    onRemoveClick: () -> Unit
) {
    val density = LocalDensity.current

    Box(
        modifier = Modifier
            .size(width = if (attachment.isPhoto) ItemSize else ItemSize * 1.6f, height = ItemSize)
            .clip(ItemShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
    ) {
        if (attachment.isPhoto) {
            AsyncImage(
                model = attachment.uri,
                contentDescription = attachment.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_draft_fill_round_24),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = attachment.name,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = with(density) { 12.dp.toSp() }
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.MiddleEllipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(ItemSize * 1.6f - 16.dp)
                )
            }
        }

        when {
            attachment.isUploading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = Color.White,
                        strokeWidth = 2.5.dp
                    )
                }
            }

            attachment.isFailed -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_refresh_round_24),
                        contentDescription = "Retry upload",
                        tint = Color.White
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(onClick = onRemoveClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_close_round_24),
                contentDescription = "Remove attachment",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
