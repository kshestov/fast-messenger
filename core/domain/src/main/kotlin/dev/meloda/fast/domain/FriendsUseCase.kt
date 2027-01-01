package dev.meloda.fast.domain

import dev.meloda.fast.data.State
import dev.meloda.fast.model.FriendsInfo
import dev.meloda.fast.model.api.domain.FriendStatus
import dev.meloda.fast.model.api.domain.VkUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow

interface FriendsUseCase {

    /** Friends added and deleted in the app. */
    val friendChanges: SharedFlow<FriendChange>

    fun getAllFriends(
        order: String = "hints",
        count: Int?,
        offset: Int?
    ): Flow<State<FriendsInfo>>

    fun getFriends(
        order: String = "hints",
        count: Int?,
        offset: Int?
    ): Flow<State<List<VkUser>>>

    /** Everyone in the friends of [userId], sorted by name. */
    fun getFriendsOf(userId: Long): Flow<State<List<VkUser>>>

    fun getOnlineFriends(
        count: Int?,
        offset: Int?
    ): Flow<State<List<Long>>>

    /**
     * Sends or accepts a request, or else deletes the friend or the request sent.
     *
     * @return what the user has become.
     */
    fun setFriend(userId: Long, isFriend: Boolean): Flow<State<FriendStatus>>

    suspend fun storeUsers(users: List<VkUser>)
}

data class FriendChange(val userId: Long, val isFriend: Boolean)
