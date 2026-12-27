package dev.meloda.fast.domain.util

import dev.meloda.fast.model.api.data.VkUserData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UserBlacklistTest {

    @Test
    fun `the mark is unknown until it was asked for`() {
        assertEquals(true, user(blacklistedByMe = 1).isBlacklisted)
        assertEquals(false, user(blacklistedByMe = 0).isBlacklisted)
        assertNull(user(blacklistedByMe = null).isBlacklisted)
    }

    private fun user(blacklistedByMe: Int?) = VkUserData(
        id = 1, firstName = "", lastName = "", canAccessClosed = true, isClosed = false,
        sex = null, photo50 = null, photo100 = null, photo200 = null, photo400Orig = null,
        photoBase = null, onlineInfo = null, lastSeen = null, screenName = "", birthday = null,
        blacklistedByMe = blacklistedByMe
    ).mapToDomain()
}
