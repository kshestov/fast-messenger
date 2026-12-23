package dev.meloda.fast.model.api.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import dev.meloda.fast.model.api.domain.VkWallDomain

@JsonClass(generateAdapter = true)
data class VkWallData(
    @Json(name = "id") val id: Long,
    @Json(name = "from_id") val from_id: Long,
    @Json(name = "owner_id") val owner_id: Long? = null,
    @Json(name = "to_id") val to_id: Long? = null,
    @Json(name = "date") val date: Int,
    @Json(name = "text") val text: String? = null,
    @Json(name = "attachments") val attachments: List<VkAttachmentItemData>? = null,
    @Json(name = "copy_history") val copy_history: List<VkWallData>? = null,
    @Json(name = "from") val from: From? = null,
    @Json(name = "comments") val comments: Comments? = null,
    @Json(name = "likes") val likes: Likes? = null,
    @Json(name = "reposts") val reposts: Reposts? = null,
    @Json(name = "views") val views: Views? = null,
    @Json(name = "is_favorite") val is_favorite: Boolean = false,
    @Json(name = "access_key") val access_key: String? = null
) {

    /** The author: a group has a name, a user has first and last names. */
    @JsonClass(generateAdapter = true)
    data class From(
        @Json(name = "name") val name: String? = null,
        @Json(name = "first_name") val firstName: String? = null,
        @Json(name = "last_name") val lastName: String? = null,
        @Json(name = "photo_100") val photo100: String? = null,
        @Json(name = "photo_base") val photoBase: String? = null
    )

    @JsonClass(generateAdapter = true)
    data class Comments(val count: Int)

    @JsonClass(generateAdapter = true)
    data class Likes(val count: Int)

    @JsonClass(generateAdapter = true)
    data class Reposts(val count: Int)

    @JsonClass(generateAdapter = true)
    data class Views(val count: Int)

    fun toDomain(): VkWallDomain = VkWallDomain(
        id = id,
        fromId = from_id,
        ownerId = owner_id ?: to_id ?: from_id,
        date = date,
        text = text.orEmpty(),
        attachments = attachments.orEmpty().map(VkAttachmentItemData::toDomain),
        fromName = from?.name ?: listOfNotNull(from?.firstName, from?.lastName)
            .joinToString(" ").ifBlank { null },
        fromPhotoBase = from?.photoBase,
        fromPhoto100 = from?.photo100,
        repost = copy_history?.firstOrNull()?.toDomain(),
        comments = comments?.count,
        likes = likes?.count,
        reposts = reposts?.count,
        views = views?.count,
        isFavorite = is_favorite,
        accessKey = access_key
    )
}
