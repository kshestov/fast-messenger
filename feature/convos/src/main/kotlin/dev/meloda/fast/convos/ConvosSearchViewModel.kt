package dev.meloda.fast.convos

import android.content.res.Resources
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.meloda.fast.convos.model.ConvosSearchState
import dev.meloda.fast.convos.model.UiSearchResult
import dev.meloda.fast.data.State
import dev.meloda.fast.data.VkMemoryCache
import dev.meloda.fast.data.api.messages.MessagesSearchInfo
import dev.meloda.fast.data.processState
import dev.meloda.fast.datastore.UserSettings
import dev.meloda.fast.domain.ConvoUseCase
import dev.meloda.fast.domain.MessagesUseCase
import dev.meloda.fast.domain.util.asPresentation
import dev.meloda.fast.domain.util.formatStatus
import dev.meloda.fast.model.api.PeerType
import dev.meloda.fast.model.api.domain.VkConvo
import dev.meloda.fast.model.api.domain.VkMessage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Searches for chats by their names and for messages by their text. */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class ConvosSearchViewModel(
    private val convoUseCase: ConvoUseCase,
    private val messagesUseCase: MessagesUseCase,
    private val userSettings: UserSettings,
    private val resources: Resources
) : ViewModel() {

    private val state = MutableStateFlow(ConvosSearchState())
    val stateFlow: StateFlow<ConvosSearchState> get() = state.asStateFlow()

    /** Every request has its own number: one that repeats the previous text runs too. */
    private data class Request(val query: String, val number: Int)

    private val request = MutableStateFlow(Request("", 0))
    private var pageJob: Job? = null

    /** Found messages asked from VK so far, also those that are not shown. */
    private var messagesOffset = 0
    private var isPageFailed = false

    init {
        viewModelScope.launch {
            request
                .debounce { if (it.query.isEmpty()) 0L else SEARCH_DELAY_MILLIS }
                .collectLatest { (query, _) -> if (query.isNotEmpty()) search(query) }
        }
    }

    fun onOpened() {
        state.value = ConvosSearchState(query = "")
    }

    fun onClosed() {
        pageJob?.cancel()
        request("")
        state.value = ConvosSearchState()
    }

    fun onQueryChanged(query: String) {
        // The text field can report a change when the search is already closed
        if (state.value.query == null) return

        val newQuery = query.trim()
        if (newQuery == request.value.query) {
            state.update { it.copy(query = query) }
            return
        }

        pageJob?.cancel()
        request(newQuery)
        state.update { old ->
            if (newQuery.isEmpty()) ConvosSearchState(query = query)
            else old.copy(query = query, isLoading = true, isFailed = false, canPaginate = false)
        }
    }

    fun onRetry() {
        if (isPageFailed) {
            loadMoreMessages()
        } else {
            state.update { it.copy(isLoading = true, isFailed = false) }
            request(request.value.query)
        }
    }

    fun onPaginationConditionsMet() {
        if (state.value.canPaginate) loadMoreMessages()
    }

    private fun request(query: String) {
        isPageFailed = false
        request.update { Request(query, it.number + 1) }
    }

    private suspend fun search(query: String) = coroutineScope {
        val chats = async { convoUseCase.search(query, CHATS_COUNT).result() }
        val messages = async { messagesUseCase.search(query, MESSAGES_COUNT, 0).result() }

        val foundChats = chats.await()
        val foundMessages = messages.await()
        // The text has changed, its own search starts soon
        if (request.value.query != query) return@coroutineScope

        messagesOffset = if (foundMessages is State.Success) MESSAGES_COUNT else 0

        state.update { old ->
            old.copy(
                resultsQuery = query,
                chats = (foundChats as? State.Success)?.data.orEmpty().map { it.toUi() },
                messages = (foundMessages as? State.Success)?.data?.toUi().orEmpty(),
                isLoading = false,
                isFailed = foundChats is State.Error || foundMessages is State.Error,
                canPaginate = foundMessages is State.Success &&
                        foundMessages.data.count > messagesOffset
            )
        }
    }

    private fun loadMoreMessages() {
        val query = request.value.query
        isPageFailed = false
        state.update { it.copy(isLoading = true, isFailed = false, canPaginate = false) }

        pageJob?.cancel()
        pageJob = viewModelScope.launch {
            messagesUseCase.search(query, MESSAGES_COUNT, messagesOffset).result().processState(
                error = {
                    isPageFailed = true
                    state.update { it.copy(isLoading = false, isFailed = true) }
                },
                success = { info ->
                    messagesOffset += MESSAGES_COUNT
                    state.update { old ->
                        old.copy(
                            // A message that came in the meantime moves the others by one
                            messages = (old.messages + info.toUi())
                                .distinctBy(UiSearchResult::messageId),
                            isLoading = false,
                            canPaginate = info.messages.isNotEmpty() && info.count > messagesOffset
                        )
                    }
                }
            )
        }
    }

    private suspend fun <T> Flow<State<T>>.result(): State<T> = first { !it.isLoading() }

    private fun VkConvo.toUi(): UiSearchResult {
        val convo = asPresentation(resources, userSettings.useContactNames.value)
        return UiSearchResult(
            convoId = id,
            messageId = null,
            avatar = convo.avatar,
            isAccount = convo.isAccount,
            title = convo.title,
            text = user?.takeIf { !convo.isAccount }
                ?.formatStatus(resources)
                ?.let(::AnnotatedString),
            date = null
        )
    }

    private fun MessagesSearchInfo.toUi(): List<UiSearchResult> {
        val convosById = convos.associateBy(VkConvo::id)
        return messages.map { message ->
            message.toUi(
                convo = convosById[message.peerId]
                    ?: VkMemoryCache.getConvo(message.peerId)
                    ?: unknownConvo(message.peerId)
            )
        }
    }

    /** A chat that VK did not describe: the message is still worth showing. */
    private fun unknownConvo(peerId: Long): VkConvo = VkConvo.EMPTY.copy(
        id = peerId,
        peerType = when {
            peerId > CHAT_PEER_ID_START -> PeerType.CHAT
            peerId < 0 -> PeerType.GROUP
            else -> PeerType.USER
        },
        user = VkMemoryCache.getUser(peerId),
        group = VkMemoryCache.getGroup(abs(peerId))
    )

    private fun VkMessage.toUi(convo: VkConvo): UiSearchResult {
        // Looks like the row of its chat would if this message was the last one
        val row = convo.copy(lastMessage = this)
            .asPresentation(resources, userSettings.useContactNames.value)
        return UiSearchResult(
            convoId = convo.id,
            messageId = id,
            avatar = row.avatar,
            isAccount = row.isAccount,
            title = row.title,
            text = row.message,
            date = row.date
        )
    }

    companion object {
        const val CHATS_COUNT = 20
        const val MESSAGES_COUNT = 30
        const val SEARCH_DELAY_MILLIS = 400L

        private const val CHAT_PEER_ID_START = 2_000_000_000L
    }
}
