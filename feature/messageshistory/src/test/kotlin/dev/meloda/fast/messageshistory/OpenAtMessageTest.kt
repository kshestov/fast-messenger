package dev.meloda.fast.messageshistory

import android.content.Context
import android.os.Looper
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import com.slack.eithernet.ApiResult
import dev.meloda.fast.common.LongPollControllerImpl
import dev.meloda.fast.common.provider.ResourceProviderImpl
import dev.meloda.fast.data.State
import dev.meloda.fast.data.api.messages.MessagesHistoryInfo
import dev.meloda.fast.data.api.files.FilesRepository
import dev.meloda.fast.data.api.photos.PhotosRepository
import dev.meloda.fast.data.api.videos.VideosRepository
import dev.meloda.fast.database.CacheDatabase
import dev.meloda.fast.datastore.AppSettings
import dev.meloda.fast.domain.DocumentOpener
import dev.meloda.fast.domain.GetMessageReadPeersUseCase
import dev.meloda.fast.domain.LoadConvosByIdUseCase
import dev.meloda.fast.domain.LongPollEventsHandler
import dev.meloda.fast.domain.UploadAttachmentUseCase
import dev.meloda.fast.logger.FastLogger
import dev.meloda.fast.messageshistory.model.MessagesHistoryArguments
import dev.meloda.fast.model.LongPollParsedEvent
import dev.meloda.fast.model.api.domain.VkConvo
import dev.meloda.fast.model.api.domain.VkMessage
import dev.meloda.fast.model.api.responses.MessagesSendResponse
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy
import java.time.Duration

