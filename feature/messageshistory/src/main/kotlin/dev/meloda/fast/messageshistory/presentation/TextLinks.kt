package dev.meloda.fast.messageshistory.presentation

import android.util.Patterns

/**
 * Domains that make a link even without a scheme and a path, like "vk.com". Others need a path,
 * as "readme.md", "script.py" or two words with a missed space also look like addresses.
 */
private val COMMON_DOMAINS = setOf(
    "com", "net", "org", "info", "biz", "edu", "gov", "io", "dev", "app", "me", "tv", "cc", "gg",
    "ru", "su", "by", "ua", "kz", "uz", "kg", "ge", "az", "eu", "de", "uk", "fr", "pl",
    "online", "site", "store", "shop", "pro", "club", "xyz", "top", "link", "moscow",
    "рф", "рус", "москва", "онлайн", "сайт", "бел", "укр"
)

/** Finds the addresses typed in [text], returns their places in it. */
internal fun findTextLinks(text: String): List<IntRange> = buildList {
    val matcher = Patterns.WEB_URL.matcher(text)
    while (matcher.find()) {
        val start = matcher.start()
        val end = matcher.end()
        val found = matcher.group()

        val hasPrefix = found.contains("://") || found.startsWith("www.", ignoreCase = true)
        if (hasPrefix || isBareAddress(found, text.getOrNull(start - 1), text.getOrNull(end))) {
            add(start until end)
        }
    }
}

private fun isBareAddress(found: String, before: Char?, after: Char?): Boolean {
    // A part of an e-mail or of a file path
    if (before != null && before in "@/\\_" || after == '@') return false

    val host = found.substringBefore('/').substringBefore('?').substringBefore(':')
    val labels = host.split('.')
    // Numbers like "192.168.0.1" or "9.30"
    if (labels.takeLast(2).any { label -> label.none(Char::isLetter) }) return false

    val hasPath = found.substringAfter('/', missingDelimiterValue = "").isNotEmpty()
    return hasPath || labels.last().lowercase() in COMMON_DOMAINS
}
