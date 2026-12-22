package dev.meloda.fast.data.api.videos

import com.slack.eithernet.ApiResult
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
