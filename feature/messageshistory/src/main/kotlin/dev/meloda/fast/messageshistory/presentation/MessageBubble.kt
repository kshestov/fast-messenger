package dev.meloda.fast.messageshistory.presentation

import kotlin.math.abs
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.Text
import androidx.compose.foundation.clickable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.meloda.fast.common.ImmutableList
import dev.meloda.fast.common.emptyImmutableList
import dev.meloda.fast.domain.util.annotated
import dev.meloda.fast.messageshistory.presentation.attachments.Attachments
import dev.meloda.fast.messageshistory.presentation.attachments.endsWithRowAttachment
import dev.meloda.fast.messageshistory.presentation.attachments.Reply
import dev.meloda.fast.model.api.domain.VkAttachment
import dev.meloda.fast.model.api.domain.VkStickerDomain
import dev.meloda.fast.model.api.domain.VkVideoMessageDomain
import dev.meloda.fast.messageshistory.presentation.attachments.linkPreview
import dev.meloda.fast.model.api.domain.VkLinkDomain
import dev.meloda.fast.ui.common.FastPreview
import dev.meloda.fast.ui.model.vk.SendingStatus
import dev.meloda.fast.ui.model.vk.UiForwardedMessage
import dev.meloda.fast.ui.theme.AppTheme
import dev.meloda.fast.ui.theme.LocalThemeConfig

