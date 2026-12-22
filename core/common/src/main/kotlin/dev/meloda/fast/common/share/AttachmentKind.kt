package dev.meloda.fast.common.share

/** How a local file goes to VK: as a photo, a video or a document. */
enum class AttachmentKind {
    PHOTO, VIDEO, DOCUMENT;

    companion object {
        /** Image formats VK accepts as photos; other images (HEIC and so on) go as documents. */
        private val PHOTO_MIME_TYPES = setOf("image/jpeg", "image/png", "image/gif", "image/webp")

        fun of(mimeType: String?): AttachmentKind = when {
            mimeType in PHOTO_MIME_TYPES -> PHOTO
            mimeType?.startsWith("video/") == true -> VIDEO
            else -> DOCUMENT
        }
    }
}
