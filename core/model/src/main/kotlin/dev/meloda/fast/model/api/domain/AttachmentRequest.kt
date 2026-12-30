package dev.meloda.fast.model.api.domain

/**
 * The attachment as VK expects it in a request, "photo{owner}_{id}_{key}",
 * or null when it can't be attached by an id.
 */
fun VkAttachment.asRequestString(): String? = when (this) {
    // These print themselves in the needed form
    is VkPhotoDomain, is VkVideoDomain, is VkAudioDomain, is VkFileDomain -> toString()

    is VkWallDomain -> "wall${ownerId}_$id" +
            accessKey?.takeIf(String::isNotBlank)?.let { "_$it" }.orEmpty()

    // VK keeps voice messages among documents
    is VkAudioMessageDomain -> "doc${ownerId}_$id" +
            accessKey.takeIf(String::isNotBlank)?.let { "_$it" }.orEmpty()

    is VkVideoMessageDomain -> if (ownerId == 0L) null else {
        "video_message${ownerId}_$id" +
                accessKey?.takeIf(String::isNotBlank)?.let { "_$it" }.orEmpty()
    }

    else -> null
}

/** Value of the "attachment" parameter, or null when there is nothing to send. */
internal fun List<VkAttachment>.asRequestString(): String? =
    mapNotNull(VkAttachment::asRequestString)
        .takeIf { it.isNotEmpty() }
        ?.joinToString(separator = ",")

/**
 * messages.edit replaces the attachments, so a message can be edited only when all of
 * them can be sent again. Links are not sent: VK keeps them itself (keep_snippets).
 * A voice or a video message has nothing to edit.
 */
fun VkMessage.canBeEditedWithoutLoss(): Boolean =
    !hasGeo() && attachments.orEmpty().all {
        it is VkLinkDomain || it !is VkAudioMessageDomain && it !is VkVideoMessageDomain &&
                it.asRequestString() != null
    }

/** Whether something is left when the text is erased. A link card goes away with its text. */
fun VkMessage.hasContentWithoutText(): Boolean =
    hasForwards() || attachments.orEmpty().any { it.asRequestString() != null }
