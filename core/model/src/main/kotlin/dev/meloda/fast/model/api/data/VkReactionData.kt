package dev.meloda.fast.model.api.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import dev.meloda.fast.model.api.domain.VkReaction
import dev.meloda.fast.model.api.domain.VkReactionAsset

@JsonClass(generateAdapter = true)
data class VkReactionData(
    @Json(name = "reaction_id") val reactionId: Int,
    @Json(name = "count") val count: Int
) {

    fun asDomain(): VkReaction = VkReaction(id = reactionId, count = count)
}

@JsonClass(generateAdapter = true)
data class VkReactionAssetData(
    @Json(name = "reaction_id") val reactionId: Int,
    @Json(name = "links") val links: Links?
) {

    @JsonClass(generateAdapter = true)
    data class Links(
        @Json(name = "static") val static: String?
    )

    fun asDomain(isAvailable: Boolean): VkReactionAsset? =
        links?.static?.let { url ->
            VkReactionAsset(id = reactionId, imageUrl = url, isAvailable = isAvailable)
        }
}
