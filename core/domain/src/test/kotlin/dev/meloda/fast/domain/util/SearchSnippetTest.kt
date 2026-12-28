package dev.meloda.fast.domain.util

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchSnippetTest {

    private fun snippet(text: String, query: String): Pair<String, List<String>> {
        val result = AnnotatedString(text).searchSnippet(query, SpanStyle(fontWeight = FontWeight.Bold))
        return result.text to result.spanStyles.map { result.text.substring(it.start, it.end) }
    }

    @Test
    fun `words of the query are marked`() {
        assertEquals("Вы: Ёлка и ель" to listOf("Ёлка", "ель"), snippet("Вы: Ёлка и ель", "ЕЛКА ель"))
    }

    @Test
    fun `a match inside a word is not marked`() {
        assertEquals("Окот и кот" to listOf("кот"), snippet("Окот и кот", "кот"))
    }

    @Test
    fun `another form of the word is marked`() {
        assertEquals("Новая машина" to listOf("маши"), snippet("Новая машина", "машину").let {
            it.first to it.second.map { match -> match.take(4) }
        })
    }

    @Test
    fun `a long beginning is cut at a word`() {
        val (text, marked) = snippet("Очень длинное начало сообщения, которое не поместится, и ответ", "ответ")
        assertEquals("…не поместится, и ответ", text)
        assertEquals(listOf("ответ"), marked)
    }

    @Test
    fun `a long word before the match is dropped`() {
        assertEquals("…кот", snippet("https://example.com/a/very/long/link/кот", "кот").first)
    }

    @Test
    fun `a text without a match stays as it is`() {
        assertEquals("Фотография" to emptyList<String>(), snippet("Фотография", "кот"))
        assertEquals("Фотография" to emptyList<String>(), snippet("Фотография", "?"))
    }
}
