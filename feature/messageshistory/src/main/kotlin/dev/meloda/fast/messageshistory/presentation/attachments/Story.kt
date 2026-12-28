package dev.meloda.fast.messageshistory.presentation.attachments

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import dev.meloda.fast.model.api.domain.VkStoryDomain
import dev.meloda.fast.ui.R

@Composable
fun Story(
    item: VkStoryDomain,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {}
) {
    val preview = item.photo?.getMaxSize()?.url ?: item.videoPreviewUrl

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(8.dp)
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (preview != null) {
            AsyncImage(
                model = preview,
                contentDescription = null,
                modifier = Modifier
                    .size(width = 81.dp, height = 144.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                contentScale = ContentScale.Crop
            )
        }

        Column {
            Text(
                text = stringResource(R.string.message_attachments_story),
                fontSize = 17.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = stringResource(
                    if (item.isUnavailable && preview == null) R.string.story_unavailable
                    else R.string.story_open
                ),
                fontSize = 13.sp,
                lineHeight = 16.sp,
                color = LocalContentColor.current.copy(alpha = 0.7f)
            )
        }
    }
}
