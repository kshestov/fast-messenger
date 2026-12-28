package dev.meloda.fast.convos

import android.os.Looper
import dev.meloda.fast.convos.model.ConvosSearchState
import dev.meloda.fast.convos.model.UiSearchResult
import dev.meloda.fast.data.State
import dev.meloda.fast.data.api.messages.MessagesSearchInfo
import dev.meloda.fast.datastore.UserSettings
import dev.meloda.fast.domain.ConvoUseCase
import dev.meloda.fast.domain.MessagesUseCase
import dev.meloda.fast.model.api.PeerType
import dev.meloda.fast.model.api.domain.VkConvo
import dev.meloda.fast.model.api.domain.VkMessage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ConvosSearchTest {

    private val chatId = 2_000_000_001L

    /** Ids of the messages VK has for any query, from the newest. */
    private val allMessages = (70L downTo 1L).toList()

    private val searches = mutableListOf<String>()
    private var isChatsFailing = false
    private var isMessagesFailing = false

    private val viewModel = ConvosSearchViewModel(
        convoUseCase = fake { method, args ->
            check(method == "search")
            answer(isChatsFailing) { listOf(chat(title = "Чат ${args[0]}")) }
        },
        messagesUseCase = fake { method, args ->
            check(method == "search")
            val (query, count, offset) = args
            searches += "$query $offset"
            answer(isMessagesFailing) {
                MessagesSearchInfo(
                    count = allMessages.size,
                    messages = allMessages.drop(offset as Int).take(count as Int).map(::message),
                    convos = listOf(chat(title = "Чат"))
                )
            }
        },
        userSettings = fake { _, _ -> MutableStateFlow(false) },
        resources = RuntimeEnvironment.getApplication().resources
    )

    private inline fun <reified T> fake(crossinline answer: (String, List<Any?>) -> Any): T =
        Proxy.newProxyInstance(javaClass.classLoader, arrayOf(T::class.java)) { _, method, args ->
            answer(method.name, args.orEmpty().toList())
        } as T

    private fun <T> answer(isFailing: Boolean, data: () -> T) = flow {
        emit(State.Loading)
        delay(100)
        emit(if (isFailing) State.Error.ConnectionError else State.Success(data()))
    }

    private fun chat(title: String) =
        VkConvo.EMPTY.copy(id = chatId, title = title, peerType = PeerType.CHAT)

    private fun message(id: Long) = VkMessage(
        id = id, cmId = id, text = "Сообщение $id", isOut = false, peerId = chatId, fromId = 1,
        date = id.toInt(), randomId = 0, action = null, actionMemberId = null, actionText = null,
        actionCmId = null, actionMessage = null, updateTime = null, pinnedAt = null,
        isPinned = false, isImportant = false, isSpam = false, forwards = null,
        attachments = null, replyMessage = null, formatData = null, geoType = null, user = null,
        group = null, actionUser = null, actionGroup = null, isDeleted = false
    )

    private fun wait(millis: Long): ConvosSearchState {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))
        return viewModel.stateFlow.value
    }

    private fun search(query: String): ConvosSearchState {
        viewModel.onOpened()
        viewModel.onQueryChanged(query)
        return wait(1000)
    }

    private fun ConvosSearchState.messageIds() = messages.map(UiSearchResult::messageId)

    @Test
    fun `finds chats and messages`() {
        val state = search("кот")

        assertEquals(listOf("Чат кот"), state.chats.map(UiSearchResult::title))
        assertEquals(allMessages.take(30), state.messageIds())
        assertEquals("Чат", state.messages.first().title)
        assertFalse(state.isLoading || state.isFailed)
    }

    @Test
    fun `only the last typed text is sent`() {
        viewModel.onOpened()
        listOf("к", "ко", "кот", "кот ").forEach(viewModel::onQueryChanged)
        assertTrue(viewModel.stateFlow.value.isLoading)
        wait(1000)

        assertEquals(listOf("кот 0"), searches)
    }

    @Test
    fun `text typed back is searched again`() {
        search("кот")
        viewModel.onQueryChanged("коты")
        viewModel.onQueryChanged("кот")

        assertFalse(wait(1000).isLoading)
    }

    @Test
    fun `an answer for the previous text is not shown`() {
        search("кот")
        viewModel.onQueryChanged("пёс")
        // The request is sent, the answer is on its way
        wait(450)
        viewModel.onQueryChanged("пёс и")

        val state = wait(200)
        assertEquals("кот", state.resultsQuery)
        assertTrue(state.isLoading)
        assertEquals("пёс и", wait(1000).resultsQuery)
    }

    @Test
    fun `messages load in pages to the end`() {
        search("кот")
        viewModel.onPaginationConditionsMet()
        assertEquals(allMessages.take(60), wait(500).messageIds())

        viewModel.onPaginationConditionsMet()
        val state = wait(500)
        assertEquals(allMessages, state.messageIds())
        assertFalse(state.canPaginate)
    }

    @Test
    fun `a failed page is loaded again`() {
        search("кот")
        isMessagesFailing = true
        viewModel.onPaginationConditionsMet()
        assertTrue(wait(500).isFailed)

        isMessagesFailing = false
        viewModel.onRetry()
        assertEquals(allMessages.take(60), wait(500).messageIds())
    }

    @Test
    fun `messages are shown without the chats and a retry finds the chats`() {
        isChatsFailing = true
        val failed = search("кот")
        assertTrue(failed.isFailed)
        assertEquals(30, failed.messages.size)

        isChatsFailing = false
        viewModel.onRetry()
        val state = wait(1000)
        assertEquals(1, state.chats.size)
        assertFalse(state.isFailed)
    }

    @Test
    fun `erased text clears the results`() {
        search("кот")
        viewModel.onQueryChanged("")

        assertEquals(ConvosSearchState(query = ""), wait(1000))
    }
}
