package dev.meloda.fast.model.api.domain

import dev.meloda.fast.model.api.data.AttachmentType

data class VkWallDomain(
    val id: Long,
    val fromId: Long,
    val ownerId: Long,
    val date: Int,
    val text: String,
    val attachments: List<VkAttachment>,
    /** Group name or user's full name, when VK sent the author along. */
    val fromName: String?,
    val fromPhotoBase: String?,
    val fromPhoto100: String?,
    /** The post this one reposts. */
    val repost: VkWallDomain?,
    val comments: Int?,
    val likes: Int?,
    val reposts: Int?,
    val views: Int?,
    val isFavorite: Boolean,
    val accessKey: String?
) : VkAttachment {

    override val type: AttachmentType = AttachmentType.WALL

    /** Author avatar URL with the given side in pixels. */
    fun fromPhotoUrl(size: Int): String? = resolvePhotoUrl(fromPhotoBase, size, fromPhoto100)

    /** Link to the post on the VK website. */
    val url: String
        get() = "https://vk.com/wall${ownerId}_$id" + accessKey?.let { "?access_key=$it" }.orEmpty()
}
