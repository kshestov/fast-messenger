package dev.meloda.fast.domain.util

import android.content.res.Resources
import androidx.compose.ui.text.buildAnnotatedString
import dev.meloda.fast.common.provider.ResourceProvider
import dev.meloda.fast.model.api.domain.VkConvo
import dev.meloda.fast.model.api.domain.VkMessage
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.model.vk.MessageUiItem
import dev.meloda.fast.ui.model.vk.SendingStatus
import dev.meloda.fast.ui.model.vk.UiForwardedMessage
import dev.meloda.fast.ui.model.vk.UiReaction
import dev.meloda.fast.common.ImmutableList.Companion.toImmutableList

fun VkMessage.asPresentation(
    convo: VkConvo,
    resourceProvider: ResourceProvider,
    showName: Boolean,
    prevMessage: VkMessage?,
    nextMessage: VkMessage?,
    showTimeInActionMessages: Boolean,
    isSelected: Boolean,
    reactionImages: Map<Int, String> = emptyMap()
): MessageUiItem = when {
    action != null -> MessageUiItem.ActionMessage(
        id = id,
        cmId = cmId,
        text = extractActionText(
            resources = resourceProvider.resources,
            youPrefix = resourceProvider.getString(R.string.you_message_prefix),
            showTime = showTimeInActionMessages
        )?.withActionPeers(this) ?: buildAnnotatedString { },
        actionCmId = actionCmId,
        sentAtSeconds = date
    )

    else -> MessageUiItem.Message(
        id = id,
        cmId = cmId,
        text = extractTextWithVisualizedMentions(
            isOut = isOut,
            originalText = text,
            formatData = formatData
        ),
        isOut = isOut,
        fromId = fromId,
        date = extractDate(),
        randomId = randomId,
        isInChat = isPeerChat(),
        name = extractTitle(),
        showDate = true,
        showAvatar = extractShowAvatar(nextMessage),
        showName = showName && extractShowName(prevMessage),
        avatar = extractAvatar(),
        isEdited = updateTime != null,
        isRead = isRead(convo),
        sendingStatus = when {
            isFailed() -> SendingStatus.FAILED
            id <= 0 -> SendingStatus.SENDING
            else -> SendingStatus.SENT
        },
        isSelected = isSelected,
        isPinned = isPinned,
        isImportant = isImportant,
        attachments = attachments?.ifEmpty { null }?.toImmutableList(),
        replyCmId = replyMessage?.cmId,
        replyTitle = extractReplyTitle(),
        replySummary = replyMessage?.extractReplySummary(resourceProvider.resources),
        forwards = forwards
            ?.map { it.asForwardPresentation(isOut = isOut, resources = resourceProvider.resources) }
            ?.ifEmpty { null }
            ?.toImmutableList(),
        sentAtSeconds = date,
        reactions = reactions.map { reaction ->
            UiReaction(
                id = reaction.id,
                count = reaction.count,
                imageUrl = reactionImages[reaction.id],
                isMine = reaction.id == myReactionId
            )
        }
    )
}

/** [isOut] is about the message that carries the forwarded one: it sets the colors. */
private fun VkMessage.asForwardPresentation(
    isOut: Boolean,
    resources: Resources
): UiForwardedMessage = UiForwardedMessage(
    authorPeerId = fromId.takeIf { it != 0L },
    name = extractFullTitle(),
    avatar = extractAvatar(),
    date = formatDateTime(resources, date * 1000L),
    text = extractTextWithVisualizedMentions(
        isOut = isOut,
        originalText = text,
        formatData = formatData
    ),
    attachments = attachments?.ifEmpty { null }?.toImmutableList(),
    attachmentsSummary = takeIf { it.hasAttachments() }
        // Without the rest the summary describes only what is attached
        ?.copy(text = null, forwards = null)
        ?.extractReplySummary(resources)
        ?.takeIf { it.isNotEmpty() },
    forwards = forwards
        ?.map { it.asForwardPresentation(isOut, resources) }
        ?.ifEmpty { null }
        ?.toImmutableList()
)
