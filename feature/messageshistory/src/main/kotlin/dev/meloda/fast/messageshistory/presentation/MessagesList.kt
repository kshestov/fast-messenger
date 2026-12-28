package dev.meloda.fast.messageshistory.presentation

import dev.meloda.fast.ui.components.ExternalLinks
import dev.meloda.fast.ui.components.VideoPlayerDialog
import dev.meloda.fast.model.api.domain.VkAudioMessageDomain
import dev.meloda.fast.messageshistory.voice.LocalVoicePlayer
import dev.meloda.fast.model.api.domain.VkVideoDomain
import dev.meloda.fast.model.api.domain.VkStoryDomain
import dev.meloda.fast.model.api.domain.VkWallDomain
import dev.meloda.fast.model.api.domain.VkGeoDomain
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.HapticFeedbackConstantsCompat
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.meloda.fast.datastore.AppSettings
import dev.meloda.fast.messageshistory.model.MessagesHistoryScreenState
import dev.meloda.fast.model.api.domain.VkAttachment
import dev.meloda.fast.model.api.domain.VkFileDomain
import dev.meloda.fast.model.api.domain.VkLinkDomain
import dev.meloda.fast.model.api.domain.VkPhotoDomain
import dev.meloda.fast.ui.model.vk.MessageUiItem
import dev.meloda.fast.ui.theme.LocalThemeConfig
import dev.meloda.fast.common.ImmutableList
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessagesList(
    modifier: Modifier = Modifier,
    screenState: MessagesHistoryScreenState,
    hasPinnedMessage: Boolean,
    hazeState: HazeState,
    listState: LazyListState,
    uiMessages: ImmutableList<MessageUiItem>,
    isSelectedAtLeastOne: Boolean,
    isPaginating: Boolean,
    firstOfDayIds: Set<Long> = emptySet(),
    isReplying: Boolean,
    messageBarHeight: Dp,
    highlightedMessageId: Long? = null,
    onRequestScrollToCmId: (cmId: Long) -> Unit = {},
    onMessageClicked: (Long) -> Unit = {},
    onMessageLongClicked: (Long) -> Unit = {},
    onPhotoClicked: (images: List<String>, index: Int) -> Unit = { _, _ -> },
    onFileClicked: (VkFileDomain) -> Unit = {},
    onOpenContact: (peerId: Long) -> Unit = {},
    onRequestMessageReply: (cmId: Long) -> Unit = {},
    onReactionClicked: (cmId: Long, reactionId: Int) -> Unit = { _, _ -> }
) {
    val theme = LocalThemeConfig.current
    val view = LocalView.current

    val scope = rememberCoroutineScope()

    /** The tapped video and the ones next to it. */
    var videoToPlay by remember {
        mutableStateOf<Pair<VkVideoDomain, List<VkVideoDomain>>?>(null)
    }

    videoToPlay?.let { (video, videos) ->
        VideoPlayerDialog(
            video = video,
            videos = videos,
            onDismiss = { videoToPlay = null }
        )
    }

    val voicePlayer = LocalVoicePlayer.current

    val onAttachmentClick by rememberUpdatedState { message: MessageUiItem.Message, attachment: VkAttachment ->
        if (isSelectedAtLeastOne) {
            onMessageClicked(message.id)
        } else {
            when (attachment) {
                is VkPhotoDomain -> {
                    val photos = message.attachmentsAround(attachment)
                        .filterIsInstance<VkPhotoDomain>()
                        .mapNotNull { photo -> photo.getMaxSize()?.url }

                    onPhotoClicked(
                        photos,
                        photos.indexOfFirst { it == attachment.getMaxSize()?.url }
                    )

//                        val maxSize = attachment.getMaxSize()
//                        maxSize?.let {
//                            context.startActivity(
//                                Intent(Intent.ACTION_VIEW, maxSize.url.toUri())
//                            )
//                        }
                }

                is VkFileDomain -> onFileClicked(attachment)

                is VkAudioMessageDomain -> voicePlayer?.toggle(attachment)

                is VkVideoDomain -> {
                    if (attachment.videoUrl != null) {
                        videoToPlay = attachment to message.attachmentsAround(attachment)
                            .filterIsInstance<VkVideoDomain>()
                    } else {
                        // External videos (YouTube and so on) come without files: open them on VK
                        ExternalLinks.open(attachment.pageUrl)
                    }
                }

                is VkLinkDomain -> ExternalLinks.open(attachment.url)

                // Without a maps app for geo: links the map opens in a browser
                is VkGeoDomain -> ExternalLinks.open(attachment.uri, fallbackUrl = attachment.webUrl)

                is VkWallDomain -> ExternalLinks.open(attachment.url)

                is VkStoryDomain -> {
                    val photoUrl = attachment.photo?.getMaxSize()?.url
                    if (photoUrl != null) onPhotoClicked(listOf(photoUrl), 0)
                    else ExternalLinks.open(attachment.url)
                }
            }
        }
    }

    val onReactionClick by rememberUpdatedState { message: MessageUiItem.Message, reactionId: Int ->
        when {
            screenState.editCmId != null -> Unit
            isSelectedAtLeastOne -> onMessageClicked(message.id)
            else -> onReactionClicked(message.cmId, reactionId)
        }
    }

    val onAuthorClick by rememberUpdatedState { message: MessageUiItem.Message, peerId: Long ->
        when {
            screenState.editCmId != null -> Unit
            isSelectedAtLeastOne -> onMessageClicked(message.id)
            else -> onOpenContact(peerId)
        }
    }

    // A long press on an attachment selects its message, like a long press on the bubble.
    // Otherwise a message with nothing but a photo could never be selected or deleted.
    val onContentLongClick by rememberUpdatedState { message: MessageUiItem.Message ->
        if (screenState.editCmId == null) {
            if (AppSettings.General.enableHaptic) {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
            onMessageLongClicked(message.id)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (theme.enableBlur) {
                    Modifier.hazeSource(state = hazeState)
                } else Modifier
            ),
        state = listState,
        reverseLayout = true
    ) {
        item {
            AnimatedVisibility(isReplying) {
                Spacer(modifier = Modifier.height(48.dp))
            }

            Spacer(modifier = Modifier.height(messageBarHeight.plus(12.dp)))
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
            )
        }

        items(
            items = uiMessages.values,
            key = MessageUiItem::id,
            contentType = { item ->
                when (item) {
                    is MessageUiItem.ActionMessage -> "action_message"
                    is MessageUiItem.Message -> "message"
                }
            }
        ) { item ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (theme.enableAnimations) Modifier.animateItem(
                            fadeInSpec = null,
                            fadeOutSpec = null
                        ) else Modifier
                    )
            ) {
                if (item.id in firstOfDayIds) {
                    DateChip(
                        sentAtSeconds = item.sentAtSeconds,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(vertical = 6.dp)
                    )
                }

                when (item) {
                    is MessageUiItem.ActionMessage -> {
                        ActionMessageItem(
                            item = item,
                            onClick = {
                                if (item.actionCmId != null) {
                                    onRequestScrollToCmId(item.actionCmId!!)
                                }
                            },
                            onPeerClick = { peerId ->
                                if (screenState.editCmId == null && !isSelectedAtLeastOne) {
                                    onOpenContact(peerId)
                                }
                            }
                        )
                    }

                    is MessageUiItem.Message -> {
                        val backgroundColor by animateColorAsState(
                            targetValue = if (item.isSelected || item.id == highlightedMessageId) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            } else {
                                Color.Transparent
                            }
                        )

                        var animate by remember { mutableStateOf(false) }
                        var offsetX by remember { mutableFloatStateOf(0f) }
                        var offsetDistinct by remember { mutableFloatStateOf(0f) }
                        val offsetAnimatable = remember { Animatable(0f) }

                        LaunchedEffect(offsetX) {
                            if (!animate) {
                                offsetAnimatable.snapTo(offsetX)
                            }
                        }

                        LaunchedEffect(Unit) {
                            snapshotFlow { offsetX.minus(5f).coerceIn(-100f, 0f) }
                                .distinctUntilChanged()
                                .collect { offsetDistinct = it }
                        }

                        LaunchedEffect(offsetDistinct) {
                            if (offsetDistinct == -100f && AppSettings.General.enableHaptic) {
                                view.performHapticFeedback(HapticFeedbackConstantsCompat.CONTEXT_CLICK)
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .then(
                                    if (screenState.editCmId == null) {
                                        Modifier
                                            .combinedClickable(
                                                onLongClick = {
                                                    if (AppSettings.General.enableHaptic) {
                                                        view.performHapticFeedback(
                                                            HapticFeedbackConstants.LONG_PRESS
                                                        )
                                                    }
                                                    onMessageLongClicked(item.id)
                                                },
                                                onClick = { onMessageClicked(item.id) }
                                            )
                                            .pointerInput(item.cmId) {
                                                detectHorizontalDragGestures(
                                                    onDragCancel = {
                                                        if (offsetX == -100f) {
                                                            onRequestMessageReply(item.cmId)
                                                        }

                                                        scope.launch {
                                                            animate = true
                                                            offsetX = 0f
                                                            offsetAnimatable.animateTo(0f)
                                                            animate = false
                                                        }
                                                    },
                                                    onDragEnd = {
                                                        if (offsetX == -100f) {
                                                            onRequestMessageReply(item.cmId)
                                                        }

                                                        scope.launch {
                                                            animate = true
                                                            offsetX = 0f
                                                            offsetAnimatable.animateTo(0f)
                                                            animate = false
                                                        }
                                                    },
                                                    onHorizontalDrag = { change, dragAmount ->
                                                        change.consume()
                                                        offsetX =
                                                            (offsetX + dragAmount).coerceIn(-100f, 0f)
                                                    }
                                                )
                                            }
                                    } else Modifier
                                ),
                            color = backgroundColor
                        ) {
                            if (item.isOut) {
                                OutgoingMessageBubble(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    enableAnimations = theme.enableAnimations,
                                    message = item,
                                    onClick = { attachment ->
                                        onAttachmentClick(item, attachment)
                                    },
                                    onLongClick = { onContentLongClick(item) },
                                    onAuthorClick = { peerId -> onAuthorClick(item, peerId) },
                                    onForwardLongClick = { onContentLongClick(item) },
                                    onReplyClick = {
                                        if (item.replyCmId != null) {
                                            onRequestScrollToCmId(item.replyCmId!!)
                                        }
                                    },
                                    onReactionClick = { reactionId ->
                                        onReactionClick(item, reactionId)
                                    },
                                    offsetX = offsetAnimatable.value
                                )
                            } else {
                                IncomingMessageBubble(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    enableAnimations = theme.enableAnimations,
                                    message = item,
                                    onClick = { attachment ->
                                        onAttachmentClick(item, attachment)
                                    },
                                    onLongClick = { onContentLongClick(item) },
                                    onAuthorClick = { peerId -> onAuthorClick(item, peerId) },
                                    onForwardLongClick = { onContentLongClick(item) },
                                    onReplyClick = {
                                        if (item.replyCmId != null) {
                                            onRequestScrollToCmId(item.replyCmId!!)
                                        }
                                    },
                                    onReactionClick = { reactionId ->
                                        onReactionClick(item, reactionId)
                                    },
                                    offsetX = offsetAnimatable.value
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            AnimatedVisibility(isPaginating) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator()
                }
            }

            if (hasPinnedMessage) {
                Spacer(modifier = Modifier.height(56.dp))
            }

            Spacer(Modifier.height(8.dp))
            Spacer(
                modifier = Modifier
                    .height(64.dp)
                    .fillMaxWidth()
            )
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            )
        }
    }
}

/**
 * What the tapped [attachment] was sent with: the attachments of the message, of a forwarded
 * one or of a post inside them.
 */
private fun MessageUiItem.Message.attachmentsAround(attachment: VkAttachment): List<VkAttachment> =
    (listOf(attachments?.values.orEmpty()) +
            forwards?.values.orEmpty().flatMap { it.attachmentGroups() })
        .flatMap { it.withPostGroups() }
        .firstOrNull { attachment in it }
        ?: listOf(attachment)

/** These attachments and, separately, the ones of every wall post among them. */
private fun List<VkAttachment>.withPostGroups(): List<List<VkAttachment>> =
    listOf(this) + filterIsInstance<VkWallDomain>().flatMap { post ->
        generateSequence(post) { it.repost }.flatMap { it.attachments.withPostGroups() }
    }
