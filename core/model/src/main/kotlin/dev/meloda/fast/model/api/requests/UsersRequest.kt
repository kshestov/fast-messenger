package dev.meloda.fast.model.api.requests

data class UsersGetRequest(
    val userIds: List<Long>? = null,
    val fields: String? = null,
    val nomCase: String? = null
) {

    val map
        get() = mutableMapOf<String, String>()
            .apply {
                userIds?.let { this["user_ids"] = it.joinToString(",") }
                fields?.let { this["fields"] = it }
                nomCase?.let { this["nom_case"] = it }
            }
}

data class UsersSearchRequest(
    val query: String,
    val count: Int,
    val fields: String
) {

    val map
        get() = mapOf(
            "q" to query,
            "count" to count.toString(),
            "fields" to fields
        )
}
