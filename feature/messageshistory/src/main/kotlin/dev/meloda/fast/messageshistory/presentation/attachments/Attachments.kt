package dev.meloda.fast.messageshistory.presentation.attachments

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import dev.meloda.fast.ui.R
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Alignment
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import dev.meloda.fast.model.api.data.AttachmentType
import dev.meloda.fast.model.api.domain.VkAttachment
import dev.meloda.fast.model.api.domain.VkAudioDomain
import dev.meloda.fast.model.api.domain.VkAudioMessageDomain
import dev.meloda.fast.model.api.domain.VkFileDomain
import dev.meloda.fast.model.api.domain.VkGiftDomain
import dev.meloda.fast.model.api.domain.VkChannelMessage
import dev.meloda.fast.model.api.domain.VkLinkDomain
import dev.meloda.fast.model.api.domain.VkPhotoDomain
import dev.meloda.fast.model.api.domain.VkStickerDomain
import dev.meloda.fast.model.api.domain.VkVideoDomain
import dev.meloda.fast.model.api.domain.VkVideoMessageDomain
import dev.meloda.fast.model.api.domain.VkWallDomain
import dev.meloda.fast.model.api.domain.VkGeoDomain
import dev.meloda.fast.common.ImmutableList
import dev.meloda.fast.common.ImmutableList.Companion.toImmutableList

private val previewTypes = listOf(
    AttachmentType.PHOTO,
    AttachmentType.VIDEO
)

/** Attachments the time is drawn over: pictures and stickers, not rows of text. */
private val overlayTimeTypes = setOf(
    AttachmentType.PHOTO,
    AttachmentType.VIDEO,
    AttachmentType.STICKER,
    AttachmentType.GIFT,
    AttachmentType.VIDEO_MESSAGE
)

/**
 * Attachments drawn one under another after the preview grid: everything
 * but photos and videos that have a picture to show.
 */
private fun List<VkAttachment>.rowAttachments(): List<VkAttachment> =
    filter { it.type !in previewTypes || it.asUiPhoto() == null }.sortedBy { it.type.ordinal }

/**
 * Whether the last attachment is a row of text (a link, a file, a post, a media
 * placeholder), so the bubble has to leave room under it for the time.
 */
internal fun endsWithRowAttachment(attachments: List<VkAttachment>): Boolean {
    val rows = attachments.rowAttachments()
    val last = rows.lastOrNull() ?: return false
    // Photos and videos land among rows only when they have no picture
    return last.type in previewTypes || last.type !in overlayTimeTypes
}

/** Attachments that [Attachments] can draw; for the others it only names the type. */
private val drawableTypes = setOf(
    AttachmentType.PHOTO,
    AttachmentType.VIDEO,
    AttachmentType.AUDIO,
    AttachmentType.FILE,
    AttachmentType.LINK,
    AttachmentType.STICKER,
    AttachmentType.GIFT,
    AttachmentType.VIDEO_MESSAGE,
    AttachmentType.AUDIO_MESSAGE,
    AttachmentType.GEO,
    AttachmentType.WALL,
    AttachmentType.CHANNEL_MESSAGE
)

internal fun VkAttachment.isDrawable(): Boolean = type in drawableTypes

