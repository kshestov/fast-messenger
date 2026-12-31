package dev.meloda.fast.messageshistory.presentation

import dev.meloda.fast.messageshistory.presentation.attachments.LinkPreviewsState
import dev.meloda.fast.messageshistory.presentation.attachments.LocalLinkPreviews
import dev.meloda.fast.messageshistory.presentation.attachments.LocalPolls
import dev.meloda.fast.messageshistory.presentation.attachments.PollsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import dev.meloda.fast.ui.R
import dev.meloda.fast.messageshistory.model.ActionMode
import dev.meloda.fast.messageshistory.voice.ProvideVoicePlayer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.meloda.fast.datastore.AppSettings
import dev.meloda.fast.messageshistory.MessagesHistoryViewModel
import dev.meloda.fast.messageshistory.MessagesHistoryViewModelImpl
import dev.meloda.fast.messageshistory.model.MessageNavigation
import dev.meloda.fast.model.BaseError
import dev.meloda.fast.common.ImmutableList.Companion.toImmutableList
import org.koin.androidx.compose.koinViewModel

@Composable
fun MessagesHistoryRoute(
    onError: (BaseError) -> Unit,
    onBack: () -> Unit,
    onNavigateToChatMaterials: (peerId: Long, cmId: Long) -> Unit,
    onNavigateToPhotoViewer: (images: List<String>, index: Int) -> Unit,
    onNavigateToContact: (peerId: Long) -> Unit,
    viewModel: MessagesHistoryViewModel = koinViewModel<MessagesHistoryViewModelImpl>()
) {
    val screenState by viewModel.screenState.collectAsStateWithLifecycle()
    val navigationEvent by viewModel.navigation.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val uiMessages by viewModel.uiMessages.collectAsStateWithLifecycle()
    val dialog by viewModel.dialog.collectAsStateWithLifecycle()
    val selectedMessages by viewModel.selectedMessages.collectAsStateWithLifecycle()
    val baseError by viewModel.baseError.collectAsStateWithLifecycle()
    val canPaginate by viewModel.canPaginate.collectAsStateWithLifecycle()
    val scrollIndex by viewModel.isNeedToScrollToIndex.collectAsStateWithLifecycle()
    val hasNewerMessages by viewModel.hasNewerMessages.collectAsStateWithLifecycle()
    val messageToFocus by viewModel.messageToFocus.collectAsStateWithLifecycle()
    val showKeyboard by viewModel.showKeyboard.collectAsStateWithLifecycle()
    val updatedPolls by viewModel.updatedPolls.collectAsStateWithLifecycle()
    val votingPolls by viewModel.votingPolls.collectAsStateWithLifecycle()
    val loadedLinkPreviews by viewModel.linkPreviews.collectAsStateWithLifecycle()
    val voiceRecording by viewModel.voiceRecording.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current

    // VK allows up to 10 attachments per message.
    val pickMediaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris -> viewModel.onMediaPicked(uris) }

    val pickFilesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> viewModel.onFilesPicked(uris) }

    val context = LocalContext.current
    val microphoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.onVoiceRecordingRequested()
        } else {
            Toast.makeText(context, R.string.voice_no_permission, Toast.LENGTH_LONG).show()
        }
    }

    var isVideoRecorderOpen by rememberSaveable { mutableStateOf(false) }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.all { it }) {
            isVideoRecorderOpen = true
        } else {
            Toast.makeText(context, R.string.video_message_no_permission, Toast.LENGTH_LONG).show()
        }
    }

    LifecycleResumeEffect(viewModel) {
        viewModel.onScreenVisibilityChanged(true)
        onPauseOrDispose { viewModel.onScreenVisibilityChanged(false) }
    }

    LaunchedEffect(navigationEvent) {
        val needToConsume = when (val navigation = navigationEvent) {
            null -> false

            is MessageNavigation.ChatMaterials -> {
                val (peerId, cmId) = navigation
                onNavigateToChatMaterials(peerId, cmId)
                true
            }
        }
        if (needToConsume) viewModel.onNavigationConsumed()
    }

    val polls = remember(updatedPolls, votingPolls, selectedMessages, screenState.editCmId, viewModel) {
        PollsState(
            updated = updatedPolls,
            voting = votingPolls,
            isVotingEnabled = selectedMessages.isEmpty() && screenState.editCmId == null,
            onVote = viewModel::onPollVoted,
            onRequest = viewModel::onPollRequested
        )
    }

    val linkPreviews = remember(loadedLinkPreviews, viewModel) {
        LinkPreviewsState(loadedLinkPreviews, viewModel::onLinkPreviewRequested)
    }

    CompositionLocalProvider(
        LocalPolls provides polls,
        LocalLinkPreviews provides linkPreviews
    ) {
        ProvideVoicePlayer(
            isRecording = voiceRecording?.isStopped == false || isVideoRecorderOpen
        ) {
            MessagesHistoryScreen(
                screenState = screenState,
                messages = messages.toImmutableList(),
                uiMessages = uiMessages.toImmutableList(),
                isSelectedAtLeastOne = selectedMessages.isNotEmpty(),
                scrollIndex = scrollIndex,
                selectedMessages = selectedMessages.toImmutableList(),
                baseError = baseError,
                canPaginate = canPaginate,
                hasNewerMessages = hasNewerMessages,
                messageToFocus = messageToFocus,
                showEmojiButton = AppSettings.General.showEmojiButton,
                showAttachmentButton = AppSettings.General.showAttachmentButton,
                showKeyboard = showKeyboard,
                onBack = onBack,
                onClose = viewModel::onCloseButtonClicked,
                onScrolledToIndex = viewModel::onScrolledToIndex,
                onSessionExpiredLogOutButtonClicked = { onError(BaseError.SessionExpired) },
                onTopBarClicked = viewModel::onTopBarClicked,
                onRefresh = viewModel::onRefresh,
                onPaginationConditionsMet = viewModel::onPaginationConditionsMet,
                onNewerPaginationConditionsMet = viewModel::onNewerPaginationConditionsMet,
                onMessageFocused = viewModel::onMessageFocused,
                onReturnToNewestClicked = viewModel::onReturnToNewestClicked,
                onMessageInputChanged = viewModel::onMessageInputChanged,
                onPickPhotosClicked = {
                    pickMediaLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
                onPickFilesClicked = { pickFilesLauncher.launch(arrayOf("*/*")) },
                onVideoMessageClicked = {
                    val isAllowed = videoMessagePermissions.all { permission ->
                        ContextCompat.checkSelfPermission(context, permission) ==
                                PackageManager.PERMISSION_GRANTED
                    }
                    if (isAllowed) isVideoRecorderOpen = true
                    else cameraLauncher.launch(videoMessagePermissions)
                },
                onPendingAttachmentClicked = viewModel::onPendingAttachmentClicked,
                onPendingAttachmentRemoved = viewModel::onPendingAttachmentRemoved,
                onActionButtonClicked = {
                    val isMicrophoneAllowed = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    val startsRecording = voiceRecording == null &&
                            screenState.actionMode == ActionMode.RECORD_AUDIO

                    if (startsRecording && !isMicrophoneAllowed) {
                        microphoneLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        viewModel.onActionButtonClicked()
                    }
                },
                voiceRecording = voiceRecording,
                onVoiceRecordingDeleted = viewModel::onVoiceRecordingDeleted,
                onEmojiButtonLongClicked = viewModel::onEmojiButtonLongClicked,
                onMessageClicked = viewModel::onMessageClicked,
                onMessageLongClicked = viewModel::onMessageLongClicked,
                onPhotoClicked = onNavigateToPhotoViewer,
                onFileClicked = viewModel::onFileClicked,
                onOpenContact = { peerId ->
                    // A second tap during the transition must not open the screen twice
                    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        if (peerId == screenState.convoId) viewModel.onTopBarClicked()
                        else onNavigateToContact(peerId)
                    }
                },
                onReactionClicked = viewModel::onReactionClicked,
                onPinnedMessageClicked = viewModel::onPinnedMessageClicked,
                onOriginalMessageClicked = viewModel::onOriginalMessageClicked,
                onUnpinMessageButtonClicked = viewModel::onUnpinMessageClicked,
                onEditSelectedMessageClicked = viewModel::onEditSelectedMessageClicked,
                onDeleteSelectedButtonClicked = viewModel::onDeleteSelectedMessagesClicked,
                onForwardSelectedClicked = viewModel::onForwardSelectedMessagesClicked,
                onForwardSelectedHereClicked = viewModel::onForwardSelectedMessagesHereClicked,
                onBoldRequested = viewModel::onBoldClicked,
                onItalicRequested = viewModel::onItalicClicked,
                onUnderlineRequested = viewModel::onUnderlineClicked,
                onLinkRequested = viewModel::onLinkClicked,
                onRegularRequested = viewModel::onRegularClicked,
                onReplyCloseClicked = viewModel::onReplyCloseClicked,
                onRequestReplyToMessage = viewModel::onRequestReplyToMessage,
                onKeyboardShown = viewModel::onKeyboardShown
            )

            if (isVideoRecorderOpen) {
                VideoMessageRecorderScreen(
                    onRecording = viewModel::onVideoMessageRecording,
                    onSend = { recording ->
                        isVideoRecorderOpen = false
                        viewModel.onVideoMessageRecorded(recording)
                    },
                    onClose = { isVideoRecorderOpen = false }
                )
            }
        }
    }

    HandleDialogs(
        screenState = screenState,
        dialog = dialog,
        messageReadPeersLoader = viewModel::loadMessageReadPeers,
        onConfirmed = viewModel::onDialogConfirmed,
        onDismissed = viewModel::onDialogDismissed,
        onItemPicked = viewModel::onDialogItemPicked
    )
}

private val videoMessagePermissions =
    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
