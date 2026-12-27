package dev.meloda.fast.chatmaterials.util

/**
 * The items around [index] and its position among them. The photo viewer keeps its photos
 * in the saved state, which can't hold the addresses of a whole chat.
 */
internal fun <T> List<T>.around(index: Int, radius: Int = 50): Pair<List<T>, Int> {
    val from = (index - radius).coerceAtLeast(0)
    val to = (index + radius + 1).coerceAtMost(size)

    return subList(from, to).toList() to index - from
}
