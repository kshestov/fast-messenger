package dev.meloda.fast.domain.util

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString

/** Longer beginnings of a text are cut, so that the found word is on the screen. */
private const val MAX_TEXT_BEFORE_MATCH = 24

/** Endings shorter than this are not dropped from words to find their other forms. */
private const val MIN_STEM_LENGTH = 4

/**
 * This text from about the first word of [query], with the words of the query in [matchStyle].
 * VK also finds other forms of a word, so without an exact match its ending is ignored.
 */
fun AnnotatedString.searchSnippet(query: String, matchStyle: SpanStyle): AnnotatedString {
    // Both replacements keep the length, so the positions are the same as in the text
    val searchedText = text.map { it.lowercaseChar().withoutYo() }.joinToString("")
    val matches = query.map { it.lowercaseChar().withoutYo() }.joinToString("")
        .split(Regex("[^\\p{L}\\p{N}]+"))
        .filter(String::isNotEmpty)
        .flatMap { word ->
            searchedText.wordsStartingWith(word).ifEmpty {
                val stem = word.dropLast(2)
                if (stem.length >= MIN_STEM_LENGTH) searchedText.wordsStartingWith(stem)
                else emptyList()
            }
        }
    val firstMatch = matches.minOfOrNull { it.first } ?: return this

    val highlighted = buildAnnotatedString {
        append(this@searchSnippet)
        matches.forEach { addStyle(matchStyle, it.first, it.last + 1) }
    }
    if (firstMatch <= MAX_TEXT_BEFORE_MATCH) return highlighted

    // Starts with a whole word
    val space = text.indexOf(' ', startIndex = firstMatch - MAX_TEXT_BEFORE_MATCH)
    val start = if (space in 0 until firstMatch) space + 1 else firstMatch
    return AnnotatedString("…") + highlighted.subSequence(start, highlighted.length)
}

private fun Char.withoutYo(): Char = if (this == 'ё') 'е' else this

private fun String.wordsStartingWith(word: String): List<IntRange> =
    generateSequence(indexOf(word)) { indexOf(word, startIndex = it + 1) }
        .takeWhile { it >= 0 }
        .filter { it == 0 || !this[it - 1].isLetterOrDigit() }
        .map { it until it + word.length }
        .toList()
