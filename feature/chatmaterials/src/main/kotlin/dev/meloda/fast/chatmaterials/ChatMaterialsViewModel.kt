package dev.meloda.fast.chatmaterials

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.meloda.fast.chatmaterials.model.ChatMaterialsScreenState
import dev.meloda.fast.chatmaterials.model.MaterialType
import dev.meloda.fast.chatmaterials.navigation.ChatMaterials
import dev.meloda.fast.chatmaterials.util.MaterialsCursor
import dev.meloda.fast.chatmaterials.util.asPresentation
import dev.meloda.fast.chatmaterials.util.withNextPage
import dev.meloda.fast.common.extensions.listenValue
import dev.meloda.fast.common.extensions.setValue
import dev.meloda.fast.data.State
import dev.meloda.fast.data.processState
import dev.meloda.fast.data.VkMemoryCache
import dev.meloda.fast.domain.LoadConvosByIdUseCase
import dev.meloda.fast.domain.MessagesUseCase
import dev.meloda.fast.model.BaseError
import dev.meloda.fast.model.api.domain.VkAttachmentHistoryMessage
import dev.meloda.fast.network.VkErrorCode
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

interface ChatMaterialsViewModel {
    val screenState: StateFlow<ChatMaterialsScreenState>
    val baseError: StateFlow<BaseError?>
    val imagesToPreload: StateFlow<List<String>>
    val canPaginate: StateFlow<Boolean>

    fun onPaginationConditionsMet()

    fun onRefresh()

    fun onErrorConsumed()

    fun onTypeChanged(newType: String)
}

class ChatMaterialsViewModelImpl(
    private val materialType: MaterialType,
    private val messagesUseCase: MessagesUseCase,
    private val loadConvosByIdUseCase: LoadConvosByIdUseCase,
    savedStateHandle: SavedStateHandle
) : ViewModel(), ChatMaterialsViewModel {

    override val screenState = MutableStateFlow(ChatMaterialsScreenState.EMPTY)

    override val baseError = MutableStateFlow<BaseError?>(null)
    override val imagesToPreload = MutableStateFlow<List<String>>(emptyList())
    override val canPaginate = MutableStateFlow(false)

    private var history: List<VkAttachmentHistoryMessage> = emptyList()
    private var cursor: MaterialsCursor? = null
    private var loadingJob: Job? = null

    init {
        val arguments = ChatMaterials.from(savedStateHandle)

        screenState.setValue { old ->
            old.copy(
                peerId = arguments.peerId,
                cmId = arguments.cmId
            )
        }

        loadChatMaterials()
    }

    override fun onPaginationConditionsMet() {
        if (loadingJob?.isActive == true) return
        loadChatMaterials(cursor ?: return)
    }

    override fun onRefresh() {
        loadChatMaterials()
    }

    override fun onErrorConsumed() {
        baseError.setValue { null }
    }

    override fun onTypeChanged(newType: String) {
        screenState.setValue { old -> old.copy(attachmentType = newType) }
        loadChatMaterials()
    }

    /** Loads the page at [from], or the newest one again. */
    private fun loadChatMaterials(from: MaterialsCursor? = null) {
        val newestCmId = screenState.value.cmId
        if (newestCmId <= 0) {
            findLastMessage()
            return
        }

        val start = from ?: MaterialsCursor(newestCmId)

        loadingJob?.cancel()
        loadingJob = messagesUseCase.getHistoryAttachments(
            peerId = screenState.value.peerId,
            count = LOAD_COUNT,
            offset = start.offset,
            attachmentTypes = listOf(materialType.toString()),
            cmId = start.cmId
        ).listenValue(viewModelScope) { state ->
            state.processState(
                error = { error ->
                    // What is already shown stays when the next page fails
                    if (from == null) handleError(error)
                },
                success = { response ->
                    baseError.setValue { null }

                    val itemsCountSufficient = response.size == LOAD_COUNT
                    canPaginate.setValue { itemsCountSufficient }

                    history = if (from == null) response else history.withNextPage(response)
                    cursor = start.after(response)

                    screenState.setValue { old ->
                        old.copy(
                            isPaginationExhausted = !itemsCountSufficient &&
                                    old.materials.isNotEmpty(),
                            materials = history.mapNotNull(VkAttachmentHistoryMessage::asPresentation)
                        )
                    }
                }
            )

            screenState.setValue { old ->
                old.copy(
                    isLoading = from == null && state.isLoading(),
                    isPaginating = from != null && state.isLoading()
                )
            }
        }
    }

    /** The attachments are listed back from a message: takes the last one of the chat. */
    private fun findLastMessage() {
        val peerId = screenState.value.peerId

        VkMemoryCache.getConvo(peerId)?.lastCmId?.takeIf { it > 0 }?.let { cmId ->
            screenState.setValue { old -> old.copy(cmId = cmId) }
            loadChatMaterials()
            return
        }

        loadConvosByIdUseCase(peerIds = listOf(peerId)).listenValue(viewModelScope) { state ->
            state.processState(
                error = ::handleError,
                success = { convos ->
                    val cmId = convos.firstOrNull()?.lastCmId ?: 0
                    // Nothing has been written in this chat yet
                    if (cmId <= 0) return@listenValue screenState.setValue { old ->
                        old.copy(isLoading = false)
                    }

                    screenState.setValue { old -> old.copy(cmId = cmId) }
                    loadChatMaterials()
                }
            )
        }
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

    companion object {
        const val LOAD_COUNT = 100
    }
}
