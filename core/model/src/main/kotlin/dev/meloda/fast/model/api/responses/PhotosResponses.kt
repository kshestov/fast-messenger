package dev.meloda.fast.model.api.responses

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class PhotosGetMessagesUploadServerResponse(
    @Json(name = "album_id")
    val albumid: Long,
    @Json(name = "upload_url")
    val uploadUrl: String
)

/**
 * Upload server answer. VK reports a failed upload with an empty `photo` ("[]")
 * or with `error`.
 */
@JsonClass(generateAdapter = true)
data class PhotosUploadPhotoResponse(
    @Json(name = "server") val server: Int?,
    @Json(name = "photo") val photo: String?,
    @Json(name = "hash") val hash: String?,
    @Json(name = "error") val error: String?
)
