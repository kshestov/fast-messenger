package dev.meloda.fast.network.service.videos

import com.slack.eithernet.ApiResult
import dev.meloda.fast.model.api.responses.VideoMessageShapesResponse
import dev.meloda.fast.model.api.responses.VideoMessageUploadInfoResponse
import dev.meloda.fast.model.api.responses.VideosSaveResponse
import dev.meloda.fast.model.api.responses.VideosUploadResponse
import dev.meloda.fast.network.ApiResponse
import dev.meloda.fast.network.RestApiError
import okhttp3.MultipartBody
import retrofit2.http.FieldMap
import retrofit2.http.FormUrlEncoded
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Url

interface VideosService {

    @FormUrlEncoded
    @POST(VideosUrls.SAVE)
    suspend fun save(
        @FieldMap map: Map<String, String>
    ): ApiResult<ApiResponse<VideosSaveResponse>, RestApiError>

    @FormUrlEncoded
    @POST(VideosUrls.GET_VIDEO_MESSAGE_SHAPES)
    suspend fun getVideoMessageShapes(
        @FieldMap map: Map<String, String>
    ): ApiResult<ApiResponse<VideoMessageShapesResponse>, RestApiError>

    @FormUrlEncoded
    @POST(VideosUrls.GET_VIDEO_MESSAGE_UPLOAD_INFO)
    suspend fun getVideoMessageUploadInfo(
        @FieldMap map: Map<String, String>
    ): ApiResult<ApiResponse<VideoMessageUploadInfoResponse>, RestApiError>

    @Multipart
    @POST
    suspend fun upload(
        @Url url: String,
        @Part file: MultipartBody.Part
    ): ApiResult<VideosUploadResponse, RestApiError>
}
