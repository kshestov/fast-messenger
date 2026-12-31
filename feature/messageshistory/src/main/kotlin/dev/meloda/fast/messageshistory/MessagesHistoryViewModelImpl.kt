package dev.meloda.fast.messageshistory

import android.os.SystemClock
import dev.meloda.fast.domain.LinkPreviewUseCase
import dev.meloda.fast.domain.PollUseCase
import dev.meloda.fast.domain.util.extractInteractionText
import dev.meloda.fast.messageshistory.presentation.attachments.pollKey
import dev.meloda.fast.model.InteractionType
import dev.meloda.fast.model.api.domain.VkPollDomain
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmapOrNull
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.imageLoader
import coil.request.ImageRequest
import com.conena.nanokt.collections.indexOfFirstOrNull
import dev.meloda.fast.common.LongPollController
import dev.meloda.fast.common.VkConstants
import dev.meloda.fast.common.share.AttachmentKind
import dev.meloda.fast.common.share.ShareInbox
import dev.meloda.fast.common.extensions.getParcelableCompat
import dev.meloda.fast.common.extensions.listenValue
import dev.meloda.fast.common.extensions.orDots
import dev.meloda.fast.common.extensions.removeIfCompat
import dev.meloda.fast.common.extensions.setValue
import dev.meloda.fast.common.provider.ResourceProvider
import dev.meloda.fast.data.State
import dev.meloda.fast.data.UserConfig
import dev.meloda.fast.data.VkMemoryCache
import dev.meloda.fast.data.processState
import dev.meloda.fast.datastore.AppSettings
import dev.meloda.fast.datastore.ChatDrafts
import dev.meloda.fast.datastore.UserSettings
import dev.meloda.fast.domain.ConvoUseCase
import dev.meloda.fast.domain.DocumentOpener
import dev.meloda.fast.domain.ForwardInbox
import dev.meloda.fast.domain.GetMessageReadPeersUseCase
import dev.meloda.fast.domain.LoadConvosByIdUseCase
import dev.meloda.fast.domain.LongPollEventsHandler
import dev.meloda.fast.domain.MessagesUseCase
import dev.meloda.fast.domain.UploadAttachmentUseCase
import dev.meloda.fast.domain.util.asForwardRequest
import dev.meloda.fast.domain.util.asPresentation
import dev.meloda.fast.domain.util.extractAvatar
import dev.meloda.fast.domain.util.extractReplySummary
import dev.meloda.fast.domain.util.extractReplyTitle
import dev.meloda.fast.domain.util.extractTitle
import dev.meloda.fast.domain.util.toForward
import dev.meloda.fast.domain.util.withNewestPage
import dev.meloda.fast.domain.util.withSendResult
import dev.meloda.fast.messageshistory.model.ActionMode
import dev.meloda.fast.messageshistory.model.MessageDialog
import dev.meloda.fast.messageshistory.model.MessageNavigation
import dev.meloda.fast.messageshistory.model.MessageOption
import dev.meloda.fast.messageshistory.model.MessagesHistoryScreenState
import dev.meloda.fast.messageshistory.model.PendingAttachment
import dev.meloda.fast.messageshistory.presentation.asAttachment
import dev.meloda.fast.messageshistory.video.VideoRecording
import dev.meloda.fast.messageshistory.voice.OutgoingRecording
import dev.meloda.fast.messageshistory.voice.VoiceInput
import dev.meloda.fast.messageshistory.voice.VoiceRecorder
import dev.meloda.fast.messageshistory.voice.VoiceRecording
import dev.meloda.fast.model.api.domain.VkAudioMessageDomain
import dev.meloda.fast.messageshistory.navigation.MessagesHistory
import dev.meloda.fast.model.BaseError
import dev.meloda.fast.model.LongPollParsedEvent
import dev.meloda.fast.model.api.domain.FormatDataType
import dev.meloda.fast.model.api.domain.VkAttachment
import dev.meloda.fast.model.api.domain.VkFileDomain
import dev.meloda.fast.model.api.domain.afterTextChange
import dev.meloda.fast.model.api.domain.VkVideoMessageDomain
import dev.meloda.fast.model.api.domain.canBeEditedWithoutLoss
import dev.meloda.fast.model.api.domain.clippedTo
import dev.meloda.fast.model.api.domain.hasContentWithoutText
import dev.meloda.fast.model.api.domain.VkMessage
import dev.meloda.fast.model.api.domain.OnlineStatus
import dev.meloda.fast.model.api.domain.VkConvo
import dev.meloda.fast.model.api.PeerType
import dev.meloda.fast.domain.util.formatStatus
import dev.meloda.fast.model.api.domain.VkReactionAsset
import dev.meloda.fast.model.api.domain.withMyReaction
import dev.meloda.fast.model.api.domain.VkPhotoDomain
import dev.meloda.fast.network.VkErrorCode
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.model.vk.MessageUiItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.random.Random

