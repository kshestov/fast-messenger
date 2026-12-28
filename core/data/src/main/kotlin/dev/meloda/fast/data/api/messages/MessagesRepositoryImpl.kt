package dev.meloda.fast.data.api.messages

import com.slack.eithernet.ApiResult
import dev.meloda.fast.common.VkConstants
import dev.meloda.fast.data.ResponseSnapshots
import dev.meloda.fast.data.VkGroupsMap
import dev.meloda.fast.data.VkMemoryCache
import dev.meloda.fast.data.VkUsersMap
import dev.meloda.fast.data.withSenders
import dev.meloda.fast.database.dao.ConvoDao
import dev.meloda.fast.database.dao.GroupDao
import dev.meloda.fast.database.dao.MessageDao
import dev.meloda.fast.database.dao.UserDao
import dev.meloda.fast.model.api.data.VkAttachmentHistoryMessageData
import dev.meloda.fast.model.api.data.VkChatData
import dev.meloda.fast.model.api.data.VkContactData
import dev.meloda.fast.model.api.data.VkGroupData
import dev.meloda.fast.model.api.data.VkUserData
import dev.meloda.fast.model.api.data.asDomain
import dev.meloda.fast.model.api.domain.VkAttachment
import dev.meloda.fast.model.api.domain.VkAttachmentHistoryMessage
import dev.meloda.fast.model.api.domain.VkConvo
import dev.meloda.fast.model.api.domain.VkGroupDomain
import dev.meloda.fast.model.api.domain.VkMessage
import dev.meloda.fast.model.api.domain.VkReactionAsset
import dev.meloda.fast.model.api.domain.VkUser
import dev.meloda.fast.model.api.domain.asEntity
import dev.meloda.fast.model.api.requests.MessagesCreateChatRequest
import dev.meloda.fast.model.api.requests.MessagesDeleteRequest
import dev.meloda.fast.model.api.requests.MessagesEditRequest
import dev.meloda.fast.model.api.requests.MessagesGetByIdRequest
import dev.meloda.fast.model.api.requests.MessagesGetChatRequest
import dev.meloda.fast.model.api.requests.MessagesGetConvoMembersRequest
import dev.meloda.fast.model.api.requests.MessagesGetHistoryAttachmentsRequest
import dev.meloda.fast.model.api.requests.MessagesGetHistoryRequest
import dev.meloda.fast.model.api.requests.MessagesMarkAsImportantRequest
import dev.meloda.fast.model.api.requests.MessagesMarkAsReadRequest
import dev.meloda.fast.model.api.requests.MessagesPinMessageRequest
import dev.meloda.fast.model.api.requests.MessagesRemoveChatUserRequest
import dev.meloda.fast.model.api.requests.MessagesSendRequest
import dev.meloda.fast.model.api.requests.MessagesUnpinMessageRequest
import dev.meloda.fast.model.api.responses.MessagesGetConvoMembersResponse
import dev.meloda.fast.model.api.responses.MessagesGetHistoryResponse
import dev.meloda.fast.model.api.responses.MessagesGetReactionsAssetsResponse
import dev.meloda.fast.model.api.responses.MessagesGetReadPeersResponse
import dev.meloda.fast.model.api.responses.MessagesSendResponse
import dev.meloda.fast.network.RestApiErrorDomain
import dev.meloda.fast.network.mapApiDefault
import dev.meloda.fast.network.mapApiResult
import dev.meloda.fast.network.service.messages.MessagesService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MessagesRepositoryImpl(
    private val messagesService: MessagesService,
    private val messageDao: MessageDao,
    private val userDao: UserDao,
    private val groupDao: GroupDao,
    private val convoDao: ConvoDao,
    private val snapshots: ResponseSnapshots
) : MessagesRepository {

    @Volatile
    private var reactionAssets: List<VkReactionAsset>? = null

    override suspend fun getHistory(
        convoId: Long,
        offset: Int?,
        count: Int?,
        startMessageId: Long?
    ): ApiResult<MessagesHistoryInfo, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        val requestModel = MessagesGetHistoryRequest(
            count = count,
            offset = offset,
            peerId = convoId,
            extended = true,
            startMessageId = startMessageId,
            rev = null,
            fields = VkConstants.ALL_FIELDS
        )

        messagesService.getHistory(requestModel.map).mapApiResult(
            successMapper = { apiResponse ->
                val response = apiResponse.requireResponse()

                val info = mapHistoryResponse(response)

                launch(Dispatchers.IO) {
                    if (startMessageId == null && (offset == null || offset == 0)) {
                        snapshots.save(
                            key = historyKey(convoId),
                            value = response,
                            type = MessagesGetHistoryResponse::class.java
                        )
                    }

                    convoDao.insertAll(info.convos.map(VkConvo::asEntity))
                    messageDao.insertAll(info.messages.map(VkMessage::asEntity))
                    userDao.insertAll(
                        response.profiles.orEmpty().map { it.mapToDomain().asEntity() }
                    )
                    groupDao.insertAll(
                        response.groups.orEmpty().map { it.mapToDomain().asEntity() }
                    )
                }

                info
            },
            errorMapper = { error ->
                error?.toDomain()
            }
        )
    }

    override suspend fun search(
        query: String,
        count: Int,
        offset: Int
    ): ApiResult<MessagesSearchInfo, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        val requestParams = mapOf(
            "q" to query,
            "count" to count.toString(),
            "offset" to offset.toString(),
            "extended" to "1",
            "fields" to VkConstants.ALL_FIELDS
        )

        messagesService.search(requestParams).mapApiResult(
            successMapper = { apiResponse ->
                val response = apiResponse.requireResponse()

                val info = mapHistoryResponse(
                    MessagesGetHistoryResponse(
                        count = response.count,
                        items = response.items,
                        convos = null,
                        profiles = response.profiles,
                        groups = response.groups,
                        contacts = response.contacts
                    )
                )
                val usersMap = VkUsersMap.forUsers(
                    response.profiles.orEmpty().map(VkUserData::mapToDomain)
                )
                val groupsMap = VkGroupsMap.forGroups(
                    response.groups.orEmpty().map(VkGroupData::mapToDomain)
                )

                MessagesSearchInfo(
                    count = response.count,
                    messages = info.messages,
                    convos = response.convos.orEmpty().map { item ->
                        item.asDomain().let { convo ->
                            convo.copy(
                                user = usersMap.convoUser(convo),
                                group = groupsMap.convoGroup(convo)
                            )
                        }
                    }
                )
            },
            errorMapper = { error -> error?.toDomain() }
        )
    }

    override suspend fun getCachedHistory(
        convoId: Long
    ): MessagesHistoryInfo? = withContext(Dispatchers.IO) {
        snapshots.load(historyKey(convoId), MessagesGetHistoryResponse::class.java)
            ?.let(::mapHistoryResponse)
    }

    private fun historyKey(convoId: Long) = "history:$convoId"

    private fun mapHistoryResponse(response: MessagesGetHistoryResponse): MessagesHistoryInfo {
        val profilesList = response.profiles.orEmpty().map(VkUserData::mapToDomain)
        val groupsList = response.groups.orEmpty().map(VkGroupData::mapToDomain)
        val contactsList = response.contacts.orEmpty().map(VkContactData::mapToDomain)

        val usersMap = VkUsersMap.forUsers(profilesList)
        val groupsMap = VkGroupsMap.forGroups(groupsList)

        VkMemoryCache.appendUsers(profilesList)
        VkMemoryCache.appendGroups(groupsList)
        VkMemoryCache.appendContacts(contactsList)

        val messages = response.items.map { item ->
            item.asDomain()
                .withSenders(usersMap, groupsMap)
                .also { VkMemoryCache[it.id] = it }
        }

        val convos = response.convos.orEmpty().map { item ->
            val message = messages.firstOrNull { it.id == item.lastMessageId }
            item.asDomain(message)
                .let { convo ->
                    convo.copy(
                        user = usersMap.convoUser(convo),
                        group = groupsMap.convoGroup(convo)
                    ).also { VkMemoryCache[convo.id] = it }
                }
        }

        return MessagesHistoryInfo(
            messages = messages,
            convos = convos
        )
    }

    override suspend fun getById(
        peerCmIds: List<Long>?,
        peerId: Long?,
        messagesIds: List<Long>?,
        cmIds: List<Long>?,
        extended: Boolean?,
        fields: String?
    ): ApiResult<List<VkMessage>, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        val requestModel = MessagesGetByIdRequest(
            peerCmIds = peerCmIds,
            peerId = peerId,
            messagesIds = messagesIds,
            cmIds = cmIds,
            extended = extended,
            fields = fields
        )

        messagesService.getById(requestModel.map).mapApiResult(
            successMapper = { apiResponse ->
                val response = apiResponse.requireResponse()

                val messages = response.items

                val profilesList = response.profiles.orEmpty().map(VkUserData::mapToDomain)
                val groupsList = response.groups.orEmpty().map(VkGroupData::mapToDomain)
                val contactsList = response.contacts.orEmpty().map(VkContactData::mapToDomain)

                val usersMap = VkUsersMap.forUsers(profilesList)
                val groupsMap = VkGroupsMap.forGroups(groupsList)

                val domainMessages = messages.map { message ->
                    message.asDomain().withSenders(usersMap, groupsMap)
                }

                launch(Dispatchers.IO) {
                    messageDao.insertAll(domainMessages.map(VkMessage::asEntity))
                    userDao.insertAll(profilesList.map(VkUser::asEntity))
                    groupDao.insertAll(groupsList.map(VkGroupDomain::asEntity))
                }

                VkMemoryCache.appendUsers(profilesList)
                VkMemoryCache.appendGroups(groupsList)
                VkMemoryCache.appendContacts(contactsList)

                domainMessages
            },
            errorMapper = { error -> error?.toDomain() }
        )
    }

    override suspend fun send(
        peerId: Long,
        randomId: Long,
        message: String?,
        forward: String?,
        attachments: List<VkAttachment>?,
        formatData: VkMessage.FormatData?
    ): ApiResult<MessagesSendResponse, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        val requestModel = MessagesSendRequest(
            peerId = peerId,
            randomId = randomId,
            message = message,
            forward = forward,
            attachments = attachments,
            formatData = formatData
        )

        messagesService.send(requestModel.map).mapApiDefault()
    }

    override suspend fun setActivity(
        peerId: Long,
        type: String
    ): ApiResult<Int, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        messagesService.setActivity(
            mapOf("peer_id" to peerId.toString(), "type" to type)
        ).mapApiDefault()
    }

    override suspend fun markAsRead(
        peerId: Long,
        startMessageId: Long?
    ): ApiResult<Int, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        val requestModel = MessagesMarkAsReadRequest(
            peerId = peerId,
            startMessageId = startMessageId
        )

        messagesService.markAsRead(requestModel.map).mapApiDefault()
    }

    override suspend fun getHistoryAttachments(
        peerId: Long,
        count: Int?,
        offset: Int?,
        attachmentTypes: List<String>,
        cmId: Long
    ): ApiResult<List<VkAttachmentHistoryMessage>, RestApiErrorDomain> =
        withContext(Dispatchers.IO) {
            val requestModel = MessagesGetHistoryAttachmentsRequest(
                peerId = peerId,
                extended = true,
                count = count,
                offset = offset,
                preserveOrder = true,
                attachmentTypes = attachmentTypes,
                cmId = cmId,
                fields = VkConstants.ALL_FIELDS
            )

            messagesService.getHistoryAttachments(requestModel.map).mapApiResult(
                successMapper = { apiResponse ->
                    val response = apiResponse.requireResponse()

                    val profilesList = response.profiles.orEmpty().map(VkUserData::mapToDomain)
                    val groupsList = response.groups.orEmpty().map(VkGroupData::mapToDomain)
                    val contactsList = response.contacts.orEmpty().map(VkContactData::mapToDomain)

                    VkMemoryCache.appendUsers(profilesList)
                    VkMemoryCache.appendGroups(groupsList)
                    VkMemoryCache.appendContacts(contactsList)

                    launch(Dispatchers.IO) {
                        userDao.insertAll(profilesList.map(VkUser::asEntity))
                        groupDao.insertAll(groupsList.map(VkGroupDomain::asEntity))
                    }

                    response.items.map(VkAttachmentHistoryMessageData::toDomain)
                },
                errorMapper = { error ->
                    error?.toDomain()
                }
            )
        }

    override suspend fun createChat(
        userIds: List<Long>?,
        title: String?
    ): ApiResult<Long, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        val requestModel = MessagesCreateChatRequest(
            userIds = userIds,
            title = title
        )

        messagesService.createChat(requestModel.map).mapApiResult(
            successMapper = { apiResponse ->
                apiResponse.requireResponse().chatId
            },
            errorMapper = { error -> error?.toDomain() }
        )
    }

    override suspend fun pin(
        peerId: Long,
        messageId: Long?,
        cmId: Long?
    ): ApiResult<VkMessage, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        val requestModel = MessagesPinMessageRequest(
            peerId = peerId,
            messageId = messageId,
            cmId = cmId
        )

        messagesService.pin(requestModel.map).mapApiResult(
            successMapper = { apiResponse ->
                apiResponse.requireResponse().asDomain()
            },
            errorMapper = { error -> error?.toDomain() }
        )
    }

    override suspend fun unpin(
        peerId: Long
    ): ApiResult<Int, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        val requestModel = MessagesUnpinMessageRequest(peerId = peerId)
        messagesService.unpin(requestModel.map).mapApiDefault()
    }

    override suspend fun markAsImportant(
        peerId: Long,
        messageIds: List<Long>?,
        cmIds: List<Long>?,
        important: Boolean
    ): ApiResult<List<Long>, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        val requestModel = MessagesMarkAsImportantRequest(
            messagesIds = messageIds.orEmpty(),
            important = important
        )
        messagesService.markAsImportant(requestModel.map).mapApiResult(
            successMapper = { apiResponse ->
                apiResponse.requireResponse().marked.map { it.cmId }
            },
            errorMapper = { error -> error?.toDomain() }
        )
    }

    override suspend fun delete(
        peerId: Long,
        messageIds: List<Long>?,
        cmIds: List<Long>?,
        spam: Boolean,
        deleteForAll: Boolean
    ): ApiResult<List<Any>, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        val requestModel = MessagesDeleteRequest(
            peerId = peerId,
            messagesIds = messageIds,
            cmIds = cmIds,
            isSpam = spam,
            deleteForAll = deleteForAll
        )
        messagesService.delete(requestModel.map).mapApiDefault()
    }

    override suspend fun storeMessages(messages: List<VkMessage>) {
        messageDao.insertAll(messages.map(VkMessage::asEntity))
    }

    override suspend fun edit(
        peerId: Long,
        messageId: Long?,
        cmId: Long?,
        message: String?,
        lat: Float?,
        long: Float?,
        attachments: List<VkAttachment>?,
        notParseLinks: Boolean,
        keepSnippets: Boolean,
        keepForwardedMessages: Boolean,
        formatData: VkMessage.FormatData?
    ): ApiResult<Int, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        val requestModel = MessagesEditRequest(
            peerId = peerId,
            messageId = messageId,
            cmId = cmId,
            message = message,
            lat = lat,
            long = long,
            attachments = attachments,
            notParseLinks = notParseLinks,
            keepSnippets = keepSnippets,
            keepForwardedMessages = keepForwardedMessages,
            formatData = formatData
        )

        messagesService.edit(requestModel.map).mapApiDefault()
    }

    override suspend fun getChat(
        chatId: Long,
        fields: String?
    ): ApiResult<VkChatData, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        val requestModel = MessagesGetChatRequest(
            chatId = chatId,
            fields = fields
        )

        messagesService.getChat(requestModel.map).mapApiDefault()
    }

    override suspend fun getConvoMembers(
        peerId: Long,
        offset: Int?,
        count: Int?,
        extended: Boolean?,
        fields: String?
    ): ApiResult<MessagesGetConvoMembersResponse, RestApiErrorDomain> =
        withContext(Dispatchers.IO) {
            val requestModel = MessagesGetConvoMembersRequest(
                peerId = peerId,
                offset = offset,
                count = count,
                extended = extended,
                fields = fields
            )

            messagesService.getConvoMembers(requestModel.map).mapApiDefault()
        }

    override suspend fun removeChatUser(
        chatId: Long,
        memberId: Long
    ): ApiResult<Int, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        val requestModel = MessagesRemoveChatUserRequest(
            chatId = chatId,
            memberId = memberId
        )

        messagesService.removeChatUser(requestModel.map).mapApiDefault()
    }

    override suspend fun getMessageReadPeers(
        peerId: Long,
        cmId: Long
    ): ApiResult<MessagesGetReadPeersResponse, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        messagesService.getMessageReadPeers(
            mapOf(
                "peer_id" to peerId.toString(),
                "cmid" to cmId.toString(),
                "extended" to "1",
                "fields" to VkConstants.USER_FIELDS
            )
        ).mapApiDefault()
    }

    override suspend fun getReactionAssets(): ApiResult<List<VkReactionAsset>, RestApiErrorDomain> =
        withContext(Dispatchers.IO) {
            reactionAssets?.let { return@withContext ApiResult.success(it) }

            messagesService.getReactionsAssets().mapApiResult(
                successMapper = { apiResponse ->
                    val response = apiResponse.requireResponse()

                    launch(Dispatchers.IO) {
                        snapshots.save(
                            key = REACTION_ASSETS_KEY,
                            value = response,
                            type = MessagesGetReactionsAssetsResponse::class.java
                        )
                    }

                    mapReactionAssets(response).also { reactionAssets = it }
                },
                errorMapper = { error -> error?.toDomain() }
            )
        }

    override suspend fun getCachedReactionAssets(): List<VkReactionAsset> =
        withContext(Dispatchers.IO) {
            reactionAssets
                ?: snapshots
                    .load(REACTION_ASSETS_KEY, MessagesGetReactionsAssetsResponse::class.java)
                    ?.let(::mapReactionAssets)
                    .orEmpty()
        }

    /** Reactions that can be sent come first, in the order VK gives for the picker. */
    private fun mapReactionAssets(
        response: MessagesGetReactionsAssetsResponse
    ): List<VkReactionAsset> {
        val assets = response.assets.orEmpty()
        val availableIds = response.reactionIds ?: assets.map { it.reactionId }

        return assets
            .mapNotNull { it.asDomain(isAvailable = it.reactionId in availableIds) }
            .sortedBy { asset ->
                availableIds.indexOf(asset.id).takeIf { it >= 0 } ?: Int.MAX_VALUE
            }
    }

    override suspend fun setReaction(
        peerId: Long,
        cmId: Long,
        reactionId: Int?
    ): ApiResult<Int, RestApiErrorDomain> = withContext(Dispatchers.IO) {
        val params = mapOf(
            "peer_id" to peerId.toString(),
            "cmid" to cmId.toString()
        )

        if (reactionId == null) {
            messagesService.deleteReaction(params).mapApiDefault()
        } else {
            messagesService
                .sendReaction(params + ("reaction_id" to reactionId.toString()))
                .mapApiDefault()
        }
    }

    private companion object {
        const val REACTION_ASSETS_KEY = "reaction_assets"
    }
}
