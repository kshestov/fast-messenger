package dev.meloda.fast.messageshistory.util

import android.content.res.Resources
import android.text.format.DateFormat
import dev.meloda.fast.model.api.domain.VkUser
import dev.meloda.fast.ui.R
import java.util.Calendar
import java.util.Locale

/**
 * Text under the chat title: "online", "last seen at 14:05",
 * "last seen yesterday at 14:05" or a rough "last seen recently"
 * when the user hides the exact time. Null when VK sent nothing.
 */
internal fun VkUser.formatStatus(
    resources: Resources,
    nowMillis: Long = System.currentTimeMillis()
): String? {
    if (onlineStatus.isOnline()) {
        return resources.getString(R.string.user_status_online)
    }

    val seenAt = lastSeen?.takeIf { it > 0 }?.let {
        formatSeenTime(resources, it * 1000L, nowMillis)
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

private fun formatSeenTime(resources: Resources, seenMillis: Long, nowMillis: Long): String {
    val locale = resources.configuration.locales[0] ?: Locale.getDefault()
    val seen = Calendar.getInstance().apply { timeInMillis = seenMillis }
    val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val time = DateFormat.format("HH:mm", seen).toString()

    fun Calendar.dayNumber() = get(Calendar.YEAR) * 1000 + get(Calendar.DAY_OF_YEAR)
    val yesterday = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }

    return when {
        seen.dayNumber() == now.dayNumber() ->
            resources.getString(R.string.user_status_at_time, time)

        seen.dayNumber() == yesterday.dayNumber() ->
            resources.getString(R.string.user_status_yesterday_at, time)

        else -> {
            val pattern = if (seen.get(Calendar.YEAR) == now.get(Calendar.YEAR)) "d MMM" else "d MMM yyyy"
            val date = DateFormat.format(DateFormat.getBestDateTimePattern(locale, pattern), seen)
            resources.getString(R.string.user_status_date_at, date, time)
        }
    }
}
