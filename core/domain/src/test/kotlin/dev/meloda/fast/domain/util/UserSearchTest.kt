package dev.meloda.fast.domain.util

import dev.meloda.fast.model.api.data.VkUserData
import dev.meloda.fast.model.api.domain.VkUser
import org.junit.Assert.assertEquals
import org.junit.Test

class UserSearchTest {

    private fun user(id: Long, firstName: String, lastName: String): VkUser = VkUserData(
        id = id, firstName = firstName, lastName = lastName, canAccessClosed = true,
        isClosed = false, sex = null, photo50 = null, photo100 = null, photo200 = null,
        photo400Orig = null, photoBase = null, onlineInfo = null, lastSeen = null,
        screenName = "", birthday = null
    ).mapToDomain()

    private val users = listOf(
        user(1, "Пётр", "Иванов"),
        user(2, "Иван", "Петров"),
        user(3, "Анна", "Римская-Корсакова")
    )

    private fun search(query: String, contactName: (Long) -> String? = { null }) =
        users.searchByName(query, contactName).map(VkUser::id)

    @Test
    fun `finds by the start of any name`() {
        assertEquals(listOf(1L, 2L), search("иван"))
        assertEquals(listOf(3L), search("корс"))
        assertEquals(emptyList<Long>(), search("ванов"))
    }

    @Test
    fun `all words have to match in any order`() {
        assertEquals(listOf(1L), search("иванов петр"))
        assertEquals(listOf(2L), search("  ИВАН   петров "))
        assertEquals(emptyList<Long>(), search("иван анна"))
    }

    @Test
    fun `yo is the same as ye`() {
        assertEquals(listOf(1L), search("пётр и").filter { it == 1L })
        assertEquals(search("петр"), search("пётр"))
    }

    @Test
    fun `finds by the name in the phone book`() {
        assertEquals(listOf(3L), search("сестра") { id -> "Сестра".takeIf { id == 3L } })
    }

    @Test
    fun `a blank query keeps everyone and a query of signs finds no one`() {
        assertEquals(listOf(1L, 2L, 3L), search(" "))
        assertEquals(emptyList<Long>(), search("!?"))
    }
}
