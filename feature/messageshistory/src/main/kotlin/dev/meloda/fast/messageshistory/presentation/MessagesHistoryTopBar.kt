package dev.meloda.fast.messageshistory.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.HapticFeedbackConstantsCompat
import coil.compose.AsyncImage
import dev.chrisbanes.haze.HazeState
import dev.meloda.fast.datastore.AppSettings
import dev.meloda.fast.ui.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesHistoryTopBar(
    modifier: Modifier = Modifier,
    hazeState: HazeState,
    showReplyAction: Boolean,
    showEditAction: Boolean,
    isClickable: Boolean,
    isMessagesSelecting: Boolean,
    isPeerAccount: Boolean,
    avatarUrl: String?,
    avatarResourceId: Int?,
    title: String,
    subtitle: String? = null,
    isEditing: Boolean,
    onTopBarClicked: () -> Unit = {},
    onBack: () -> Unit = {},
    onClose: () -> Unit = {},
    onDeleteSelectedButtonClicked: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onEditSelectedMessageClicked: () -> Unit = {}
) {
    val view = LocalView.current

    var dropDownMenuExpanded by remember {
        mutableStateOf(false)
    }

    val isDefaultMode = !isMessagesSelecting && !isEditing

    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FloatingChip(
            modifier = Modifier.size(TopBarChipHeight),
            hazeState = hazeState,
            shape = CircleShape
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable {
                        if (isDefaultMode) onBack() else onClose()
                    },
                contentAlignment = Alignment.Center
            ) {
                Crossfade(targetState = isDefaultMode) { state ->
                    Icon(
                        painter = painterResource(
                            if (state) R.drawable.ic_arrow_back_round_24
                            else R.drawable.ic_close_round_24
                        ),
                        contentDescription = if (state) "Back button" else "Close button"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        FloatingChip(
            modifier = Modifier
                .weight(1f)
                .height(TopBarChipHeight)
                .then(
                    if (!isClickable) Modifier
                    else Modifier.clickable { onTopBarClicked() }
                ),
            hazeState = hazeState
        ) {
            AnimatedVisibility(isDefaultMode) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(modifier = Modifier.width(2.dp))
                    TopBarAvatar(
                        isPeerAccount = isPeerAccount,
                        avatarUrl = avatarUrl,
                        avatarResourceId = avatarResourceId
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }
            }

            if (!isDefaultMode) {
                Spacer(modifier = Modifier.width(16.dp))
            }


            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 16.dp)
                    .animateContentSize()
            ) {
                Text(
                    text = title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = titleTextStyle()
                )
                if (isDefaultMode && !subtitle.isNullOrEmpty()) {
                    Text(
                        text = subtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = subtitleTextStyle()
                    )
                }
            }
        }

        val actions: List<TopBarAction> = if (isMessagesSelecting) {
            buildList {
                if (showReplyAction) {
                    add(TopBarAction(R.drawable.ic_reply_round_24) { view.reject() })
                }
                add(TopBarAction(R.drawable.ic_reply_all_round_24) { view.reject() })
                add(TopBarAction(R.drawable.ic_forward_round_24) { view.reject() })
                if (showEditAction) {
                    add(TopBarAction(R.drawable.ic_edit_round_24, onEditSelectedMessageClicked))
                }
                add(TopBarAction(R.drawable.ic_delete_round_24, onDeleteSelectedButtonClicked))
            }
        } else if (AppSettings.General.showManualRefreshOptions) {
            listOf(TopBarAction(R.drawable.ic_more_vert_round_24) { dropDownMenuExpanded = true })
        } else {
            emptyList()
        }

        AnimatedVisibility(actions.isNotEmpty()) {
            Row {
                Spacer(modifier = Modifier.width(6.dp))

                FloatingChip(
                    modifier = Modifier
                        .height(TopBarChipHeight)
                        .animateContentSize(),
                    hazeState = hazeState
                ) {
                    actions.forEach { action ->
                        Box(
                            modifier = Modifier
                                .size(TopBarChipHeight)
                                .clickable(onClick = action.onClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(action.iconResId),
                                contentDescription = null
                            )
                        }
                    }
                }

                DropdownMenu(
                    modifier = Modifier.defaultMinSize(minWidth = 140.dp),
                    expanded = dropDownMenuExpanded,
                    onDismissRequest = { dropDownMenuExpanded = false },
                    offset = DpOffset(x = (-4).dp, y = 0.dp)
                ) {
                    DropdownMenuItem(
                        onClick = {
                            onRefresh()
                            dropDownMenuExpanded = false
                        },
                        text = { Text(text = stringResource(R.string.action_refresh)) },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_refresh_round_24),
                                contentDescription = null
                            )
                        }
                    )
                }
            }
        }
    }
}

private class TopBarAction(
    val iconResId: Int,
    val onClick: () -> Unit
)

private fun android.view.View.reject() {
    if (AppSettings.General.enableHaptic) {
        performHapticFeedback(HapticFeedbackConstantsCompat.REJECT)
    }
}

/** Chat title: 16 dp, semibold, independent of the system font scale. */
@Composable
private fun titleTextStyle(): TextStyle {
    val density = LocalDensity.current
    return MaterialTheme.typography.titleMedium.merge(
        with(density) {
            TextStyle(
                fontSize = 16.dp.toSp(),
                lineHeight = 20.dp.toSp(),
                fontWeight = FontWeight.SemiBold
            )
        }
    )
}

/** Status under the title: 12 dp, muted, independent of the system font scale. */
@Composable
private fun subtitleTextStyle(): TextStyle {
    val density = LocalDensity.current
    return MaterialTheme.typography.bodySmall.merge(
        with(density) {
            TextStyle(
                fontSize = 12.dp.toSp(),
                lineHeight = 14.dp.toSp(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    )
}

@Composable
private fun TopBarAvatar(
    isPeerAccount: Boolean,
    avatarUrl: String?,
    avatarResourceId: Int?
) {
    val avatarModifier = Modifier
        .size(42.dp)
        .clip(CircleShape)

    when {
        isPeerAccount -> {
            Box(
                modifier = avatarModifier.background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    modifier = Modifier.size(22.dp),
                    painter = painterResource(id = R.drawable.ic_bookmark_round_24),
                    contentDescription = "Favorites icon",
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        }

        avatarUrl != null -> {
            AsyncImage(
                model = avatarUrl,
                contentDescription = "Profile Image",
                modifier = avatarModifier,
                placeholder = painterResource(id = R.drawable.ic_account_circle_fill_round_24),
            )
        }

        avatarResourceId != null -> {
            Image(
                painter = painterResource(avatarResourceId),
                contentDescription = null,
                modifier = avatarModifier
            )
        }

        else -> Spacer(modifier = Modifier.size(42.dp))
    }
}
