package dev.meloda.fast.data.api.videos

import com.slack.eithernet.ApiResult
import dev.meloda.fast.model.api.responses.VideoMessageShapesResponse
import dev.meloda.fast.model.api.responses.VideoMessageUploadInfoResponse
import dev.meloda.fast.model.api.responses.VideosSaveResponse
import dev.meloda.fast.model.api.responses.VideosUploadResponse
import dev.meloda.fast.network.RestApiErrorDomain
import dev.meloda.fast.network.mapApiDefault
import dev.meloda.fast.network.mapDefault
import dev.meloda.fast.network.service.videos.VideosService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File

class VideosRepository(
    private val videosService: VideosService
) {

    /**
     * Creates a video for a message and returns where to upload it.
     * A private video is reachable only through the message it is sent in.
     */
    suspend fun saveForMessage(
        name: String
    ): ApiResult<VideosSaveResponse, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        videosService.save(
            mapOf(
                "name" to name,
                "is_private" to "1",
                "wallpost" to "0"
            )
        ).mapApiDefault()
    }

    /** `client_version` 0 asks for all of them, not only for the new ones. */
    suspend fun getVideoMessageShapes(): ApiResult<VideoMessageShapesResponse, RestApiErrorDomain> =
        withContext(Dispatchers.IO) {
            videosService.getVideoMessageShapes(mapOf("client_version" to "0")).mapApiDefault()
        }

    /** Creates a video message and returns where to upload it. VK doesn't document this method. */
    suspend fun getVideoMessageUploadInfo(
        shapeId: Long
    ): ApiResult<VideoMessageUploadInfoResponse, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        videosService.getVideoMessageUploadInfo(
            mapOf("shape_id" to shapeId.toString())
        ).mapApiDefault()
    }

    suspend fun upload(
        url: String,
        file: File,
        fileName: String,
        mimeType: String?
    ): ApiResult<VideosUploadResponse, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        val body = file.asRequestBody((mimeType ?: "video/*").toMediaTypeOrNull())
        val part = MultipartBody.Part.createFormData("video_file", fileName, body)
        videosService.upload(url, part).mapDefault()
    }
}
