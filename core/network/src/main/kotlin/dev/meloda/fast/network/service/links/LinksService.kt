package dev.meloda.fast.network.service.links

import com.slack.eithernet.ApiResult
import dev.meloda.fast.model.api.responses.ParseLinksResponse
import dev.meloda.fast.network.ApiResponse
import dev.meloda.fast.network.RestApiError
import retrofit2.http.FieldMap
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST

interface LinksService {

    @FormUrlEncoded
    @POST(LinksUrls.PARSE)
    suspend fun parse(
        @FieldMap params: Map<String, String>
    ): ApiResult<ApiResponse<ParseLinksResponse>, RestApiError>
}
