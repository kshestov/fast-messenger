package dev.meloda.fast.messageshistory.presentation

import dev.meloda.fast.model.api.domain.VkFileDomain
import androidx.activity.compose.BackHandler
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.HapticFeedbackConstantsCompat
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.meloda.fast.common.model.UiImage
import dev.meloda.fast.data.UserConfig
import dev.meloda.fast.datastore.AppSettings
import dev.meloda.fast.messageshistory.model.MessagesHistoryScreenState
import dev.meloda.fast.messageshistory.voice.VoiceRecordingState
import dev.meloda.fast.model.BaseError
import dev.meloda.fast.model.api.domain.VkMessage
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.components.Loader
import dev.meloda.fast.ui.components.VkErrorView
import dev.meloda.fast.ui.model.vk.MessageUiItem
import dev.meloda.fast.ui.theme.LocalThemeConfig
import dev.meloda.fast.common.ImmutableList
import dev.meloda.fast.common.emptyImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.snapshots.Snapshot

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalHazeMaterialsApi::class,
    ExperimentalLayoutApi::class,
)
@Composable
fun MessagesHistoryScreen(
    screenState: MessagesHistoryScreenState = MessagesHistoryScreenState.EMPTY,
    messages: ImmutableList<VkMessage> = emptyImmutableList(),
    uiMessages: ImmutableList<MessageUiItem> = emptyImmutableList(),
    isSelectedAtLeastOne: Boolean = false,
    scrollIndex: Int? = null,
    selectedMessages: ImmutableList<VkMessage> = emptyImmutableList(),
    baseError: BaseError? = null,
    canPaginate: Boolean = false,
    hasNewerMessages: Boolean = false,
    messageToFocus: Long? = null,
    showEmojiButton: Boolean = false,
    showAttachmentButton: Boolean = false,
    showKeyboard: Boolean,
    onBack: () -> Unit = {},
    onClose: () -> Unit = {},
    onScrolledToIndex: () -> Unit = {},
    onSessionExpiredLogOutButtonClicked: () -> Unit = {},
    onTopBarClicked: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onEditSelectedMessageClicked: () -> Unit = {},
    onPaginationConditionsMet: () -> Unit = {},
    onNewerPaginationConditionsMet: () -> Unit = {},
    onMessageFocused: () -> Unit = {},
    onReturnToNewestClicked: () -> Unit = {},
    onMessageInputChanged: (TextFieldValue) -> Unit = {},
    onPickPhotosClicked: () -> Unit = {},
    onPickFilesClicked: () -> Unit = {},
    onVideoMessageClicked: () -> Unit = {},
    onPendingAttachmentClicked: (key: Long) -> Unit = {},
    onPendingAttachmentRemoved: (key: Long) -> Unit = {},
    onActionButtonClicked: () -> Unit = {},
    voiceRecording: VoiceRecordingState? = null,
    onVoiceRecordingDeleted: () -> Unit = {},
    onEmojiButtonLongClicked: () -> Unit = {},
    onMessageClicked: (Long) -> Unit = {},
    onMessageLongClicked: (Long) -> Unit = {},
    onPhotoClicked: (images: List<String>, index: Int) -> Unit = { _, _ -> },
    onFileClicked: (VkFileDomain) -> Unit = {},
    onOpenContact: (peerId: Long) -> Unit = {},
    onReactionClicked: (cmId: Long, reactionId: Int) -> Unit = { _, _ -> },
    onPinnedMessageClicked: (Long) -> Unit = {},
    onOriginalMessageClicked: (cmId: Long) -> Unit = {},
    onUnpinMessageButtonClicked: () -> Unit = {},
    onDeleteSelectedButtonClicked: () -> Unit = {},
    onForwardSelectedClicked: () -> Unit = {},
    onForwardSelectedHereClicked: () -> Unit = {},
    onBoldRequested: () -> Unit = {},
    onItalicRequested: () -> Unit = {},
    onLinkRequested: () -> Unit = {},
    onUnderlineRequested: () -> Unit = {},
    onRegularRequested: () -> Unit = {},
    onReplyCloseClicked: () -> Unit = {},
    onRequestReplyToMessage: (cmId: Long) -> Unit = {},
    onKeyboardShown: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val theme = LocalThemeConfig.current
    val listState = rememberLazyListState()
    val hazeState = remember { HazeState(true) }

    val currentOnMessageClicked by rememberUpdatedState(onMessageClicked)

    LaunchedEffect(scrollIndex) {
        if (scrollIndex != null) {
            coroutineScope.launch {
                listState.animateScrollToItem(scrollIndex)
                onScrolledToIndex()
            }
        }
    }

    KeepPositionOnNewerMessages(uiMessages, hasNewerMessages, listState)

    var highlightedMessageId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(messageToFocus, uiMessages) {
        val messageId = messageToFocus ?: return@LaunchedEffect
        val index = uiMessages.values.indexOfFirst { it.id == messageId }
        if (index < 0) return@LaunchedEffect

        // Not in the effect itself: it restarts once the focus is reported
        coroutineScope.launch {
            // Item 0 is the spacer. The message goes to the middle, clear of the input bar.
            listState.scrollToItem(
                index = index + 1,
                scrollOffset = -listState.layoutInfo.viewportSize.height / 3
            )
            onMessageFocused()
            highlightedMessageId = messageId
            delay(MESSAGE_HIGHLIGHT_MILLIS)
            highlightedMessageId = null
        }
    }

    val newerPaginationConditionMet by remember(hasNewerMessages, messageToFocus, listState) {
        derivedStateOf {
            hasNewerMessages && messageToFocus == null && listState.firstVisibleItemIndex <= 6
        }
    }

    LaunchedEffect(newerPaginationConditionMet) {
        if (newerPaginationConditionMet) onNewerPaginationConditionsMet()
    }

    BackHandler(
        enabled = selectedMessages.isNotEmpty() || screenState.editCmId != null,
        onBack = onClose
    )

    val pinnedMessage = screenState.pinnedMessage

    val paginationConditionMet by remember(canPaginate, listState) {
        derivedStateOf {
            canPaginate &&
                    (listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
                        ?: -9) >= (listState.layoutInfo.totalItemsCount - 6)
        }
    }

    LaunchedEffect(paginationConditionMet) {
        if (paginationConditionMet && !screenState.isPaginating) {
            onPaginationConditionsMet()
        }
    }

    val topBarContainerColorAlpha by animateFloatAsState(
        targetValue = if (!theme.enableBlur || !listState.canScrollBackward) 1f else 0f,
        label = "toolbarColorAlpha",
        animationSpec = tween(
            durationMillis = 200,
            easing = FastOutLinearInEasing
        )
    )

    val topBarContainerColor by animateColorAsState(
        targetValue =
            if (theme.enableBlur || !listState.canScrollBackward) MaterialTheme.colorScheme.surface
            else MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp),
        label = "toolbarColorAlpha",
        animationSpec = tween(
            durationMillis = 200,
            easing = FastOutLinearInEasing
        )
    )

    // Height of the input bar measured from the bottom of the screen: the list
    // runs under it, so a message is out of sight once it sinks below its top.
    var inputBarCoverPx by remember { mutableIntStateOf(0) }

    val showScrollToBottom by remember(listState) {
        derivedStateOf {
            // Item 0 is the spacer under the input bar, item 1 the newest message.
            // With reverseLayout, item offsets count from the bottom of the list.
            val newest = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 1 }
            if (newest == null) listState.firstVisibleItemIndex >= 1
            else newest.offset + newest.size <= inputBarCoverPx
        }
    }

    // The newest message at the moment the list was scrolled away from the bottom.
    // Incoming messages newer than it are the ones the user has not seen yet.
    var unseenAnchorCmId by remember { mutableStateOf<Long?>(null) }
    val currentUiMessages by rememberUpdatedState(uiMessages)

    LaunchedEffect(showScrollToBottom, hasNewerMessages) {
        // Messages loaded after an old one are not new
        unseenAnchorCmId = if (showScrollToBottom && !hasNewerMessages) {
            currentUiMessages.values.maxOfOrNull(MessageUiItem::cmId)
        } else null
    }

    val unseenCount by remember(listState) {
        derivedStateOf {
            val anchor = unseenAnchorCmId ?: return@derivedStateOf 0
            // The lowest message that shows above the input bar; item 0 is the spacer.
            val lowestShown = listState.layoutInfo.visibleItemsInfo
                .filter { it.index >= 1 && it.offset + it.size > inputBarCoverPx }
                .minOfOrNull { it.index } ?: return@derivedStateOf 0
            currentUiMessages.values.take(lowestShown - 1).count { item ->
                item is MessageUiItem.Message && !item.isOut && item.cmId > anchor
            }
        }
    }

    var messageBarHeight by remember {
        mutableStateOf(0.dp)
    }

    val showReplyAction by remember(selectedMessages) {
        derivedStateOf { selectedMessages.size == 1 }
    }

    val isLoadingText = stringResource(R.string.title_loading)
    val editMessageText = stringResource(R.string.title_edit_message)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            val topBarTitle by remember(screenState, selectedMessages) {
                derivedStateOf {
                    when {
                        screenState.isLoading -> isLoadingText
                        screenState.editCmId != null -> editMessageText
                        selectedMessages.isNotEmpty() -> "(${selectedMessages.size})"
                        else -> screenState.title
                    }
                }
            }

            MessagesHistoryTopBarContainer(
                hazeState = hazeState,
                showReplyAction = showReplyAction,
                showEditAction = selectedMessages.size == 1,
                topBarContainerColor = topBarContainerColor,
                topBarContainerColorAlpha = topBarContainerColorAlpha,
                isClickable = !(screenState.isLoading && messages.isEmpty()),
                isMessagesSelecting = selectedMessages.isNotEmpty(),
                isPeerAccount = screenState.convoId == UserConfig.userId,
                avatarUrl = screenState.avatar.takeIf { it is UiImage.Url }?.extractUrl(),
                avatarResourceId = screenState.avatar.takeIf { it is UiImage.Resource }?.extractResId(),
                title = topBarTitle,
                subtitle = (screenState.interaction ?: screenState.status).takeIf {
                    !screenState.isLoading && selectedMessages.isEmpty() && screenState.editCmId == null
                },
                isMuted = screenState.convo.isMuted,
                isEditing = screenState.editCmId != null,
                showHorizontalProgressBar = screenState.isLoadingOriginal ||
                        screenState.isLoading && messages.isNotEmpty(),
                showPinnedContainer = !screenState.isLoading && pinnedMessage != null,
                pinnedMessage = pinnedMessage,
                pinnedTitle = screenState.pinnedTitle,
                pinnedSummary = screenState.pinnedSummary,
                showUnpinButton = screenState.convo.canChangePin,
                onTopBarClicked = onTopBarClicked,
                onBack = onBack,
                onClose = onClose,
                onDeleteSelectedButtonClicked = onDeleteSelectedButtonClicked,
                onForwardSelectedClicked = onForwardSelectedClicked,
                onForwardSelectedHereClicked = onForwardSelectedHereClicked,
                onEditSelectedMessageClicked = onEditSelectedMessageClicked,
                onRefresh = onRefresh,
                onPinnedMessageClicked = onPinnedMessageClicked,
                onUnpinMessageButtonClicked = onUnpinMessageButtonClicked
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = padding.calculateStartPadding(LayoutDirection.Ltr))
                .padding(end = padding.calculateEndPadding(LayoutDirection.Ltr))
                .padding(bottom = padding.calculateBottomPadding()),
        ) {
            ChatWallpaper(modifier = Modifier.matchParentSize())

            val firstOfDayIds = remember(uiMessages, screenState.isPaginationExhausted) {
                uiMessages.firstOfDayIds(isHistoryComplete = screenState.isPaginationExhausted)
            }

            MessagesList(
                modifier = Modifier.align(Alignment.BottomStart),
                screenState = screenState,
                hazeState = hazeState,
                listState = listState,
                hasPinnedMessage = pinnedMessage != null,
                uiMessages = uiMessages,
                isSelectedAtLeastOne = isSelectedAtLeastOne,
                isPaginating = screenState.isPaginating,
                firstOfDayIds = firstOfDayIds,
                isReplying = screenState.replyTitle != null,
                messageBarHeight = messageBarHeight,
                highlightedMessageId = highlightedMessageId,
                onRequestScrollToCmId = onOriginalMessageClicked,
                onMessageClicked = { id ->
                    if (selectedMessages.isNotEmpty()) {
                        if (AppSettings.General.enableHaptic) {
                            view.performHapticFeedback(HapticFeedbackConstantsCompat.CONTEXT_CLICK)
                        }
                    }
                    currentOnMessageClicked.invoke(id)
                },
                onMessageLongClicked = onMessageLongClicked,
                onPhotoClicked = onPhotoClicked,
                onFileClicked = onFileClicked,
                onOpenContact = onOpenContact,
                onRequestMessageReply = onRequestReplyToMessage,
                onReactionClicked = onReactionClicked
            )

            // The bar ends with a fading shadow, the date goes right under the controls
            val dateTop = (padding.calculateTopPadding() - 14.dp).coerceAtLeast(0.dp)
            FloatingDate(
                uiMessages = uiMessages,
                listState = listState,
                firstOfDayIds = firstOfDayIds,
                topCoverPx = with(LocalDensity.current) { dateTop.roundToPx() },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = dateTop)
            )

            AnimatedVisibility(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(end = 12.dp, bottom = messageBarHeight + 20.dp),
                visible = showScrollToBottom || hasNewerMessages,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut()
            ) {
                ScrollToBottomButton(
                    hazeState = hazeState,
                    unseenCount = unseenCount,
                    onClick = {
                        if (hasNewerMessages) onReturnToNewestClicked()
                        else coroutineScope.launch {
                            // A long animated scroll looks like a slideshow: jump close first.
                            if (listState.firstVisibleItemIndex > SCROLL_TO_BOTTOM_JUMP) {
                                listState.scrollToItem(SCROLL_TO_BOTTOM_JUMP)
                            }
                            listState.animateScrollToItem(0)
                        }
                    }
                )
            }

            InputBar(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .onSizeChanged { inputBarCoverPx = it.height }
                    .padding(bottom = 8.dp),
                message = screenState.message,
                onMessageInputChanged = onMessageInputChanged,
                onBoldRequested = onBoldRequested,
                onItalicRequested = onItalicRequested,
                onUnderlineRequested = onUnderlineRequested,
                onLinkRequested = onLinkRequested,
                onRegularRequested = onRegularRequested,
                hazeState = hazeState,
                showEmojiButton = showEmojiButton,
                showAttachmentButton = showAttachmentButton,
                actionMode = screenState.actionMode,
                replyTitle = screenState.replyTitle,
                replyText = screenState.replyText,
                showKeyboard = showKeyboard,
                onSetMessageBarHeight = { messageBarHeight = it },
                onEmojiButtonLongClicked = onEmojiButtonLongClicked,
                attachments = screenState.attachments,
                voiceRecording = voiceRecording,
                onPickPhotosClicked = onPickPhotosClicked,
                onPickFilesClicked = onPickFilesClicked,
                onVideoMessageClicked = onVideoMessageClicked,
                onPendingAttachmentClicked = onPendingAttachmentClicked,
                onPendingAttachmentRemoved = onPendingAttachmentRemoved,
                onActionButtonClicked = onActionButtonClicked,
                onVoiceRecordingDeleted = onVoiceRecordingDeleted,
                onReplyCloseClicked = onReplyCloseClicked,
                onKeyboardShown = onKeyboardShown
            )

            when {
                screenState.isLoading && messages.values.isEmpty() -> {
                    Loader(modifier = Modifier.align(Alignment.Center))
                }

                // Messages shown from the cache stay on screen when the network
                // fails; only a lost session or blocked account replaces them.
                baseError != null && (
                        messages.values.isEmpty() ||
                                baseError is BaseError.SessionExpired ||
                                baseError is BaseError.AccountBlocked
                        ) -> {
                    VkErrorView(baseError = baseError)
                }
            }
        }
    }
}

