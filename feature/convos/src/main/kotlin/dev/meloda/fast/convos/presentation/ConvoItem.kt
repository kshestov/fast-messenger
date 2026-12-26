package dev.meloda.fast.convos.presentation

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.layout.heightIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ElevatedAssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.basic.ContentAlpha
import dev.meloda.fast.ui.basic.LocalContentAlpha
import dev.meloda.fast.ui.components.DotsFlashing
import dev.meloda.fast.ui.model.vk.ConvoOption
import dev.meloda.fast.ui.model.vk.UiConvo
import dev.meloda.fast.ui.util.getImage
import dev.meloda.fast.ui.util.getResourcePainter
import dev.meloda.fast.ui.util.getString
import androidx.compose.ui.unit.sp

val BirthdayColor = Color(0xffb00b69)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConvoItem(
    onItemClick: (convoId: Long) -> Unit,
    onItemLongClick: (convoId: Long) -> Unit,
    onOptionClicked: (ConvoOption) -> Unit,
    maxLines: Int,
    isUserAccount: Boolean,
    convo: UiConvo,
    modifier: Modifier = Modifier
) {
    val hapticFeedback = LocalHapticFeedback.current

    // Sizes are set in dp, like in Telegram, independent of the system font scale.
    val typography = MaterialTheme.typography
    val titleStyle = remember(typography) {
        typography.titleMedium.merge(
            TextStyle(
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold
            )
        )
    }
    val messageStyle = remember(typography) {
        typography.bodyLarge.merge(
            TextStyle(fontSize = 15.sp, lineHeight = 19.sp)
        )
    }
    val dateStyle = remember(typography) {
        typography.bodySmall.merge(
            TextStyle(fontSize = 13.sp, lineHeight = 16.sp)
        )
    }
    val badgeStyle = remember(typography) {
        typography.labelMedium.merge(
            TextStyle(
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium
            )
        )
    }

    val bottomStartCornerRadius by animateDpAsState(
        targetValue = if (convo.isExpanded) 10.dp else 34.dp,
        label = "bottomStartCornerRadius"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { onItemClick(convo.id) },
                onLongClick = {
                    onItemLongClick(convo.id)
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            )
    ) {
        val showBackground by remember(convo) {
            derivedStateOf { convo.isExpanded }
        }

        AnimatedVisibility(
            visible = showBackground,
            modifier = Modifier
                .matchParentSize()
                .padding(start = 8.dp),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(
                        RoundedCornerShape(
                            topStart = 34.dp,
                            bottomStart = bottomStartCornerRadius
                        )
                    )
                    .background(MaterialTheme.colorScheme.surfaceColorAtElevation(5.dp))
            )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.size(54.dp)) {
                    if (isUserAccount) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(32.dp),
                                painter = painterResource(id = R.drawable.ic_bookmark_round_24),
                                contentDescription = "Favorites icon",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    } else {
                        val avatarImage = convo.avatar?.getImage()
                        if (avatarImage is Painter) {
                            Icon(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                                painter = avatarImage,
                                contentDescription = "Avatar",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        } else {
                            AsyncImage(
                                model = avatarImage,
                                contentDescription = "Avatar",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                                placeholder = painterResource(id = R.drawable.ic_account_circle_fill_round_24)
                            )
                        }
                    }

                    if (convo.isPinned) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
                                .background(MaterialTheme.colorScheme.outline)
                        ) {
                            Icon(
                                modifier = Modifier
                                    .height(14.dp)
                                    .align(Alignment.Center),
                                painter = painterResource(id = R.drawable.ic_keep_fill_round_24),
                                contentDescription = "Pin icon",
                                tint = Color.White
                            )
                        }
                    }

                    if (convo.isOnline) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .size(14.4.dp)
                                .background(
                                    MaterialTheme.colorScheme.background
                                )
                                .padding(1.6.dp)
                                .align(Alignment.BottomEnd)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .matchParentSize()
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }

                    if (convo.isBirthday) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .size(16.dp)
                                .background(
                                    MaterialTheme.colorScheme.background
                                )
                                .padding(2.dp)
                                .align(Alignment.TopEnd)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .matchParentSize()
                                    .background(BirthdayColor)
                            ) {
                                Icon(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .size(10.dp),
                                    painter = painterResource(id = R.drawable.ic_cake_fill_round_24),
                                    contentDescription = "Birthday icon",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 54.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                modifier = Modifier.weight(1f, fill = false),
                                text = convo.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = titleStyle,
                            )
                            if (convo.isMuted) {
                                Icon(
                                    modifier = Modifier
                                        .padding(start = 4.dp)
                                        .size(16.dp),
                                    painter = painterResource(R.drawable.ic_notifications_off_fill_round_24),
                                    contentDescription = stringResource(R.string.chat_muted),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // Read status of our last message, the same marks as in the chat:
                        // a clock while sending, one check when sent, two when read.
                        // Not shown in the chat with yourself, where nobody reads.
                        val lastMessage = convo.lastMessage
                        if (lastMessage != null && lastMessage.isOut && !convo.isAccount) {
                            Icon(
                                modifier = Modifier.size(16.dp),
                                painter = painterResource(
                                    when {
                                        lastMessage.id <= 0 -> R.drawable.ic_schedule_round_24
                                        convo.isUnread -> R.drawable.ic_check_round_24
                                        else -> R.drawable.ic_done_all_round_24
                                    }
                                ),
                                tint = MaterialTheme.colorScheme.primary,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                        }

                        LocalContentAlpha(alpha = ContentAlpha.medium) {
                            Text(
                                text = convo.date,
                                maxLines = 1,
                                style = dateStyle
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (convo.interactionText != null) {
                                Text(
                                    text = convo.interactionText.orEmpty(),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = messageStyle
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                DotsFlashing(
                                    modifier = Modifier
                                        .align(Alignment.Bottom)
                                        .padding(bottom = 7.dp),
                                    dotSize = 4.dp,
                                    dotColor = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                convo.attachmentImage?.getResourcePainter()?.let { painter ->
                                    Icon(
                                        modifier = Modifier.size(16.dp),
                                        painter = painter,
                                        contentDescription = "attachment image",
                                        tint = MaterialTheme.colorScheme.primary
                                    )

                                    Spacer(modifier = Modifier.width(3.dp))
                                }

                                LocalContentAlpha(alpha = ContentAlpha.medium) {
                                    Text(
                                        modifier = Modifier.weight(1f),
                                        text = kotlin.run {
                                            val builder =
                                                AnnotatedString.Builder(convo.message.text)

                                            convo.message.spanStyles.forEach { spanStyleRange ->
                                                val updatedSpanStyle =
                                                    if (spanStyleRange.item.color == Color.Red) {
                                                        spanStyleRange.item.copy(color = MaterialTheme.colorScheme.primary)
                                                    } else {
                                                        spanStyleRange.item
                                                    }

                                                builder.addStyle(
                                                    style = updatedSpanStyle,
                                                    start = spanStyleRange.start,
                                                    end = spanStyleRange.end
                                                )
                                            }

                                            convo.message.paragraphStyles.forEach { style ->
                                                builder.addStyle(
                                                    style = style.item,
                                                    start = style.start,
                                                    end = style.end
                                                )
                                            }

                                            builder.toAnnotatedString()
                                        },
                                        minLines = 1,
                                        maxLines = maxLines,
                                        style = messageStyle,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        convo.unreadCount?.let { count ->
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                                    .background(
                                        // Muted chats do not ask for attention
                                        if (convo.isMuted) MaterialTheme.colorScheme.outline
                                        else MaterialTheme.colorScheme.primary
                                    )
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = count,
                                    style = badgeStyle,
                                    color = if (convo.isMuted) MaterialTheme.colorScheme.surface
                                    else MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))
            }

            AnimatedVisibility(convo.isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .padding(start = 8.dp)
                ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(4.dp))

                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        overscrollEffect = null,
                    ) {
                        itemsIndexed(
                            items = convo.options.toList(),
                            key = { _, option -> option.hashCode() }
                        ) { index, option ->
                            if (index == 0) {
                                Spacer(modifier = Modifier.width(8.dp))
                            }

                            ElevatedAssistChip(
                                onClick = { onOptionClicked(option) },
                                leadingIcon = {
                                    option.icon.getResourcePainter()?.let { painter ->
                                        Icon(
                                            painter = painter,
                                            contentDescription = "Chip icon",
                                            modifier = Modifier.size(16.dp),
                                            tint = if (option is ConvoOption.Delete) {
                                                MaterialTheme.colorScheme.error
                                            } else LocalContentColor.current
                                        )
                                    }
                                },
                                label = {
                                    Text(text = option.title.getString().orEmpty())
                                }
                            )

                            if (index == convo.options.lastIndex) {
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                        }
                    }
                }
            }

            val bottomSpacerHeight by animateDpAsState(
                targetValue = if (convo.isExpanded) 4.dp else 8.dp,
                label = "bottomSpacerHeight"
            )

            Spacer(modifier = Modifier.height(bottomSpacerHeight))
        }
    }
}
