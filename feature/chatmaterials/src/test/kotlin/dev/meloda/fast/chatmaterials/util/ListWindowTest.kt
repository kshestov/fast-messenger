package dev.meloda.fast.chatmaterials.util

import org.junit.Assert.assertEquals
import org.junit.Test

class ListWindowTest {

    @Test
    fun `the position points to the same item`() {
        val items = List(200) { it }

        for (index in listOf(0, 3, 100, 198, 199)) {
            val (around, position) = items.around(index, radius = 5)
            assertEquals(index, around[position])
        }
    }

    @Test
    fun `the window stays inside the list`() {
        assertEquals(listOf(1, 2, 3) to 1, listOf(1, 2, 3).around(1))
        assertEquals(listOf(1, 2) to 0, listOf(1, 2, 3).around(0, radius = 1))
        assertEquals(listOf(2, 3) to 1, listOf(1, 2, 3).around(2, radius = 1))
    }
}
