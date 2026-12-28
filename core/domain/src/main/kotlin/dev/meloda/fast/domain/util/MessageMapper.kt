package dev.meloda.fast.domain.util

import android.content.res.Resources
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import dev.meloda.fast.common.extensions.orDots
import dev.meloda.fast.common.model.UiImage
import dev.meloda.fast.common.model.UiText
import dev.meloda.fast.common.model.parseString
import dev.meloda.fast.data.UserConfig
import dev.meloda.fast.model.api.PeerType.Companion.getPeerType
import dev.meloda.fast.model.api.domain.VkMessage
import dev.meloda.fast.ui.R
import java.text.SimpleDateFormat
import java.util.Locale

import dev.meloda.fast.model.api.domain.photo

fun VkMessage.extractAvatar() = when {
    isUser() -> {
        if (isAccount(id)) null
        else user?.photo(200)
    }

    isGroup() -> {
        group?.photo(200)
    }

    else -> null
}?.let(UiImage::Url) ?: UiImage.Resource(R.drawable.ic_account_circle_fill_round_24)

fun VkMessage.extractDate(): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(date * 1000L)

fun VkMessage.extractTitle(): String = when {
    isUser() -> "%s %s".format(
        user?.firstName.orDots(),
        user?.lastName?.firstOrNull()?.toString().orEmpty().plus(".")
    )

    isGroup() -> group?.name.orDots()

    // fromId = 0 приходит у служебных сообщений и у reply на них: показываем заглушку, а не падаем
    else -> null.orDots()
}

/** The author with the whole last name, for places with enough room. */
fun VkMessage.extractFullTitle(): String =
    user?.takeIf { isUser() }?.fullName?.takeIf { it.isNotBlank() } ?: extractTitle()

fun VkMessage.extractReplyTitle(): String? = replyMessage?.extractTitle()

fun VkMessage.extractReplySummary(resources: Resources): AnnotatedString? =
    extractMessage(
        resources = resources,
        lastMessage = this,
        peerId = peerId,
        peerType = getPeerType(),
        showPeer = false
    )

fun VkMessage.extractShowAvatar(nextMessage: VkMessage?): Boolean {
    if (isOut) return false
    return nextMessage == null || nextMessage.fromId != fromId
}

fun VkMessage.extractShowName(prevMessage: VkMessage?): Boolean {
    if (isOut || !isPeerChat()) return false
    return prevMessage == null || prevMessage.fromId != fromId
}

/** Tag of the names in a service message, the annotation is the id of the peer. */
const val ACTION_PEER_TAG = "peer"

/** Marks those named in this text of the service [message], except the user himself. */
fun AnnotatedString.withActionPeers(message: VkMessage): AnnotatedString = buildAnnotatedString {
    val source = this@withActionPeers
    append(source)

    fun mark(peerId: Long?, name: String?, from: Int): Int? {
        if (peerId == null || peerId == 0L || name.isNullOrBlank()) return null
        if (peerId == UserConfig.userId) return null
        val start = source.text.indexOf(name, startIndex = from).takeIf { it >= 0 } ?: return null
        val end = start + name.length
        addStringAnnotation(ACTION_PEER_TAG, peerId.toString(), start, end)
        return end
    }

    val authorName = (message.user?.fullName ?: message.group?.name)
        ?.takeIf(source.text::startsWith)
    val authorEnd = mark(message.fromId, authorName, from = 0)

    val memberId = message.actionMemberId
    if (memberId != message.fromId || authorEnd == null) {
        mark(memberId, message.actionUser?.fullName ?: message.actionGroup?.name, authorEnd ?: 0)
    }
}

