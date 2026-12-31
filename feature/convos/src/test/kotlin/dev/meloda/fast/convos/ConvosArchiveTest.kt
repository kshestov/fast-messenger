package dev.meloda.fast.convos

import android.content.Context
import android.os.Looper
import androidx.room.Room
import coil.ImageLoader
import com.slack.eithernet.ApiResult
import dev.meloda.fast.common.LongPollControllerImpl
import dev.meloda.fast.common.NetworkStateListener
import dev.meloda.fast.convos.model.ConvoIntent
import dev.meloda.fast.data.State
import dev.meloda.fast.data.UserConfig
import dev.meloda.fast.database.CacheDatabase
import dev.meloda.fast.datastore.AppSettings
import dev.meloda.fast.domain.ConvoUseCase
import dev.meloda.fast.domain.LoadConvosByIdUseCase
import dev.meloda.fast.domain.LongPollEventsHandler
import dev.meloda.fast.logger.FastLogger
import dev.meloda.fast.model.ConvosFilter
import dev.meloda.fast.model.LongPollParsedEvent
import dev.meloda.fast.model.api.domain.VkConvo
import dev.meloda.fast.model.api.domain.VkMessage
import dev.meloda.fast.ui.model.vk.ConvoOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy
import java.time.Duration

/** Chat 1 is in the main list and chat 2 in the archive, both with the message 10. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ConvosArchiveTest {

    private val context = RuntimeEnvironment.getApplication()

    /** What the server has: the last message of each chat and whether it is archived. */
    private val server = mutableMapOf(1L to (10L to false), 2L to (10L to true))
    private val archiveRequests = mutableListOf<Pair<Long, Boolean>>()

    private val convoUseCase = fake<ConvoUseCase> { method, args ->
        when (method) {
            "getConvos" -> flowOf(
                State.Success(convos { it.isArchived == (args[2] == ConvosFilter.ARCHIVE) })
            )

            "changeArchivedState" -> {
                val (id, isArchived) = args[0] as Long to args[1] as Boolean
                archiveRequests += id to isArchived
                server[id] = server.getValue(id).first to isArchived
                flowOf(State.Success(1))
            }

            "getCachedConvos" -> null
            else -> Unit
        }
    }

    private lateinit var events: LongPollEventsHandler
    private lateinit var main: ConvosViewModel
    private lateinit var archive: ConvosViewModel

    @Before
    fun setUp() {
        AppSettings.init(context.getSharedPreferences("test", Context.MODE_PRIVATE))
        UserConfig.userId = 5
    }

    private fun start(isKept: Boolean) {
        AppSettings.General.keepChatsInArchive = isKept
        val database = Room.inMemoryDatabaseBuilder(context, CacheDatabase::class.java).build()
        events = LongPollEventsHandler(
            FastLogger(), convoUseCase, fake(), database.convoDao(), database.messageDao()
        )
        main = viewModel(ConvosFilter.ALL)
        archive = viewModel(ConvosFilter.ARCHIVE)
        settle()
    }

    private fun viewModel(filter: ConvosFilter) = ConvosViewModel(
        eventsHandler = events,
        filter = filter,
        convoUseCase = convoUseCase,
        messagesUseCase = fake(),
        friendsUseCase = fake(),
        resources = context.resources,
        userSettings = fake { _, _ -> MutableStateFlow(false) },
        imageLoader = ImageLoader(context),
        applicationContext = context,
        loadConvosByIdUseCase = LoadConvosByIdUseCase(
            fake { _, args -> ApiResult.success(convos { it.id in args[0] as List<*> }) }
        ),
        networkStateListener = NetworkStateListener(),
        longPollController = LongPollControllerImpl(),
        logger = FastLogger()
    )

    private fun convos(filter: (VkConvo) -> Boolean) = server.map { (id, chat) ->
        VkConvo.EMPTY.copy(
            id = id, lastCmId = chat.first, isArchived = chat.second, lastMessage = message(id)
        )
    }.filter(filter)

    /** A new message comes and VK takes the chat out of the archive. */
    private fun returnByMessage(cmId: Long, isMessageFirst: Boolean = true) {
        server[2] = cmId to false
        val message = LongPollParsedEvent.MessageNew(message(2), inArchive = false)
        val returned = LongPollParsedEvent.ChatArchived(convos { it.id == 2L }.single(), false)
        events.handleEvents(if (isMessageFirst) listOf(message, returned) else listOf(returned, message))
        settle()
    }

    private fun assertLists(main: List<Long>, archive: List<Long>) {
        assertEquals(main, this.main.ids().sorted())
        assertEquals(archive, this.archive.ids())
    }

    private fun ConvosViewModel.ids() = screenStateFlow.value.convos.toList().map { it.id }

    @Test
    fun `by default the chat returns to the main list, and only once`() {
        start(isKept = false)
        assertLists(main = listOf(1), archive = listOf(2))

        returnByMessage(11)
        assertLists(main = listOf(1, 2), archive = emptyList())
        assertEquals(emptyList<Any>(), archiveRequests)
    }

    @Test
    fun `the events can come in another order`() {
        start(isKept = false)
        returnByMessage(11, isMessageFirst = false)
        assertLists(main = listOf(1, 2), archive = emptyList())
    }

    @Test
    fun `with the setting on the chat goes back to the archive every time`() {
        start(isKept = true)

        returnByMessage(11)
        assertLists(main = listOf(1), archive = listOf(2))
        assertEquals(listOf(2L to true), archiveRequests)

        returnByMessage(12, isMessageFirst = false)
        assertLists(main = listOf(1), archive = listOf(2))
        assertEquals(listOf(2L to true, 2L to true), archiveRequests)
    }

    @Test
    fun `a chat returned while the app was closed goes back on the next start`() {
        start(isKept = true)
        server[2] = 11L to false

        start(isKept = true)
        assertLists(main = listOf(1), archive = listOf(2))
        assertEquals(listOf(2L to true), archiveRequests)
    }

    @Test
    fun `a chat taken out on another device stays in the main list`() {
        start(isKept = true)
        server[2] = 10L to false
        events.handleEvents(
            listOf(LongPollParsedEvent.ChatArchived(convos { it.id == 2L }.single(), false))
        )
        settle()
        assertLists(main = listOf(1, 2), archive = emptyList())

        returnByMessage(11)
        assertLists(main = listOf(1, 2), archive = emptyList())
        assertEquals(emptyList<Any>(), archiveRequests)
    }

    @Test
    fun `a chat taken out here stays in the main list, also right after it was put back`() {
        start(isKept = true)
        returnByMessage(11)

        archive.handleIntent(ConvoIntent.ItemLongClick(2))
        archive.handleIntent(ConvoIntent.OptionItemClick(ConvoOption.Unarchive))
        archive.handleIntent(ConvoIntent.Dialog.Confirm())
        settle()
        events.handleEvents(
            listOf(LongPollParsedEvent.ChatArchived(convos { it.id == 2L }.single(), false))
        )
        settle()

        assertLists(main = listOf(1, 2), archive = emptyList())
        assertEquals(listOf(2L to true, 2L to false), archiveRequests)
    }

    private fun message(chatId: Long) = server.getValue(chatId).first.let { cmId ->
        VkMessage(
            id = chatId * 100 + cmId, cmId = cmId, text = "", isOut = false, peerId = chatId,
            fromId = chatId, date = cmId.toInt(), randomId = 0, action = null,
            actionMemberId = null, actionText = null, actionCmId = null, actionMessage = null,
            updateTime = null, pinnedAt = null, isPinned = false, isImportant = false,
            isSpam = false, forwards = null, attachments = null, replyMessage = null,
            formatData = null, geoType = null, user = null, group = null, actionUser = null,
            actionGroup = null, isDeleted = false
        )
    }

    private inline fun <reified T> fake(
        crossinline answer: (String, List<Any?>) -> Any? = { _, _ -> Unit }
    ): T = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(T::class.java)) { _, method, args ->
        answer(method.name, args.orEmpty().toList())
    } as T

    /** Events are handled in the background and come to the lists on the main thread. */
    private fun settle() = repeat(30) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
        Thread.sleep(10)
    }
}
