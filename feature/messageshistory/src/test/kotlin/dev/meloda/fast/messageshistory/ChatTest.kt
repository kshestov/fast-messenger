package dev.meloda.fast.messageshistory

import android.content.Context
import android.os.Looper
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import com.slack.eithernet.ApiResult
import dev.meloda.fast.common.LongPollControllerImpl
import dev.meloda.fast.common.provider.ResourceProviderImpl
import dev.meloda.fast.data.State
import dev.meloda.fast.data.api.files.FilesRepository
import dev.meloda.fast.data.api.messages.MessagesHistoryInfo
import dev.meloda.fast.data.api.photos.PhotosRepository
import dev.meloda.fast.data.api.links.LinksRepository
import dev.meloda.fast.data.api.polls.PollsRepository
import dev.meloda.fast.data.api.videos.VideosRepository
import dev.meloda.fast.database.CacheDatabase
import dev.meloda.fast.datastore.AppSettings
import dev.meloda.fast.domain.DocumentOpener
import dev.meloda.fast.domain.GetMessageReadPeersUseCase
import dev.meloda.fast.domain.LoadConvosByIdUseCase
import dev.meloda.fast.domain.LongPollEventsHandler
import dev.meloda.fast.domain.UploadAttachmentUseCase
import dev.meloda.fast.domain.LinkPreviewUseCase
import dev.meloda.fast.domain.PollUseCase
import dev.meloda.fast.logger.FastLogger
import dev.meloda.fast.messageshistory.model.MessagesHistoryArguments
import dev.meloda.fast.messageshistory.voice.VoiceInput
import dev.meloda.fast.model.LongPollParsedEvent
import dev.meloda.fast.model.api.domain.VkConvo
import dev.meloda.fast.model.api.domain.VkMessage
import dev.meloda.fast.model.api.responses.MessagesSendResponse
import dev.meloda.fast.network.service.files.FilesService
import dev.meloda.fast.network.service.links.LinksService
import dev.meloda.fast.network.service.polls.PollsService
import dev.meloda.fast.network.service.videos.VideosService
import java.lang.reflect.Proxy
import java.time.Duration
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Before
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** A chat with 200 messages, whose ids are 1..200, and a view model for it. */
abstract class ChatTest {

    protected val context = RuntimeEnvironment.getApplication()
    protected val peerId = 5L

    protected val chat = (1L..200L).mapTo(mutableListOf()) { message(it) }
    protected val markedAsRead = mutableListOf<Long>()
    protected val longPoll = LongPollControllerImpl()
    protected lateinit var events: LongPollEventsHandler

    /** Arguments of the requests to send a message. */
    protected val sendRequests = mutableListOf<List<Any?>>()
    protected var isSendingBroken = false
    protected var pinned: VkMessage? = null
    protected val activities = mutableListOf<String>()

    protected var filesService: FilesService = fake()
    protected var pollsService: PollsService = fake()
    protected var videosService: VideosService = fake()
    protected var linksService: LinksService = fake()
    protected var voiceInput: VoiceInput = fake()

    @Before
    fun setUp() {
        AppSettings.init(context.getSharedPreferences("test", Context.MODE_PRIVATE))
    }

