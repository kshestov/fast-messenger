package dev.meloda.fast.chatmaterials.model

import dev.meloda.fast.model.api.domain.VkAudioDomain
import dev.meloda.fast.model.api.domain.VkFileDomain
import dev.meloda.fast.model.api.domain.VkVideoDomain

sealed class UiChatMaterial(
    open val cmId: Long
) {

    data class Photo(
        override val cmId: Long,
        val previewUrl: String,
        /** The largest size, for the photo viewer. */
        val fullUrl: String
    ) : UiChatMaterial(cmId)

    data class Video(
        override val cmId: Long,
        val previewUrl: String?,
        val title: String,
        val views: Int,
        val duration: String,
        val video: VkVideoDomain
    ) : UiChatMaterial(cmId)

    data class Audio(
        override val cmId: Long,
        val previewUrl: String?,
        val title: String,
        val artist: String,
        val duration: String,
        val audio: VkAudioDomain
    ) : UiChatMaterial(cmId)

    data class File(
        override val cmId: Long,
        val previewUrl: String?,
        val title: String,
        val size: String,
        val extension: String,
        val file: VkFileDomain
    ) : UiChatMaterial(cmId)

    data class Link(
        override val cmId: Long,
        val previewUrl: String?,
        val title: String?,
        val url: String,
        val urlFirstChar: String
    ) : UiChatMaterial(cmId)
}