@Composable
fun MessageBubble(
    modifier: Modifier = Modifier,
    text: AnnotatedString?,
    isOut: Boolean,
    date: String,
    isEdited: Boolean,
    isRead: Boolean,
    sendingStatus: SendingStatus,
    isPinned: Boolean,
    isImportant: Boolean,
    isSelected: Boolean,
    attachments: ImmutableList<VkAttachment>?,
    replyTitle: String?,
    replySummary: AnnotatedString? = null,
    forwards: ImmutableList<UiForwardedMessage>? = null,
    /** Shown at the top of the bubble when it isn't null. */
    authorName: String? = null,
    authorColor: Color = Color.Unspecified,
    onNameClick: () -> Unit = {},
    onClick: (VkAttachment) -> Unit = {},
    onLongClick: (VkAttachment) -> Unit = {},
    onAuthorClick: (peerId: Long) -> Unit = {},
    onForwardLongClick: () -> Unit = {},
    onReplyClick: () -> Unit = {},
) {
    val density = LocalDensity.current

    // VK doesn't always attach the page a link in the text leads to
    @Suppress("NAME_SHADOWING")
    val attachments = attachments ?: textLinkAttachment(text)

    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongClick by rememberUpdatedState(onLongClick)

    val theme = LocalThemeConfig.current
    val colors = messageBubbleColors(isOut = isOut)
    val bubbleBackgroundColor by animateColorAsState(targetValue = colors.container)

    val shouldShowBubble = !text.isNullOrEmpty() || !forwards.isNullOrEmpty()

    val hasTopPart = replyTitle != null || authorName != null

    // The name must fit, even over a very short text
    val textMeasurer = rememberTextMeasurer()
    val authorWidth = remember(authorName, density, textMeasurer) {
        if (authorName == null) 0.dp
        else with(density) {
            textMeasurer.measure(authorName, AuthorNameStyle, maxLines = 1).size.width.toDp() + 26.dp
        }.coerceAtMost(260.dp)
    }

    var containerWidth by remember {
        mutableIntStateOf(0)
    }

    val minDateContainerWidth = remember(isEdited, isOut, isPinned, isImportant) {
        val mainPart = if (isEdited) 50 else 30
        val readIndicatorPart = if (isOut) 14 else 0
        val pinnedIndicatorPart = if (isPinned) 14 else 0
        val importantIndicatorPart = if (isImportant) 14 else 0

        (mainPart + readIndicatorPart + pinnedIndicatorPart + importantIndicatorPart).dp
    }

    val dateContainerWidth by animateDpAsState(
        targetValue = minDateContainerWidth,
        label = "dateContainerWidth"
    )

    CompositionLocalProvider(LocalContentColor provides colors.content) {
        Column(
            modifier = modifier
                .wrapContentWidth()
                .onGloballyPositioned {
                    containerWidth = it.size.width
                }
        ) {
            if (authorName != null) {
                Text(
                    text = authorName,
                    modifier = Modifier
                        .width(with(density) { containerWidth.toDp() })
                        .clip(
                            RoundedCornerShape(
                                topStart = BubbleCornerRadius,
                                topEnd = BubbleCornerRadius
                            )
                        )
                        .background(colors.container)
                        .clickable(onClick = onNameClick)
                        .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 2.dp),
                    color = authorColor,
                    style = AuthorNameStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (replyTitle != null) {
                Reply(
                    modifier = Modifier.width(with(density) { containerWidth.toDp() }),
                    shape = RoundedCornerShape(
                        topStart = if (authorName == null) BubbleCornerRadius else 0.dp,
                        topEnd = if (authorName == null) BubbleCornerRadius else 0.dp,
                    ),
                    onClick = onReplyClick,
                    title = replyTitle,
                    summary = replySummary,
                    backgroundColor = colors.replyContainer,
                    innerBackgroundColor = colors.replyInnerContainer,
                    titleColor = colors.replyTitle,
                    textColor = colors.replyText
                )
            }

            val textBubble: @Composable (minWidth: Dp) -> Unit = { minWidth ->
                // A short answer must leave room for the message it replies to
                val minBubbleWidth = maxOf(
                    minWidth,
                    authorWidth,
                    if (replyTitle != null) MinWidthWithReply else 56.dp
                )
                Box(
                    modifier = modifier
                        .widthIn(min = minBubbleWidth)
                        .clip(
                            RoundedCornerShape(
                                topStart = if (hasTopPart) 0.dp else BubbleCornerRadius,
                                topEnd = if (hasTopPart) 0.dp else BubbleCornerRadius,
                                bottomStart = if (attachments != null) 0.dp else BubbleCornerRadius,
                                bottomEnd = if (attachments != null) 0.dp else BubbleCornerRadius
                            )
                        )
                        .background(bubbleBackgroundColor)
                        .padding(
                            start = 10.dp,
                            end = 10.dp,
                            top = if (hasTopPart) 0.dp else 5.dp,
                            bottom = if (replyTitle != null) 4.dp else 5.dp
                        )
                        .then(if (theme.enableAnimations) Modifier.animateContentSize() else Modifier),
                ) {
                    Column {
                        forwards?.forEach { forward ->
                            ForwardedMessage(
                                forward = forward,
                                isOut = isOut,
                                accentColor = colors.replyTitle,
                                summaryColor = colors.replyText,
                                modifier = Modifier.padding(
                                    start = 2.dp,
                                    end = 2.dp,
                                    top = 4.dp,
                                    bottom = 2.dp
                                ),
                                onClick = currentOnClick,
                                onLongClick = currentOnLongClick,
                                onAuthorClick = onAuthorClick,
                                onForwardLongClick = onForwardLongClick
                            )
                        }

                        if (!text.isNullOrEmpty()) {
                            TextWithDateLayout(
                                modifier = Modifier.widthIn(min = minBubbleWidth - 20.dp),
                                textPadding = 2.dp,
                                dateGap = 6.dp,
                                text = { onTextLayout ->
                                    MessageTextContainer(
                                        modifier = Modifier.padding(2.dp),
                                        text = text,
                                        isOut = isOut,
                                        isSelected = isSelected,
                                        onTextLayout = onTextLayout,
                                    )
                                },
                                date = if (attachments == null) {
                                    {
                                        Box {
                                            DateStatus(
                                                dateContainerWidth = dateContainerWidth,
                                                date = date,
                                                sendingStatus = sendingStatus,
                                                isImportant = isImportant,
                                                isPinned = isPinned,
                                                isEdited = isEdited,
                                                isOut = isOut,
                                                isRead = isRead
                                            )
                                        }
                                    }
                                } else null
                            )
                        } else if (attachments == null) {
                            // A bubble with nothing but forwarded messages still shows its time
                            Box(modifier = Modifier.align(Alignment.End).padding(top = 2.dp)) {
                                DateStatus(
                                    dateContainerWidth = dateContainerWidth,
                                    date = date,
                                    sendingStatus = sendingStatus,
                                    isImportant = isImportant,
                                    isPinned = isPinned,
                                    isEdited = isEdited,
                                    isOut = isOut,
                                    isRead = isRead
                                )
                            }
                        }
                    }
                }
            }

            val attachmentsBlock: @Composable (minWidth: Dp) -> Unit = { minWidth ->
                val attachments = attachments ?: emptyImmutableList()
                val firstAttachment = attachments.firstOrNull()
                val isMediaAttachment = firstAttachment is VkStickerDomain ||
                        firstAttachment is VkVideoMessageDomain
                val attachmentBackgroundColor = if (isMediaAttachment) {
                    Color.Transparent
                } else {
                    colors.container
                }

                Box(
                    modifier = Modifier
                        // Under a wider text bubble the attachments stretch to its width,
                        // so the two parts line up into one bubble
                        .widthIn(min = maxOf(minWidth, authorWidth))
                        .clip(
                            if (!shouldShowBubble) {
                                RoundedCornerShape(
                                    topStart = if (hasTopPart) 0.dp else BubbleCornerRadius,
                                    topEnd = if (hasTopPart) 0.dp else BubbleCornerRadius,
                                    bottomEnd = BubbleCornerRadius,
                                    bottomStart = BubbleCornerRadius,
                                )
                            } else RoundedCornerShape(
                                topStart = 0.dp,
                                topEnd = 0.dp,
                                bottomEnd = BubbleCornerRadius,
                                bottomStart = BubbleCornerRadius,
                            )
                        )
                        .background(attachmentBackgroundColor)
                ) {
                    // Attachments drawn as rows (links, files, places, posts) leave room
                    // under them for the time, so it does not cover their text
                    val endsWithRow = remember(attachments) {
                        endsWithRowAttachment(attachments.values)
                    }

                    Column {
                        Attachments(
                            withText = text != null,
                            withReply = hasTopPart,
                            modifier = Modifier,
                            attachments = attachments,
                            minPreviewWidth = maxOf(minWidth, authorWidth),
                            onClick = currentOnClick,
                            onLongClick = currentOnLongClick
                        )
                        if (endsWithRow) {
                            Spacer(modifier = Modifier.height(TimeRowHeight))
                        }
                    }

                    val dateStatusBackground = if (theme.darkMode) Color.Black.copy(alpha = 0.5f)
                    else Color.White.copy(alpha = 0.5f)

                    CompositionLocalProvider(LocalContentColor provides colors.content) {
                        DateStatus(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(bottom = 6.dp, end = 6.dp)
                                .widthIn(min = 42.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(dateStatusBackground)
                                .padding(4.dp),
                            dateContainerWidth = dateContainerWidth,
                            date = date,
                            sendingStatus = sendingStatus,
                            isImportant = isImportant,
                            isPinned = isPinned,
                            isEdited = isEdited,
                            isOut = isOut,
                            isRead = isRead
                        )
                    }
                }
            }

            BubbleParts(
                text = if (shouldShowBubble) textBubble else null,
                attachments = if (attachments != null) attachmentsBlock else null
            )
        }
    }
}

/** The page behind the first link in [text], once its preview is loaded. */
@Composable
private fun textLinkAttachment(text: AnnotatedString?): ImmutableList<VkAttachment>? {
    val url = remember(text) { text?.let(::findFirstLink) } ?: return null
    val preview = linkPreview(url) ?: return null
    return remember(url, preview) {
        ImmutableList.of<VkAttachment>(
            VkLinkDomain(
                url = url,
                title = preview.title,
                caption = null,
                photo = null,
                target = null,
                isFavorite = false
            )
        )
    }
}

private enum class BubbleSlot { Text, WideText, Attachments }

/**
 * Lays out the text part of a bubble over its attachments so both parts get
 * the same width in one layout pass: the attachments stretch to the text and
 * the text bubble stretches to wider attachments. Measuring widths after the
 * frame and feeding them back made the bubble visibly grow while scrolling.
 */
@Composable
private fun BubbleParts(
    text: (@Composable (minWidth: Dp) -> Unit)?,
    attachments: (@Composable (minWidth: Dp) -> Unit)?
) {
    SubcomposeLayout { constraints ->
        val loose = constraints.copy(minWidth = 0)

        val natural = text?.let { content ->
            subcompose(BubbleSlot.Text) { content(0.dp) }.map { it.measure(loose) }
        }.orEmpty()
        val textWidth = natural.maxOfOrNull { it.width } ?: 0

        val bottom = attachments?.let { content ->
            subcompose(BubbleSlot.Attachments) { content(textWidth.toDp()) }
                .map { it.measure(loose) }
        }.orEmpty()
        val attachmentsWidth = bottom.maxOfOrNull { it.width } ?: 0

        val top = if (text != null && attachmentsWidth > textWidth) {
            val width = attachmentsWidth.toDp()
            subcompose(BubbleSlot.WideText) { text(width) }
                .map { it.measure(loose.copy(minWidth = attachmentsWidth)) }
        } else natural

        val width = maxOf(top.maxOfOrNull { it.width } ?: 0, attachmentsWidth)
            .coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = top.sumOf { it.height } + bottom.sumOf { it.height }

        layout(width, height) {
            var y = 0
            (top + bottom).forEach {
                it.placeRelative(0, y)
                y += it.height
            }
        }
    }
}

/** Room left under row attachments for the time badge. */
private val TimeRowHeight = 28.dp

/** Bubble corner radius, the same as Telegram's default. */
private val BubbleCornerRadius = 17.dp

private val MinWidthWithReply = 200.dp

private val AuthorNameStyle = TextStyle(
    fontSize = 15.sp,
    lineHeight = 18.sp,
    fontWeight = FontWeight.Medium
)

/** Every author has a color of their own, the same in all the chats. */
@Composable
internal fun authorColor(peerId: Long): Color {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val colors = if (isDark) AuthorColorsDark else AuthorColorsLight
    return colors[(abs(peerId) % colors.size).toInt()]
}

private val AuthorColorsDark = listOf(
    Color(0xFFE17076), Color(0xFFFAA774), Color(0xFFA695E7), Color(0xFF7BC862),
    Color(0xFF6EC9CB), Color(0xFF65AADD), Color(0xFFEE7AAE)
)

private val AuthorColorsLight = listOf(
    Color(0xFFC03D33), Color(0xFFB85A14), Color(0xFF8544D6), Color(0xFF3A8A1E),
    Color(0xFF1B7F84), Color(0xFF126FA8), Color(0xFFCD4073)
)

/**
 * Lays out message text and the date/status block.
 *
 * The date goes to the end of the last text line when it fits there,
 * otherwise it moves to a separate line aligned to the end of the bubble.
 */
@Composable
private fun TextWithDateLayout(
    modifier: Modifier = Modifier,
    textPadding: Dp,
    dateGap: Dp,
    text: @Composable (onTextLayout: (TextLayoutResult) -> Unit) -> Unit,
    date: (@Composable () -> Unit)?,
) {
    val textLayoutHolder = remember { arrayOfNulls<TextLayoutResult>(1) }

    Layout(
        modifier = modifier,
        content = {
            Box { text { textLayoutHolder[0] = it } }
            if (date != null) Box { date() }
        }
    ) { measurables, constraints ->
        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val textPlaceable = measurables[0].measure(looseConstraints)
        val datePlaceable = measurables.getOrNull(1)?.measure(looseConstraints)

        if (datePlaceable == null) {
            return@Layout layout(
                width = textPlaceable.width.coerceAtLeast(constraints.minWidth),
                height = textPlaceable.height.coerceAtLeast(constraints.minHeight)
            ) {
                textPlaceable.placeRelative(0, 0)
            }
        }

        val paddingPx = textPadding.roundToPx()
        val gapPx = dateGap.roundToPx()
        val maxWidth = constraints.maxWidth

        val textLayout = textLayoutHolder[0]
        val lastLine = textLayout?.lineCount?.minus(1) ?: 0
        val isLtrLastLine = textLayout == null ||
                textLayout.getParagraphDirection(textLayout.getLineStart(lastLine)) ==
                ResolvedTextDirection.Ltr
        val lastLineRight = textLayout?.let { layout ->
            paddingPx + kotlin.math.ceil(layout.getLineRight(lastLine)).toInt()
        } ?: textPlaceable.width

        val inlineWidth = lastLineRight + gapPx + datePlaceable.width
        val fitsInline = isLtrLastLine && inlineWidth <= maxWidth

        val width: Int
        val height: Int
        val dateY: Int

        if (fitsInline) {
            width = maxOf(textPlaceable.width, inlineWidth)
            height = maxOf(textPlaceable.height, datePlaceable.height + paddingPx)
            val lastLineBottom = textLayout?.let { layout ->
                paddingPx + kotlin.math.ceil(layout.getLineBottom(lastLine)).toInt()
            } ?: textPlaceable.height
            dateY = (lastLineBottom - datePlaceable.height).coerceAtLeast(0)
        } else {
            width = maxOf(textPlaceable.width, datePlaceable.width)
            height = textPlaceable.height + datePlaceable.height
            dateY = textPlaceable.height
        }

        val finalWidth = width.coerceIn(constraints.minWidth, maxWidth)
        val finalHeight = height.coerceAtLeast(constraints.minHeight)

        layout(finalWidth, finalHeight) {
            textPlaceable.placeRelative(0, 0)
            datePlaceable.placeRelative(finalWidth - datePlaceable.width, dateY)
        }
    }
}

@Immutable
private data class MessageBubbleColors(
    val container: Color,
    val content: Color,
    val replyContainer: Color,
    val replyInnerContainer: Color,
    val replyTitle: Color,
    val replyText: Color
)

@Composable
private fun messageBubbleColors(isOut: Boolean): MessageBubbleColors {
    return if (isOut) {
        val containerColor = MaterialTheme.colorScheme.primaryContainer

        MessageBubbleColors(
            container = containerColor,
            content = MaterialTheme.colorScheme.onPrimaryContainer,
            replyContainer = containerColor,
            replyInnerContainer = MaterialTheme.colorScheme.background.copy(
                if (isSystemInDarkTheme()) 0.3f else 0.45f
            ),
            replyTitle = MaterialTheme.colorScheme.primary,
            replyText = MaterialTheme.colorScheme.onBackground
        )
    } else {
        val containerColor = MaterialTheme.colorScheme.surfaceContainer

        MessageBubbleColors(
            container = containerColor,
            content = MaterialTheme.colorScheme.onSurface,
            replyContainer = containerColor,
            replyInnerContainer = MaterialTheme.colorScheme.surfaceColorAtElevation(20.dp),
            replyTitle = MaterialTheme.colorScheme.primary,
            replyText = MaterialTheme.colorScheme.onBackground
        )
    }
}

@FastPreview
@Composable
private fun Bubble() {
    AppTheme(
        useDarkTheme = isSystemInDarkTheme(),
        useDynamicColors = true
    ) {
        Column {
            MessageBubble(
                modifier = Modifier,
                text = AnnotatedString("Some cool text"),
                isOut = true,
                date = "19:01",
                isEdited = true,
                isRead = true,
                sendingStatus = SendingStatus.SENT,
                isPinned = true,
                isImportant = true,
                isSelected = false,
                attachments = emptyImmutableList(),
                replyTitle = "Danil Nikolaev",
                replySummary = "2 photos".annotated(),
                onClick = {},
                onLongClick = {},
            )

            MessageBubble(
                modifier = Modifier,
                text = AnnotatedString("Some cool text"),
                isOut = false,
                date = "19:01",
                isEdited = true,
                isRead = true,
                sendingStatus = SendingStatus.SENT,
                isPinned = true,
                isImportant = true,
                isSelected = false,
                attachments = emptyImmutableList(),
                replyTitle = "Danil Nikolaev",
                replySummary = "2 photos".annotated(),
                onClick = {},
                onLongClick = {},
            )
        }
    }
}
