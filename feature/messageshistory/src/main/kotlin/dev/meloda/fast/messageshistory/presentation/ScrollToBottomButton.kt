package dev.meloda.fast.messageshistory.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.meloda.fast.ui.R

/** Round floating button that brings the message list back to the newest message. */
@Composable
internal fun ScrollToBottomButton(
    modifier: Modifier = Modifier,
    hazeState: HazeState,
    unseenCount: Int = 0,
    onClick: () -> Unit
) {
    // Extra room on top so the counter can stick out above the circle
    Box(modifier = modifier.padding(top = 10.dp)) {
        FloatingChip(
            modifier = Modifier
                .size(FloatingChipHeight)
                .clickable(onClick = onClick),
            hazeState = hazeState,
            shape = CircleShape
        ) {
            Icon(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp)
                    .rotate(180f),
                painter = painterResource(id = R.drawable.ic_keyboard_arrow_up_round_24),
                contentDescription = stringResource(R.string.action_scroll_to_bottom),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }

        if (unseenCount > 0) {
            Badge(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-10).dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Text(text = if (unseenCount > 99) "99+" else unseenCount.toString())
            }
        }
    }
}
