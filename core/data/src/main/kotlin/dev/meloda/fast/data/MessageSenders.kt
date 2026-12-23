package dev.meloda.fast.data

import dev.meloda.fast.model.api.domain.VkMessage

/**
 * Fills the authors of a message, of the message it replies to and of every message
 * forwarded in it, at any depth, from the profiles and groups of one response.
 */
internal fun VkMessage.withSenders(usersMap: VkUsersMap, groupsMap: VkGroupsMap): VkMessage =
    copy(
        user = usersMap.messageUser(this),
        group = groupsMap.messageGroup(this),
        actionUser = usersMap.messageActionUser(this),
        actionGroup = groupsMap.messageActionGroup(this),
        replyMessage = replyMessage?.withSenders(usersMap, groupsMap),
        forwards = forwards?.map { it.withSenders(usersMap, groupsMap) }
    )
