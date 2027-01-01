package dev.meloda.fast.data.api.friends

import com.slack.eithernet.ApiResult
import com.slack.eithernet.successOrElse
import dev.meloda.fast.common.VkConstants
import dev.meloda.fast.data.VkMemoryCache
import dev.meloda.fast.database.dao.UserDao
import dev.meloda.fast.model.FriendsInfo
import dev.meloda.fast.model.api.data.VkContactData
import dev.meloda.fast.model.api.data.VkUserData
import dev.meloda.fast.model.api.domain.FriendStatus
import dev.meloda.fast.model.api.domain.VkUser
import dev.meloda.fast.model.api.domain.asEntity
import dev.meloda.fast.model.api.requests.GetFriendsRequest
import dev.meloda.fast.model.api.requests.GetOnlineFriendsRequest
import dev.meloda.fast.network.RestApiErrorDomain
import dev.meloda.fast.network.mapApiDefault
import dev.meloda.fast.network.mapApiResult
import dev.meloda.fast.network.service.friends.FriendsService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext

class FriendsRepositoryImpl(
    private val service: FriendsService,
    private val dao: UserDao
) : FriendsRepository {

    override suspend fun getAllFriends(
        order: String,
        count: Int?,
        offset: Int?
    ): ApiResult<FriendsInfo, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        val friends = async { getFriends(order, count, offset) }.await()
            .successOrElse { failure ->
                return@withContext failure
            }

        val onlineFriends = async { getOnlineFriends(count, offset) }.await()
            .successOrElse { failure ->
                return@withContext failure
            }

        ApiResult.success(FriendsInfo(friends, onlineFriends))
    }

    override suspend fun getFriends(
        order: String,
        count: Int?,
        offset: Int?
    ): ApiResult<List<VkUser>, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        val requestModel = GetFriendsRequest(
            order = order,
            count = count,
            offset = offset,
            fields = VkConstants.USER_FIELDS,
            extended = true
        )
        service.getFriends(requestModel.map).mapApiResult(
            successMapper = { apiResponse ->
                val response = apiResponse.requireResponse()

                val users = response.items.map(VkUserData::mapToDomain)
                val contactsList = response.contacts.orEmpty().map(VkContactData::mapToDomain)

                VkMemoryCache.appendUsers(users)
                VkMemoryCache.appendContacts(contactsList)

                users
            },
            errorMapper = { error -> error?.toDomain() }
        )
    }

    override suspend fun getFriendsOf(
        userId: Long
    ): ApiResult<List<VkUser>, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        val friends = mutableListOf<VkUser>()

        do {
            val requestModel = GetFriendsRequest(
                order = "name",
                count = MAX_FRIENDS_PER_REQUEST,
                offset = friends.size,
                fields = VkConstants.USER_FIELDS,
                extended = null,
                userId = userId
            )
            val page = service.getFriends(requestModel.map).mapApiResult(
                successMapper = { it.requireResponse().items.map(VkUserData::mapToDomain) },
                errorMapper = { error -> error?.toDomain() }
            ).successOrElse { failure -> return@withContext failure }

            friends += page
        } while (page.size == MAX_FRIENDS_PER_REQUEST)

        // Their cards open with a name and a photo at once. More can be known about someone
        // who is in the cache already.
        VkMemoryCache.appendUsers(friends.filter { VkMemoryCache.getUser(it.id) == null })

        ApiResult.success(friends.distinctBy(VkUser::id))
    }

    override suspend fun getOnlineFriends(
        count: Int?,
        offset: Int?
    ): ApiResult<List<Long>, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        val requestModel = GetOnlineFriendsRequest(
            order = "hints",
            count = count,
            offset = offset,
        )

        service.getOnlineFriends(requestModel.map).mapApiDefault()
    }

    override suspend fun addFriend(
        userId: Long
    ): ApiResult<FriendStatus, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        service.add(mapOf("user_id" to userId.toString())).mapApiResult(
            successMapper = { response ->
                if (response.requireResponse() == REQUEST_ACCEPTED) FriendStatus.FRIEND
                else FriendStatus.REQUEST_SENT
            },
            errorMapper = { error -> error?.toDomain() }
        )
    }

    override suspend fun deleteFriend(
        userId: Long
    ): ApiResult<FriendStatus, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        service.delete(mapOf("user_id" to userId.toString())).mapApiResult(
            successMapper = { response ->
                response.requireResponse()
                FriendStatus.NONE
            },
            errorMapper = { error -> error?.toDomain() }
        )
    }

    override suspend fun storeUsers(users: List<VkUser>) = withContext(Dispatchers.IO) {
        dao.insertAll(users.map(VkUser::asEntity))
    }

    private companion object {
        // Limit of friends.get.
        const val MAX_FRIENDS_PER_REQUEST = 5000

        // Answer of friends.add; the other ones mean that a request was sent.
        const val REQUEST_ACCEPTED = 2
    }
}
