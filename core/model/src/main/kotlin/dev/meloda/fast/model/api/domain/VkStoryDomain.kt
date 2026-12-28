package dev.meloda.fast.model.api.domain

import dev.meloda.fast.model.api.data.AttachmentType

data class VkStoryDomain(
    val id: Long,
    val ownerId: Long,
    val date: Int,
    val photo: VkPhotoDomain?,
    /** First frame, when the story is a video. */
    val videoPreviewUrl: String? = null,
    val isUnavailable: Boolean = false
) : VkAttachment {

    override val type: AttachmentType = AttachmentType.STORY

    val url: String get() = "https://vk.com/story${ownerId}_$id"
}
