package dev.meloda.fast.domain.util

import dev.meloda.fast.model.api.domain.FormatDataType
import dev.meloda.fast.model.api.domain.VkAttachment
import dev.meloda.fast.model.api.domain.VkLinkDomain
import dev.meloda.fast.model.api.domain.VkMessage
import dev.meloda.fast.model.api.domain.VkPollDomain
import dev.meloda.fast.model.api.domain.VkVideoDomain
import dev.meloda.fast.model.api.domain.VkWallDomain
import dev.meloda.fast.model.api.domain.afterTextChange
import dev.meloda.fast.model.api.domain.asRequestString
import dev.meloda.fast.model.api.domain.clippedTo
import dev.meloda.fast.model.api.domain.hasContentWithoutText
import dev.meloda.fast.model.api.requests.MessagesEditRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageEditTest {

    private val link = VkLinkDomain("https://vk.com", null, null, null, null, false)

    private val video = VkVideoDomain(
        id = 2, ownerId = 1, images = emptyList(), firstFrames = null, accessKey = "key",
        title = "", views = 0, duration = 0, isShortVideo = false
    )

    private val wall = VkWallDomain(
        id = 4, fromId = -3, ownerId = -3, date = 0, text = "", attachments = emptyList(),
        fromName = null, fromPhotoBase = null, fromPhoto100 = null, repost = null,
        comments = null, likes = null, reposts = null, views = null, isFavorite = false,
        accessKey = null
    )

    @Test
    fun `attachments go by id and links are left to VK`() {
        assertEquals("video1_2_key,wall-3_4", request(listOf(video, link, wall))["attachment"])
        assertFalse("attachment" in request(listOf(link)))
        assertNull(VkPollDomain(1).asRequestString())
    }

    @Test
    fun `only a message with nothing but text is empty without it`() {
        fun message(vararg attachments: VkAttachment) = VkMessage(
            id = 1, cmId = 1, text = "text", isOut = true, peerId = 1, fromId = 1, date = 0,
            randomId = 0, action = null, actionMemberId = null, actionText = null,
            actionCmId = null, actionMessage = null, updateTime = null, pinnedAt = null,
            isPinned = false, isImportant = false, isSpam = false, forwards = null,
            attachments = attachments.toList(), replyMessage = null, formatData = null,
            geoType = null, user = null, group = null, actionUser = null, actionGroup = null,
            isDeleted = false
        )

        assertTrue(message(video).hasContentWithoutText())
        assertTrue(message().copy(forwards = listOf(message())).hasContentWithoutText())
        assertFalse(message().hasContentWithoutText())
        assertFalse(message(link).hasContentWithoutText())
    }

    @Test
    fun `an erased caption is sent as an empty text`() {
        assertEquals("", request(listOf(video))["message"])
    }

    @Test
    fun `a link keeps its address in format data`() {
        val data = format(0, 4, FormatDataType.URL, "https://a.b/?q=\"x\"")
        assertEquals(
            """{"version":"1","items":[{"type":"url","offset":0,"length":4,"url":"https://a.b/?q=\"x\""}]}""",
            request(null, data)["format_data"]
        )
    }

    @Test
    fun `styles follow the text`() {
        // "one BOLD two", BOLD is 4..8
        fun edit(new: String, cursor: Int) =
            format(4, 4).afterTextChange("one BOLD two", new, cursor).items
                .map { it.offset to it.offset + it.length }

        assertEquals(listOf(6 to 10), edit("a one BOLD two", 2))
        assertEquals(listOf(4 to 8), edit("one BOLD two!", 13))
        assertEquals(listOf(4 to 9), edit("one BOxLD two", 7))
        assertEquals(listOf(4 to 6), edit("one BO two", 6))
        assertEquals(listOf(2 to 4), edit("onLD two", 2))
        assertEquals(emptyList<Pair<Int, Int>>(), edit("one  two", 4))
        assertEquals(emptyList<Pair<Int, Int>>(), edit("", 0))
    }

    @Test
    fun `the cursor tells apart equal letters`() {
        // "aa" is bold; one more "a" typed before it and after it
        val before = format(0, 2).afterTextChange("aa", "aaa", 1).items.single()
        val after = format(0, 2).afterTextChange("aa", "aaa", 3).items.single()

        assertEquals(1 to 2, before.offset to before.length)
        assertEquals(0 to 2, after.offset to after.length)
    }

    @Test
    fun `styles do not go beyond the text`() {
        assertEquals(2, format(1, 5).clippedTo(3).items.single().length)
        assertEquals(0, format(3, 5).clippedTo(3).items.size)
    }

    private fun format(
        offset: Int,
        length: Int,
        type: FormatDataType = FormatDataType.BOLD,
        url: String? = null
    ) = VkMessage.FormatData("1", listOf(VkMessage.FormatData.Item(offset, length, type, url)))

    private fun request(
        attachments: List<VkAttachment>?,
        formatData: VkMessage.FormatData? = null
    ) = MessagesEditRequest(
        peerId = 1, cmId = 1, messageId = null, message = "", lat = null, long = null,
        attachments = attachments, notParseLinks = false, keepSnippets = true,
        keepForwardedMessages = true, formatData = formatData
    ).map
}
