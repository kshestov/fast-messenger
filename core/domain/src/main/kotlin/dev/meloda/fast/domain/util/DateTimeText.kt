package dev.meloda.fast.domain.util

import android.content.res.Resources
import android.text.format.DateFormat
import dev.meloda.fast.ui.R
import java.util.Calendar
import java.util.Locale

/** "at 14:05" for today, "yesterday at 14:05" or "24 Dec at 14:05", with the year if it is another one. */
fun formatDateTime(
    resources: Resources,
    timeMillis: Long,
    nowMillis: Long = System.currentTimeMillis()
): String {
    val moment = Calendar.getInstance().apply { timeInMillis = timeMillis }
    val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val time = DateFormat.format("HH:mm", moment).toString()

    fun Calendar.dayNumber() = get(Calendar.YEAR) * 1000 + get(Calendar.DAY_OF_YEAR)
    val yesterday = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }

    return when {
        moment.dayNumber() == now.dayNumber() ->
            resources.getString(R.string.user_status_at_time, time)

        moment.dayNumber() == yesterday.dayNumber() ->
            resources.getString(R.string.user_status_yesterday_at, time)

        else -> {
            val date = formatDate(resources, timeMillis, nowMillis)
            resources.getString(R.string.user_status_date_at, date, time)
        }
    }
}

/** "24 Dec", with the year if it is another one. */
fun formatDate(
    resources: Resources,
    timeMillis: Long,
    nowMillis: Long = System.currentTimeMillis()
): String {
    val locale = resources.configuration.locales[0] ?: Locale.getDefault()
    val moment = Calendar.getInstance().apply { timeInMillis = timeMillis }
    val now = Calendar.getInstance().apply { timeInMillis = nowMillis }

    val pattern = if (moment.get(Calendar.YEAR) == now.get(Calendar.YEAR)) "d MMM" else "d MMM yyyy"
    return DateFormat.format(DateFormat.getBestDateTimePattern(locale, pattern), moment).toString()
}
