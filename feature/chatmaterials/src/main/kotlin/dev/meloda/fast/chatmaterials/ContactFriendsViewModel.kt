package dev.meloda.fast.chatmaterials

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.meloda.fast.chatmaterials.model.ContactFriendsState
import dev.meloda.fast.chatmaterials.navigation.ChatMaterials
import dev.meloda.fast.common.extensions.listenValue
import dev.meloda.fast.common.provider.ResourceProvider
import dev.meloda.fast.data.State
import dev.meloda.fast.data.VkMemoryCache
import dev.meloda.fast.data.processState
import dev.meloda.fast.datastore.AppSettings
import dev.meloda.fast.domain.FriendsUseCase
import dev.meloda.fast.domain.util.asPresentation
import dev.meloda.fast.domain.util.formatStatus
import dev.meloda.fast.domain.util.searchByName
import dev.meloda.fast.model.api.domain.VkUser
import dev.meloda.fast.network.VkErrorCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** Loads all the friends at once, so the search works without the network. */
@OptIn(ExperimentalCoroutinesApi::class)
class ContactFriendsViewModel(
    private val friendsUseCase: FriendsUseCase,
    private val resourceProvider: ResourceProvider,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val userId: Long = ChatMaterials.from(savedStateHandle).peerId

    private val query = MutableStateFlow("")
    private val loaded = MutableStateFlow(Loaded())
    private var loadingJob: Job? = null

    val screenState: StateFlow<ContactFriendsState> = combine(query, loaded, ::Pair)
        .mapLatest { (query, loaded) -> find(query, loaded) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, ContactFriendsState())

    init {
        onRefresh()
    }

    fun onQueryChanged(newQuery: String) {
        query.value = newQuery
    }

    fun onRefresh() {
        loadingJob?.cancel()
        loaded.update { it.copy(isLoading = true) }
        loadingJob = friendsUseCase.getFriendsOf(userId).listenValue(viewModelScope) { state ->
            state.processState(
                error = { error ->
                    loaded.update { it.copy(isLoading = false, error = error.toReason()) }
                },
                success = { users -> loaded.value = Loaded(users, isLoading = false) }
            )
        }
    }

    private fun find(query: String, loaded: Loaded): ContactFriendsState {
        val useContactNames = AppSettings.General.useContactNames

        return ContactFriendsState(
            query = query,
            friends = loaded.users
                .searchByName(query) { userId ->
                    if (useContactNames) VkMemoryCache.getContact(userId)?.name else null
                }
                .map { user ->
                    user.asPresentation(useContactNames)
                        .copy(status = user.formatStatus(resourceProvider.resources))
                },
            hasFriends = loaded.users.isNotEmpty(),
            isLoading = loaded.isLoading,
            error = loaded.error
        )
    }

    private fun State.Error.toReason(): ContactFriendsState.Error =
        if (this is State.Error.ApiError && errorCode in HIDDEN_CODES) {
            ContactFriendsState.Error.HIDDEN
        } else {
            ContactFriendsState.Error.FAILED
        }

    private data class Loaded(
        val users: List<VkUser> = emptyList(),
        val isLoading: Boolean = true,
        val error: ContactFriendsState.Error? = null
    )

    private companion object {
        val HIDDEN_CODES = setOf(
            VkErrorCode.ACCESS_DENIED,
            VkErrorCode.USER_BANNED_OR_DELETED,
            VkErrorCode.PROFILE_IS_PRIVATE
        )
    }
}
