package dev.meloda.fast.model.api.responses

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/** VK also tells which of a friend and a request it has deleted. */
@JsonClass(generateAdapter = true)
data class DeleteFriendResponse(
    @Json(name = "success") val success: Int?
)