fun VkMessage.extractActionText(
    resources: Resources,
    youPrefix: String,
    showTime: Boolean
): AnnotatedString? {
    val lastMessage = this

    val action = lastMessage.action ?: return null

    val formattedMessageDate =
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(lastMessage.date * 1000L)

    val fromId = lastMessage.fromId
    val text = lastMessage.actionText.orDots()
    val groupName = lastMessage.group?.name.orDots()
    val userName = lastMessage.user?.fullName.orDots()
    val actionGroupName = lastMessage.actionGroup?.name.orDots()
    val actionUserName = lastMessage.actionUser?.fullName.orDots()
    val memberId = lastMessage.actionMemberId
    val isMemberUser = (memberId ?: 0) > 0
    val isMemberGroup = (memberId ?: 0) < 0

    val prefix = when {
        lastMessage.fromId == UserConfig.userId -> youPrefix
        lastMessage.isGroup() -> groupName
        lastMessage.isUser() -> userName
        else -> null
    }.orDots()

    val memberPrefix = when {
        memberId == UserConfig.userId -> youPrefix
        isMemberUser -> actionUserName
        isMemberGroup -> actionGroupName
        else -> null
    }.orDots()

    return buildAnnotatedString {
        when (action) {
            VkMessage.Action.CHAT_CREATE -> {
                val string = UiText.ResourceParams(
                    R.string.message_action_chat_created,
                    listOf(prefix, text)
                ).parseString(resources)
                    .orEmpty()
                    .let { text ->
                        if (showTime) {
                            text.plus("\n")
                                .plus(formattedMessageDate)
                        } else text
                    }.also(::append)

                addStyle(
                    style = SpanStyle(fontWeight = FontWeight.Medium),
                    start = 0,
                    end = prefix.length
                )

                val textStartIndex = string.indexOf(text)

                addStyle(
                    style = SpanStyle(fontWeight = FontWeight.Medium),
                    start = textStartIndex,
                    end = textStartIndex + text.length
                )
            }

            VkMessage.Action.CHAT_TITLE_UPDATE -> {
                val string = UiText.ResourceParams(
                    R.string.message_action_chat_renamed,
                    listOf(prefix, text)
                ).parseString(resources)
                    .orEmpty()
                    .let { text ->
                        if (showTime) {
                            text.plus("\n")
                                .plus(formattedMessageDate)
                        } else text
                    }.also(::append)

                addStyle(
                    style = SpanStyle(fontWeight = FontWeight.Medium),
                    start = 0,
                    end = prefix.length
                )

                val textStartIndex = string.indexOf(text)

                addStyle(
                    style = SpanStyle(fontWeight = FontWeight.Medium),
                    start = textStartIndex,
                    end = textStartIndex + text.length
                )
            }

            VkMessage.Action.CHAT_PHOTO_UPDATE -> {
                UiText.ResourceParams(
                    R.string.message_action_chat_photo_update,
                    listOf(prefix)
                ).parseString(resources)
                    .orEmpty()
                    .let { text ->
                        if (showTime) {
                            text.plus("\n")
                                .plus(formattedMessageDate)
                        } else text
                    }.also(::append)

                addStyle(
                    style = SpanStyle(fontWeight = FontWeight.Medium),
                    start = 0,
                    end = prefix.length
                )
            }

            VkMessage.Action.CHAT_PHOTO_REMOVE -> {
                UiText.ResourceParams(
                    R.string.message_action_chat_photo_remove,
                    listOf(prefix)
                ).parseString(resources)
                    .orEmpty()
                    .let { text ->
                        if (showTime) {
                            text.plus("\n")
                                .plus(formattedMessageDate)
                        } else text
                    }.also(::append)

                addStyle(
                    style = SpanStyle(fontWeight = FontWeight.Medium),
                    start = 0,
                    end = prefix.length
                )
            }

            VkMessage.Action.CHAT_KICK_USER -> {
                if (memberId == fromId) {
                    UiText.ResourceParams(
                        R.string.message_action_chat_user_left,
                        listOf(memberPrefix)
                    ).parseString(resources)
                        .orEmpty()
                        .let { text ->
                            if (showTime) {
                                text.plus("\n")
                                    .plus(formattedMessageDate)
                            } else text
                        }.also(::append)

                    addStyle(
                        style = SpanStyle(fontWeight = FontWeight.Medium),
                        start = 0,
                        end = memberPrefix.length
                    )
                } else {
                    val postfix =
                        if (memberId == UserConfig.userId) youPrefix.lowercase()
                        else lastMessage.actionUser.toString()

                    val string = UiText.ResourceParams(
                        R.string.message_action_chat_user_kicked,
                        listOf(prefix, postfix)
                    ).parseString(resources)
                        .orEmpty()
                        .let { text ->
                            if (showTime) {
                                text.plus("\n")
                                    .plus(formattedMessageDate)
                            } else text
                        }.also(::append)

                    addStyle(
                        style = SpanStyle(fontWeight = FontWeight.Medium),
                        start = 0,
                        end = prefix.length
                    )

                    val postfixStartIndex = string.indexOf(postfix, startIndex = prefix.length)

                    addStyle(
                        style = SpanStyle(fontWeight = FontWeight.Medium),
                        start = postfixStartIndex,
                        end = postfixStartIndex + postfix.length
                    )
                }
            }

            VkMessage.Action.CHAT_INVITE_USER -> {
                if (memberId == lastMessage.fromId) {
                    UiText.ResourceParams(
                        R.string.message_action_chat_user_returned,
                        listOf(memberPrefix)
                    ).parseString(resources)
                        .orEmpty()
                        .let { text ->
                            if (showTime) {
                                text.plus("\n")
                                    .plus(formattedMessageDate)
                            } else text
                        }.also(::append)

                    addStyle(
                        style = SpanStyle(fontWeight = FontWeight.Medium),
                        start = 0,
                        end = memberPrefix.length
                    )
                } else {
                    val postfix =
                        if (memberId == UserConfig.userId) youPrefix.lowercase()
                        else lastMessage.actionUser.toString()

                    val string = UiText.ResourceParams(
                        R.string.message_action_chat_user_invited,
                        listOf(prefix, postfix)
                    ).parseString(resources)
                        .orEmpty()
                        .let { text ->
                            if (showTime) {
                                text.plus("\n")
                                    .plus(formattedMessageDate)
                            } else text
                        }.also(::append)

                    addStyle(
                        style = SpanStyle(fontWeight = FontWeight.Medium),
                        start = 0,
                        end = prefix.length
                    )

                    val postfixStartIndex = string.indexOf(postfix, startIndex = prefix.length)

                    addStyle(
                        style = SpanStyle(fontWeight = FontWeight.Medium),
                        start = postfixStartIndex,
                        end = postfixStartIndex + postfix.length
                    )
                }
            }

            VkMessage.Action.CHAT_INVITE_USER_BY_LINK -> {
                UiText.ResourceParams(
                    R.string.message_action_chat_user_joined_by_link,
                    listOf(prefix)
                ).parseString(resources)
                    .orEmpty()
                    .let { text ->
                        if (showTime) {
                            text.plus("\n")
                                .plus(formattedMessageDate)
                        } else text
                    }.also(::append)

                addStyle(
                    style = SpanStyle(fontWeight = FontWeight.Medium),
                    start = 0,
                    end = prefix.length
                )
            }

            VkMessage.Action.CHAT_INVITE_USER_BY_CALL -> {
                UiText.ResourceParams(
                    R.string.message_action_chat_user_joined_by_call,
                    listOf(prefix)
                ).parseString(resources)
                    .orEmpty()
                    .let { text ->
                        if (showTime) {
                            text.plus("\n")
                                .plus(formattedMessageDate)
                        } else text
                    }.also(::append)

                addStyle(
                    style = SpanStyle(fontWeight = FontWeight.Medium),
                    start = 0,
                    end = prefix.length
                )
            }

            VkMessage.Action.CHAT_INVITE_USER_BY_CALL_LINK -> {
                UiText.ResourceParams(
                    R.string.message_action_chat_user_joined_by_call_link,
                    listOf(prefix)
                ).parseString(resources)
                    .orEmpty()
                    .let { text ->
                        if (showTime) {
                            text.plus("\n")
                                .plus(formattedMessageDate)
                        } else text
                    }.also(::append)

                addStyle(
                    style = SpanStyle(fontWeight = FontWeight.Medium),
                    start = 0,
                    end = prefix.length
                )
            }

            VkMessage.Action.CHAT_PIN_MESSAGE -> {
                // TODO: 16/07/2024, Danil Nikolaev: get pinned message by cmid
//                val messageText = lastMessage.text.orEmpty().trim()
//                val croppedMessage = messageText.take(40)
//                val hasMessageText = messageText.isNotEmpty()

                UiText.ResourceParams(
                    R.string.message_action_chat_pin_message,
                    listOf(prefix)
                ).parseString(resources)
                    .orEmpty()
//                    .let { text ->
//                        if (hasMessageText) {
//                            text.plus("«%s»".format(croppedMessage))
//                                .plus(if (messageText.length > 40) "..." else "")
//                        } else text
//                    }
                    .let { text ->
                        if (showTime) {
                            text.plus("\n")
                                .plus(formattedMessageDate)
                        } else text
                    }.also(::append)

                addStyle(
                    style = SpanStyle(fontWeight = FontWeight.Medium),
                    start = 0,
                    end = prefix.length
                )

//                if (hasMessageText) {
//                    val croppedIndex = fullText.indexOf(croppedMessage)
//
//                    addStyle(
//                        style = SpanStyle(fontWeight = FontWeight.Medium),
//                        start = croppedIndex - 1,
//                        end = croppedIndex - 1 + croppedMessage.length + 1
//                    )
//                }
            }

            VkMessage.Action.CHAT_UNPIN_MESSAGE -> {
                UiText.ResourceParams(
                    R.string.message_action_chat_unpin_message,
                    listOf(prefix)
                ).parseString(resources)
                    .orEmpty()
                    .let { text ->
                        if (showTime) {
                            text.plus("\n")
                                .plus(formattedMessageDate)
                        } else text
                    }.also(::append)

                addStyle(
                    style = SpanStyle(fontWeight = FontWeight.Medium),
                    start = 0,
                    end = prefix.length
                )
            }

            VkMessage.Action.CHAT_SCREENSHOT -> {
                UiText.ResourceParams(
                    R.string.message_action_chat_screenshot,
                    listOf(prefix)
                ).parseString(resources)
                    .orEmpty()
                    .let { text ->
                        if (showTime) {
                            text.plus("\n")
                                .plus(formattedMessageDate)
                        } else text
                    }.also(::append)

                addStyle(
                    style = SpanStyle(fontWeight = FontWeight.Medium),
                    start = 0,
                    end = prefix.length
                )
            }

            VkMessage.Action.CHAT_STYLE_UPDATE -> {
                UiText.ResourceParams(
                    R.string.message_action_chat_style_update,
                    listOf(prefix)
                ).parseString(resources)
                    .orEmpty()
                    .let { text ->
                        if (showTime) {
                            text.plus("\n")
                                .plus(formattedMessageDate)
                        } else text
                    }.also(::append)

                addStyle(
                    style = SpanStyle(fontWeight = FontWeight.Medium),
                    start = 0,
                    end = prefix.length
                )
            }
        }
    }
}
