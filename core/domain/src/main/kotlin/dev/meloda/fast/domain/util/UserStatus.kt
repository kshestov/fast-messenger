package dev.meloda.fast.domain.util

import android.content.res.Resources
import dev.meloda.fast.model.api.domain.VkUser
import dev.meloda.fast.ui.R

/** The same users with who is online and when they were last seen taken from [fresh]. */
fun List<VkUser>.withStatusesFrom(fresh: List<VkUser>): List<VkUser> {
    val freshById = fresh.associateBy(VkUser::id)
    return map { user ->
        val freshUser = freshById[user.id] ?: return@map user
        user.copy(
            onlineStatus = freshUser.onlineStatus,
            lastSeen = freshUser.lastSeen,
            lastSeenStatus = freshUser.lastSeenStatus
        )
    }
}

/**
 * Text under the chat title: "online", "last seen at 14:05",
 * "last seen yesterday at 14:05" or a rough "last seen recently"
 * when the user hides the exact time. Null when VK sent nothing.
 */
fun VkUser.formatStatus(
    resources: Resources,
    nowMillis: Long = System.currentTimeMillis()
): String? {
    if (onlineStatus.isOnline()) {
        return resources.getString(R.string.user_status_online)
    }

    val seenAt = lastSeen?.takeIf { it > 0 }?.let {
        formatDateTime(resources, it * 1000L, nowMillis)
    }
    val seenWhen = seenAt ?: when (lastSeenStatus) {
        "recently" -> resources.getString(R.string.user_status_recently)
        "last_week" -> resources.getString(R.string.user_status_last_week)
        "last_month" -> resources.getString(R.string.user_status_last_month)
        "long_ago" -> resources.getString(R.string.user_status_long_ago)
        else -> null
    } ?: return null

    val template = when (sex) {
        1 -> R.string.user_status_last_seen_female
        2 -> R.string.user_status_last_seen_male
        else -> R.string.user_status_last_seen_unknown
    }
    return resources.getString(template, seenWhen)
}
