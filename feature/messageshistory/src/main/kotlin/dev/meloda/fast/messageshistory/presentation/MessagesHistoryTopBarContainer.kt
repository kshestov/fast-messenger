package dev.meloda.fast.messageshistory.presentation

import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import dev.chrisbanes.haze.HazeState
import dev.meloda.fast.common.extensions.orDots
import dev.meloda.fast.model.api.domain.VkMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesHistoryTopBarContainer(
    modifier: Modifier = Modifier,
    hazeState: HazeState,
    showReplyAction: Boolean,
    showEditAction: Boolean,
    topBarContainerColor: Color,
    topBarContainerColorAlpha: Float,
    isClickable: Boolean,
    isMessagesSelecting: Boolean,
    isPeerAccount: Boolean,
    avatarUrl: String?,
    avatarResourceId: Int?,
    title: String,
    subtitle: String? = null,
    isMuted: Boolean = false,
    isEditing: Boolean,
    showHorizontalProgressBar: Boolean,
    showPinnedContainer: Boolean,
    pinnedMessage: VkMessage?,
    pinnedTitle: String?,
    pinnedSummary: AnnotatedString?,
    showUnpinButton: Boolean,
    onTopBarClicked: () -> Unit = {},
    onBack: () -> Unit = {},
    onClose: () -> Unit = {},
    onDeleteSelectedButtonClicked: () -> Unit = {},
    onForwardSelectedClicked: () -> Unit = {},
    onForwardSelectedHereClicked: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onEditSelectedMessageClicked: () -> Unit = {},
    onPinnedMessageClicked: (Long) -> Unit = {},
    onUnpinMessageButtonClicked: () -> Unit = {}
) {
    // Darkens the status bar and the area under the floating controls,
    // so that messages scrolled under them do not mix with the controls.
    val scrimColor = MaterialTheme.colorScheme.background

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to scrimColor.copy(alpha = 0.92f),
                    0.55f to scrimColor.copy(alpha = 0.75f),
                    1f to Color.Transparent
                )
            )
    ) {
        MessagesHistoryTopBar(
            modifier = Modifier,
            hazeState = hazeState,
            showReplyAction = showReplyAction,
            showEditAction = showEditAction,
            isClickable = isClickable,
            isMessagesSelecting = isMessagesSelecting,
            isPeerAccount = isPeerAccount,
            avatarUrl = avatarUrl,
            avatarResourceId = avatarResourceId,
            title = title,
            subtitle = subtitle,
            isMuted = isMuted,
            isEditing = isEditing,
            onTopBarClicked = onTopBarClicked,
            onBack = onBack,
            onClose = onClose,
            onDeleteSelectedButtonClicked = onDeleteSelectedButtonClicked,
            onForwardSelectedClicked = onForwardSelectedClicked,
            onForwardSelectedHereClicked = onForwardSelectedHereClicked,
            onRefresh = onRefresh,
            onEditSelectedMessageClicked = onEditSelectedMessageClicked
        )

        AnimatedVisibility(showHorizontalProgressBar) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp)
                    .clip(FloatingChipShape)
            )
        }

        if (showPinnedContainer) {
            FloatingChip(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                hazeState = hazeState,
                shape = FloatingChipShape
            ) {
                PinnedMessageContainer(
                    modifier = Modifier,
                    title = pinnedTitle.orDots(),
                    summary = pinnedSummary,
                    canChangePin = showUnpinButton,
                    onPinnedMessageClicked = { onPinnedMessageClicked(pinnedMessage?.id ?: -1) },
                    onUnpinMessageButtonClicked = onUnpinMessageButtonClicked
                )
            }
        }

        // Room for the scrim to fade out below the controls.
        Spacer(modifier = Modifier.height(20.dp))
    }
}
