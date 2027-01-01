package dev.meloda.fast.friends

import android.content.res.Resources
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.meloda.fast.common.extensions.listenValue
import dev.meloda.fast.common.extensions.setValue
import dev.meloda.fast.data.State
import dev.meloda.fast.data.processState
import dev.meloda.fast.data.UserConfig
import dev.meloda.fast.data.VkMemoryCache
import dev.meloda.fast.datastore.UserSettings
import dev.meloda.fast.domain.FriendChange
import dev.meloda.fast.domain.FriendsUseCase
import dev.meloda.fast.domain.LoadUsersByIdsUseCase
import dev.meloda.fast.domain.SearchUsersUseCase
import dev.meloda.fast.domain.util.asPresentation
import dev.meloda.fast.domain.util.formatStatus
import dev.meloda.fast.domain.util.searchByName
import dev.meloda.fast.domain.util.withStatusesFrom
import dev.meloda.fast.friends.model.FriendsScreenState
import dev.meloda.fast.friends.model.FriendsSearchResults
import dev.meloda.fast.model.BaseError
import dev.meloda.fast.model.api.domain.VkUser
import dev.meloda.fast.network.VkErrorCode
import dev.meloda.fast.ui.model.vk.UiFriend
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

interface FriendsViewModel {

    val screenState: StateFlow<FriendsScreenState>
    val baseError: StateFlow<BaseError?>
    val imagesToPreload: StateFlow<List<String>>
    val currentOffset: StateFlow<Int>
    val canPaginate: StateFlow<Boolean>

    /** Null while the search is closed. */
    val searchQuery: StateFlow<String?>
    val searchResults: StateFlow<FriendsSearchResults>

    fun onSearchOpened()
    fun onSearchQueryChanged(query: String)
    fun onSearchClosed()

    /** Loads again what the search failed to load. */
    fun onSearchRetry()

    fun onPaginationConditionsMet()

    fun onRefresh()

    /** Updates who is online and when the loaded friends were last seen. */
    fun refreshStatuses()

    fun onErrorConsumed()

    fun setScrollIndex(index: Int)
    fun setScrollOffset(offset: Int)