/** An icon and a title in place of a photo or video VK sent no picture for. */
@Composable
private fun MediaWithoutPreview(
    iconResId: Int,
    title: String,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(iconResId),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun Attachments(
    withText: Boolean,
    withReply: Boolean,
    modifier: Modifier = Modifier,
    attachments: ImmutableList<out VkAttachment>,
    /** Width of the text above, for previews to stretch to. */
    minPreviewWidth: Dp = 0.dp,
    onClick: (VkAttachment) -> Unit = {},
    onLongClick: (VkAttachment) -> Unit = {}
) {
    if (attachments.isEmpty()) return

    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongClick by rememberUpdatedState(onLongClick)

    Column(modifier = modifier) {
        val previewPairs = remember(attachments) {
            attachments.values
                .filter { it.type in previewTypes }
                .mapNotNull { attachment ->
                    val preview = attachment.asUiPhoto() ?: return@mapNotNull null
                    preview to attachment
                }
        }

        val nonPreviewAttachments = remember(attachments) { attachments.values.rowAttachments() }

        if (previewPairs.isNotEmpty()) {
            DynamicPreviewGrid(
                withText = withText,
                withReply = withReply,
                modifier = Modifier,
                minWidth = minPreviewWidth,
                previews = previewPairs
                    .map { it.first }
                    .toImmutableList(),
                onClick = { index ->
                    currentOnClick(previewPairs[index].second)
                },
                onLongClick = { index ->
                    currentOnLongClick(previewPairs[index].second)
                }
            )
        }

        nonPreviewAttachments.forEach { attachment ->
            when (attachment.type) {
                // A photo or video without a picture, such as a video VK made unavailable
                AttachmentType.PHOTO -> {
                    MediaWithoutPreview(
                        iconResId = R.drawable.ic_image_fill_round_24,
                        title = stringResource(R.string.message_attachments_photo_one)
                    )
                }

                AttachmentType.VIDEO -> {
                    MediaWithoutPreview(
                        iconResId = R.drawable.ic_video_fill_round_24,
                        title = (attachment as VkVideoDomain).title
                            .ifBlank { stringResource(R.string.message_attachments_video_one) },
                        onClick = { currentOnClick(attachment) }
                    )
                }

                AttachmentType.AUDIO -> {
                    Audio(
                        item = attachment as VkAudioDomain,
                        modifier = Modifier
                    )
                }

                AttachmentType.FILE -> {
                    File(
                        item = attachment as VkFileDomain,
                        modifier = Modifier,
                        onClick = { currentOnClick(attachment) },
                        onLongClick = { currentOnLongClick(attachment) }
                    )
                }

                AttachmentType.LINK -> {
                    Link(
                        item = attachment as VkLinkDomain,
                        modifier = Modifier,
                        onClick = { currentOnClick(attachment) },
                        onLongClick = { currentOnLongClick(attachment) }
                    )
                }

                AttachmentType.STICKER -> {
                    Sticker(
                        url = (attachment as VkStickerDomain).getUrl(
                            width = 256,
                            withBackground = false
                        )
                    )
                }

                AttachmentType.GIFT -> {
                    Gift(url = (attachment as VkGiftDomain).getDefaultThumbSizeOrLess())
                }

                AttachmentType.VIDEO_MESSAGE -> {
                    VideoMessage(item = attachment as VkVideoMessageDomain)
                }

                AttachmentType.AUDIO_MESSAGE -> {
                    fun downsampleWaveform(wave: List<Int>): List<Int> {
                        val result = mutableListOf<Int>()
                        for (i in wave.indices step 2) {
                            val first = wave[i]
                            val second = wave.getOrNull(i + 1) ?: first
                            result.add((first + second) / 2)
                        }
                        return result
                    }

                    fun amplifyWaveform(wave: List<Int>, originalMax: Int): List<Int> {
                        val newMax = wave.maxOrNull() ?: 1
                        val factor = if (newMax == 0) 1.0 else originalMax.toDouble() / newMax
                        return wave.map { (it * factor).toInt() }
                    }

                    val audioMessage = attachment as VkAudioMessageDomain
                    AudioMessage(
                        waveform = audioMessage.waveform
                            .let(::downsampleWaveform)
                            .let(::downsampleWaveform)
                            .let { amplifyWaveform(it, audioMessage.waveform.max()) }
                            .map(::WaveForm)
                            .toImmutableList(),
                        isPlaying = false,
                        onPlayClick = {}
                    )
                }

                AttachmentType.GEO -> {
                    Geo(
                        item = attachment as VkGeoDomain,
                        onClick = { currentOnClick(attachment) },
                        onLongClick = { currentOnLongClick(attachment) }
                    )
                }

                AttachmentType.WALL -> {
                    WallPost(
                        item = attachment as VkWallDomain,
                        onClick = currentOnClick,
                        onLongClick = currentOnLongClick
                    )
                }

                AttachmentType.CHANNEL_MESSAGE -> {
                    ChannelMessage(
                        item = attachment as VkChannelMessage,
                        onClick = currentOnClick,
                        onLongClick = currentOnLongClick
                    )
                }

                else -> {
                    Text(
                        text = buildAnnotatedString {
                            append("Unsupported attachment: [${attachment.type}]")
                            addStyle(SpanStyle(fontWeight = FontWeight.Medium), 0, length)
                            addStyle(SpanStyle(fontStyle = FontStyle.Italic), 0, length)
                            addStyle(
                                SpanStyle(textDecoration = TextDecoration.Underline),
                                0,
                                length
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                    )
                }
            }
        }
    }
}

fun VkAttachment.asUiPhoto(): UiPreview? {
    return when (this) {
        is VkPhotoDomain -> {
            val size = this.getDefault() ?: return null
            if (size.url.isBlank() || size.width <= 0 || size.height <= 0) return null

            UiPreview(
                id = this.id,
                url = size.url,
                width = size.width,
                height = size.height,
                isVideo = false
            )
        }

        is VkVideoDomain -> {
            val size = this.getDefault() ?: return null
            if (size.url.isBlank() || size.width <= 0 || size.height <= 0) return null

            UiPreview(
                id = this.id,
                url = size.url,
                width = size.width,
                height = size.height,
                isVideo = true
            )
        }

        is VkFileDomain -> {
            val video = this.preview?.video
            val photoSize = this.preview?.photo?.sizes?.firstOrNull()

            when {
                video != null && video.src.isNotBlank() && video.width > 0 && video.height > 0 -> {
                    UiPreview(
                        id = id,
                        url = video.src,
                        width = video.width,
                        height = video.height,
                        isVideo = true
                    )
                }

                photoSize != null && photoSize.src.isNotBlank() && photoSize.width > 0 && photoSize.height > 0 -> {
                    UiPreview(
                        id = id,
                        url = photoSize.src,
                        width = photoSize.width,
                        height = photoSize.height,
                        isVideo = false
                    )
                }

                else -> null
            }
        }

        else -> null
    }
}

@Immutable
data class UiPreview(
    val id: Long,
    val url: String,
    val width: Int,
    val height: Int,
    val isVideo: Boolean
)
