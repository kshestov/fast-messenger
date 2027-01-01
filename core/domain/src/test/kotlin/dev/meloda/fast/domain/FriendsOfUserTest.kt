package dev.meloda.fast.domain

import com.slack.eithernet.ApiResult
import com.squareup.moshi.Moshi
import dev.meloda.fast.data.VkMemoryCache
import dev.meloda.fast.data.api.friends.FriendsRepositoryImpl
import dev.meloda.fast.database.dao.UserDao
import dev.meloda.fast.model.api.data.VkUserData
import dev.meloda.fast.model.api.domain.VkUser
import dev.meloda.fast.model.api.responses.DeleteFriendResponse
import dev.meloda.fast.model.api.responses.GetFriendsResponse
import dev.meloda.fast.model.database.VkUserEntity
import dev.meloda.fast.network.ApiResponse
import dev.meloda.fast.network.RestApiError
import dev.meloda.fast.network.service.friends.FriendsService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class FriendsOfUserTest {

    private val requests = mutableListOf<Map<String, String>>()

    private fun load(count: Int): List<VkUser> {
        val all = List(count) {
            VkUserData(
                id = it + 1L, firstName = "Name", lastName = "", sex = null, photo50 = null,
                photo100 = null, photo200 = null, photo400Orig = null, photoBase = null,
                onlineInfo = null, lastSeen = null, birthday = null
            )
        }
        val service = object : FriendsService {
            override suspend fun getFriends(
                params: Map<String, String>
            ): ApiResult<ApiResponse<GetFriendsResponse>, RestApiError> {
                requests += params
                val page = all.drop(params.getValue("offset").toInt())
                    .take(params.getValue("count").toInt())
                return ApiResult.success(
                    ApiResponse(response = GetFriendsResponse(count, page, null), error = null)
                )
            }

            override suspend fun getOnlineFriends(
                params: Map<String, String>
            ): ApiResult<ApiResponse<List<Long>>, RestApiError> = error("Not used")

            override suspend fun add(
                params: Map<String, String>
            ): ApiResult<ApiResponse<Int>, RestApiError> = error("Not used")

            override suspend fun delete(
                params: Map<String, String>
            ): ApiResult<ApiResponse<DeleteFriendResponse>, RestApiError> = error("Not used")
        }
        val result = runBlocking { FriendsRepositoryImpl(service, UnusedDao).getFriendsOf(42) }
        return (result as ApiResult.Success).value
    }

    @Test
    fun `a short list takes one request about the right person`() {
        assertEquals(3, load(3).size)
        assertEquals(1, requests.size)
        assertEquals("42", requests.single()["user_id"])
    }

    @Test
    fun `new people get into the cache and known ones stay as they are`() {
        val known = load(1).single().copy(isBlacklisted = true)
        VkMemoryCache[1] = known
        load(2)
        assertEquals(known, VkMemoryCache.getUser(1))
        assertEquals(2L, VkMemoryCache.getUser(2)?.id)
    }

    @Test
    fun `a list over the limit is loaded whole`() {
        assertEquals((1L..5003L).toList(), load(5003).map(VkUser::id))
        assertEquals(listOf("0", "5000"), requests.map { it["offset"] })
    }

    @Test
    fun `a deleted user does not break the list`() {
        val response = Moshi.Builder().build().adapter(GetFriendsResponse::class.java).fromJson(
            """{"count":1,"items":[{"id":7,"first_name":"DELETED","last_name":"",
               "deactivated":"deleted","photo_50":"https://vk.com/images/deactivated_50.png"}]}"""
        )!!
        assertEquals(listOf(7L), response.items.map { it.mapToDomain().id })
    }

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
