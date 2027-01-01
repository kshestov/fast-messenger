package dev.meloda.fast.data.api.friends

import dev.meloda.fast.model.FriendsInfo
import dev.meloda.fast.model.api.domain.FriendStatus
import dev.meloda.fast.model.api.domain.VkUser
import dev.meloda.fast.network.RestApiErrorDomain
import com.slack.eithernet.ApiResult

interface FriendsRepository {

    suspend fun getAllFriends(
        order: String,
        count: Int?,
        offset: Int?
    ): ApiResult<FriendsInfo, RestApiErrorDomain>

    suspend fun getFriends(
        order: String,
        count: Int?,
        offset: Int?
    ): ApiResult<List<VkUser>, RestApiErrorDomain>

    /** Everyone in the friends of [userId], sorted by name. */
    suspend fun getFriendsOf(userId: Long): ApiResult<List<VkUser>, RestApiErrorDomain>

    suspend fun getOnlineFriends(
        count: Int?,
        offset: Int?
    ): ApiResult<List<Long>, RestApiErrorDomain>

    /**
     * Sends a request or accepts the one received.
     *
     * @return what the user has become.
     */
    suspend fun addFriend(userId: Long): ApiResult<FriendStatus, RestApiErrorDomain>

    /** Deletes a friend or takes back the request sent. */
    suspend fun deleteFriend(userId: Long): ApiResult<FriendStatus, RestApiErrorDomain>

    suspend fun storeUsers(users: List<VkUser>)
}
