package dev.meloda.fast.domain.util

import dev.meloda.fast.model.api.domain.FormatDataType
import dev.meloda.fast.model.api.domain.VkAttachment
import dev.meloda.fast.model.api.domain.VkLinkDomain
import dev.meloda.fast.model.api.domain.VkMessage
import dev.meloda.fast.model.api.domain.VkPollDomain
import dev.meloda.fast.model.api.domain.VkVideoDomain
import dev.meloda.fast.model.api.domain.VkWallDomain
import dev.meloda.fast.model.api.domain.asRequestString
import dev.meloda.fast.model.api.requests.MessagesEditRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
