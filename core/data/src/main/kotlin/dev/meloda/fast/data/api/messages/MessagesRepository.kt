package dev.meloda.fast.data.api.messages

import com.slack.eithernet.ApiResult
import dev.meloda.fast.model.api.data.VkChatData
import dev.meloda.fast.model.api.domain.VkAttachment
import dev.meloda.fast.model.api.domain.VkAttachmentHistoryMessage
import dev.meloda.fast.model.api.domain.VkMessage
import dev.meloda.fast.model.api.domain.VkReactionAsset
import dev.meloda.fast.model.api.responses.MessagesGetConvoMembersResponse
import dev.meloda.fast.model.api.responses.MessagesGetReadPeersResponse
import dev.meloda.fast.model.api.responses.MessagesSendResponse
import dev.meloda.fast.network.RestApiErrorDomain

interface MessagesRepository {

    suspend fun storeMessages(messages: List<VkMessage>)

    /**
     * Messages from the newest to the oldest. They start from [startMessageId], and with a
     * negative [offset] from that many messages newer than it.
     */
    suspend fun getHistory(
        convoId: Long,
        offset: Int?,
        count: Int?,
        startMessageId: Long? = null
    ): ApiResult<MessagesHistoryInfo, RestApiErrorDomain>

    /** Searches in the messages of all chats, the newest come first. */
    suspend fun search(
        query: String,
        count: Int,
        offset: Int
    ): ApiResult<MessagesSearchInfo, RestApiErrorDomain>

    /** The newest page saved after the last successful load, or null if there is none. */
    suspend fun getCachedHistory(convoId: Long): MessagesHistoryInfo?

    suspend fun getById(
        peerCmIds: List<Long>?,
        peerId: Long?,
        messagesIds: List<Long>?,
        cmIds: List<Long>?,
        extended: Boolean?,
        fields: String?
    ): ApiResult<List<VkMessage>, RestApiErrorDomain>

    suspend fun send(
        peerId: Long,
        randomId: Long,
        message: String?,
        forward: String?,
        attachments: List<VkAttachment>?,
        formatData: VkMessage.FormatData?
    ): ApiResult<MessagesSendResponse, RestApiErrorDomain>

    /** Shows the others for some seconds that the user types or records a voice message. */
    suspend fun setActivity(
        peerId: Long,
        type: String
    ): ApiResult<Int, RestApiErrorDomain>

    suspend fun markAsRead(
        peerId: Long,
        startMessageId: Long?
    ): ApiResult<Int, RestApiErrorDomain>

    suspend fun getHistoryAttachments(
        peerId: Long,
        count: Int?,
        offset: Int?,
        attachmentTypes: List<String>,
        cmId: Long
    ): ApiResult<List<VkAttachmentHistoryMessage>, RestApiErrorDomain>

    suspend fun createChat(
        userIds: List<Long>?,
        title: String?
    ): ApiResult<Long, RestApiErrorDomain>

    suspend fun pin(
        peerId: Long,
        messageId: Long? = null,
        cmId: Long? = null
    ): ApiResult<VkMessage, RestApiErrorDomain>

    suspend fun unpin(
        peerId: Long
    ): ApiResult<Int, RestApiErrorDomain>

    suspend fun markAsImportant(
        peerId: Long,
        messageIds: List<Long>? = null,
        cmIds: List<Long>? = null,
        important: Boolean
    ): ApiResult<List<Long>, RestApiErrorDomain>

    suspend fun delete(
        peerId: Long,
        messageIds: List<Long>?,
        cmIds: List<Long>?,
        spam: Boolean,
        deleteForAll: Boolean
    ): ApiResult<List<Any>, RestApiErrorDomain>

    suspend fun edit(
        peerId: Long,
        messageId: Long? = null,
        cmId: Long? = null,
        message: String? = null,
        lat: Float? = null,
        long: Float? = null,
        attachments: List<VkAttachment>? = null,
        notParseLinks: Boolean = false,
        keepSnippets: Boolean = true,
        keepForwardedMessages: Boolean = true,
        formatData: VkMessage.FormatData? = null
    ): ApiResult<Int, RestApiErrorDomain>

    suspend fun getChat(
        chatId: Long,
        fields: String? = null
    ): ApiResult<VkChatData, RestApiErrorDomain>

    suspend fun getConvoMembers(
        peerId: Long,
        offset: Int? = null,
        count: Int? = null,
        extended: Boolean? = null,
        fields: String? = null
    ): ApiResult<MessagesGetConvoMembersResponse, RestApiErrorDomain>

    suspend fun removeChatUser(
        chatId: Long,
        memberId: Long
    ): ApiResult<Int, RestApiErrorDomain>

    suspend fun getMessageReadPeers(
        peerId: Long,
        cmId: Long
    ): ApiResult<MessagesGetReadPeersResponse, RestApiErrorDomain>

    /** Reaction pictures from VK: asked once per app run, then served from memory. */
    suspend fun getReactionAssets(): ApiResult<List<VkReactionAsset>, RestApiErrorDomain>

    /** Reaction pictures saved by an earlier run. */
    suspend fun getCachedReactionAssets(): List<VkReactionAsset>

    /** Puts [reactionId] on the message, or takes the current user's reaction back with null. */
    suspend fun setReaction(
        peerId: Long,
        cmId: Long,
        reactionId: Int?
    ): ApiResult<Int, RestApiErrorDomain>
}
