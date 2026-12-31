package dev.meloda.fast.messageshistory.presentation.attachments

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.imageLoader
import dev.meloda.fast.model.LinkPreview
import dev.meloda.fast.model.api.domain.VkLinkDomain
import dev.meloda.fast.ui.basic.ContentAlpha
import dev.meloda.fast.ui.basic.LocalContentAlpha

/** Previews of the links VK sent no picture for. */
@Immutable
data class LinkPreviewsState(
    val loaded: Map<String, LinkPreview?> = emptyMap(),
    val onRequest: (url: String) -> Unit = {}
)

val LocalLinkPreviews = compositionLocalOf { LinkPreviewsState() }

/** The preview of the page at [url], or null while it is not loaded or when there is none. */
@Composable
internal fun linkPreview(url: String): LinkPreview? {
    val previews = LocalLinkPreviews.current
    LaunchedEffect(url) { previews.onRequest(url) }
    return previews.loaded[url]
}

@Composable
fun Link(
    modifier: Modifier = Modifier,
    item: VkLinkDomain,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            // Room below so the preview does not touch the bubble's bottom edge
            .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
            .clip(RoundedCornerShape(4.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        var errorLoading by remember(item) {
            mutableStateOf(false)
        }

        // TODO: 11-Apr-25, Danil Nikolaev: extract to ui model
        val ownPhoto = remember(item) { item.photo?.getMaxSize()?.url }
        val loaded = if (ownPhoto == null) linkPreview(item.url) else null
        val preview = ownPhoto ?: loaded?.photoUrl
        val title = item.title?.takeIf(String::isNotBlank) ?: loaded?.title
        val urlFirstChar by remember(item) {
            derivedStateOf {
                item.url
                    .replace("https://", "")
                    .replace("http://", "")
                    .first()
                    .toString()
            }
        }

        if (preview != null && !errorLoading) {
            Image(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .size(width = 96.dp, height = 72.dp),
                painter = rememberAsyncImagePainter(
                    model = preview,
                    imageLoader = LocalContext.current.imageLoader,
                    onState = {
                        errorLoading = it is AsyncImagePainter.State.Error
                    }
                ),
                contentDescription = null,
                contentScale = ContentScale.Crop
            )
        } else {
            Text(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceColorAtElevation(8.dp))
                    .size(width = 48.dp, height = 36.dp),
                text = urlFirstChar,
                textAlign = TextAlign.Center,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.titleLarge
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(modifier = Modifier.weight(1f)) {
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            LocalContentAlpha(
                alpha = if (title != null) ContentAlpha.medium
                else ContentAlpha.high
            ) {
                Text(
                    text = item.url,
                    style = if (title != null) {
                        MaterialTheme.typography.bodyMedium
                    } else {
                        MaterialTheme.typography.bodyLarge
                    },
                    maxLines = if (title != null) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