/**
 * LazyColumn follows the first visible item, but at the very bottom that is the spacer under
 * the input bar. Newer messages that load there would push the ones being read out of sight,
 * so the message that was the lowest stays at its place.
 */
@Composable
internal fun KeepPositionOnNewerMessages(
    uiMessages: ImmutableList<MessageUiItem>,
    hasNewerMessages: Boolean,
    listState: LazyListState
) {
    val previous = remember { PreviousMessages() }

    SideEffect {
        val lowestId = previous.lowestId
        val hadNewerMessages = previous.hasNewerMessages
        previous.lowestId = uiMessages.values.firstOrNull()?.id
        previous.hasNewerMessages = hasNewerMessages

        if (!hadNewerMessages || lowestId == null || lowestId == previous.lowestId) return@SideEffect
        val index = uiMessages.values.indexOfFirst { it.id == lowestId }
        if (index < 0) return@SideEffect

        Snapshot.withoutReadObservation {
            val spacer = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 0 }
            if (listState.firstVisibleItemIndex == 0 && spacer != null) {
                listState.requestScrollToItem(
                    index = index + 1,
                    scrollOffset = listState.firstVisibleItemScrollOffset - spacer.size
                )
            }
        }
    }
}

/** Not a state: it only remembers what the last composition had. */
private class PreviousMessages {
    var lowestId: Long? = null
    var hasNewerMessages = false
}

private const val SCROLL_TO_BOTTOM_JUMP = 10
private const val MESSAGE_HIGHLIGHT_MILLIS = 1500L
