package dev.meloda.fast.network.service.polls

import com.slack.eithernet.ApiResult
import dev.meloda.fast.model.api.data.VkPollData
import dev.meloda.fast.network.ApiResponse
import dev.meloda.fast.network.RestApiError
import retrofit2.http.FieldMap
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST

interface PollsService {

    @FormUrlEncoded
    @POST(PollsUrls.GET_BY_ID)
    suspend fun getById(
        @FieldMap params: Map<String, String>
    ): ApiResult<ApiResponse<VkPollData>, RestApiError>

    @FormUrlEncoded
    @POST(PollsUrls.ADD_VOTE)
    suspend fun addVote(
        @FieldMap params: Map<String, String>
    ): ApiResult<ApiResponse<Int>, RestApiError>

    @FormUrlEncoded
    @POST(PollsUrls.DELETE_VOTE)
    suspend fun deleteVote(
        @FieldMap params: Map<String, String>
    ): ApiResult<ApiResponse<Int>, RestApiError>
}
