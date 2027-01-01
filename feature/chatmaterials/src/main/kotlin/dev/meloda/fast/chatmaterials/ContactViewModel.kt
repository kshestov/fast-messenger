package dev.meloda.fast.chatmaterials

import android.content.Context
import android.widget.Toast
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.meloda.fast.chatmaterials.model.ContactScreenState
import dev.meloda.fast.chatmaterials.navigation.ChatMaterials
import dev.meloda.fast.chatmaterials.util.dialablePhone
import dev.meloda.fast.common.VkConstants
import dev.meloda.fast.common.extensions.listenValue
import dev.meloda.fast.common.extensions.setValue
import dev.meloda.fast.common.model.UiImage
import dev.meloda.fast.common.provider.ResourceProvider
import dev.meloda.fast.data.UserConfig
import dev.meloda.fast.data.VkMemoryCache
import dev.meloda.fast.data.processState
import dev.meloda.fast.datastore.AppSettings
import dev.meloda.fast.domain.AccountUseCase
import dev.meloda.fast.domain.DocumentOpener
import dev.meloda.fast.domain.FriendsUseCase
import dev.meloda.fast.domain.LoadConvosByIdUseCase
import dev.meloda.fast.domain.LoadUserByIdUseCase
import dev.meloda.fast.domain.LongPollEventsHandler
import dev.meloda.fast.domain.util.extractAvatar
import dev.meloda.fast.domain.util.extractTitle
import dev.meloda.fast.domain.util.formatStatus
import dev.meloda.fast.model.LongPollParsedEvent
import dev.meloda.fast.model.api.domain.FriendStatus
import dev.meloda.fast.model.api.domain.VkConvo
import dev.meloda.fast.model.api.domain.VkFileDomain
import dev.meloda.fast.model.api.domain.VkUser
import dev.meloda.fast.model.api.domain.photo
import dev.meloda.fast.ui.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ContactViewModel(
    private val loadConvosByIdUseCase: LoadConvosByIdUseCase,
    private val loadUserByIdUseCase: LoadUserByIdUseCase,
    private val accountUseCase: AccountUseCase,
    private val friendsUseCase: FriendsUseCase,
    private val resourceProvider: ResourceProvider,
    private val applicationContext: Context,
    private val eventsHandler: LongPollEventsHandler,
    private val documentOpener: DocumentOpener,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val arguments = ChatMaterials.from(savedStateHandle)
    val peerId: Long = arguments.peerId

    private val _screenState = MutableStateFlow(
        ContactScreenState(
            isChatButtonVisible = !arguments.isFromChat,
            areFriendsShown = peerId in 1..<CHAT_PEER_ID_START
        )
    )
    val screenState: StateFlow<ContactScreenState> = _screenState.asStateFlow()

    private var convo: VkConvo? = VkMemoryCache.getConvo(peerId)
    private var user: VkUser? = VkMemoryCache.getUser(peerId)
    private var isMuteRequested = false
    private var isBlacklistRequested = false
    private var isFriendRequested = false

    init {
        syncState()
        eventsHandler.onChatMuteChange { event ->
            if (event.peerId == peerId) setMuted(event.isMuted)
        }
        loadConvo()
        if (peerId in 1..<CHAT_PEER_ID_START) loadUser()
    }

    fun onFileClicked(file: VkFileDomain) {
        viewModelScope.launch { documentOpener.open(file) }
    }

    fun onMuteClicked() {
        val wasMuted = _screenState.value.isMuted ?: return
        if (isMuteRequested) return
        isMuteRequested = true

        setMuted(!wasMuted)
        accountUseCase.setMuted(peerId = peerId, isMuted = !wasMuted)
            .listenValue(viewModelScope) { state ->
                state.processState(
                    any = { isMuteRequested = false },
                    error = {
                        setMuted(wasMuted)
                        Toast.makeText(
                            applicationContext,
                            R.string.contact_mute_failed,
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    success = {
                        // The chat list and the open chat show it too
                        eventsHandler.handleEvents(
                            listOf(LongPollParsedEvent.ChatMuteChanged(peerId, !wasMuted))
                        )
                    }
                )
            }
    }

    /** Unlike the mute button, waits for the answer: a wrong mark here would mislead. */
    fun onBlacklistClicked() {
        val isBlacklisted = !(_screenState.value.isBlacklisted ?: return)
        if (isBlacklistRequested) return
        isBlacklistRequested = true

        accountUseCase.setBlacklisted(userId = peerId, isBlacklisted = isBlacklisted)
            .listenValue(viewModelScope) { state ->
                state.processState(
                    any = { isBlacklistRequested = false },
                    error = {
                        Toast.makeText(
                            applicationContext,
                            R.string.contact_blacklist_failed,
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    success = {
                        // VK takes a blocked person out of the friends
                        updateUser { it.copy(isBlacklisted = isBlacklisted, friendStatus = null) }
                        if (!isBlacklisted) loadUser()
                    }
                )
            }
    }

    /** Adds a friend, or deletes one or the request sent. */
    fun onFriendClicked() {
        val isFriend = when (_screenState.value.friendStatus ?: return) {
            FriendStatus.NONE, FriendStatus.REQUEST_RECEIVED -> true
            FriendStatus.REQUEST_SENT, FriendStatus.FRIEND -> false
        }
        if (isFriendRequested) return
        isFriendRequested = true

        friendsUseCase.setFriend(userId = peerId, isFriend = isFriend)
            .listenValue(viewModelScope) { state ->
                state.processState(
                    any = { isFriendRequested = false },
                    error = {
                        Toast.makeText(
                            applicationContext,
                            R.string.contact_friend_failed,
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    success = { status -> updateUser { it.copy(friendStatus = status) } }
                )
            }
    }

    private fun updateUser(change: (VkUser) -> VkUser) {
        user = user?.let(change)?.also { VkMemoryCache[it.id] = it }
        syncState()
    }

    private fun setMuted(isMuted: Boolean) {
        convo = convo?.copy(isMuted = isMuted)
        syncState()
    }

    private fun loadConvo() {
        loadConvosByIdUseCase(
            peerIds = listOf(peerId),
            extended = true,
            fields = VkConstants.ALL_FIELDS
        ).listenValue(viewModelScope) { state ->
            state.processState(
                // The header stays with what is known, the attachments show the error
                error = {},
                success = { convos ->
                    convo = convos.firstOrNull() ?: return@listenValue
                    syncState()
                }
            )
        }
    }

    private fun loadUser() {
        loadUserByIdUseCase(
            userId = peerId,
            fields = "${VkConstants.USER_FIELDS},contacts,blacklisted_by_me," +
                    "friend_status,can_send_friend_request"
        ).listenValue(viewModelScope) { state ->
            state.processState(
                error = {},
                success = { loaded ->
                    user = loaded ?: return@listenValue
                    syncState()
                }
            )
        }
    }

    private fun syncState() {
        val resources = resourceProvider.resources
        val user = user ?: convo?.user
        val group = convo?.group
        val isSelf = peerId == UserConfig.userId

        val isBlacklisted = if (isSelf) null else user?.isBlacklisted

        // Someone the user has never written to may have no chat yet
        val source = convo?.copy(user = user)

        _screenState.setValue { old ->
            old.copy(
                title = source?.extractTitle(
                    useContactName = AppSettings.General.useContactNames,
                    resources = resources
                ) ?: user?.fullName.orEmpty(),
                avatar = source?.extractAvatar()
                    ?: user?.photo(200)?.let(UiImage::Url)
                    ?: old.avatar,
                screenName = (user?.screenName ?: group?.screenName)?.takeIf { it.isNotBlank() },
                status = when {
                    isSelf -> null
                    isBlacklisted == true -> resources.getString(R.string.contact_blacklisted)
                    user != null -> user.formatStatus(resources)
                    else -> (convo?.membersCount ?: group?.membersCount)?.let { count ->
                        resources.getString(R.string.contact_members, count)
                    }
                },
                isOnline = !isSelf && isBlacklisted != true && user?.onlineStatus?.isOnline() == true,
                phone = user?.mobilePhone?.trim()?.takeIf { dialablePhone(it) != null },
                profileUrl = when {
                    peerId >= CHAT_PEER_ID_START -> null
                    peerId > 0 -> "https://vk.com/id$peerId"
                    else -> "https://vk.com/club${-peerId}"
                },
                isMuted = if (isSelf) null else convo?.isMuted,
                isBlacklisted = isBlacklisted,
                friendStatus = user?.friendStatus?.takeIf { !isSelf && isBlacklisted != true }
            )
        }
    }

    private companion object {
        const val CHAT_PEER_ID_START = 2_000_000_000L
    }
}
