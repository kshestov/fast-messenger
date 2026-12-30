package dev.meloda.fast.model.api.domain

import dev.meloda.fast.model.api.data.AttachmentType

data class VkVideoMessageDomain(
    val id: Long,
    val image: String?,
    /** Direct mp4 link; VK signs it and it expires in a few days. */
    val videoUrl: String? = null,
    /**
     * The same file on VK's failover host. The main host checks that the request comes from
     * the IP that called the API, which breaks on mobile networks; this one does not.
     */
    val failoverVideoUrl: String? = null,
    val durationSeconds: Int? = null,
    val ownerId: Long = 0,
    val accessKey: String? = null
) : VkAttachment {

    override val type: AttachmentType = AttachmentType.VIDEO_MESSAGE
}
