package dev.meloda.fast.chatmaterials.presentation

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import dev.meloda.fast.chatmaterials.model.ContactScreenState
import dev.meloda.fast.chatmaterials.util.dialablePhone
import dev.meloda.fast.model.api.domain.FriendStatus
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.components.ExternalLinks
import dev.meloda.fast.ui.components.MaterialDialog
import dev.meloda.fast.ui.util.getImage

private val OnlineColor = Color(0xFF4BB34B)

/** Avatar, name, status, actions and the phone of the one the chat is with. */
@Composable
internal fun ContactHeader(
    state: ContactScreenState,
    onChatClicked: () -> Unit,
    onMuteClicked: () -> Unit,
    onFriendClicked: () -> Unit,
    onBlacklistClicked: () -> Unit,
    onAvatarClicked: (url: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            val avatarUrl = state.avatar.extractUrl()
            val avatarModifier = Modifier
                .size(104.dp)
                .clip(CircleShape)
            val avatarImage = state.avatar.getImage()

            // The icon shown until the photo is known: the image loader crashes on a painter
            if (avatarImage is Painter) {
                Icon(
                    painter = avatarImage,
                    contentDescription = null,
                    modifier = avatarModifier
                )
            } else {
                AsyncImage(
                    model = avatarImage,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = avatarModifier.then(
                        if (avatarUrl != null) Modifier.clickable { onAvatarClicked(avatarUrl) }
                        else Modifier
                    )
                )
            }
            if (state.isOnline) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 6.dp, bottom = 6.dp)
                        .size(18.dp)
                        .border(3.dp, MaterialTheme.colorScheme.surface, CircleShape)
                        .padding(2.dp)
                        .background(OnlineColor, CircleShape)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = state.title,
            modifier = Modifier.padding(horizontal = 24.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        state.screenName?.let { screenName ->
            Text(
                text = "@$screenName",
                modifier = Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        state.status?.let { status ->
            Text(
                text = status,
                modifier = Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            if (state.isChatButtonVisible) {
                HeaderAction(
                    iconResId = R.drawable.ic_mail_round_24,
                    title = stringResource(R.string.contact_chat),
                    onClick = onChatClicked
                )
            }
            state.profileUrl?.let { url ->
                HeaderAction(
                    iconResId = R.drawable.ic_account_circle_round_24,
                    title = stringResource(R.string.contact_profile),
                    onClick = { ExternalLinks.open(url) }
                )
            }
            state.phone?.let { phone ->
                HeaderAction(
                    iconResId = R.drawable.ic_call_round_24,
                    title = stringResource(R.string.contact_call),
                    onClick = { context.dial(phone) }
                )
            }
            state.isMuted?.let { isMuted ->
                HeaderAction(
                    iconResId = if (isMuted) R.drawable.ic_notifications_off_fill_round_24
                    else R.drawable.ic_notifications_fill_round_24,
                    title = stringResource(
                        if (isMuted) R.string.contact_unmute else R.string.contact_mute
                    ),
                    onClick = onMuteClicked
                )
            }
        }

        state.phone?.let { phone ->
            HeaderRow(
                iconResId = R.drawable.ic_call_round_24,
                title = phone,
                color = MaterialTheme.colorScheme.primary,
                onClick = { context.dial(phone) }
            )
        }

        state.friendStatus?.let { status ->
            FriendRow(status = status, onConfirmed = onFriendClicked)
        }

        state.isBlacklisted?.let { isBlacklisted ->
            BlacklistRow(isBlacklisted = isBlacklisted, onConfirmed = onBlacklistClicked)
        }
    }
}

/** Only deleting a friend asks first: a request is easy to send or take back. */
@Composable
private fun FriendRow(
    status: FriendStatus,
    onConfirmed: () -> Unit
) {
    var isDialogShown by rememberSaveable { mutableStateOf(false) }

    when (status) {
        FriendStatus.NONE, FriendStatus.REQUEST_RECEIVED -> HeaderRow(
            iconResId = R.drawable.ic_person_add_round_24,
            title = stringResource(R.string.contact_friend_add),
            color = MaterialTheme.colorScheme.primary,
            onClick = onConfirmed
        )

        FriendStatus.REQUEST_SENT -> HeaderRow(
            iconResId = R.drawable.ic_person_remove_round_24,
            title = stringResource(R.string.contact_friend_cancel_request),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = onConfirmed
        )

        FriendStatus.FRIEND -> HeaderRow(
            iconResId = R.drawable.ic_person_remove_round_24,
            title = stringResource(R.string.contact_friend_delete),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = { isDialogShown = true }
        )
    }

    if (isDialogShown) {
        MaterialDialog(
            onDismissRequest = { isDialogShown = false },
            title = stringResource(R.string.contact_friend_delete_confirm_title),
            text = stringResource(R.string.contact_friend_delete_confirm_text),
            confirmText = stringResource(R.string.contact_friend_delete_confirm),
            confirmAction = {
                isDialogShown = false
                onConfirmed()
            },
            confirmContainerColor = MaterialTheme.colorScheme.error,
            cancelText = stringResource(R.string.cancel)
        )
    }
}

/** Adding asks first, taking out does not: it is easy to undo. */
@Composable
private fun BlacklistRow(
    isBlacklisted: Boolean,
    onConfirmed: () -> Unit
) {
    var isDialogShown by rememberSaveable { mutableStateOf(false) }

    HeaderRow(
        iconResId = R.drawable.ic_block_round_24,
        title = stringResource(
            if (isBlacklisted) R.string.contact_blacklist_remove
            else R.string.contact_blacklist_add
        ),
        color = if (isBlacklisted) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.error,
        onClick = { if (isBlacklisted) onConfirmed() else isDialogShown = true }
    )

    if (isDialogShown) {
        MaterialDialog(
            onDismissRequest = { isDialogShown = false },
            title = stringResource(R.string.contact_blacklist_confirm_title),
            text = stringResource(R.string.contact_blacklist_confirm_text),
            confirmText = stringResource(R.string.contact_blacklist_confirm),
            confirmAction = {
                isDialogShown = false
                onConfirmed()
            },
            confirmContainerColor = MaterialTheme.colorScheme.error,
            cancelText = stringResource(R.string.cancel)
        )
    }
}

/** A line under the buttons, with a divider over it. */
@Composable
private fun HeaderRow(
    iconResId: Int,
    title: String,
    color: Color,
    onClick: () -> Unit
) {
    HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(iconResId),
            contentDescription = null,
            tint = color
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(text = title, style = MaterialTheme.typography.bodyLarge, color = color)
    }
}

@Composable
private fun HeaderAction(
    iconResId: Int,
    title: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(painter = painterResource(iconResId), contentDescription = null)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = title, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

private fun Context.dial(phone: String) {
    val number = dialablePhone(phone) ?: return
    try {
        startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)))
    } catch (_: ActivityNotFoundException) {
        // A tablet without a dialer
    }
}