    protected fun open(messageId: Long? = null): MessagesHistoryViewModelImpl {
        val messagesUseCase = fake<dev.meloda.fast.domain.MessagesUseCase> { method, args ->
            when (method) {
                "getMessagesHistory" -> flow {
                    emit(State.Loading)
                    delay(100)
                    emit(State.Success(MessagesHistoryInfo(history(args), emptyList())))
                }

                "sendMessage" -> flow {
                    delay(50)
                    sendRequests += args
                    if (isSendingBroken) {
                        emit(State.Error.ConnectionError)
                        return@flow
                    }
                    val sent = message(chat.last().id + 1).copy(isOut = true, randomId = args[1] as Long)
                    chat += sent
                    emit(State.Success(MessagesSendResponse(sent.id, sent.cmId)))
                }

                "markAsRead" -> {
                    markedAsRead += args[1] as Long
                    flowOf(State.Success(1))
                }

                "getCachedReactionAssets" -> emptyList<Any>()
                "getReactionAssets" -> flowOf(State.Error.ConnectionError)
                "getCachedHistory" -> null
                "setActivity" -> {
                    activities += args[1] as String
                    flowOf(State.Success(1))
                }

                "getById" -> flowOf(
                    State.Success(chat.filter { it.cmId in (args[3] as List<*>) })
                )
                else -> Unit
            }
        }
        val database = Room.inMemoryDatabaseBuilder(context, CacheDatabase::class.java).build()
        events = LongPollEventsHandler(
            FastLogger(), fake(), messagesUseCase, database.convoDao(), database.messageDao()
        )

        return MessagesHistoryViewModelImpl(
            applicationContext = context,
            messagesUseCase = messagesUseCase,
            convoUseCase = fake(),
            resourceProvider = ResourceProviderImpl(context.resources),
            userSettings = fake { _, _ -> MutableStateFlow(false) },
            loadConvosByIdUseCase = LoadConvosByIdUseCase(
                fake { _, _ -> ApiResult.success(
                    listOf(VkConvo.EMPTY.copy(id = peerId, pinnedMessage = pinned))
                ) }
            ),
            getMessageReadPeersUseCase = GetMessageReadPeersUseCase(fake()),
            uploadAttachmentUseCase = UploadAttachmentUseCase(
                PhotosRepository(fake()), FilesRepository(filesService),
                VideosRepository(videosService)
            ),
            documentOpener = DocumentOpener(context),
            pollUseCase = PollUseCase(PollsRepository(pollsService)),
            linkPreviewUseCase = LinkPreviewUseCase(LinksRepository(linksService)),
            voiceInput = voiceInput,
            eventsHandler = events,
            longPollController = longPoll,
            savedStateHandle = SavedStateHandle(
                mapOf("arguments" to MessagesHistoryArguments(peerId, messageId))
            )
        ).also {
            it.onScreenVisibilityChanged(true)
            settle()
            it.onMessageFocused()
        }
    }

    /** messages.getHistory: with a start message the offset counts from it, back and forth. */
    protected fun history(args: List<Any?>): List<VkMessage> {
        val newestFirst = chat.asReversed()
        val start = (args[3] as Long?)?.let { id -> newestFirst.indexOfFirst { it.id == id } } ?: 0
        return newestFirst.drop((start + (args[2] as Int)).coerceAtLeast(0)).take(args[1] as Int)
    }

    protected inline fun <reified T> fake(
        crossinline answer: (String, List<Any?>) -> Any? = { _, _ -> Unit }
    ): T = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(T::class.java)) { _, method, args ->
        answer(method.name, args.orEmpty().toList())
    } as T

    protected fun message(id: Long) = VkMessage(
        id = id, cmId = id, text = "$id", isOut = false, peerId = peerId, fromId = peerId,
        date = id.toInt(), randomId = 0, action = null, actionMemberId = null, actionText = null,
        actionCmId = null, actionMessage = null, updateTime = null, pinnedAt = null,
        isPinned = false, isImportant = false, isSpam = false, forwards = null,
        attachments = null, replyMessage = null, formatData = null, geoType = null, user = null,
        group = null, actionUser = null, actionGroup = null, isDeleted = false
    )

    protected fun settle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

    /** Events are handled on another thread. */
    protected fun receive(message: VkMessage) {
        chat += message
        events.handleEvents(listOf(LongPollParsedEvent.MessageNew(message, false)))
        repeat(20) {
            Thread.sleep(10)
            settle()
        }
    }

    protected fun MessagesHistoryViewModelImpl.ids() = messages.value.map(VkMessage::id)

    protected fun ids(range: IntRange) = range.map(Int::toLong).asReversed()
}
