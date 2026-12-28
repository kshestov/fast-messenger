package dev.meloda.fast.domain.util

import dev.meloda.fast.model.api.data.VkUserData
import dev.meloda.fast.model.api.domain.OnlineStatus
import dev.meloda.fast.model.api.domain.VkUser
import org.junit.Assert.assertEquals
import org.junit.Test

class UserStatusTest {

    private fun user(
        id: Long,
        name: String = "",
        isOnline: Boolean = false,
        lastSeen: Int? = null
    ): VkUser = VkUserData(
        id = id, firstName = name, lastName = "", canAccessClosed = true, isClosed = false,
        sex = null, photo50 = null, photo100 = null, photo200 = null, photo400Orig = null,
        photoBase = null,
        onlineInfo = VkUserData.OnlineInfo(
            visible = true, status = null, lastSeen = lastSeen,
            isOnline = isOnline, isOnlineMobile = false, appId = null
        ),
        lastSeen = null, screenName = "", birthday = null
    ).mapToDomain()

    @Test
    fun `fresh statuses replace the old ones and nothing else`() {
        val shown = listOf(user(1, "A", isOnline = true), user(2, "B", lastSeen = 10), user(3, "C", lastSeen = 5))
        // Another order, no user 3 and one who isn't in the list.
        val fresh = listOf(user(4, "D"), user(2, "x", isOnline = true), user(1, "y", lastSeen = 20))

        val result = shown.withStatusesFrom(fresh)

        assertEquals(listOf("A", "B", "C"), result.map(VkUser::firstName))
        assertEquals(listOf(OnlineStatus.Offline, OnlineStatus.Online(), OnlineStatus.Offline), result.map(VkUser::onlineStatus))
        assertEquals(listOf(20, null, 5), result.map(VkUser::lastSeen))
    }
}
