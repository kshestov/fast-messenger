package dev.meloda.fast.domain.util

import java.util.Calendar

/** [birthday] is VK's bdate: "D.M.YYYY", or "D.M" when the year is hidden. */
fun isBirthdayOn(birthday: String?, date: Calendar): Boolean {
    val parts = birthday?.split(".")?.map(String::toIntOrNull) ?: return false
    if (parts.size < 2) return false

    return parts[0] == date.get(Calendar.DAY_OF_MONTH) &&
            parts[1] == date.get(Calendar.MONTH) + 1
}
