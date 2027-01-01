package dev.meloda.fast.domain

import com.slack.eithernet.ApiResult
import com.squareup.moshi.Moshi
import dev.meloda.fast.data.State
import dev.meloda.fast.data.api.friends.FriendsRepository
import dev.meloda.fast.data.api.friends.FriendsRepositoryImpl
import dev.meloda.fast.database.dao.UserDao
import dev.meloda.fast.model.api.data.VkUserData
import dev.meloda.fast.model.api.domain.FriendStatus
import dev.meloda.fast.model.api.responses.DeleteFriendResponse
import dev.meloda.fast.model.api.responses.GetFriendsResponse
import dev.meloda.fast.model.database.VkUserEntity
import dev.meloda.fast.network.ApiResponse
import dev.meloda.fast.network.RestApiError
import dev.meloda.fast.network.service.friends.FriendsService
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class SetFriendTest {

    private val moshi = Moshi.Builder().build()
    private val requests = mutableListOf<String>()
    private var addAnswer: ApiResult<ApiResponse<Int>, RestApiError> = answer(1)

    private val service = object : FriendsService {
        override suspend fun add(
            params: Map<String, String>
        ): ApiResult<ApiResponse<Int>, RestApiError> {
            requests += "add $params"
            return addAnswer
        }

        override suspend fun delete(
            params: Map<String, String>
        ): ApiResult<ApiResponse<DeleteFriendResponse>, RestApiError> {
            requests += "delete $params"
            return answer(
                moshi.adapter(DeleteFriendResponse::class.java)
                    .fromJson("""{"success":1,"friend_deleted":1}""")!!
            )
        }

        override suspend fun getFriends(
            params: Map<String, String>
        ): ApiResult<ApiResponse<GetFriendsResponse>, RestApiError> = error("Not used")

        override suspend fun getOnlineFriends(
            params: Map<String, String>
        ): ApiResult<ApiResponse<List<Long>>, RestApiError> = error("Not used")
    }

    private fun <T : Any> answer(value: T): ApiResult<ApiResponse<T>, RestApiError> =
        ApiResult.success(ApiResponse(response = value, error = null))

    /** The last state and the changes the other screens were told about. */
    private fun set(isFriend: Boolean): Pair<State<FriendStatus>, List<FriendChange>> =
        runBlocking {
            val repository: FriendsRepository = FriendsRepositoryImpl(service, UnusedDao)
            val useCase = FriendsUseCaseImpl(repository)
            val changes = mutableListOf<FriendChange>()
            val listener = launch(Dispatchers.Unconfined, CoroutineStart.UNDISPATCHED) {
                useCase.friendChanges.collect(changes::add)
            }
            val state = useCase.setFriend(7, isFriend).toList().last()
            listener.cancel()
            state to changes
        }

    @Test
    fun `a request to a stranger waits for the answer`() {
        val (state, changes) = set(isFriend = true)
        assertEquals(State.Success(FriendStatus.REQUEST_SENT), state)
        assertEquals(listOf(FriendChange(7, isFriend = false)), changes)
        assertEquals(listOf("add {user_id=7}"), requests)
    }

    @Test
    fun `someone who has asked first becomes a friend at once`() {
        addAnswer = answer(2)
        val (state, changes) = set(isFriend = true)
        assertEquals(State.Success(FriendStatus.FRIEND), state)
        assertEquals(listOf(FriendChange(7, isFriend = true)), changes)
    }

    @Test
    fun `a friend is deleted`() {
        val (state, changes) = set(isFriend = false)
        assertEquals(State.Success(FriendStatus.NONE), state)
        assertEquals(listOf(FriendChange(7, isFriend = false)), changes)
        assertEquals(listOf("delete {user_id=7}"), requests)
    }

    @Test
    fun `a failure changes nothing`() {
        addAnswer = ApiResult.networkFailure(IOException())
        val (state, changes) = set(isFriend = true)
        assertTrue(state is State.Error)
        assertEquals(emptyList<FriendChange>(), changes)
    }

    @Test
    fun `the status comes from the profile`() {
        assertEquals(FriendStatus.NONE, status("\"friend_status\":0,\"can_send_friend_request\":1"))
        assertEquals(FriendStatus.REQUEST_SENT, status("\"friend_status\":1"))
        assertEquals(FriendStatus.REQUEST_RECEIVED, status("\"friend_status\":2"))
        // A friend can be deleted whether or not they take requests
        assertEquals(FriendStatus.FRIEND, status("\"friend_status\":3,\"can_send_friend_request\":0"))
        assertNull(status("\"friend_status\":0,\"can_send_friend_request\":0"))
        assertNull(status("\"sex\":1"))
    }

    private fun status(fields: String): FriendStatus? = moshi.adapter(VkUserData::class.java)
        .fromJson("""{"id":7,"first_name":"Anna","last_name":"",$fields}""")!!
        .mapToDomain().friendStatus

    private object UnusedDao : UserDao() {
        override suspend fun getAll(): List<VkUserEntity> = error("Not used")
        override suspend fun getAllByIds(ids: List<Long>): List<VkUserEntity> = error("Not used")
        override suspend fun deleteByIds(ids: List<Long>): Int = error("Not used")
        override suspend fun insertAll(values: List<VkUserEntity>) = error("Not used")
        override suspend fun insert(value: VkUserEntity) = error("Not used")
        override suspend fun delete(value: VkUserEntity): Int = error("Not used")
        override suspend fun deleteAll(values: List<VkUserEntity>): Int = error("Not used")
    }
}
