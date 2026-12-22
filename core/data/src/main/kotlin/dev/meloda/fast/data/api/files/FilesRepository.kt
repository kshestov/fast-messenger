package dev.meloda.fast.data.api.files

import com.slack.eithernet.ApiResult
import dev.meloda.fast.model.api.responses.FilesGetMessagesUploadServerResponse
import dev.meloda.fast.model.api.responses.FilesSaveFileResponse
import dev.meloda.fast.model.api.responses.FilesUploadFileResponse
import dev.meloda.fast.network.RestApiErrorDomain
import dev.meloda.fast.network.mapApiDefault
import dev.meloda.fast.network.mapDefault
import dev.meloda.fast.network.service.files.FilesService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File

class FilesRepository(
    private val filesService: FilesService
) {

    enum class FileType(val value: String) {
        DOC("doc"),
        AUDIO_MESSAGE("audio_message")
    }

    suspend fun getMessagesUploadServer(
        peerId: Long,
        type: FileType
    ): ApiResult<FilesGetMessagesUploadServerResponse, RestApiErrorDomain> =
        withContext(Dispatchers.IO) {
            filesService.getUploadServer(
                mapOf(
                    "peer_id" to peerId.toString(),
                    "type" to type.value
                )
            ).mapApiDefault()
        }

    suspend fun uploadFile(
        url: String,
        file: File,
        fileName: String,
        mimeType: String?
    ): ApiResult<FilesUploadFileResponse, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        val body = file.asRequestBody(mimeType?.toMediaTypeOrNull())
        val part = MultipartBody.Part.createFormData("file", fileName, body)
        filesService.upload(url, part).mapDefault()
    }

    suspend fun saveMessageFile(
        file: String,
        title: String?
    ): ApiResult<FilesSaveFileResponse, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        filesService.save(
            buildMap {
                put("file", file)
                title?.let { put("title", it) }
            }
        ).mapApiDefault()
    }
}
