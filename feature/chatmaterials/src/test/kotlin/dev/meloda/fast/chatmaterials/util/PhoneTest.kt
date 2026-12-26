package dev.meloda.fast.chatmaterials.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneTest {

    @Test
    fun `separators are dropped and the plus stays`() {
        assertEquals("+79001234567", dialablePhone("+7 (900) 123-45-67"))
        assertEquals("89001234567", dialablePhone("8 900 123 45 67"))
    }

    @Test
    fun `any other text is not a phone`() {
        listOf("", "-", "ask me", "112", "8900123****", "+7 900 or 901").forEach {
            assertNull(it, dialablePhone(it))
        }
    }
}
