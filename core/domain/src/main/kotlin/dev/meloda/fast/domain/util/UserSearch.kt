package dev.meloda.fast.domain.util

import dev.meloda.fast.model.api.domain.VkUser

private val notLetterOrDigit = Regex("[^\\p{L}\\p{N}]+")

private fun String.toSearchWords(): List<String> =
    lowercase().replace('ё', 'е').split(notLetterOrDigit).filter(String::isNotEmpty)

/**
 * Users whose names have words starting with every word of [query], in any order.
 * [contactName] is the name of the user in the phone book.
 */
fun List<VkUser>.searchByName(
    query: String,
    contactName: (userId: Long) -> String? = { null }
): List<VkUser> {
    val queryWords = query.toSearchWords()
    if (queryWords.isEmpty()) return if (query.isBlank()) this else emptyList()

    return filter { user ->
        val nameWords = "${user.fullName} ${contactName(user.id).orEmpty()}".toSearchWords()
        queryWords.all { word -> nameWords.any { it.startsWith(word) } }
    }
}