    fun onOrderTypeChanged(newOrderType: String)
}

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class FriendsViewModelImpl(
    private val friendsUseCase: FriendsUseCase,
    private val loadUsersByIdsUseCase: LoadUsersByIdsUseCase,
    private val searchUsersUseCase: SearchUsersUseCase,
    private val userSettings: UserSettings,
    private val resources: Resources
) : ViewModel(), FriendsViewModel {

    override val screenState = MutableStateFlow(FriendsScreenState.EMPTY)

    override val baseError = MutableStateFlow<BaseError?>(null)
    override val imagesToPreload = MutableStateFlow<List<String>>(emptyList())
    override val currentOffset = MutableStateFlow(0)
    override val canPaginate = MutableStateFlow(false)

    private val friends = MutableStateFlow<List<VkUser>>(emptyList())

    override val searchQuery = MutableStateFlow<String?>(null)
    private val searchAttempt = MutableStateFlow(0)
    private val allFriends = MutableStateFlow(Found())
    private val foundPeople = MutableStateFlow(Found())

    override val searchResults: StateFlow<FriendsSearchResults> = combine(
        searchQuery, friends, allFriends, foundPeople, userSettings.useContactNames
    ) { query, loaded, all, people, useContactNames ->
        // Deferred, so that only the latest input is searched.
        query?.let { { findFriends(it, loaded, all, people, useContactNames) } }
    }
        .mapLatest { find -> find?.invoke() ?: FriendsSearchResults.EMPTY }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, FriendsSearchResults.EMPTY)

    init {
        userSettings.useContactNames.listenValue(viewModelScope) { showFriends() }
        friendsUseCase.friendChanges.listenValue(viewModelScope, ::handleFriendChange)
        loadFriends()
        searchPeople()
    }

    private fun handleFriendChange(change: FriendChange) {
        if (change.isFriend) {
            // Only VK knows the place of a new friend in the list
            loadFriends(offset = 0)
            if (searchQuery.value != null) loadAllFriends()
        } else {
            friends.update { users -> users.filter { it.id != change.userId } }
            allFriends.update { all ->
                all.copy(users = all.users.filter { it.id != change.userId })
            }
            showFriends()
        }
    }

    override fun onSearchOpened() {
        loadAllFriends()
        searchQuery.value = ""
    }

    override fun onSearchQueryChanged(query: String) {
        // The text field can report a change when the search is already closed.
        searchQuery.update { old -> if (old == null) null else query }
    }

    override fun onSearchClosed() {
        searchQuery.value = null
    }

    override fun onSearchRetry() {
        if (allFriends.value.isFailed) loadAllFriends()
        if (foundPeople.value.isFailed) searchAttempt.update { it + 1 }
    }

    /** The list on the screen is loaded in pages, but the search needs everyone. */
    private fun loadAllFriends() {
        allFriends.update { it.copy(isLoading = true, isFailed = false) }

        friendsUseCase.getFriends(count = MAX_FRIENDS_PER_REQUEST, offset = 0)
            .listenValue(viewModelScope) { state ->
                state.processState(
                    error = { allFriends.update { it.copy(isLoading = false, isFailed = true) } },
                    success = { users -> allFriends.value = Found(users) }
                )
            }
    }

    private fun searchPeople() {
        viewModelScope.launch {
            combine(searchQuery, searchAttempt) { query, attempt ->
                query.orEmpty().trim() to attempt
            }
                .distinctUntilChanged()
                .debounce { (query, _) -> if (query.isEmpty()) 0L else SEARCH_DELAY_MILLIS }
                .collectLatest { (query, _) ->
                    if (query.isEmpty()) {
                        foundPeople.value = Found()
                        return@collectLatest
                    }

                    searchUsersUseCase(query = query, count = FOUND_PEOPLE_COUNT).collect { state ->
                        state.processState(
                            error = { foundPeople.value = Found(query = query, isFailed = true) },
                            success = { users -> foundPeople.value = Found(users, query) }
                        )
                        if (state.isLoading()) {
                            foundPeople.update { it.copy(isLoading = true, isFailed = false) }
                        }
                    }
                }
        }
    }

    private fun findFriends(
        query: String,
        loaded: List<VkUser>,
        all: Found,
        people: Found,
        useContactNames: Boolean
    ): FriendsSearchResults {
        val friends = all.users.ifEmpty { loaded }
        val knownIds = friends.mapTo(hashSetOf(UserConfig.userId), VkUser::id)

        return FriendsSearchResults(
            query = query,
            friends = friends
                .searchByName(query) { userId ->
                    if (useContactNames) VkMemoryCache.getContact(userId)?.name else null
                }
                .map { it.toUi() },
            people = if (query.isBlank()) {
                emptyList()
            } else {
                people.users.filter { it.id !in knownIds }.distinctBy(VkUser::id).map { it.toUi() }
            },
            isLoading = all.isLoading || people.isLoading || people.query != query.trim(),
            isFailed = all.isFailed || people.isFailed
        )
    }

    override fun onPaginationConditionsMet() {
        currentOffset.update { screenState.value.friends.size }
        loadFriends()
    }

    override fun onRefresh() {
        onErrorConsumed()
        loadFriends(offset = 0)
    }

    override fun refreshStatuses() {
        friends.value.map(VkUser::id).chunked(MAX_USERS_PER_REQUEST).forEach { userIds ->
            loadUsersByIdsUseCase(userIds = userIds).listenValue(viewModelScope) { state ->
                // The list stays usable with older statuses, so a failure is not shown.
                state.processState(
                    error = {},
                    success = { users ->
                        friends.update { old -> old.withStatusesFrom(users) }
                        showFriends()
                    }
                )
            }
        }
    }

    override fun onErrorConsumed() {
        baseError.setValue { null }
    }

    override fun setScrollIndex(index: Int) {
        screenState.setValue { old -> old.copy(scrollIndex = index) }
    }

    override fun setScrollOffset(offset: Int) {
        screenState.setValue { old -> old.copy(scrollOffset = offset) }
    }

    override fun onOrderTypeChanged(newOrderType: String) {
        if (screenState.value.orderType == newOrderType) return
        screenState.setValue { old -> old.copy(orderType = newOrderType) }
        loadFriends(offset = 0)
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

    private fun showFriends() {
        val uiFriends = friends.value.map { it.toUi() }
        screenState.setValue { old -> old.copy(friends = uiFriends) }
    }

    private fun VkUser.toUi(): UiFriend =
        asPresentation(userSettings.useContactNames.value)
            .copy(status = formatStatus(resources))

    private fun loadFriends(offset: Int = currentOffset.value) {
        friendsUseCase.getFriends(
            order = screenState.value.orderType,
            count = LOAD_COUNT,
            offset = offset
        ).listenValue(viewModelScope) { state ->
            state.processState(
                error = ::handleError,
                success = { response ->
                    val itemsCountSufficient = response.size == LOAD_COUNT
                    canPaginate.setValue { itemsCountSufficient }

                    val paginationExhausted = !itemsCountSufficient
                            && screenState.value.friends.isNotEmpty()

                    imagesToPreload.setValue {
                        response.mapNotNull(VkUser::photo100)
                    }

                    friendsUseCase.storeUsers(response)

                    val loadedFriends = response.map { it.toUi() }

                    val newState = screenState.value.copy(
                        isPaginationExhausted = paginationExhausted
                    )

                    if (offset == 0) {
                        friends.emit(response)
                        screenState.setValue {
                            newState.copy(friends = loadedFriends)
                        }
                    } else {
                        friends.emit(friends.value.plus(response))
                        screenState.setValue {
                            newState.copy(friends = newState.friends.plus(loadedFriends))
                        }
                    }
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

    private data class Found(
        val users: List<VkUser> = emptyList(),
        val query: String = "",
        val isLoading: Boolean = false,
        val isFailed: Boolean = false
    )

    private companion object {
        const val LOAD_COUNT = 30

        // Limit of users.get.
        const val MAX_USERS_PER_REQUEST = 1000

        // Limit of friends.get.
        const val MAX_FRIENDS_PER_REQUEST = 5000

        const val FOUND_PEOPLE_COUNT = 100
        const val SEARCH_DELAY_MILLIS = 400L
    }
}
