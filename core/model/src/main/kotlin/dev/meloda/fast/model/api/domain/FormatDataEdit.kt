package dev.meloda.fast.model.api.domain

/** Value of the "format_data" parameter. */
internal fun VkMessage.FormatData.asRequestString(): String =
    items.joinToString(
        separator = ",",
        prefix = "{\"version\":\"$version\",\"items\":[",
        postfix = "]}"
    ) { item ->
        val url = item.url?.let { ",\"url\":\"${it.escapeJson()}\"" }.orEmpty()
        "{\"type\":\"${item.type}\",\"offset\":${item.offset},\"length\":${item.length}$url}"
    }

private fun String.escapeJson(): String = buildString {
    this@escapeJson.forEach { char ->
        when {
            char == '"' || char == '\\' -> append('\\').append(char)
            char < ' ' -> append("\\u%04x".format(char.code))
            else -> append(char)
        }
    }
}

/**
 * Moves the styles along with the text when [old] was changed to [new].
 *
 * [cursor] is where the cursor stands in [new]: the change ends there, which tells
 * apart equal letters typed next to each other.
 */
fun VkMessage.FormatData.afterTextChange(
    old: String,
    new: String,
    cursor: Int
): VkMessage.FormatData {
    if (old == new || items.isEmpty()) return this

    val shortest = minOf(old.length, new.length)
    val maxSuffix = minOf(shortest, (new.length - cursor).coerceAtLeast(0))
    var suffix = 0
    while (suffix < maxSuffix && old[old.lastIndex - suffix] == new[new.lastIndex - suffix]) suffix++
    var start = 0
    while (start < shortest - suffix && old[start] == new[start]) start++

    val oldEnd = old.length - suffix
    val newEnd = new.length - suffix
    val delta = newEnd - oldEnd

    return copy(
        items = items.mapNotNull { item ->
            val from = item.offset
            val to = item.offset + item.length

            val (newFrom, newTo) = when {
                to <= start -> from to to
                from >= oldEnd -> from + delta to to + delta
                from <= start && to >= oldEnd -> from to to + delta
                from < start -> from to start
                to > oldEnd -> newEnd to to + delta
                else -> return@mapNotNull null
            }
            item.copy(offset = newFrom, length = newTo - newFrom).takeIf { it.length > 0 }
        }
    )
}

/** Cuts the styles that go beyond a text of [length] characters. */
fun VkMessage.FormatData.clippedTo(length: Int): VkMessage.FormatData = copy(
    items = items
        .map { it.copy(length = minOf(it.length, length - it.offset)) }
        .filter { it.length > 0 }
)
