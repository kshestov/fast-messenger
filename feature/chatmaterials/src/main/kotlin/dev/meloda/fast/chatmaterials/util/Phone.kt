package dev.meloda.fast.chatmaterials.util

/** The number to dial from what a user wrote as the phone, or null when it is not a number. */
internal fun dialablePhone(text: String): String? {
    if (text.any { !it.isDigit() && it !in "+-() .\u00A0" }) return null

    val digits = text.filter(Char::isDigit)
    if (digits.length !in 5..15) return null

    return if (text.trimStart().startsWith("+")) "+$digits" else digits
}
