package dev.meloda.fast.model.api.responses

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class VideosSaveResponse(
    @Json(name = "access_key") val accessKey: String?,
    @Json(name = "description") val description: String?,
    @Json(name = "owner_id") val ownerid: Long,
    @Json(name = "title") val title: String?,
    @Json(name = "upload_url") val uploadUrl: String,
    @Json(name = "video_id") val videoid: Long
)

/** Upload server answer; VK reports a failed upload with `error`. */
@JsonClass(generateAdapter = true)
data class VideosUploadResponse(
    @Json(name = "video_hash") val hash: String?,
    @Json(name = "size") val size: Long?,
    @Json(name = "owner_id") val ownerid: Long?,
    @Json(name = "video_id") val videoid: Long?,
    @Json(name = "error") val error: String?
)

/** The shapes a video message can have; every client cuts the square video by its shape. */
@JsonClass(generateAdapter = true)
data class VideoMessageShapesResponse(
    @Json(name = "shapes") val shapes: List<Shape>?,
    @Json(name = "shape_orders") val order: List<Long>?
) {

    @JsonClass(generateAdapter = true)
    data class Shape(
        @Json(name = "id") val id: Long
    )

    /** The one VK's own apps offer first. */
    val defaultShapeId: Long?
        get() {
            val ids = shapes.orEmpty().map(Shape::id)
            return order.orEmpty().firstOrNull { it in ids } ?: ids.firstOrNull()
        }
}

@JsonClass(generateAdapter = true)
data class VideoMessageUploadInfoResponse(
    @Json(name = "upload_url") val uploadUrl: String,
    @Json(name = "video_id") val videoId: Long,
    @Json(name = "owner_id") val ownerId: Long,
    @Json(name = "access_key") val accessKey: String?
)
