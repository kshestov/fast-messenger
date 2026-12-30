package dev.meloda.fast.domain

import com.slack.eithernet.ApiResult
import dev.meloda.fast.data.State
import dev.meloda.fast.data.api.files.FilesRepository
import dev.meloda.fast.data.api.photos.PhotosRepository
import dev.meloda.fast.data.api.videos.VideosRepository
import dev.meloda.fast.data.mapToState
import dev.meloda.fast.model.api.domain.VkAudioMessageDomain
import dev.meloda.fast.model.api.domain.VkFileDomain
import dev.meloda.fast.model.api.domain.VkPhotoDomain
import dev.meloda.fast.model.api.domain.VkVideoDomain
import dev.meloda.fast.model.api.domain.VkVideoMessageDomain
import dev.meloda.fast.model.api.requests.PhotosSaveMessagePhotoRequest
import dev.meloda.fast.model.api.responses.FilesSaveFileResponse
import dev.meloda.fast.model.api.responses.PhotosUploadPhotoResponse
import dev.meloda.fast.network.RestApiErrorDomain
import dev.meloda.fast.network.VkErrorCode
import java.io.File

/**
 * Uploads a local file to VK so it can be attached to a message.
 *
 * Each upload takes three steps: ask VK for an upload server, send the file there,
 * then save the uploaded file and get the attachment back.
 */
class UploadAttachmentUseCase(
    private val photosRepository: PhotosRepository,
    private val filesRepository: FilesRepository,
    private val videosRepository: VideosRepository
) {

    suspend fun uploadPhoto(
        peerId: Long,
        file: File,
        fileName: String,
        mimeType: String?
    ): State<VkPhotoDomain> = runSteps {
        // The upload server now and then answers 200 with an empty "photo" and no
        // error, about one upload in five; the same file goes through on a retry.
        var attempt = 0
        var uploaded: PhotosUploadPhotoResponse
        while (true) {
            attempt++
            val server = photosRepository.getMessagesUploadServer(peerId).orFail()
            uploaded = photosRepository.uploadPhoto(
                url = server.uploadUrl,
                file = file,
                fileName = fileName,
                mimeType = mimeType
            ).orFail()

            val photo = uploaded.photo
            val accepted = uploaded.server != null && uploaded.hash != null &&
                    !photo.isNullOrBlank() && photo != "[]"
            if (accepted) break

            if (uploaded.error != null || attempt >= PHOTO_UPLOAD_ATTEMPTS) {
                throw StepFailed(uploadError(uploaded.error))
            }
        }

        val photo = uploaded.photo!!

        photosRepository.saveMessagePhoto(
            PhotosSaveMessagePhotoRequest(
                photo = photo,
                server = uploaded.server!!,
                hash = uploaded.hash!!
            )
        ).orFail().firstOrNull()?.toDomain() ?: throw StepFailed(State.UNKNOWN_ERROR)
    }

    suspend fun uploadDocument(
        peerId: Long,
        file: File,
        fileName: String,
        mimeType: String?
    ): State<VkFileDomain> = runSteps {
        uploadFile(peerId, FilesRepository.FileType.DOC, file, fileName, mimeType)
            .file
            ?.toDomain()
            ?: throw StepFailed(State.UNKNOWN_ERROR)
    }

    suspend fun uploadVoiceMessage(
        peerId: Long,
        file: File,
        mimeType: String?
    ): State<VkAudioMessageDomain> = runSteps {
        uploadFile(peerId, FilesRepository.FileType.AUDIO_MESSAGE, file, file.name, mimeType)
            .voiceMessage
            ?.toDomain()
            ?: throw StepFailed(State.UNKNOWN_ERROR)
    }

    private suspend fun uploadFile(
        peerId: Long,
        type: FilesRepository.FileType,
        file: File,
        fileName: String,
        mimeType: String?
    ): FilesSaveFileResponse {
        val server = filesRepository.getMessagesUploadServer(peerId = peerId, type = type).orFail()
        val uploaded = filesRepository.uploadFile(
            url = server.uploadUrl,
            file = file,
            fileName = fileName,
            mimeType = mimeType
        ).orFail()

        val uploadedFile = uploaded.file
            ?: throw StepFailed(uploadError(uploaded.errorDescription ?: uploaded.error))

        return filesRepository.saveMessageFile(file = uploadedFile, title = fileName).orFail()
    }

    /**
     * Video goes the other way round: video.save creates the video first and gives
     * an upload URL, so the attachment is known before the file is sent.
     */
    suspend fun uploadVideo(
        file: File,
        fileName: String,
        mimeType: String?
    ): State<VkVideoDomain> = runSteps {
        val saved = videosRepository.saveForMessage(name = fileName).orFail()
        val uploaded = videosRepository.upload(
            url = saved.uploadUrl,
            file = file,
            fileName = fileName,
            mimeType = mimeType
        ).orFail()

        if (uploaded.error != null || uploaded.videoid == null) {
            throw StepFailed(uploadError(uploaded.error))
        }

        VkVideoDomain(
            id = saved.videoid,
            ownerId = saved.ownerid,
            images = emptyList(),
            firstFrames = null,
            accessKey = saved.accessKey,
            title = saved.title ?: fileName,
            views = 0,
            duration = 0,
            isShortVideo = false
        )
    }

    /**
     * Like [uploadVideo], but the video is created with a shape. The result has no links:
     * VK gives them later, when it has processed the video.
     */
    suspend fun uploadVideoMessage(
        file: File,
        mimeType: String?
    ): State<VkVideoMessageDomain> = runSteps {
        val shapeId = videosRepository.getVideoMessageShapes().orFail().defaultShapeId
            ?: throw StepFailed(State.UNKNOWN_ERROR)
        val created = videosRepository.getVideoMessageUploadInfo(shapeId).orFail()
        val uploaded = videosRepository.upload(
            url = created.uploadUrl,
            file = file,
            fileName = file.name,
            mimeType = mimeType
        ).orFail()

        if (uploaded.error != null) throw StepFailed(uploadError(uploaded.error))

        VkVideoMessageDomain(
            id = created.videoId,
            image = null,
            ownerId = created.ownerId,
            accessKey = created.accessKey
        )
    }

    private companion object {
        const val PHOTO_UPLOAD_ATTEMPTS = 3
    }

    private class StepFailed(val error: State.Error) : Exception()

    private fun <T : Any> ApiResult<T, RestApiErrorDomain>.orFail(): T = when (this) {
        is ApiResult.Success -> value
        else -> throw StepFailed(mapToState() as State.Error)
    }

    private fun uploadError(message: String?): State.Error =
        State.Error.ApiError(
            errorCode = VkErrorCode.UNKNOWN_ERROR,
            errorMessage = message ?: "Upload failed"
        )

    private suspend fun <T> runSteps(block: suspend () -> T): State<T> =
        try {
            State.Success(block())
        } catch (failed: StepFailed) {
            failed.error
        }
}
