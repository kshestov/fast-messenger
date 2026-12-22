package dev.meloda.fast.data.api.photos

import com.slack.eithernet.ApiResult
import dev.meloda.fast.model.api.data.VkPhotoData
import dev.meloda.fast.model.api.requests.PhotosSaveMessagePhotoRequest
import dev.meloda.fast.model.api.responses.PhotosGetMessagesUploadServerResponse
import dev.meloda.fast.model.api.responses.PhotosUploadPhotoResponse
import dev.meloda.fast.network.RestApiErrorDomain
import dev.meloda.fast.network.mapApiDefault
import dev.meloda.fast.network.mapDefault
import dev.meloda.fast.network.service.photos.PhotosService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File

class PhotosRepository(
    private val photosService: PhotosService
) {

    suspend fun getMessagesUploadServer(
        peerId: Long
    ): ApiResult<PhotosGetMessagesUploadServerResponse, RestApiErrorDomain> =
        withContext(Dispatchers.IO) {
            photosService.getUploadServer(mapOf("peer_id" to peerId.toString())).mapApiDefault()
        }

    suspend fun uploadPhoto(
        url: String,
        file: File,
        fileName: String,
        mimeType: String?
    ): ApiResult<PhotosUploadPhotoResponse, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        val body = file.asRequestBody((mimeType ?: "image/*").toMediaTypeOrNull())
        val part = MultipartBody.Part.createFormData("photo", fileName, body)
        photosService.upload(url, part).mapDefault()
    }

    suspend fun saveMessagePhoto(
        request: PhotosSaveMessagePhotoRequest
    ): ApiResult<List<VkPhotoData>, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        photosService.save(request.map).mapApiDefault()
    }
}