/** Opens a chat with 200 messages at an old one. The ids of the messages are 1..200. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OpenAtMessageTest {

    private val context = RuntimeEnvironment.getApplication()
    private val peerId = 5L

    private val chat = (1L..200L).mapTo(mutableListOf()) { message(it) }
    private val markedAsRead = mutableListOf<Long>()
    private val longPoll = LongPollControllerImpl()
    private lateinit var events: LongPollEventsHandler

    @Before
    fun setUp() {
        AppSettings.init(context.getSharedPreferences("test", Context.MODE_PRIVATE))
    }

    private fun open(messageId: Long?): MessagesHistoryViewModelImpl {
        val messagesUseCase = fake<dev.meloda.fast.domain.MessagesUseCase> { method, args ->
            when (method) {
                "getMessagesHistory" -> flow {
                    emit(State.Loading)
                    delay(100)
                    emit(State.Success(MessagesHistoryInfo(history(args), emptyList())))
                }

                "sendMessage" -> flow {
                    delay(50)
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
                fake { _, _ -> ApiResult.success(listOf(VkConvo.EMPTY.copy(id = peerId))) }
            ),
            getMessageReadPeersUseCase = GetMessageReadPeersUseCase(fake()),
            uploadAttachmentUseCase = UploadAttachmentUseCase(
                PhotosRepository(fake()), FilesRepository(fake()), VideosRepository(fake())
            ),
            documentOpener = DocumentOpener(context),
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
    private fun history(args: List<Any?>): List<VkMessage> {
        val newestFirst = chat.asReversed()
        val start = (args[3] as Long?)?.let { id -> newestFirst.indexOfFirst { it.id == id } } ?: 0
        return newestFirst.drop((start + (args[2] as Int)).coerceAtLeast(0)).take(args[1] as Int)
    }

    private inline fun <reified T> fake(
        crossinline answer: (String, List<Any?>) -> Any? = { _, _ -> Unit }
    ): T = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(T::class.java)) { _, method, args ->
        answer(method.name, args.orEmpty().toList())
    } as T

    private fun message(id: Long) = VkMessage(
        id = id, cmId = id, text = "$id", isOut = false, peerId = peerId, fromId = peerId,
        date = id.toInt(), randomId = 0, action = null, actionMemberId = null, actionText = null,
        actionCmId = null, actionMessage = null, updateTime = null, pinnedAt = null,
        isPinned = false, isImportant = false, isSpam = false, forwards = null,
        attachments = null, replyMessage = null, formatData = null, geoType = null, user = null,
        group = null, actionUser = null, actionGroup = null, isDeleted = false
    )

    private fun settle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

    /** Events are handled on another thread. */
    private fun receive(message: VkMessage) {
        chat += message
        events.handleEvents(listOf(LongPollParsedEvent.MessageNew(message, false)))
        repeat(20) {
            Thread.sleep(10)
            settle()
        }
    }

    private fun MessagesHistoryViewModelImpl.ids() = messages.value.map(VkMessage::id)

    private fun ids(range: IntRange) = range.map(Int::toLong).asReversed()

    @Test
    fun `without a message the newest ones are shown`() {
        val viewModel = open(null)

        assertEquals(ids(171..200), viewModel.ids())
        assertFalse(viewModel.hasNewerMessages.value)
        assertEquals(listOf(200L), markedAsRead)
    }

    @Test
    fun `shows the messages around and does not read the chat`() {
        val viewModel = open(100)

        assertEquals(ids(86..115), viewModel.ids())
        assertTrue(viewModel.hasNewerMessages.value)
        assertEquals(emptyList<Long>(), markedAsRead)
    }

    @Test
    fun `loads both ways without gaps down to the newest message`() {
        val viewModel = open(100)

        viewModel.onPaginationConditionsMet()
        settle()
        assertEquals(ids(57..115), viewModel.ids())

        repeat(3) {
            viewModel.onNewerPaginationConditionsMet()
            settle()
        }
        assertEquals(ids(57..200), viewModel.ids())
        assertFalse(viewModel.hasNewerMessages.value)
        assertEquals(listOf(200L), markedAsRead)

        // The usual paging goes on from here
        viewModel.onPaginationConditionsMet()
        settle()
        assertEquals(ids(27..200), viewModel.ids())
    }

    @Test
    fun `opens at one of the newest messages`() {
        val viewModel = open(195)

        assertEquals(200L, viewModel.ids().first())
        assertTrue(195L in viewModel.ids())
        assertEquals(viewModel.ids().sortedDescending(), viewModel.ids())
        assertFalse(viewModel.hasNewerMessages.value)
    }

    @Test
    fun `opens at the first message`() {
        val viewModel = open(1)

        assertEquals(1L, viewModel.ids().last())
        assertTrue(viewModel.hasNewerMessages.value)
    }

    @Test
    fun `a new message waits until the user gets to it`() {
        val viewModel = open(100)

        receive(message(201))
        longPoll.onPollingStarted()
        longPoll.onPollingStarted()
        settle()
        assertEquals(ids(86..115), viewModel.ids())

        viewModel.onReturnToNewestClicked()
        settle()
        assertEquals(ids(172..201), viewModel.ids())
        assertEquals(0, viewModel.isNeedToScrollToIndex.value)
    }

    @Test
    fun `a new message is added to the newest ones`() {
        val viewModel = open(null)
        receive(message(201))

        assertEquals(ids(171..201), viewModel.ids())
    }

    @Test
    fun `sending a message goes to the newest ones`() {
        val viewModel = open(100)

        viewModel.onMessageInputChanged(TextFieldValue("Привет"))
        viewModel.onActionButtonClicked()
        settle()

        assertEquals(ids(172..201), viewModel.ids())
        assertFalse(viewModel.hasNewerMessages.value)
    }

    @Test
    fun `leaving for the newest messages drops the page being loaded`() {
        val viewModel = open(100)

        viewModel.onPaginationConditionsMet()
        viewModel.onNewerPaginationConditionsMet()
        viewModel.onReturnToNewestClicked()
        settle()

        assertEquals(ids(171..200), viewModel.ids())
        assertFalse(viewModel.screenState.value.isPaginating)
        assertNull(viewModel.baseError.value)
    }
}
