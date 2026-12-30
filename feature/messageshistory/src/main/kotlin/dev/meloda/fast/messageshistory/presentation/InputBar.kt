package dev.meloda.fast.messageshistory.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imeNestedScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.contextmenu.builder.item
import androidx.compose.foundation.text.contextmenu.modifier.appendTextContextMenuComponents
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.HapticFeedbackConstantsCompat
import dev.chrisbanes.haze.HazeState
import dev.meloda.fast.datastore.AppSettings
import dev.meloda.fast.domain.util.annotated
import dev.meloda.fast.messageshistory.model.ActionMode
import dev.meloda.fast.messageshistory.voice.VoiceRecordingState
import dev.meloda.fast.messageshistory.model.PendingAttachment
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.components.FastTextField
import dev.meloda.fast.ui.components.RippledClickContainer
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InputBar(
    modifier: Modifier = Modifier,
    message: TextFieldValue,
    hazeState: HazeState,
    showEmojiButton: Boolean,
    showAttachmentButton: Boolean,
    actionMode: ActionMode,
    replyTitle: String?,
    replyText: AnnotatedString?,
    attachments: List<PendingAttachment> = emptyList(),
    voiceRecording: VoiceRecordingState? = null,
    showKeyboard: Boolean,
    onMessageInputChanged: (TextFieldValue) -> Unit = {},
    onBoldRequested: () -> Unit = {},
    onItalicRequested: () -> Unit = {},
    onUnderlineRequested: () -> Unit = {},
    onLinkRequested: () -> Unit = {},
    onRegularRequested: () -> Unit = {},
    onSetMessageBarHeight: (Dp) -> Unit = {},
    onEmojiButtonLongClicked: () -> Unit = {},
    onPickPhotosClicked: () -> Unit = {},
    onPickFilesClicked: () -> Unit = {},
    onVideoMessageClicked: () -> Unit = {},
    onPendingAttachmentClicked: (key: Long) -> Unit = {},
    onPendingAttachmentRemoved: (key: Long) -> Unit = {},
    onActionButtonClicked: () -> Unit = {},
    onVoiceRecordingDeleted: () -> Unit = {},
    onReplyCloseClicked: () -> Unit = {},
    onKeyboardShown: () -> Unit
) {
    val view = LocalView.current
    val context = LocalContext.current
    val density = LocalDensity.current

    var localMessage by retain(message) {
        mutableStateOf(message)
    }

    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(showKeyboard) {
        if (showKeyboard) {
            onKeyboardShown()
            // There is no text field to focus while a voice message is recorded
            if (voiceRecording == null) focusRequester.requestFocus()
        }
    }

    val inputBarTopCornerRadius by animateDpAsState(
        targetValue = if (replyTitle == null) FloatingChipHeight / 2 else 0.dp,
        label = "inputBarTopCornerRadius"
    )

    val inputBarShape = RoundedCornerShape(
        topStart = inputBarTopCornerRadius,
        topEnd = inputBarTopCornerRadius,
        bottomStart = FloatingChipHeight / 2,
        bottomEnd = FloatingChipHeight / 2
    )

    // Input text: the same 17 sp as message text.
    val inputTextStyle = LocalTextStyle.current.merge(
        TextStyle(fontSize = 17.sp, lineHeight = 20.sp)
    )

    val iconTint = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .navigationBarsPadding()
            .imePadding()
    ) {
        AnimatedVisibility(attachments.isNotEmpty()) {
            PendingAttachmentsRow(
                attachments = attachments,
                onAttachmentClicked = onPendingAttachmentClicked,
                onRemoveClicked = onPendingAttachmentRemoved
            )
        }

        AnimatedVisibility(replyTitle != null) {
            ReplyContainer(
                modifier = Modifier.padding(
                    start = 8.dp,
                    end = 8.dp + FloatingChipHeight + 6.dp
                ),
                title = replyTitle.orEmpty(),
                text = replyText,
                onCloseClicked = onReplyCloseClicked,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .imeNestedScroll(),
            verticalAlignment = Alignment.Bottom
        ) {
            FloatingChip(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = FloatingChipHeight)
                    .onGloballyPositioned {
                        with(density) {
                            onSetMessageBarHeight(it.size.height.toDp())
                        }
                    },
                hazeState = hazeState,
                shape = inputBarShape,
                verticalAlignment = Alignment.Bottom
            ) {
                if (voiceRecording != null) {
                    VoiceRecordingRow(
                        recording = voiceRecording,
                        onDeleteClicked = onVoiceRecordingDeleted
                    )
                    return@FloatingChip
                }

                if (showEmojiButton) {
                    RippledClickContainer(
                        modifier = Modifier.size(FloatingChipHeight),
                        shape = CircleShape,
                        onClick = {
                            if (AppSettings.General.enableHaptic) {
                                view.performHapticFeedback(
                                    HapticFeedbackConstantsCompat.REJECT
                                )
                            }
                        },
                        onLongClick = {
                            if (AppSettings.General.enableHaptic) {
                                view.performHapticFeedback(
                                    HapticFeedbackConstantsCompat.LONG_PRESS
                                )
                            }
                            onEmojiButtonLongClicked()
                        },
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_sentiment_satisfied_round_24),
                            contentDescription = "Emoji button",
                            tint = iconTint
                        )
                    }
                }

                FastTextField(
                    modifier = Modifier
                        .focusRequester(focusRequester)
                        .weight(1f)
                        .heightIn(min = FloatingChipHeight)
                        .appendTextContextMenuComponents {
                            separator()

                            item(
                                key = "Bold",
                                label = context.getString(R.string.bold)
                            ) {
                                onBoldRequested()
                                close()
                            }
                            item(
                                key = "Italic",
                                label = context.getString(R.string.italic)
                            ) {
                                onItalicRequested()
                                close()
                            }
                            item(
                                key = "Underline",
                                label = context.getString(R.string.underline)
                            ) {
                                onUnderlineRequested()
                                close()
                            }
                            item(
                                key = "Link",
                                label = context.getString(R.string.link)
                            ) {
                                onLinkRequested()
                                close()
                            }
                            item(
                                key = "Regular",
                                label = context.getString(R.string.regular)
                            ) {
                                onRegularRequested()
                                close()
                            }

                            separator()
                        },
                    value = localMessage,
                    onValueChange = { newValue ->
                        localMessage = newValue
                        onMessageInputChanged(newValue)
                    },
                    textStyle = inputTextStyle,
                    // Start each sentence with a capital letter, like other messengers.
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences
                    ),
                    contentPadding = PaddingValues(
                        start = if (showEmojiButton) 0.dp else 16.dp,
                        end = if (showAttachmentButton) 0.dp else 16.dp,
                        top = 12.dp,
                        bottom = 12.dp
                    ),
                    colors = TextFieldDefaults.colors(
                        unfocusedContainerColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                    ),
                    placeholder = {
                        Text(
                            text = stringResource(id = R.string.message_input_hint),
                            style = inputTextStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                )

                if (showAttachmentButton) {
                    var showAttachMenu by remember { mutableStateOf(false) }

                    Box {
                        RippledClickContainer(
                            modifier = Modifier.size(FloatingChipHeight),
                            shape = CircleShape,
                            onClick = {
                                showAttachMenu = true
                                if (AppSettings.General.enableHaptic) {
                                    view.performHapticFeedback(
                                        HapticFeedbackConstantsCompat.CONTEXT_CLICK
                                    )
                                }
                            }
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_attach_file_round_24),
                                contentDescription = "Add attachment button",
                                tint = iconTint,
                            )
                        }

                        DropdownMenu(
                            expanded = showAttachMenu,
                            onDismissRequest = { showAttachMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(text = stringResource(R.string.attach_photo)) },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_image_fill_round_24),
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showAttachMenu = false
                                    onPickPhotosClicked()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(text = stringResource(R.string.attach_file)) },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_draft_fill_round_24),
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showAttachMenu = false
                                    onPickFilesClicked()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(text = stringResource(R.string.attach_video_message))
                                },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_video_fill_round_24),
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showAttachMenu = false
                                    onVideoMessageClicked()
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            RippledClickContainer(
                modifier = Modifier
                    .size(FloatingChipHeight)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                shape = CircleShape,
                onClick = {
                    onActionButtonClicked()
                    if (AppSettings.General.enableHaptic && actionMode == ActionMode.RECORD_AUDIO) {
                        view.performHapticFeedback(HapticFeedbackConstantsCompat.CONTEXT_CLICK)
                    }
                },
                // The microphone held down records a video message
                onLongClick = if (voiceRecording == null && actionMode == ActionMode.RECORD_AUDIO) {
                    {
                        if (AppSettings.General.enableHaptic) {
                            view.performHapticFeedback(HapticFeedbackConstantsCompat.LONG_PRESS)
                        }
                        onVideoMessageClicked()
                    }
                } else {
                    null
                }
            ) {
                AnimatedContent(
                    // A recorded message is sent with the same button that started it
                    targetState = if (voiceRecording != null) ActionMode.SEND else actionMode,
                    transitionSpec = {
                        (fadeIn() + scaleIn(initialScale = 0.9f)) togetherWith
                                (fadeOut() + scaleOut(targetScale = 1.2f))
                    }
                ) { actionMode ->
                    Icon(
                        painter = painterResource(
                            id = when (actionMode) {
                                ActionMode.DELETE -> R.drawable.ic_delete_round_24
                                ActionMode.EDIT -> R.drawable.ic_check_round_24
                                ActionMode.RECORD_AUDIO -> R.drawable.ic_mic_round_24
                                ActionMode.SEND -> R.drawable.ic_send_round_24
                            }
                        ),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun InputBarPreview() {
    InputBar(
        message = TextFieldValue("Привет!"),
        hazeState = remember { HazeState() },
        showEmojiButton = true,
        showAttachmentButton = true,
        actionMode = ActionMode.SEND,
        replyTitle = "Иннокентий Панфилович",
        replyText = "Ого, ром!".annotated(),
        showKeyboard = false,
        onKeyboardShown = {}
    )
}
