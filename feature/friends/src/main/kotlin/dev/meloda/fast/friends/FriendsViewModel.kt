package dev.meloda.fast.friends

import android.content.res.Resources
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.meloda.fast.common.extensions.listenValue
import dev.meloda.fast.common.extensions.setValue
import dev.meloda.fast.data.State
import dev.meloda.fast.data.processState
import dev.meloda.fast.datastore.UserSettings
import dev.meloda.fast.domain.FriendsUseCase
import dev.meloda.fast.domain.LoadUsersByIdsUseCase
import dev.meloda.fast.domain.util.asPresentation
import dev.meloda.fast.domain.util.formatStatus
import dev.meloda.fast.domain.util.withStatusesFrom
import dev.meloda.fast.friends.model.FriendsScreenState
import dev.meloda.fast.model.BaseError
import dev.meloda.fast.model.api.domain.VkUser
import dev.meloda.fast.network.VkErrorCode
import dev.meloda.fast.ui.model.vk.UiFriend
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

interface FriendsViewModel {

    val screenState: StateFlow<FriendsScreenState>
    val baseError: StateFlow<BaseError?>
    val imagesToPreload: StateFlow<List<String>>
    val currentOffset: StateFlow<Int>
    val canPaginate: StateFlow<Boolean>

    fun onPaginationConditionsMet()

    fun onRefresh()

    /** Updates who is online and when the loaded friends were last seen. */
    fun refreshStatuses()

    fun onErrorConsumed()

    fun setScrollIndex(index: Int)
    fun setScrollOffset(offset: Int)

    fun onOrderTypeChanged(newOrderType: String)
}

class FriendsViewModelImpl(
    private val friendsUseCase: FriendsUseCase,
    private val loadUsersByIdsUseCase: LoadUsersByIdsUseCase,
    private val userSettings: UserSettings,
    private val resources: Resources
) : ViewModel(), FriendsViewModel {

    override val screenState = MutableStateFlow(FriendsScreenState.EMPTY)

    override val baseError = MutableStateFlow<BaseError?>(null)
    override val imagesToPreload = MutableStateFlow<List<String>>(emptyList())
    override val currentOffset = MutableStateFlow(0)
    override val canPaginate = MutableStateFlow(false)

    private val friends = MutableStateFlow<List<VkUser>>(emptyList())

    init {
        userSettings.useContactNames.listenValue(viewModelScope) { showFriends() }
        loadFriends()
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

    private companion object {
        const val LOAD_COUNT = 30

        // Limit of users.get.
        const val MAX_USERS_PER_REQUEST = 1000
    }
}
