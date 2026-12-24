package dev.meloda.fast.convos.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.meloda.fast.common.ImmutableList
import dev.meloda.fast.convos.model.BirthdayUser
import dev.meloda.fast.ui.R

private const val MAX_NAMES = 3

/** Opens the chat on click only when there is a single person to congratulate. */
@Composable
fun BirthdayBanner(
    users: ImmutableList<BirthdayUser>,
    onUserClick: (Long) -> Unit,
    onCloseClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val singleUser = users.values.singleOrNull()

    val text = if (singleUser != null) {
        stringResource(R.string.birthday_banner_single, singleUser.name)
    } else {
        val names = users.values.take(MAX_NAMES).joinToString(transform = BirthdayUser::name)
        val othersCount = users.size - MAX_NAMES

        stringResource(
            R.string.birthday_banner_multiple,
            if (othersCount > 0) {
                pluralStringResource(
                    R.plurals.birthday_banner_others, othersCount, names, othersCount
                )
            } else names
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Row(
            modifier = Modifier
                .then(
                    if (singleUser != null) {
                        Modifier.clickable { onUserClick(singleUser.id) }
                    } else Modifier
                )
                .padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_cake_fill_round_24),
                contentDescription = null,
                tint = BirthdayColor
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp),
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = onCloseClick) {
                Icon(
                    painter = painterResource(R.drawable.ic_close_round_24),
                    contentDescription = stringResource(R.string.action_close)
                )
            }
        }
    }
}
