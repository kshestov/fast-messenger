package dev.meloda.fast.model.api.requests

data class GetFriendsRequest(
    val order: String?,
    val count: Int?,
    val offset: Int?,
    val fields: String?,
    val extended: Boolean?,
    /** Whose friends to list, null for the current user. */
    val userId: Long? = null
) {

    val map
        get() = mutableMapOf<String, String>()
            .apply {
                userId?.let { this["user_id"] = it.toString() }
                order?.let { this["order"] = it }
                count?.let { this["count"] = it.toString() }
                offset?.let { this["offset"] = it.toString() }
                fields?.let { this["fields"] = it }
                extended?.let { this["extended"] = it.toString() }
            }
}

data class GetOnlineFriendsRequest(
    val order: String?,
    val count: Int?,
    val offset: Int?,
) {

    val map
        get() = mutableMapOf<String, String>()
            .apply {
                order?.let { this["order"] = it }
                count?.let { this["count"] = it.toString() }
                offset?.let { this["offset"] = it.toString() }
            }
}
