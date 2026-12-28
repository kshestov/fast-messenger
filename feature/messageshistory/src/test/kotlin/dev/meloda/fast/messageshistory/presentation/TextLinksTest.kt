package dev.meloda.fast.messageshistory.presentation

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TextLinksTest {

    private fun links(text: String) = findTextLinks(text).map(text::substring)

    @Test
    fun `an address without a scheme is a link`() {
        assertEquals(
            listOf("alfa.me/ZH"),
            links("Счёт от ТЭЦ на 2159.58₽. Оплатите без комиссии:  alfa.me/ZH")
        )
        assertEquals(listOf("vk.com", "ya.ru"), links("Есть на vk.com, а ещё на ya.ru."))
        assertEquals(listOf("кремль.рф"), links("Смотри кремль.рф"))
        assertEquals(listOf("youtu.be/abc?t=5"), links("youtu.be/abc?t=5"))
    }

    @Test
    fun `an address with a scheme or www is a link`() {
        assertEquals(
            listOf("https://example.md", "www.example.it"),
            links("https://example.md и www.example.it")
        )
    }

    @Test
    fun `files, e-mails, numbers and missed spaces are no links`() {
        listOf(
            "readme.md", "script.py", "file.txt", "photo.jpg",
            "ivan.petrov@mail.ru", "ivan.me@mail.ru",
            "192.168.0.1", "192.168.0.1/24", "Баланс: 18363.99", "в 9.30",
            "Привет.Как дела", "и т.д.", "C:/work/site.com"
        ).forEach { assertEquals(it, emptyList<String>(), links(it)) }
    }
}
