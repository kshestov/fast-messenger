package dev.meloda.fast.model.api.data

import dev.meloda.fast.model.api.domain.VkStoryDomain
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class VkStoryData(
    val id: Long,
    val owner_id: Long,
    val access_key: String?,
    val can_comment: Int?,
    val can_reply: Int?,
    val can_like: Boolean?,
    val can_share: Int?,
    val can_hide: Int?,
    val date: Int?,
    val expires_at: Int?,
    val is_expired: Boolean?,
    val is_deleted: Boolean?,
    val is_ads: Boolean?,
    val photo: VkPhotoData?,
    val video: Video?,
    val replies: Replies?,
    val is_one_time: Boolean?,
    val track_code: String?,
    val type: String?,
    val views: Int?,
    val likes_count: Int?,
    val is_restricted: Boolean?,
) : VkAttachmentData {

    @JsonClass(generateAdapter = true)
    data class Replies(
        val count: Int?,
        val new: Int?
    )

    /** Only what the preview needs: the video of a story has fewer fields than a usual one. */
    @JsonClass(generateAdapter = true)
    data class Video(
        val first_frame: List<Image>?,
        val image: List<Image>?
    )

    @JsonClass(generateAdapter = true)
    data class Image(
        val url: String?,
        val width: Int?
    )

    fun toDomain() = VkStoryDomain(
        id = id,
        ownerId = owner_id,
        date = date ?: 0,
        photo = photo?.toDomain(),
        videoPreviewUrl = (video?.first_frame.orEmpty() + video?.image.orEmpty())
            .filter { !it.url.isNullOrBlank() }
            .maxByOrNull { it.width ?: 0 }
            ?.url,
        isUnavailable = is_expired == true || is_deleted == true || is_restricted == true
    )
}