class MessagesHistoryViewModelImpl(
    private val applicationContext: Context,
    private val messagesUseCase: MessagesUseCase,
    private val convoUseCase: ConvoUseCase,
    private val resourceProvider: ResourceProvider,
    private val userSettings: UserSettings,
    private val loadConvosByIdUseCase: LoadConvosByIdUseCase,
    private val getMessageReadPeersUseCase: GetMessageReadPeersUseCase,
    private val uploadAttachmentUseCase: UploadAttachmentUseCase,
    private val documentOpener: DocumentOpener,
    private val pollUseCase: PollUseCase,
    private val linkPreviewUseCase: LinkPreviewUseCase,
    voiceInput: VoiceInput,
    private val eventsHandler: LongPollEventsHandler,
    longPollController: LongPollController,
    savedStateHandle: SavedStateHandle
) : MessagesHistoryViewModel, ViewModel() {

    override val screenState = MutableStateFlow(MessagesHistoryScreenState.EMPTY)
    override val navigation = MutableStateFlow<MessageNavigation?>(null)
    override val dialog = MutableStateFlow<MessageDialog?>(null)
    override val selectedMessages = MutableStateFlow<List<VkMessage>>(emptyList())

    override val showKeyboard = MutableStateFlow(false)

    override val isNeedToScrollToIndex = MutableStateFlow<Int?>(null)

    override val baseError = MutableStateFlow<BaseError?>(null)
    override val imagesToPreload = MutableStateFlow<List<String>>(emptyList())

    override val currentOffset = MutableStateFlow(0)

    override val canPaginate = MutableStateFlow(false)

    override val messages = MutableStateFlow<List<VkMessage>>(emptyList())
    override val uiMessages = MutableStateFlow<List<MessageUiItem>>(emptyList())

    private var lastMessageText: String? = null

    /** Never reused: two messages with one id would break the list. */
    private var nextLocalId = -1L
    private var nextFailedId = FAILED_MESSAGE_ID

    private var replyToCmId: Long? = null

    private var editMessage: VkMessage? = null

    private var isScreenVisible = false
    private var lastMarkedReadId = 0L

    private val voiceRecorder = VoiceRecorder(
        input = voiceInput,
        directory = File(applicationContext.cacheDir, "uploads"),
        scope = viewModelScope
    )
    override val voiceRecording = voiceRecorder.state

    override val updatedPolls = MutableStateFlow<Map<String, VkPollDomain>>(emptyMap())
    override val votingPolls = MutableStateFlow<Set<String>>(emptySet())
    private val requestedPolls = mutableSetOf<String>()

    override val linkPreviews = linkPreviewUseCase.previews
    private val requestedLinks = mutableSetOf<String>()
    private val linksToLoad = linkedSetOf<String>()
    private var linksJob: Job? = null

    /** What was reported last with [reportActivity], and when. */
    private var lastActivity: Pair<String, Long>? = null

    /** Those who type in the chat now. */
    private var interactingIds: List<Long> = emptyList()
    private var interactionJob: Job? = null

    /** What a message that isn't sent yet needs besides itself, by its randomId. */
    private val outgoing = mutableMapOf<Long, Outgoing>()

    /** Video messages sent from here by their ids: how they are shown, and their files. */
    private val sentVideos = mutableMapOf<Long, Pair<VkVideoMessageDomain, VideoRecording>>()

    private val uploadJobs = mutableMapOf<Long, Job>()
    private var nextAttachmentKey = 0L

    /** Messages whose reaction is being sent: VK must get the changes one by one. */
    private val reactionRequests = mutableSetOf<Long>()

    private var formatData = VkMessage.FormatData("1", emptyList())

    /** Set once the network has answered, so a late cache read can't overwrite it. */
    private var historyLoadedFromNetwork = false

    override val hasNewerMessages = MutableStateFlow(false)
    override val messageToFocus = MutableStateFlow<Long?>(null)

    /**
     * The newest message loaded without a gap when the chat was opened at an old one.
     * Null when the list goes down to the newest message of the chat, as usual.
     */
    private var loadedUpToId: Long? = null
        set(value) {
            field = value
            hasNewerMessages.value = value != null
        }

    /** Loading of older or newer messages next to an old one. */
    private var olderJob: Job? = null
    private var newerJob: Job? = null
    private var originalJob: Job? = null
    private var pinHistory: PinHistory? = null

    init {
        val arguments = MessagesHistory.from(savedStateHandle).arguments

        screenState.setValue { old -> old.copy(convoId = arguments.convoId) }

        val messageId = arguments.messageId
        if (messageId == null) {
            showCachedHistory()
            loadConvo()
            loadMessagesHistory()
        } else {
            showCachedConvo()
            loadConvo()
            loadMessagesAround(messageId)
        }
        restoreDraft()
        takeSharedContent()
        attachForwards(ForwardInbox.take())
        loadReactionAssets()

        eventsHandler.onMessageNew(::handleNewMessage)
        eventsHandler.onMessageEdit(::handleEditedMessage)
        eventsHandler.onMessageIncomingRead(::handleReadIncomingEvent)
        eventsHandler.onMessageOutgoingRead(::handleReadOutgoingEvent)
        eventsHandler.onMessageDelete(::handleMessageDeleted)
        eventsHandler.onMessageRestore(::handleMessageRestored)
        eventsHandler.onMessageMarkAsImportant(::handleMessageMarkedAsImportant)
        eventsHandler.onMessageMarkAsSpam(::handleMessageMarkedAsSpam)
        eventsHandler.onMessageMarkAsNotSpam(::handleMessageMarkedAsNotSpam)
        eventsHandler.onMessageReactionsChange(::handleMessageReactionsChanged)
        eventsHandler.onUserOnlineChange(::handleUserOnlineChanged)
        eventsHandler.onChatMuteChange(::handleChatMuteChanged)
        eventsHandler.onInteraction(::handleInteraction)

        voiceRecording.listenValue(viewModelScope) { recording ->
            if (recording?.isStopped == false) reportActivity(ACTIVITY_VOICE)
        }

        // Messages that came while long poll was stopped never reach the handlers above
        longPollController.resyncRequests.listenValue(viewModelScope) {
            loadConvo()
            // Keeps the older messages: the user may be reading them. Near an old message
            // the newest ones are not in the list, they load when the user gets to them.
            if (loadedUpToId == null) loadMessagesHistory(offset = 0, keepOlder = true)
        }
    }

    override fun onNavigationConsumed() {
        navigation.setValue { null }
    }

    override fun onTopBarClicked() {
        // Without a delivered message the contact screen finds the last one itself
        val cmId = if (loadedUpToId != null) 0
        else messages.value.firstOrNull { it.cmId > 0 }?.cmId ?: 0

        navigation.setValue {
            MessageNavigation.ChatMaterials(
                peerId = screenState.value.convoId,
                cmId = cmId
            )
        }
    }

    override fun onDialogConfirmed(dialog: MessageDialog, bundle: Bundle) {
        if (dialog is MessageDialog.SharedImagesMode) {
            this.dialog.setValue { null }
            addSharedImages(dialog, asFile = bundle.getBoolean("asFile"))
            return
        }

        onDialogDismissed(dialog)

        when (dialog) {
            is MessageDialog.MessageOptions -> Unit

            is MessageDialog.MessageDelete -> {
                val deleteForEveryone = bundle.getBoolean("everyone")

                if (dialog.message.id <= 0) {
                    val newMessages = messages.value.toMutableList()
                    newMessages.remove(dialog.message)
                    forgetUnsent(listOf(dialog.message))
                    messages.setValue { newMessages }
                    syncUiMessages()
                    return
                }

                deleteMessage(
                    messageIds = listOf(dialog.message.id),
                    deleteForAll = deleteForEveryone
                )
            }

            is MessageDialog.MessagesDelete -> {
                val deleteForEveryone = bundle.getBoolean("everyone")

                val failedMessages = dialog.messages.filter { it.id <= 0 }
                val messageIdsToDelete =
                    dialog.messages
                        .filter { it.id > 0 }
                        .map(VkMessage::id)

                deleteMessage(
                    messageIds = messageIdsToDelete,
                    deleteForAll = deleteForEveryone,
                    onSuccess = {
                        val newMessages = messages.value.toMutableList()
                        newMessages.removeAll(failedMessages)
                        forgetUnsent(failedMessages)
                        messages.setValue { newMessages }
                        selectedMessages.setValue { emptyList() }
                        syncUiMessages()
                    }
                )
            }

            is MessageDialog.MessagePin -> {
                pinMessage(dialog.messageId)
            }

            is MessageDialog.MessageUnpin -> {
                unpinMessage(dialog.messageId)
            }

            is MessageDialog.MessageMarkImportance -> {
                markAsImportant(
                    messageIds = listOf(dialog.message.id),
                    important = dialog.isImportant
                )
            }

            is MessageDialog.MessageSpam -> {
                if (dialog.isSpam) {
                    deleteMessage(
                        messageIds = listOf(dialog.message.id),
                        spam = true
                    )
                } else {
                    // TODO: 29-Mar-25, Danil Nikolaev: report as not spam
                }
            }
        }
    }

    override fun onDialogDismissed(dialog: MessageDialog) {
        // Closing the shared pictures dialog without a choice drops the pictures.
        this.dialog.setValue { null }
    }

    override fun onDialogItemPicked(dialog: MessageDialog, bundle: Bundle) {
        when (dialog) {
            is MessageDialog.MessageOptions -> {
                if (bundle.containsKey("reactionId")) {
                    onReactionClicked(
                        cmId = dialog.message.cmId,
                        reactionId = bundle.getInt("reactionId")
                    )
                    return
                }

//                val messageId = bundle.getLong("messageId")
                val cmId = bundle.getLong("cmId")

                when (val option = bundle.getParcelableCompat("option", MessageOption::class)) {
                    null -> Unit

                    MessageOption.Retry -> {
                        retrySending(dialog.message)
                    }

                    MessageOption.Reply -> replyToMessage(cmId)

                    MessageOption.ForwardHere -> attachForwards(listOf(dialog.message))

                    MessageOption.Forward -> forwardToOtherChat(listOf(dialog.message))

                    MessageOption.Pin -> {
                        this.dialog.setValue {
                            MessageDialog.MessagePin(dialog.message.id)
                        }
                    }

                    MessageOption.Unpin -> {
                        this.dialog.setValue {
                            MessageDialog.MessageUnpin(dialog.message.id)
                        }
                    }

                    MessageOption.Read -> {
                        readMessage(dialog.message)
                    }

                    MessageOption.Copy -> {
                        copyMessage(dialog.message)
                    }

                    MessageOption.Select -> selectMessage(dialog.message)

                    MessageOption.MarkAsImportant,
                    MessageOption.UnmarkAsImportant -> {
                        this.dialog.setValue {
                            MessageDialog.MessageMarkImportance(
                                message = dialog.message,
                                isImportant = option is MessageOption.MarkAsImportant
                            )
                        }
                    }

                    MessageOption.MarkAsSpam,
                    MessageOption.UnmarkAsSpam -> {
                        this.dialog.setValue {
                            MessageDialog.MessageSpam(
                                message = dialog.message,
                                isSpam = option is MessageOption.MarkAsSpam
                            )
                        }
                    }

                    MessageOption.Edit -> {
                        editMessage(cmId)
                        syncUiMessages()
                    }

                    MessageOption.Delete -> {
                        this.dialog.setValue {
                            MessageDialog.MessageDelete(dialog.message)
                        }
                    }
                }
            }

            is MessageDialog.MessageDelete -> Unit
            is MessageDialog.MessageUnpin -> Unit
            is MessageDialog.MessageMarkImportance -> Unit
            is MessageDialog.MessageSpam -> Unit
            is MessageDialog.MessagePin -> Unit
            is MessageDialog.MessagesDelete -> Unit
            is MessageDialog.SharedImagesMode -> Unit
        }
    }

    override fun onScrolledToIndex() {
        isNeedToScrollToIndex.setValue { null }
    }

    override fun onCloseButtonClicked() {
        if (selectedMessages.value.isNotEmpty()) {
            selectedMessages.setValue { emptyList() }
        }

        if (screenState.value.editCmId != null) {
            stopEditMessage()
        }

        syncUiMessages()
    }

    override fun onRefresh() {
        loadMessagesHistory(offset = 0, scrollToNewest = loadedUpToId != null)
    }

    override fun onFileClicked(file: VkFileDomain) {
        viewModelScope.launch { documentOpener.open(file) }
    }

    override fun onScreenVisibilityChanged(isVisible: Boolean) {
        isScreenVisible = isVisible

        if (isVisible) {
            markLatestIncomingAsRead()
        } else {
            voiceRecorder.stop()
            saveDraft()
        }
    }

    /**
     * Marks everything up to the latest incoming message as read, like opening the chat
     * in the official app. Runs only while the chat is on screen, quietly: a failure
     * here must not replace the chat with an error.
     */
    private fun markLatestIncomingAsRead() {
        // The latest message is not loaded near an old one
        if (!isScreenVisible || loadedUpToId != null) return

        val latest = messages.value
            .filter { !it.isOut && it.id > 0 }
            .maxByOrNull { it.id }
            ?: return
        if (latest.id <= lastMarkedReadId || latest.id <= screenState.value.convo.inRead) return

        lastMarkedReadId = latest.id
        messagesUseCase.markAsRead(
            peerId = screenState.value.convoId,
            startMessageId = latest.id
        ).listenValue(viewModelScope) { state ->
            state.processState(
                error = { lastMarkedReadId = 0L },
                success = {
                    advanceReadState(inRead = latest.id, inReadCmId = latest.cmId)

                    // The chat list must not wait for long poll: it may be restarting now,
                    // for example when the app was just opened from a notification
                    eventsHandler.handleEvents(
                        listOf(
                            LongPollParsedEvent.IncomingMessageRead(
                                peerId = screenState.value.convoId,
                                cmId = latest.cmId,
                                unreadCount = 0
                            )
                        )
                    )
                }
            )
        }
    }

    /**
     * Read marks only move forward: an answer or an event that is late must not make
     * messages unread again.
     */
    private fun VkConvo.withReadState(
        inRead: Long = -1,
        inReadCmId: Long = -1,
        outRead: Long = -1,
        outReadCmId: Long = -1
    ): VkConvo = copy(
        inRead = maxOf(this.inRead, inRead),
        inReadCmId = maxOf(this.inReadCmId, inReadCmId),
        outRead = maxOf(this.outRead, outRead),
        outReadCmId = maxOf(this.outReadCmId, outReadCmId)
    )

    private fun advanceReadState(
        inRead: Long = -1,
        inReadCmId: Long = -1,
        outRead: Long = -1,
        outReadCmId: Long = -1
    ) {
        screenState.setValue { old ->
            old.copy(
                convo = old.convo.withReadState(inRead, inReadCmId, outRead, outReadCmId)
            )
        }
        syncUiMessages()
    }

    /** Photos and videos from the gallery: the type of each file decides how it goes. */
    override fun onMediaPicked(uris: List<Uri>) = addPendingAttachments(uris)

    override fun onFilesPicked(uris: List<Uri>) =
        addPendingAttachments(uris, kind = AttachmentKind.DOCUMENT)

    override fun onPendingAttachmentClicked(key: Long) {
        val attachment = screenState.value.attachments.firstOrNull { it.key == key } ?: return
        if (!attachment.isFailed) return

        updatePendingAttachment(key) { it.copy(isFailed = false) }
        startUpload(attachment.copy(isFailed = false))
    }

    override fun onPendingAttachmentRemoved(key: Long) {
        uploadJobs.remove(key)?.cancel()
        screenState.setValue { old ->
            val attachments = old.attachments.filterNot { it.key == key }
            old.copy(
                attachments = attachments,
                actionMode = idleActionMode(old.copy(attachments = attachments))
            )
        }
    }

    private fun restoreDraft() {
        val text = ChatDrafts.get(UserConfig.userId, screenState.value.convoId)
        if (text.isNotEmpty()) {
            onMessageInputChanged(TextFieldValue(text, selection = TextRange(text.length)))
        }
    }

    private fun saveDraft() {
        val state = screenState.value
        // An edit takes the place of the unsent text, which comes back after it
        val text = if (state.editCmId != null) lastMessageText.orEmpty() else state.message.text
        ChatDrafts.save(UserConfig.userId, state.convoId, text)
    }

    /** Puts files and text shared from another app into this chat's input. */
    private fun takeSharedContent() {
        val shared = ShareInbox.take() ?: return

        shared.text?.let { text ->
            val draft = screenState.value.message.text
            val newText = if (draft.isBlank()) text else "$draft\n$text"
            onMessageInputChanged(TextFieldValue(newText, selection = TextRange(newText.length)))
        }

        val uris = shared.files.map { Uri.parse(it.uri) }
        val resolver = applicationContext.contentResolver
        val (images, others) = uris.partition { uri ->
            AttachmentKind.of(resolver.getType(uri)) == AttachmentKind.PHOTO
        }

        addPendingAttachments(others)

        // Like Telegram: shared pictures may go compressed or as original files.
        if (images.isNotEmpty()) {
            dialog.setValue { MessageDialog.SharedImagesMode(images.map(Uri::toString)) }
        }
    }

    private fun addSharedImages(dialog: MessageDialog.SharedImagesMode, asFile: Boolean) {
        addPendingAttachments(
            uris = dialog.uris.map(Uri::parse),
            kind = if (asFile) AttachmentKind.DOCUMENT else null
        )
    }

    /** [kind] forces the type; without it the MIME type of each file decides. */
    private fun addPendingAttachments(uris: List<Uri>, kind: AttachmentKind? = null) {
        if (uris.isEmpty()) return

        val freeSlots = (MAX_ATTACHMENTS - screenState.value.attachments.size).coerceAtLeast(0)
        if (uris.size > freeSlots) {
            Toast.makeText(
                applicationContext,
                resourceProvider.resources.getString(
                    R.string.message_attachments_limit, MAX_ATTACHMENTS
                ),
                Toast.LENGTH_SHORT
            ).show()
        }
        if (freeSlots == 0) return

        val resolver = applicationContext.contentResolver
        val added = uris.take(freeSlots).map { uri ->
            val mimeType = resolver.getType(uri)
            PendingAttachment(
                key = nextAttachmentKey++,
                uri = uri.toString(),
                name = queryDisplayName(uri) ?: uri.lastPathSegment ?: "file",
                mimeType = mimeType,
                kind = kind ?: AttachmentKind.of(mimeType),
                uploaded = null,
                isFailed = false
            )
        }

        screenState.setValue { old ->
            old.copy(
                attachments = old.attachments + added,
                actionMode = if (old.editCmId == null) ActionMode.SEND else old.actionMode
            )
        }

        added.forEach(::startUpload)
    }

    private fun startUpload(attachment: PendingAttachment) {
        uploadJobs[attachment.key]?.cancel()
        uploadJobs[attachment.key] = viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching { copyToCache(attachment) }.getOrNull()
            }

            if (file == null) {
                updatePendingAttachment(attachment.key) { it.copy(isFailed = true) }
                return@launch
            }

            val state = try {
                val peerId = screenState.value.convoId
                when (attachment.kind) {
                    AttachmentKind.PHOTO -> uploadAttachmentUseCase.uploadPhoto(
                        peerId = peerId,
                        file = file,
                        fileName = attachment.name,
                        mimeType = attachment.mimeType
                    )

                    AttachmentKind.VIDEO -> uploadAttachmentUseCase.uploadVideo(
                        file = file,
                        fileName = attachment.name,
                        mimeType = attachment.mimeType
                    )

                    AttachmentKind.DOCUMENT -> uploadAttachmentUseCase.uploadDocument(
                        peerId = peerId,
                        file = file,
                        fileName = attachment.name,
                        mimeType = attachment.mimeType
                    )
                }
            } finally {
                withContext(NonCancellable + Dispatchers.IO) { file.delete() }
            }

            state.processState(
                error = {
                    updatePendingAttachment(attachment.key) { it.copy(isFailed = true) }
                },
                success = { uploaded ->
                    updatePendingAttachment(attachment.key) { it.copy(uploaded = uploaded) }
                }
            )
            uploadJobs.remove(attachment.key)
        }
    }

    private fun updatePendingAttachment(
        key: Long,
        transform: (PendingAttachment) -> PendingAttachment
    ) {
        screenState.setValue { old ->
            old.copy(
                attachments = old.attachments.map { if (it.key == key) transform(it) else it }
            )
        }
    }

    private fun queryDisplayName(uri: Uri): String? =
        runCatching {
            applicationContext.contentResolver.query(
                uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() }

    /** Uploads need a real file with a known length, so the picked content is copied first. */
    private fun copyToCache(attachment: PendingAttachment): File {
        val directory = File(applicationContext.cacheDir, "uploads").apply { mkdirs() }
        val file = File(directory, "${attachment.key}_${System.nanoTime()}")

        applicationContext.contentResolver.openInputStream(Uri.parse(attachment.uri)).use { input ->
            requireNotNull(input) { "Cannot open ${attachment.uri}" }
            FileOutputStream(file).use { output -> input.copyTo(output) }
        }
        return file
    }

    /** Action button mode when nothing is being edited: send if there is something to send. */
    private fun idleActionMode(state: MessagesHistoryScreenState): ActionMode = when {
        state.editCmId != null -> state.actionMode
        state.message.text.isNotBlank() || state.attachments.isNotEmpty() ||
                state.forwards.isNotEmpty() -> ActionMode.SEND
        else -> ActionMode.RECORD_AUDIO
    }

    override fun onMessageInputChanged(newText: TextFieldValue) {
        val isTyping = newText.text.isNotBlank() && newText.text != screenState.value.message.text
        // A draft and a text shared from another app are put here before the chat is shown
        if (isTyping && isScreenVisible && screenState.value.editCmId == null) {
            reportActivity(ACTIVITY_TYPING)
        }

        formatData = formatData.afterTextChange(
            old = screenState.value.message.text,
            new = newText.text,
            cursor = newText.selection.end
        )

        screenState.setValue { old ->
            old.copy(
                message = newText,
                actionMode =
                    when {
                        screenState.value.editCmId != null -> {
                            // A photo or a forward stays without a text: only an empty message is deleted
                            if (newText.text.isBlank() &&
                                editMessage?.hasContentWithoutText() != true
                            ) {
                                ActionMode.DELETE
                            } else {
                                ActionMode.EDIT
                            }
                        }

                        newText.text.isBlank() && old.attachments.isEmpty() &&
                                old.forwards.isEmpty() ->
                            ActionMode.RECORD_AUDIO
                        else -> ActionMode.SEND
                    }
            )
        }
        updateStyles()
    }

    override fun onEmojiButtonLongClicked() {
        AppSettings.Features.fastText.takeIf { it.isNotBlank() }?.let { text ->
            val newText = "${screenState.value.message.text}$text"
            onMessageInputChanged(
                TextFieldValue(text = newText, selection = TextRange(newText.length))
            )
        }
    }

    override fun onVoiceRecordingRequested() {
        if (screenState.value.actionMode != ActionMode.RECORD_AUDIO) return
        if (!voiceRecorder.start()) showToast(R.string.voice_record_failed)
    }

    override fun onVoiceRecordingDeleted() = voiceRecorder.cancel()

    private fun sendVoiceMessage() {
        val recording = voiceRecorder.finish()
        if (recording == null) showToast(R.string.voice_too_short) else sendMessage(recording)
    }

    override fun onVideoMessageRecording() = reportActivity(ACTIVITY_VIDEO_MESSAGE)

    override fun onVideoMessageRecorded(recording: VideoRecording) = sendMessage(recording)

    private fun showToast(textResId: Int) {
        Toast.makeText(applicationContext, textResId, Toast.LENGTH_SHORT).show()
    }

    override fun onCleared() {
        voiceRecorder.cancel()
        sentVideos.values.forEach { (_, recording) -> recording.delete() }
    }

    override fun onActionButtonClicked() {
        if (voiceRecording.value != null) {
            sendVoiceMessage()
            return
        }

        when (screenState.value.actionMode) {
            ActionMode.DELETE -> confirmDeleteCurrentEditMessage()

            ActionMode.EDIT -> editCurrentEditMessage()

            ActionMode.RECORD_AUDIO -> onVoiceRecordingRequested()

            ActionMode.SEND -> sendMessage()
        }
    }

    override fun onPaginationConditionsMet() {
        if (loadedUpToId != null) {
            loadOlderMessages()
            return
        }

        currentOffset.update { messages.value.count { it.id > 0 } }
        loadMessagesHistory()
    }

    override fun onMessageClicked(messageId: Long) {
        val currentMessage = messages.value.firstOrNull { it.id == messageId } ?: return

        if (selectedMessages.value.isNotEmpty()) {
            val isSelected = selectedMessages.value.contains(currentMessage)

            selectedMessages.setValue { old ->
                old.toMutableList().also {
                    if (isSelected) {
                        it.remove(currentMessage)
                    } else {
                        it.add(currentMessage)
                    }
                }
            }
            syncUiMessages()
        }
    }

    /** Long press opens the message menu; while selecting it acts like a tap. */
    override fun onMessageLongClicked(messageId: Long) {
        val currentMessage = messages.value.firstOrNull { it.id == messageId } ?: return

        if (selectedMessages.value.isNotEmpty()) {
            onMessageClicked(messageId)
            return
        }

        dialog.setValue {
            MessageDialog.MessageOptions(currentMessage)
        }
    }

    private fun selectMessage(message: VkMessage) {
        if (selectedMessages.value.contains(message)) return

        selectedMessages.setValue { old -> old + message }
        syncUiMessages()
    }

    /** The first tap goes to the pinned message, the next ones to those pinned before it. */
    override fun onPinnedMessageClicked(messageId: Long) {
        val pinnedCmId = screenState.value.pinnedMessage?.cmId ?: return

        goToOriginal {
            if (pinHistory?.cmIds?.first() != pinnedCmId) pinHistory = PinHistory(pinnedCmId)
            val history = pinHistory ?: return@goToOriginal null

            if (history.position == history.cmIds.lastIndex) findEarlierPins(history)
            // After the oldest one it starts again
            history.position = (history.position + 1) % history.cmIds.size
            history.cmIds[history.position]
        }
    }

    override fun onOriginalMessageClicked(cmId: Long) = goToOriginal { cmId }

    private fun goToOriginal(findCmId: suspend () -> Long?) {
        if (originalJob?.isActive == true) return

        originalJob = viewModelScope.launch {
            try {
                screenState.setValue { old -> old.copy(isLoadingOriginal = true) }
                val cmId = findCmId() ?: return@launch

                val loaded = messages.value.firstOrNull { it.cmId == cmId }
                if (loaded != null) {
                    messageToFocus.value = loaded.id
                    return@launch
                }

                val id = findMessageId(cmId)
                if (id != null) loadMessagesAround(id, isChatOpen = true).join()
                else showToast(R.string.message_original_unavailable)
            } finally {
                screenState.setValue { old -> old.copy(isLoadingOriginal = false) }
            }
        }
    }

    /** A reply knows only the number of the message in the chat, the history needs its id. */
    private suspend fun findMessageId(cmId: Long): Long? {
        val result = messagesUseCase.getById(
            peerCmIds = null,
            peerId = screenState.value.convoId,
            messageIds = null,
            cmIds = listOf(cmId),
            extended = null,
            fields = null
        ).first { !it.isLoading() }

        return (result as? State.Success)?.data
            ?.firstOrNull { it.cmId == cmId && !it.isDeleted }
            ?.id
            ?.takeIf { it > 0 }
    }

    /**
     * VK gives only the message that is pinned now. The earlier ones are found by the notes
     * that somebody pinned a message, which stay in the history.
     */
    private suspend fun findEarlierPins(history: PinHistory) {
        var pagesLeft = PIN_SEARCH_PAGES
        while (!history.isComplete && pagesLeft-- > 0) {
            val fromId = history.searchedDownToId
                ?: maxOf(
                    screenState.value.convo.lastMessageId ?: 0,
                    messages.value.maxOfOrNull(VkMessage::id) ?: 0
                )
            if (fromId <= 0) return

            val result = messagesUseCase.getMessagesHistory(
                convoId = screenState.value.convoId,
                count = PIN_SEARCH_PAGE_SIZE,
                offset = 0,
                startMessageId = fromId
            ).first { !it.isLoading() }
            // The next tap will try again from the same place
            val page = (result as? State.Success)?.data?.messages ?: return

            val oldestId = page.minOfOrNull(VkMessage::id)
            history.isComplete = page.size < PIN_SEARCH_PAGE_SIZE || oldestId == fromId
            history.searchedDownToId = oldestId ?: fromId

            val found = page
                .filter { it.action == VkMessage.Action.CHAT_PIN_MESSAGE }
                .sortedByDescending(VkMessage::id)
                .mapNotNull(VkMessage::actionCmId)
                .distinct()
                .filterNot { it in history.cmIds }
            history.cmIds += found
            if (found.isNotEmpty()) return
        }
    }

    /** Messages that were pinned in the chat, from the one pinned now to the earlier ones. */
    private class PinHistory(pinnedCmId: Long) {
        val cmIds = mutableListOf(pinnedCmId)

        /** The one shown last, -1 before the first tap. */
        var position = -1
        var searchedDownToId: Long? = null
        var isComplete = false
    }

    override fun onPollRequested(poll: VkPollDomain) {
        if (poll.pollKey in updatedPolls.value || !requestedPolls.add(poll.pollKey)) return

        viewModelScope.launch {
            when (val result = pollUseCase.load(poll)) {
                is State.Success -> updatedPolls.update { it + (poll.pollKey to result.data) }
                // It will be asked for again when it is on the screen next time
                State.Error.ConnectionError -> requestedPolls -= poll.pollKey
                // Closed for the user: the link stays
                else -> Unit
            }
        }
    }

    /** Links on the screen are asked for together, not one by one. */
    override fun onLinkPreviewRequested(url: String) {
        if (url in linkPreviews.value || !requestedLinks.add(url)) return
        linksToLoad += url
        if (linksJob?.isActive == true) return

        linksJob = viewModelScope.launch {
            while (linksToLoad.isNotEmpty()) {
                delay(LINKS_DELAY_MS)
                val urls = linksToLoad.take(LINKS_AT_ONCE)
                linksToLoad -= urls.toSet()
                // They will be asked for again when they are on the screen next time
                if (!linkPreviewUseCase.load(urls)) requestedLinks -= urls.toSet()
            }
        }
    }

    override fun onPollVoted(poll: VkPollDomain, answerIds: Set<Long>) {
        if (poll.pollKey in votingPolls.value) return
        votingPolls.update { it + poll.pollKey }

        viewModelScope.launch {
            val result = pollUseCase.vote(poll, answerIds)
            if (result !is State.Success) {
                val reason = (result as? State.Error.ApiError)?.errorMessage
                val text = resourceProvider.resources.getString(R.string.poll_vote_failed)
                Toast.makeText(
                    applicationContext,
                    if (reason.isNullOrBlank()) text else "$text: $reason",
                    Toast.LENGTH_LONG
                ).show()
            }

            // After a failure the vote may be only half changed
            val newPoll = result as? State.Success ?: pollUseCase.load(poll) as? State.Success
            newPoll?.let { state -> updatedPolls.update { it + (poll.pollKey to state.data) } }
            votingPolls.update { it - poll.pollKey }
        }
    }

    override fun onUnpinMessageClicked() {
        val pinnedMessageId = screenState.value.pinnedMessage?.id ?: return
        dialog.setValue {
            MessageDialog.MessageUnpin(pinnedMessageId)
        }
    }

    override fun onEditSelectedMessageClicked() {
        val cmId = selectedMessages.value.firstOrNull()?.cmId ?: return

        selectedMessages.setValue { emptyList() }

        editMessage(cmId)

        syncUiMessages()
    }

    override fun onDeleteSelectedMessagesClicked() {
        dialog.setValue {
            MessageDialog.MessagesDelete(selectedMessages.value)
        }
    }

    override fun onForwardSelectedMessagesClicked() {
        forwardToOtherChat(takeSelectedMessages())
    }

    override fun onForwardSelectedMessagesHereClicked() {
        attachForwards(takeSelectedMessages())
    }

    private fun takeSelectedMessages(): List<VkMessage> {
        val selected = selectedMessages.value
        selectedMessages.setValue { emptyList() }
        syncUiMessages()
        return selected
    }

    /** The app goes back to the chat list and waits there for the user to pick a chat. */
    private fun forwardToOtherChat(messages: List<VkMessage>) {
        ForwardInbox.offer(messages.toForward())
    }

    /** VK takes either a reply or forwarded messages, so these replace a reply. */
    private fun attachForwards(messages: List<VkMessage>) {
        val forwards = messages.toForward()
        if (forwards.isEmpty()) return

        replyToCmId = null
        screenState.setValue { old ->
            old.copy(forwards = forwards)
                .withForwardsPreview()
                .let { it.copy(actionMode = idleActionMode(it)) }
        }
    }

    /** Shows the forwarded messages over the input, where a reply is shown. */
    private fun MessagesHistoryScreenState.withForwardsPreview(): MessagesHistoryScreenState {
        val resources = resourceProvider.resources
        val single = forwards.singleOrNull()

        return when {
            forwards.isEmpty() -> copy(replyTitle = null, replyText = null)

            single != null -> copy(
                replyTitle = resources.getString(R.string.forward_preview_one),
                replyText = buildAnnotatedString {
                    append(single.extractTitle())
                    single.extractReplySummary(resources)?.takeIf { it.isNotEmpty() }?.let {
                        append(": ")
                        append(it)
                    }
                }
            )

            else -> copy(
                replyTitle = resources.getString(R.string.forward_preview_many, forwards.size),
                replyText = AnnotatedString(
                    forwards.map(VkMessage::extractTitle).distinct().joinToString()
                )
            )
        }
    }

    private fun replyToMessage(cmId: Long) {
        val messageToReply = messages.value.find { it.cmId == cmId } ?: return

        showKeyboard.setValue { true }
        replyToCmId = cmId
        screenState.setValue { old ->
            old.copy(
                forwards = emptyList(),
                replyTitle = messageToReply.extractTitle(),
                replyText = messageToReply.extractReplySummary(resourceProvider.resources)
            ).let { it.copy(actionMode = idleActionMode(it)) }
        }
    }

    private fun editMessage(cmId: Long) {
        val messageToEdit = messages.value.firstOrNull { it.cmId == cmId } ?: return
        if (!messageToEdit.canBeEditedWithoutLoss()) {
            Toast.makeText(
                applicationContext,
                R.string.message_edit_unsupported_attachment,
                Toast.LENGTH_LONG
            ).show()
            return
        }

        this.screenState.setValue { old ->
            old.copy(editCmId = cmId)
        }

        editMessage = messageToEdit

        lastMessageText = screenState.value.message.text
        // Keep the message's bold/italic/links while it is edited.
        formatData = messageToEdit.formatData ?: VkMessage.FormatData("1", emptyList())

        var newState = screenState.value.copy(
            message = TextFieldValue(
                text = messageToEdit.text.orEmpty(),
                selection = TextRange(messageToEdit.text.orEmpty().length)
            ),
            actionMode = ActionMode.EDIT
        )
        // They wait for the end of the edit, see withForwardsPreview
        if (newState.forwards.isNotEmpty()) {
            newState = newState.copy(replyTitle = null, replyText = null)
        }

        messageToEdit.replyMessage?.let { reply ->
            replyToCmId = reply.cmId
            newState = newState.copy(
                replyTitle = reply.extractReplyTitle(),
                replyText = reply.extractReplySummary(resourceProvider.resources)
            )
        }

        showKeyboard.setValue { true }
        screenState.setValue { newState }
    }

    private fun stopEditMessage() {
        val lastText = lastMessageText.orEmpty().trim()
        editMessage = null
        replyToCmId = null
        formatData = VkMessage.FormatData("1", emptyList())

        screenState.setValue { old ->
            old.copy(
                editCmId = null,
                message = TextFieldValue(
                    text = lastText,
                    selection = TextRange(lastText.length)
                ),
            )
                // TODO: 13/03/2026, Danil Nikolaev: use last reply
                .withForwardsPreview()
                .let { it.copy(actionMode = idleActionMode(it)) }
        }
    }


    private fun updateStyles() {
        val annotations =
            mutableListOf<AnnotatedString.Range<out AnnotatedString.Annotation>>()

        formatData.items.forEachIndexed { index, item ->
            val spanStyle = when (item.type) {
                FormatDataType.BOLD -> {
                    SpanStyle(fontWeight = FontWeight.SemiBold)
                }

                FormatDataType.ITALIC -> {
                    SpanStyle(fontStyle = FontStyle.Italic)
                }

                FormatDataType.UNDERLINE -> {
                    SpanStyle(textDecoration = TextDecoration.Underline)
                }

                FormatDataType.URL -> null
            }

            spanStyle?.let {
                annotations += AnnotatedString.Range(
                    item = spanStyle,
                    start = item.offset,
                    end = item.offset + item.length
                )
            }
        }

        val newText = AnnotatedString(
            text = screenState.value.message.text,
            annotations = annotations
        )

        screenState.setValue { old ->
            old.copy(message = old.message.copy(annotatedString = newText))
        }
    }

    override fun onBoldClicked() {
        val selectionRange = screenState.value.message.selection
        val newItems = formatData.items.toMutableList()
        val wasRemoved = newItems.removeIfCompat {
            it.type == FormatDataType.BOLD &&
                    it.offset == selectionRange.start &&
                    it.offset + it.length == selectionRange.end
        }

        if (!wasRemoved) {
            newItems += VkMessage.FormatData.Item(
                offset = selectionRange.start,
                length = selectionRange.end - selectionRange.start,
                type = FormatDataType.BOLD,
                url = null
            )
        }

        formatData = formatData.copy(items = newItems)
        updateStyles()
    }

    override fun onItalicClicked() {
        val selectionRange = screenState.value.message.selection
        val newItems = formatData.items.toMutableList()
        val wasRemoved = newItems.removeIfCompat {
            it.type == FormatDataType.ITALIC &&
                    it.offset == selectionRange.start &&
                    it.offset + it.length == selectionRange.end
        }

        if (!wasRemoved) {
            newItems += VkMessage.FormatData.Item(
                offset = selectionRange.start,
                length = selectionRange.end - selectionRange.start,
                type = FormatDataType.ITALIC,
                url = null
            )
        }

        formatData = formatData.copy(items = newItems)
        updateStyles()
    }

    override fun onUnderlineClicked() {
        val selectionRange = screenState.value.message.selection
        val newItems = formatData.items.toMutableList()
        val wasRemoved = newItems.removeIfCompat {
            it.type == FormatDataType.UNDERLINE &&
                    it.offset == selectionRange.start &&
                    it.offset + it.length == selectionRange.end
        }

        if (!wasRemoved) {
            newItems += VkMessage.FormatData.Item(
                offset = selectionRange.start,
                length = selectionRange.end - selectionRange.start,
                type = FormatDataType.UNDERLINE,
                url = null
            )
        }

        formatData = formatData.copy(items = newItems)
        updateStyles()
    }

    override fun onLinkClicked() {

    }

    override fun onRegularClicked() {
        formatData = formatData.copy(items = emptyList())
        updateStyles()
    }

    override fun onReplyCloseClicked() {
        replyToCmId = null

        screenState.setValue { old ->
            old.copy(
                // While a message is edited its own reply is shown there
                forwards = if (old.editCmId == null) emptyList() else old.forwards,
                replyTitle = null,
                replyText = null
            ).let { it.copy(actionMode = idleActionMode(it)) }
        }
    }

    override fun onRequestReplyToMessage(cmId: Long) {
        replyToMessage(cmId)
    }

    override fun onKeyboardShown() {
        showKeyboard.setValue { false }
    }

    override suspend fun loadMessageReadPeers(peerId: Long, cmId: Long): Int =
        suspendCancellableCoroutine {
            viewModelScope.launch {
                getMessageReadPeersUseCase
                    .invoke(peerId = peerId, cmId = cmId)
                    .listenValue(viewModelScope) { state ->
                        state.processState(
                            error = { error ->
                                it.resume(-1)
                            },
                            success = { count ->
                                it.resume(count)
                            }
                        )
                    }
            }
        }

    /** Tells the others what the user does. VK shows it for some seconds, so it is repeated. */
    private fun reportActivity(type: String) {
        val peerId = screenState.value.convoId
        if (peerId == UserConfig.userId) return

        val now = SystemClock.elapsedRealtime()
        val last = lastActivity
        if (last != null && last.first == type && now - last.second < ACTIVITY_REPEAT_MILLIS) return
        lastActivity = type to now

        // Nobody waits for the answer, and an error is no reason to disturb the user
        messagesUseCase.setActivity(peerId = peerId, type = type).launchIn(viewModelScope)
    }

    private fun handleInteraction(event: LongPollParsedEvent.Interaction) {
        if (event.peerId != screenState.value.convoId) return

        viewModelScope.launch {
            val userIds = event.userIds.filter { it != UserConfig.userId }
            interactionJob?.cancel()
            interactingIds = userIds
            showInteraction(event.interactionType)
            if (userIds.isEmpty()) return@launch

            interactionJob = viewModelScope.launch {
                delay(INTERACTION_VISIBLE_MILLIS)
                interactingIds = emptyList()
                showInteraction(null)
            }
        }
    }

    private fun showInteraction(type: InteractionType?) {
        val text = type?.takeIf { interactingIds.isNotEmpty() }?.let {
            extractInteractionText(
                resources = resourceProvider.resources,
                convo = screenState.value.convo.copy(
                    interactionType = type.value,
                    interactionIds = interactingIds
                )
            )
        }
        screenState.setValue { old -> old.copy(interaction = text) }
    }

    private fun handleNewMessage(event: LongPollParsedEvent.MessageNew) {
        val message = event.message

        if (message.peerId != screenState.value.convoId) return
        if (message.fromId in interactingIds) {
            interactionJob?.cancel()
            interactingIds = emptyList()
            showInteraction(null)
        }
        // There would be a gap before it
        if (loadedUpToId != null) return
        if (messages.value.indexOfFirstOrNull { it.id == message.id } != null) return

        val randomIds = messages.value.map(VkMessage::randomId)
        if (message.randomId != 0L && message.randomId in randomIds) return

        val newMessages = messages.value.toMutableList()
        newMessages.add(0, message)

        messages.setValue { newMessages }

        syncUiMessages()

        if (!message.isOut) markLatestIncomingAsRead()
    }

    private fun handleEditedMessage(event: LongPollParsedEvent.MessageEdited) {
        val message = event.message
        if (message.peerId != screenState.value.convoId) return

        val newMessages = messages.value.toMutableList()
        val index = newMessages.indexOfFirstOrNull { it.id == message.id }
        if (index == null) { // сообщения нет в списке
            // pizdets
        } else {
            newMessages[index] = message
            messages.setValue { newMessages }
            syncUiMessages()
        }
    }

    private fun handleReadIncomingEvent(event: LongPollParsedEvent.IncomingMessageRead) {
        if (event.peerId != screenState.value.convoId) return

        // The message may be not in the list yet: a just sent one gets its id from the answer
        advanceReadState(inReadCmId = event.cmId)
    }

    private fun handleReadOutgoingEvent(event: LongPollParsedEvent.OutgoingMessageRead) {
        if (event.peerId != screenState.value.convoId) return

        advanceReadState(outReadCmId = event.cmId)
    }

    private fun handleMessageDeleted(event: LongPollParsedEvent.MessageDeleted) {
        if (event.peerId != screenState.value.convoId) return

        val newMessages = messages.value.toMutableList()
        val index = newMessages.indexOfFirstOrNull { it.cmId == event.cmId }

        if (index == null) { // сообщения нет в списке
            // pizdets
        } else {
            newMessages.removeAt(index)
            messages.setValue { newMessages }
            syncUiMessages()
        }
    }

    private fun handleMessageRestored(event: LongPollParsedEvent.MessageRestored) {
        if (event.message.peerId != screenState.value.convoId) return

        val newMessages = messages.value.toMutableList()
        val minDate = newMessages.minOf(VkMessage::date)

        val isNotLoadedYet = loadedUpToId?.let { event.message.id > it } == true
        if (event.message.date < minDate || isNotLoadedYet) { // сообщения не должно быть в списке
            // pizdets
            return
        }

        newMessages.add(event.message)
        messages.setValue { newMessages.sorted() }
        syncUiMessages()
    }

    private fun handleMessageMarkedAsImportant(event: LongPollParsedEvent.MessageMarkedAsImportant) {
        if (event.peerId != screenState.value.convoId) return

        val newMessages = messages.value.toMutableList()
        val index = newMessages.indexOfFirstOrNull { it.cmId == event.cmId }

        if (index == null) { // сообщения нет в списке
            // pizdets
        } else {
            val newMessage = newMessages[index].copy(isImportant = event.marked)
            newMessages[index] = newMessage
            messages.setValue { newMessages }
            syncUiMessages()
        }
    }

    private fun handleMessageReactionsChanged(event: LongPollParsedEvent.MessageReactionsChanged) {
        if (event.peerId != screenState.value.convoId) return

        updateMessageReactions(event.cmId) { message ->
            message.copy(
                reactions = event.reactions,
                myReactionId = if (event.isMyReactionChanged) event.myReactionId
                else message.myReactionId
            )
        }
    }

    private fun updateMessageReactions(cmId: Long, transform: (VkMessage) -> VkMessage) {
        val update = { list: List<VkMessage> ->
            list.map { if (it.cmId == cmId) transform(it) else it }
        }

        messages.update(update)
        // The selection is looked up by equal messages, so it has to follow the list.
        selectedMessages.update(update)
        syncUiMessages()
    }

    override fun onReactionClicked(cmId: Long, reactionId: Int) {
        val message = messages.value.firstOrNull { it.cmId == cmId } ?: return
        if (message.id <= 0 || !screenState.value.convo.canSendReactions) return
        if (!reactionRequests.add(cmId)) return

        val newReactionId = reactionId.takeIf { it != message.myReactionId }

        updateMessageReactions(cmId) { it.withMyReaction(newReactionId) }

        messagesUseCase.setReaction(
            peerId = screenState.value.convoId,
            cmId = cmId,
            reactionId = newReactionId
        ).listenValue(viewModelScope) { state ->
            state.processState(
                error = {
                    reactionRequests.remove(cmId)
                    updateMessageReactions(cmId) { it.withMyReaction(message.myReactionId) }
                    Toast.makeText(
                        applicationContext,
                        R.string.reaction_change_failed,
                        Toast.LENGTH_SHORT
                    ).show()
                },
                success = { reactionRequests.remove(cmId) }
            )
        }
    }

    private fun loadReactionAssets() {
        viewModelScope.launch {
            applyReactionAssets(messagesUseCase.getCachedReactionAssets())

            messagesUseCase.getReactionAssets().listenValue(viewModelScope) { state ->
                state.processState(
                    // Without the pictures the chat works as before, so there is nothing to show.
                    error = {},
                    success = ::applyReactionAssets
                )
            }
        }
    }

    private fun applyReactionAssets(assets: List<VkReactionAsset>) {
        if (assets.isEmpty() || assets == screenState.value.reactionAssets) return

        screenState.setValue { old -> old.copy(reactionAssets = assets) }
        syncUiMessages()
    }

    private fun handleMessageMarkedAsSpam(event: LongPollParsedEvent.MessageMarkedAsSpam) {
        if (event.peerId != screenState.value.convoId) return

        val newMessages = messages.value.toMutableList()
        val index = newMessages.indexOfFirstOrNull { it.cmId == event.cmId }

        if (index == null) { // сообщения нет в списке
            // pizdets
        } else {
            newMessages.removeAt(index)
            messages.setValue { newMessages }
            syncUiMessages()
        }
    }

    private fun handleMessageMarkedAsNotSpam(event: LongPollParsedEvent.MessageMarkedAsNotSpam) {
        if (event.message.peerId != screenState.value.convoId) return

        val newMessages = messages.value.toMutableList()
        val maxDate = newMessages.maxOf(VkMessage::date)
        val minDate = newMessages.minOf(VkMessage::date)

        if (event.message.date !in minDate..maxDate) return

        newMessages.add(event.message)
        messages.setValue { newMessages.sorted() }
        syncUiMessages()
    }

    private fun loadConvo() {
        loadConvosByIdUseCase(
            peerIds = listOf(screenState.value.convoId),
            extended = true,
            fields = VkConstants.ALL_FIELDS
        ).listenValue(viewModelScope) { state ->
            state.processState(
                error = ::handleError,
                success = { response ->
                    val convo = response.firstOrNull() ?: return@listenValue
                    val title = convo.extractTitle(
                        useContactName = AppSettings.General.useContactNames,
                        resources = resourceProvider.resources
                    )
                    val avatar = convo.extractAvatar()

                    screenState.setValue { old ->
                        old.copy(
                            // Could have been requested before the messages were marked as read
                            convo = convo.withReadState(
                                inRead = old.convo.inRead,
                                inReadCmId = old.convo.inReadCmId,
                                outRead = old.convo.outRead,
                                outReadCmId = old.convo.outReadCmId
                            ),
                            title = title,
                            status = convo.userStatus(),
                            avatar = avatar
                        )
                    }

                    syncUiMessages()

                    convo.pinnedMessage?.let(::handlePinnedMessage)
                }
            )
        }
    }

    /** Online status of the other person, or how many members the chat has. */
    private fun VkConvo.userStatus(): String? {
        if (peerType == PeerType.CHAT) {
            return membersCount?.takeIf { it > 0 }?.let { count ->
                resourceProvider.resources.getQuantityString(R.plurals.chat_members, count, count)
            }
        }
        if (peerType != PeerType.USER || id == UserConfig.userId) return null
        return user?.formatStatus(resourceProvider.resources)
    }

    private fun handleChatMuteChanged(event: LongPollParsedEvent.ChatMuteChanged) {
        if (event.peerId != screenState.value.convoId) return

        screenState.setValue { old ->
            old.copy(convo = old.convo.copy(isMuted = event.isMuted))
        }
    }

    private fun handleUserOnlineChanged(event: LongPollParsedEvent.UserOnlineChanged) {
        val convo = screenState.value.convo
        val user = convo.user ?: return
        if (convo.peerType != PeerType.USER || user.id != event.userId) return

        val newUser = user.copy(
            onlineStatus = when {
                !event.isOnline -> OnlineStatus.Offline
                event.isMobile -> OnlineStatus.OnlineMobile()
                else -> OnlineStatus.Online()
            },
            // Someone who hides the exact time keeps a rough "recently"
            lastSeen = if (!event.isOnline && user.lastSeen != null) event.timestamp else user.lastSeen,
            lastSeenStatus = if (!event.isOnline && user.lastSeen == null) "recently" else user.lastSeenStatus
        )
        val newConvo = convo.copy(user = newUser)

        screenState.setValue { old ->
            old.copy(convo = newConvo, status = newConvo.userStatus())
        }
    }

    private fun handlePinnedMessage(pinnedMessage: VkMessage?) {
        if (pinnedMessage == null) {
            screenState.setValue { old ->
                old.copy(
                    pinnedMessage = null,
                    convo = old.convo.copy(
                        pinnedMessage = null,
                        pinnedMessageId = null
                    ),
                    pinnedSummary = null,
                    pinnedTitle = null
                )
            }
            return
        }

        val pinnedUser = VkMemoryCache.getUser(pinnedMessage.fromId)
        val pinnedGroup = VkMemoryCache.getGroup(abs(pinnedMessage.fromId))
        val pinnedTitle = pinnedUser?.fullName ?: pinnedGroup?.name

        // Names the attachments of a message without a text
        val pinnedSummary = pinnedMessage.extractReplySummary(resourceProvider.resources)
            ?.takeIf { it.isNotEmpty() }
            ?: AnnotatedString("...")

        screenState.setValue { old ->
            old.copy(
                pinnedMessage = pinnedMessage,
                convo = old.convo.copy(
                    pinnedMessage = pinnedMessage,
                    pinnedMessageId = pinnedMessage.id
                ),
                pinnedSummary = pinnedSummary,
                pinnedTitle = pinnedTitle.orDots()
            )
        }
    }

    /** Without the chat all its messages look unread, so it has to be there before them. */
    private fun showCachedConvo() {
        VkMemoryCache.getConvo(screenState.value.convoId)?.let { convo ->
            if (screenState.value.title.isEmpty()) {
                screenState.setValue { old ->
                    old.copy(
                        convo = convo,
                        title = convo.extractTitle(
                            useContactName = AppSettings.General.useContactNames,
                            resources = resourceProvider.resources
                        ),
                        status = convo.userStatus(),
                        avatar = convo.extractAvatar()
                    )
                }
            }
        }
    }

    /**
     * Shows the messages and the chat header saved by the last visit while the
     * network loads the fresh ones, which then replace them.
     */
    private fun showCachedHistory() {
        val convoId = screenState.value.convoId

        showCachedConvo()

        viewModelScope.launch {
            val cached = messagesUseCase.getCachedHistory(convoId)?.messages
            if (cached.isNullOrEmpty() ||
                historyLoadedFromNetwork ||
                messages.value.isNotEmpty()
            ) {
                return@launch
            }

            showCachedConvo()
            messages.emit(cached.sorted())
            syncUiMessages()
        }
    }

    private fun loadMessagesHistory(
        offset: Int = currentOffset.value,
        keepOlder: Boolean = false,
        scrollToNewest: Boolean = false
    ) {
        if (offset == 0) cancelLoadingAround()

        messagesUseCase.getMessagesHistory(
            convoId = screenState.value.convoId,
            count = MESSAGES_LOAD_COUNT,
            offset = offset,
        ).listenValue(viewModelScope) { state ->
            state.processState(
                error = ::handleError,
                success = { response ->
                    historyLoadedFromNetwork = true
                    if (offset == 0) {
                        cancelLoadingAround()
                        loadedUpToId = null
                        if (!keepOlder) messageToFocus.value = null
                    }

                    val messages = response.messages
                    // Messages being sent stay in the list: their answers look for them there
                    val (sending, others) = if (offset == 0) {
                        this.messages.value.withNewestPage(messages, keepOlder)
                    } else {
                        this.messages.value.plus(messages).distinctBy(VkMessage::id)
                    }.partition { it.id <= 0 && !it.isFailed() }
                    val fullMessages = sending + others.sorted()

                    val convos = response.convos

                    imagesToPreload.setValue {
                        messages.mapNotNull { it.extractAvatar().extractUrl() }
                    }

                    messagesUseCase.storeMessages(messages)
                    convoUseCase.storeConvos(convos)

                    val itemsCountSufficient = messages.size == MESSAGES_LOAD_COUNT

                    val paginationExhausted = !itemsCountSufficient &&
                            this.messages.value.isNotEmpty()
                    screenState.setValue { old ->
                        old.copy(isPaginationExhausted = paginationExhausted)
                    }

                    showCachedConvo()
                    this.messages.emit(fullMessages)
                    syncUiMessages()
                    canPaginate.setValue { itemsCountSufficient }

                    if (scrollToNewest) isNeedToScrollToIndex.value = 0
                    if (offset == 0) markLatestIncomingAsRead()
                }
            )

            screenState.setValue { old ->
                old.copy(
                    isLoading = offset == 0 && state.isLoading(),
                    isPaginating = offset > 0 && state.isLoading()
                )
            }
        }
    }

    /**
     * Shows an old message with some messages before and after it: opens the chat at it, or
     * goes to it when the chat [isChatOpen] already.
     */
    private fun loadMessagesAround(messageId: Long, isChatOpen: Boolean = false): Job {
        cancelLoadingAround()

        return messagesUseCase.getMessagesHistory(
            convoId = screenState.value.convoId,
            count = MESSAGES_LOAD_COUNT,
            offset = -NEWER_AROUND_COUNT,
            startMessageId = messageId
        ).listenValue(viewModelScope) { state ->
            if (!isChatOpen) screenState.setValue { old -> old.copy(isLoading = state.isLoading()) }

            state.processState(
                error = { error ->
                    if (isChatOpen) showToast(R.string.message_original_unavailable)
                    else handleError(error)
                },
                success = { response ->
                    val page = response.messages
                    if (isChatOpen && page.none { it.id == messageId }) {
                        showToast(R.string.message_original_unavailable)
                        return@listenValue
                    }
                    if (page.isEmpty()) {
                        loadMessagesHistory(offset = 0)
                        return@listenValue
                    }

                    historyLoadedFromNetwork = true
                    putPageAround(page)
                    canPaginate.value = true
                    if (page.any { it.id == messageId }) messageToFocus.value = messageId

                    if (loadedUpToId != null &&
                        page.count { it.id > messageId } < NEWER_AROUND_COUNT - 1
                    ) {
                        loadNewestMessages()
                    }
                }
            )
        }
    }

    /** The list must have no gaps: a page that doesn't touch the loaded messages replaces them. */
    private suspend fun putPageAround(page: List<VkMessage>) {
        val loadedIds = messages.value.map(VkMessage::id).filter { it > 0 }
        val newestInPage = page.maxOf(VkMessage::id)
        val isTouching = loadedIds.isNotEmpty() &&
                newestInPage >= loadedIds.min() &&
                page.minOf(VkMessage::id) <= loadedIds.max()

        if (isTouching) {
            loadedUpToId = loadedUpToId?.let { maxOf(it, newestInPage) }
        } else {
            messages.value = messages.value.filter { it.id <= 0 }
            loadedUpToId = newestInPage
        }
        addLoadedMessages(page)
    }

    private fun loadOlderMessages() {
        if (olderJob?.isActive == true) return
        val oldestId = messages.value.filter { it.id > 0 }.minOfOrNull(VkMessage::id) ?: return

        olderJob = messagesUseCase.getMessagesHistory(
            convoId = screenState.value.convoId,
            count = MESSAGES_LOAD_COUNT,
            offset = 0,
            startMessageId = oldestId
        ).listenValue(viewModelScope) { state ->
            screenState.setValue { old -> old.copy(isPaginating = state.isLoading()) }

            state.processState(
                error = ::handleError,
                success = { response ->
                    addLoadedMessages(response.messages)
                    canPaginate.value = response.messages.size == MESSAGES_LOAD_COUNT
                }
            )
        }
    }

    override fun onNewerPaginationConditionsMet() {
        val newestId = loadedUpToId ?: return
        val state = screenState.value
        if (newerJob?.isActive == true || state.isLoading || state.isLoadingOriginal) return

        newerJob = messagesUseCase.getMessagesHistory(
            convoId = screenState.value.convoId,
            count = MESSAGES_LOAD_COUNT,
            offset = -MESSAGES_LOAD_COUNT,
            startMessageId = newestId
        ).listenValue(viewModelScope) { state ->
            state.processState(
                error = ::handleError,
                success = { response ->
                    val newer = response.messages.filter { it.id > newestId }
                    if (newer.isNotEmpty()) {
                        loadedUpToId = newer.maxOf(VkMessage::id)
                        addLoadedMessages(newer)
                    }

                    if (newer.size < MESSAGES_LOAD_COUNT - 1) loadNewestMessages()
                }
            )
        }
    }

    /**
     * The loaded messages have come to the newest ones. Their usual page joins the list, so
     * nothing that came in the meantime is lost.
     */
    private fun loadNewestMessages() = loadMessagesHistory(offset = 0, keepOlder = true)

    private suspend fun addLoadedMessages(page: List<VkMessage>) {
        messagesUseCase.storeMessages(page)

        val (sending, others) = (messages.value + page)
            .distinctBy(VkMessage::id)
            .partition { it.id <= 0 && !it.isFailed() }
        messages.value = sending + others.sorted()
        syncUiMessages()
    }

    private fun cancelLoadingAround() {
        val isLoadingOlder = olderJob?.isActive == true
        olderJob?.cancel()
        newerJob?.cancel()
        if (isLoadingOlder) screenState.setValue { old -> old.copy(isPaginating = false) }
    }

    override fun onMessageFocused() {
        messageToFocus.value = null
    }

    override fun onReturnToNewestClicked() {
        originalJob?.cancel()
        pinHistory?.position = -1
        loadMessagesHistory(offset = 0, scrollToNewest = true)
    }

    private fun handleError(error: State.Error) {
        when (error) {
            is State.Error.ApiError -> {
                when (error.errorCode) {
                    VkErrorCode.USER_AUTHORIZATION_FAILED -> {
                        baseError.setValue { BaseError.SessionExpired }
                    }

                    else -> {
                        baseError.setValue {
                            BaseError.SimpleError(message = error.errorMessage)
                        }
                    }
                }
            }

            State.Error.ConnectionError -> {
                baseError.setValue {
                    BaseError.SimpleError(message = "Connection error")
                }
            }

            State.Error.InternalError -> {
                baseError.setValue {
                    BaseError.SimpleError(message = "Internal error")
                }
            }

            State.Error.UnknownError -> {
                baseError.setValue {
                    BaseError.SimpleError(message = "Unknown error")
                }
            }

            else -> Unit
        }
    }

    private fun List<VkMessage>.sorted(): List<VkMessage> {
        return sortedWith { m1, m2 ->
            val dateDiff = m2.date - m1.date
            if (dateDiff != 0) {
                dateDiff
            } else {
                val idDiff = m2.id - m1.id
                idDiff.toInt()
            }
        }
    }

    /** Sends what is in the input bar, or only the [recording] and leaves the rest there. */
    private fun sendMessage(recording: OutgoingRecording? = null) {
        val pendingAttachments = screenState.value.attachments
        if (recording == null && pendingAttachments.any { it.isUploading }) {
            Toast.makeText(
                applicationContext,
                R.string.message_attachments_still_uploading,
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        if (recording == null && pendingAttachments.any { it.isFailed }) {
            Toast.makeText(
                applicationContext,
                R.string.message_attachments_upload_failed,
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val localId = nextLocalId--
        val attachmentsToSend =
            when (recording) {
                is VoiceRecording -> listOf(recording.asAttachment(localId))
                is VideoRecording -> listOf(recording.asAttachment(localId, UserConfig.userId))
                else -> pendingAttachments.mapNotNull { it.uploaded }.ifEmpty { null }
            }

        // While a message is edited, the reply above the input bar belongs to the edit
        val isEditing = screenState.value.editCmId != null
        val forwards = if (isEditing) emptyList() else screenState.value.forwards
        val replyCmId = if (isEditing) null else replyToCmId

        if (recording == null) {
            lastMessageText = screenState.value.message.text.takeIf { it.isNotBlank() }
        }

        val newMessage = VkMessage(
            id = localId,
            cmId = localId,
            text = if (recording == null) lastMessageText else null,
            isOut = true,
            peerId = screenState.value.convoId,
            fromId = UserConfig.userId,
            date = (System.currentTimeMillis() / 1000).toInt(),
            randomId = Random.nextInt().toLong(),
            action = null,
            actionMemberId = null,
            actionText = null,
            actionCmId = null,
            actionMessage = null,
            updateTime = null,
            isImportant = false,
            forwards = forwards.ifEmpty { null },
            attachments = attachmentsToSend,
            replyMessage = when {
                replyCmId != null -> messages.value.find { it.cmId == replyCmId }
                else -> null
            },
            geoType = null,
            user = VkMemoryCache.getUser(UserConfig.userId),
            group = null,
            actionUser = null,
            actionGroup = null,
            isPinned = false,
            isSpam = false,
            pinnedAt = null,
            formatData = if (recording == null) formatData else null,
            isDeleted = false
        )
        if (recording == null) formatData = formatData.copy(items = emptyList())
        messages.setValue { old -> listOf(newMessage).plus(old) }
        syncUiMessages()
        if (loadedUpToId != null) onReturnToNewestClicked()

        if (!isEditing) {
            replyToCmId = null
            screenState.setValue { old ->
                old.copy(
                    message = if (recording == null) TextFieldValue() else old.message,
                    attachments = if (recording == null) emptyList() else old.attachments,
                    forwards = emptyList(),
                    replyTitle = null,
                    replyText = null
                ).let { it.copy(actionMode = idleActionMode(it)) }
            }
        }

        val forward = when {
            replyCmId != null -> {
                buildJsonObject {
                    put("peer_id", screenState.value.convoId)
                    put("conversation_message_ids", buildJsonArray { add(replyCmId) })
                    put("is_reply", true)
                }.toString()
            }

            else -> forwards.asForwardRequest()
        }

        if (recording == null) saveDraft()
        lastActivity = null

        outgoing[newMessage.randomId] = Outgoing(forward, recording)
        send(newMessage)
    }

    private fun VoiceRecording.asAttachment(localId: Long) = VkAudioMessageDomain(
        id = localId,
        ownerId = UserConfig.userId,
        duration = seconds,
        waveform = waveform,
        linkOgg = Uri.fromFile(file).toString(),
        linkMp3 = "",
        accessKey = "",
        transcriptState = null,
        transcript = null
    )

    private fun send(message: VkMessage) {
        val extras = outgoing[message.randomId] ?: return

        viewModelScope.launch {
            // The message must go even if the chat is closed right away
            withContext(NonCancellable) {
                var newMessage = message

                if (extras.recording != null) {
                    val uploaded = uploadRecording(message.peerId, extras.recording)
                    if (uploaded == null) {
                        onSendingFailed(newMessage)
                        return@withContext
                    }
                    newMessage = message.copy(attachments = listOf(uploaded))
                    outgoing[message.randomId] = extras.copy(recording = null)
                }

                messagesUseCase.sendMessage(
                    peerId = newMessage.peerId,
                    randomId = newMessage.randomId,
                    message = newMessage.text,
                    forward = extras.forward,
                    attachments = newMessage.attachments,
                    formatData = newMessage.formatData,
                ).collect { state ->
                    state.processState(
                        error = { onSendingFailed(newMessage) },
                        success = { response ->
                            outgoing.remove(newMessage.randomId)

                            val sentMessage = newMessage.copy(
                                id = response.messageId,
                                cmId = response.cmId
                            )
                            messages.setValue { old -> old.withSendResult(sentMessage) }
                            syncUiMessages()

                            // Repeats the request if it failed when the message came
                            markLatestIncomingAsRead()
                        }
                    )
                }
            }
        }
    }

    private suspend fun uploadRecording(
        peerId: Long,
        recording: OutgoingRecording
    ): VkAttachment? = when (recording) {
        is VoiceRecording -> uploadVoice(peerId, recording)
        is VideoRecording -> uploadVideoMessage(recording)
        else -> null
    }

    private suspend fun uploadVideoMessage(recording: VideoRecording): VkVideoMessageDomain? {
        val result = uploadAttachmentUseCase.uploadVideoMessage(recording.file, "video/mp4")
        // Not every account may send them; without the reason a retry looks broken
        (result as? State.Error.ApiError)?.let { error ->
            Toast.makeText(applicationContext, error.errorMessage, Toast.LENGTH_LONG).show()
        }
        val uploaded = (result as? State.Success)?.data ?: return null

        val local = recording.asAttachment(uploaded.id, uploaded.ownerId)
            .copy(accessKey = uploaded.accessKey)
        // The chat may be closed by now, then nobody will play the file
        if (viewModelScope.isActive) sentVideos[uploaded.id] = local to recording
        else recording.delete()
        return local
    }

    /** VK needs time to process a new video; until then the recorded file is played. */
    private fun VkMessage.withRecordedVideo(): VkMessage {
        if (sentVideos.isEmpty()) return this
        val video = attachments?.singleOrNull() as? VkVideoMessageDomain ?: return this
        if (video.videoUrl != null) return this
        val (recorded, _) = sentVideos[video.id] ?: return this
        return copy(attachments = listOf(recorded))
    }

    private suspend fun uploadVoice(peerId: Long, voice: VoiceRecording): VkAudioMessageDomain? {
        val result = uploadAttachmentUseCase.uploadVoiceMessage(peerId, voice.file, voice.mimeType)
        val uploaded = (result as? State.Success)?.data ?: return null
        voice.file.delete()
        return uploaded.copy(waveform = uploaded.waveform.ifEmpty { voice.waveform })
    }

    private fun onSendingFailed(message: VkMessage) {
        val failedMessage = message.copy(id = nextFailedId--)
        messages.setValue { old -> old.withSendResult(failedMessage) }
        syncUiMessages()
    }

    /** Sends a failed message again. VK drops the repeat by randomId if the first one got there. */
    private fun retrySending(message: VkMessage) {
        if (!message.isFailed() || message.randomId !in outgoing) return
        if (messages.value.none { it.id == message.id }) return

        val newMessage = message.copy(
            id = message.cmId,
            date = (System.currentTimeMillis() / 1000).toInt()
        )
        // It goes down to the newest messages, where it will be after a reload
        messages.setValue { old -> listOf(newMessage) + old.filterNot { it.id == message.id } }
        syncUiMessages()
        send(newMessage)
    }

    /** A message that is still on its way keeps its data until the answer. */
    private fun forgetUnsent(messages: List<VkMessage>) {
        messages.filter(VkMessage::isFailed).forEach { message ->
            outgoing.remove(message.randomId)?.recording?.delete()
        }
    }

    private data class Outgoing(
        /** "forward" parameter: the replied or the forwarded messages. */
        val forward: String?,
        /** A voice or a video message that isn't uploaded yet. */
        val recording: OutgoingRecording?
    )

    private fun confirmDeleteCurrentEditMessage() {
        val currentMessage = editMessage ?: return

        this.dialog.setValue {
            MessageDialog.MessageDelete(currentMessage)
        }
    }

    private fun editCurrentEditMessage() {
        val original = editMessage ?: return
        // trimEnd only: trimming the start would shift the format_data offsets.
        val newText = screenState.value.message.text.trimEnd()
        val newFormatData = formatData.clippedTo(newText.length).takeIf { it.items.isNotEmpty() }

        replyToCmId = null
        editMessage = null
        formatData = VkMessage.FormatData("1", emptyList())

        val lastText = lastMessageText.orEmpty().trim()

        screenState.setValue { old ->
            old.copy(
                editCmId = null,
                message = TextFieldValue(
                    text = lastText,
                    selection = TextRange(lastText.length)
                ),
            )
                .withForwardsPreview()
                .let { it.copy(actionMode = idleActionMode(it)) }
        }

        val unchanged = newText == original.text.orEmpty().trimEnd() &&
                newFormatData == original.formatData?.takeIf { it.items.isNotEmpty() }
        if (unchanged) {
            syncUiMessages()
            return
        }

        // Show the new text right away; roll back if VK refuses the edit.
        replaceMessage(original.copy(text = newText, formatData = newFormatData))

        messagesUseCase.editMessage(
            peerId = original.peerId,
            cmId = original.cmId,
            // An empty text is sent too: it removes the caption
            message = newText,
            attachments = original.attachments,
            formatData = newFormatData
        ).listenValue(viewModelScope) { state ->
            state.processState(
                success = {},
                error = { error ->
                    replaceMessage(original)
                    val reason = (error as? State.Error.ApiError)?.errorMessage
                    Toast.makeText(
                        applicationContext,
                        reason ?: resourceProvider.resources.getString(R.string.message_edit_failed),
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
        }
    }

    private fun replaceMessage(message: VkMessage) {
        val newMessages = messages.value.toMutableList()
        val index = newMessages.indexOfFirstOrNull { it.cmId == message.cmId } ?: return
        newMessages[index] = message
        messages.setValue { newMessages }
        syncUiMessages()
    }

    private fun markAsImportant(
        messageIds: List<Long>,
        important: Boolean,
    ) {
        messagesUseCase.markAsImportant(
            peerId = screenState.value.convoId,
            messageIds = messageIds,
            important = important
        ).listenValue(viewModelScope) { state ->
            state.processState(
                error = ::handleError,
                success = {
                    val newMessages = messages.value
                        .toMutableList()
                        .map { message ->
                            if (message.id in messageIds) {
                                message.copy(isImportant = important)
                            } else {
                                message
                            }
                        }
                    messages.setValue { newMessages }
                    syncUiMessages()
                }
            )
        }
    }

    private fun deleteMessage(
        messageIds: List<Long>,
        spam: Boolean = false,
        deleteForAll: Boolean = false,
        onSuccess: () -> Unit = {}
    ) {
        messagesUseCase.delete(
            peerId = screenState.value.convoId,
            messageIds = messageIds,
            spam = spam,
            deleteForAll = deleteForAll
        ).listenValue(viewModelScope) { state ->
            state.processState(
                error = ::handleError,
                success = {
                    onSuccess()
                    val newMessages = messages.value.toMutableList()
                    val messagesToDelete = newMessages.filter { it.id in messageIds }
                    newMessages.removeAll(messagesToDelete)
                    messages.setValue { newMessages }
                    syncUiMessages()
                }
            )
        }
    }

    private fun pinMessage(messageId: Long) {
        messagesUseCase.pin(
            peerId = screenState.value.convoId,
            messageId = messageId,
            cmId = null
        ).listenValue(viewModelScope) { state ->
            state.processState(
                error = ::handleError,
                success = { pinnedMessage ->
                    handlePinnedMessage(pinnedMessage)

                    val newMessages = messages.value.toMutableList()
                    val index = newMessages.indexOfFirstOrNull { it.id == messageId }

                    if (index == null) {// сообщения нет в списке
                        // pizdets
                    } else {
                        newMessages[index] = pinnedMessage
                        messages.setValue { newMessages }
                        syncUiMessages()
                    }
                }
            )
        }
    }

    private fun unpinMessage(messageId: Long) {
        messagesUseCase.unpin(screenState.value.convoId)
            .listenValue(viewModelScope) { state ->
                state.processState(
                    error = ::handleError,
                    success = {
                        val newMessages = messages.value.toMutableList()
                        val index = newMessages.indexOfFirstOrNull { it.id == messageId }

                        if (index == null) { // сообщения нет в списке
                            // pizdets
                        } else {
                            newMessages[index] = newMessages[index].copy(isPinned = false)
                            messages.setValue { newMessages }
                            syncUiMessages()
                        }

                        handlePinnedMessage(null)
                    }
                )
            }
    }

    private fun readMessage(message: VkMessage) {
        messagesUseCase.markAsRead(
            peerId = screenState.value.convoId,
            startMessageId = message.id
        ).listenValue(viewModelScope) { state ->
            state.processState(
                error = ::handleError,
                success = {
                    if (message.isOut) {
                        advanceReadState(outRead = message.id, outReadCmId = message.cmId)
                    } else {
                        advanceReadState(inRead = message.id, inReadCmId = message.cmId)
                    }
                }
            )
        }
    }

    private fun copyMessage(message: VkMessage) {
        val clipboardManager =
            applicationContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

        val messageToCopy = message.text.orEmpty().trim()
        if (messageToCopy.isEmpty()) {
            val photo = with(message.attachments.orEmpty()) {
                if (size == 1 && all { it is VkPhotoDomain }) {
                    first() as? VkPhotoDomain
                } else null
            } ?: return

            val photoMaxSize = photo.getMaxSize() ?: return

            viewModelScope.launch(Dispatchers.IO) {
                val drawable = applicationContext.imageLoader.execute(
                    ImageRequest.Builder(applicationContext)
                        .data(photoMaxSize.url)
                        .build()
                ).drawable ?: return@launch

                val imagesDir = File(applicationContext.cacheDir, "images")
                if (!imagesDir.exists()) imagesDir.mkdirs()
                val imageFile = File(imagesDir, "shared_image_id${photo.id}.png")
                FileOutputStream(imageFile).use {
                    drawable.toBitmapOrNull()?.compress(Bitmap.CompressFormat.PNG, 100, it)
                }

                val uri = FileProvider.getUriForFile(
                    applicationContext,
                    "${applicationContext.packageName}.provider",
                    imageFile
                )

                val clip = ClipData.newUri(applicationContext.contentResolver, "Image", uri)
                clipboardManager.setPrimaryClip(clip)

                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        applicationContext,
                        "Image copied to clipboard",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            return
        }

        clipboardManager.setPrimaryClip(ClipData.newPlainText("Message", messageToCopy))

        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S) {
            Toast.makeText(applicationContext, R.string.copied_to_clipboard, Toast.LENGTH_SHORT)
                .show()
        }
    }

    private fun syncUiMessages(): List<MessageUiItem> {
        val messages = messages.value
        val selectedMessages = selectedMessages.value

        val reactionImages = screenState.value.reactionAssets.associate { it.id to it.imageUrl }

        val newUiMessages = messages.mapIndexed { index, message ->
            message.withRecordedVideo().asPresentation(
                resourceProvider = resourceProvider,
                showName = true,
                prevMessage = messages.getOrNull(index + 1),
                nextMessage = messages.getOrNull(index - 1),
                showTimeInActionMessages = AppSettings.Experimental.showTimeInActionMessages,
                convo = screenState.value.convo,
                isSelected = screenState.value.editCmId == message.cmId ||
                        selectedMessages.indexOfFirstOrNull { it.id == message.id } != null,
                reactionImages = reactionImages
            )
        }
        uiMessages.setValue { newUiMessages }

        return newUiMessages
    }

    companion object {
        /** VkMessage.isFailed(): this and everything below. */
        private const val FAILED_MESSAGE_ID = -500_000L

        private const val PIN_SEARCH_PAGE_SIZE = 200
        private const val PIN_SEARCH_PAGES = 5

        private const val ACTIVITY_TYPING = "typing"
        private const val ACTIVITY_VOICE = "audiomessage"
        private const val ACTIVITY_VIDEO_MESSAGE = "videomessage"
        private const val ACTIVITY_REPEAT_MILLIS = 5_000L
        private const val INTERACTION_VISIBLE_MILLIS = 6_000L

        private const val LINKS_DELAY_MS = 300L
        private const val LINKS_AT_ONCE = 10

        const val MESSAGES_LOAD_COUNT = 30

        /** How many newer messages come with the one the chat is opened at. */
        const val NEWER_AROUND_COUNT = 15

        /** VK allows up to 10 attachments per message. */
        const val MAX_ATTACHMENTS = 10
    }
}


// TODO: 25.08.2023, Danil Nikolaev: this and down below - rewrite

//    suspend fun uploadPhoto(
//        peerid: Long,
//        photo: File,
//        name: String,
//    ) {
//        suspendCoroutine {
//            viewModelScope.launch {
//                val uploadServerUrl = getPhotoMessageUploadServer(peerId)
//                val uploadedFileInfo = uploadPhotoToServer(uploadServerUrl, photo, name)
//
//                val savedAttachment = saveMessagePhoto(
//                    uploadedFileInfo.first,
//                    uploadedFileInfo.second,
//                    uploadedFileInfo.third
//                )
//
//                it.resume(savedAttachment)
//            }
//        }
//    }

//    private suspend fun getPhotoMessageUploadServer(peerid: Long) {
//        suspendCoroutine { continuation ->
//            viewModelScope.launch {
//                sendRequestNotNull(
//                    onError = { exception ->
//                        continuation.resumeWithException(exception)
//                        true
//                    },
//                    request = { photosRepository.getMessagesUploadServer(peerId) }
//                ).response?.let { response ->
//                    continuation.resume(response.uploadUrl)
//                }
//            }
//        }
//    }

//    private suspend fun uploadPhotoToServer(
//        uploadUrl: String,
//        photo: File,
//        name: String,
//    ) {
//        suspendCoroutine { continuation ->
//            viewModelScope.launch {
//                val requestBody = photo.asRequestBody("image/*".toMediaType())
//                val body = MultipartBody.Part.createFormData("photo", name, requestBody)

//            sendRequestNotNull(
//                onError = { exception ->
//                    continuation.resumeWithException(exception)
//                    true
//                },
//                request = { photosRepository.uploadPhoto(uploadUrl, body) }
//            ).let { response ->
//                continuation.resume(Triple(response.server, response.photo, response.hash))
//            }
//            }
//        }
//    }

//    private suspend fun saveMessagePhoto(
//        server: Int,
//        photo: String,
//        hash: String,
//    ) = suspendCoroutine<VkAttachment> { continuation ->
//        viewModelScope.launch {
//            sendRequestNotNull(
//                onError = { exception ->
//                    continuation.resumeWithException(exception)
//                    true
//                },
//                request = {
//                    photosRepository.saveMessagePhoto(
//                        PhotosSaveMessagePhotoRequest(photo, server, hash)
//                    )
//                }
//            ).response?.first()?.toDomain()?.let(continuation::resume)
//        }
//    }

//    suspend fun uploadVideo(
//        file: File,
//        name: String,
//    ) {
//        suspendCoroutine {
//            viewModelScope.launch {
//                val uploadInfo = getVideoMessageUploadServer()
//
//                uploadVideoToServer(
//                    uploadInfo.first,
//                    file,
//                    name
//                )
//
//                it.resume(uploadInfo.second)
//            }
//        }
//    }

//    private suspend fun getVideoMessageUploadServer() {
//        suspendCoroutine { continuation ->
//            viewModelScope.launch {
//            sendRequestNotNull(
//                onError = { exception ->
//                    continuation.resumeWithException(exception)
//                    true
//                },
//                request = { videosRepository.save() }
//            ).response?.let { response ->
//                val uploadUrl = response.uploadUrl
//                val video = VkVideoDomain(
//                    id = response.videoId,
//                    ownerId = response.ownerId,
//                    images = emptyList(),
//                    firstFrames = null,
//                    accessKey = response.accessKey,
//                    title = response.title
//                )
//
//                continuation.resume(uploadUrl to video)
//            }
//            }
//        }
//    }

//    private suspend fun uploadVideoToServer(
//        uploadUrl: String,
//        file: File,
//        name: String,
//    ) {
//        viewModelScope.launch {
//            val requestBody = file.asRequestBody()
//            val body = MultipartBody.Part.createFormData("video_file", name, requestBody)
//
//            sendRequest(
//                onError = { exception -> throw exception },
//                request = { videosRepository.upload(uploadUrl, body) }
//            )
//        }
//    }

//    suspend fun uploadAudio(
//        file: File,
//        name: String,
//    ) {
//        suspendCoroutine {
//            viewModelScope.launch {
//                val uploadUrl = getAudioUploadServer()
//                val uploadInfo = uploadAudioToServer(uploadUrl, file, name)
//                val saveInfo = saveMessageAudio(
//                    uploadInfo.first, uploadInfo.second, uploadInfo.third
//                )
//
//                it.resume(saveInfo)
//            }
//        }
//    }

//    private suspend fun getAudioUploadServer() {
//        suspendCoroutine { continuation ->
//            viewModelScope.launch {
//                sendRequestNotNull(
//                    onError = { exception ->
//                        continuation.resumeWithException(exception)
//                        true
//                    },
//                    request = { audiosRepository.getUploadServer() }
//                ).response?.uploadUrl?.let(continuation::resume)
//            }
//        }
//    }

//    private suspend fun uploadAudioToServer(
//        uploadUrl: String,
//        file: File,
//        name: String,
//    ) {
//        suspendCoroutine { continuation ->
//            viewModelScope.launch {
//                val requestBody = file.asRequestBody()
//                val body = MultipartBody.Part.createFormData("file", name, requestBody)
//
//                sendRequestNotNull(
//                    onError = { exception ->
//                        continuation.resumeWithException(exception)
//                        true
//                    },
//                    request = { audiosRepository.upload(uploadUrl, body) }
//                ).let { response ->
//                    response.error?.let { error -> throw ApiException(error = error) }
//
//                    continuation.resume(
//                        Triple(response.server, response.audio.notNull(), response.hash)
//                    )
//                }
//            }
//        }
//    }

//    private suspend fun saveMessageAudio(
//        server: Int,
//        audio: String,
//        hash: String,
//    ) {
//        suspendCoroutine<VkAttachment> { continuation ->
//            viewModelScope.launch {
//                sendRequestNotNull(
//                    onError = { exception ->
//                        continuation.resumeWithException(exception)
//                        true
//                    },
//                    request = { audiosRepository.save(server, audio, hash) }
//                ).response?.toDomain()?.let(continuation::resume)
//            }
//        }
//    }

//    suspend fun uploadFile(
//        peerid: Long,
//        file: File,
//        name: String,
//        type: FilesRepository.FileType,
//    ) {
//        suspendCoroutine { continuation ->
//            viewModelScope.launch {
//                val uploadServerUrl = getFileMessageUploadServer(peerId, type)
//                val uploadedFileInfo = uploadFileToServer(uploadServerUrl, file, name)
//                val savedAttachmentPair = saveMessageFile(uploadedFileInfo)
//
//                continuation.resume(savedAttachmentPair.second)
//            }
//        }
//    }

//    private suspend fun getFileMessageUploadServer(
//        peerid: Long,
//        type: FilesRepository.FileType,
//    ) {
//        suspendCoroutine { continuation ->
//            viewModelScope.launch {
//                val uploadServerResponse = sendRequestNotNull(
//                    onError = { exception ->
//                        continuation.resumeWithException(exception)
//                        true
//                    },
//                    request = { filesRepository.getMessagesUploadServer(peerId, type) }
//                ).response.notNull()
//
//                continuation.resume(uploadServerResponse.uploadUrl)
//            }
//        }
//    }

//    private suspend fun uploadFileToServer(
//        uploadUrl: String,
//        file: File,
//        name: String,
//    ) {
//        suspendCoroutine { continuation ->
//            viewModelScope.launch {
//                val requestBody = file.asRequestBody()
//                val body = MultipartBody.Part.createFormData("file", name, requestBody)
//
//                sendRequestNotNull(
//                    onError = { exception ->
//                        continuation.resumeWithException(exception)
//                        true
//                    },
//                    request = { filesRepository.uploadFile(uploadUrl, body) }
//                ).let { response ->
//                    response.error?.let { error -> throw ApiException(error = error) }
//
//                    continuation.resume(response.file.notNull())
//                }
//            }
//        }
//    }

//    private suspend fun saveMessageFile(file: String) {
//        suspendCoroutine { continuation ->
//            viewModelScope.launch {
//                sendRequestNotNull(
//                    onError = { exception ->
//                        continuation.resumeWithException(exception)
//                        true
//                    },
//                    request = { filesRepository.saveMessageFile(file) }
//                ).response?.let { response ->
//                    val type = response.type
//                    val attachmentFile =
//                        response.file?.toDomain() ?: response.voiceMessage?.toDomain()
//
//                    continuation.resume(type to attachmentFile.notNull())
//                }
//            }
//        }
//    }
//}

//data class MessagesLoadedEvent(
//    val count: Int,
//    val conversations: HashMap<Int, VkConversationDomain>,
//    val messages: List<VkMessageDomain>,
//    val profiles: HashMap<Int, VkUserDomain>,
//    val groups: HashMap<Int, VkGroupDomain>,
//) : VkEvent()
//
//data class MessagesMarkAsImportantEvent(val messagesIds: List<Int>, val important: Boolean) :
//    VkEvent()
//
//data class MessagesPinEvent(val message: VkMessageDomain) : VkEvent()
//
//object MessagesUnpinEvent : VkEvent()
//
//data class MessagesDeleteEvent(val peerid: Long, val messagesIds: List<Int>) : VkEvent()
//
//data class MessagesEditEvent(val message: VkMessageDomain) : VkEvent()
//
//data class MessagesReadEvent(
//    val isOut: Boolean,
//    val peerid: Long,
//    val messageid: Long,
//) : VkEvent()
//
//data class MessagesNewEvent(
//    val message: VkMessageDomain,
//    val profiles: HashMap<Int, VkUserDomain>,
//    val groups: HashMap<Int, VkGroupDomain>,
//) : VkEvent()
