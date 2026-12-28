package dev.meloda.fast.messageshistory.presentation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.meloda.fast.messageshistory.voice.VoiceRecordingState
import dev.meloda.fast.messageshistory.voice.formatVoiceDuration
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.components.RippledClickContainer

/** Takes the place of the text field while a voice message is recorded. */
@Composable
internal fun RowScope.VoiceRecordingRow(
    recording: VoiceRecordingState,
    onDeleteClicked: () -> Unit
) {
    // The dot grows with the voice, so it is seen that the microphone hears it
    val dotScale by animateFloatAsState(
        targetValue = 1f + recording.level,
        label = "voiceLevel"
    )

    Box(
        modifier = Modifier
            .align(Alignment.CenterVertically)
            .size(FloatingChipHeight),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .graphicsLayer {
                    scaleX = dotScale
                    scaleY = dotScale
                }
                .background(
                    color = if (recording.isStopped) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.error,
                    shape = CircleShape
                )
        )
    }

    Text(
        text = formatVoiceDuration(recording.seconds),
        modifier = Modifier.align(Alignment.CenterVertically),
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 17.sp
    )

    Spacer(modifier = Modifier.width(12.dp))

    Text(
        text = stringResource(
            if (recording.isStopped) R.string.voice_recording_stopped
            else R.string.voice_recording
        ),
        modifier = Modifier
            .weight(1f)
            .align(Alignment.CenterVertically),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 15.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )

    RippledClickContainer(
        modifier = Modifier.size(FloatingChipHeight),
        shape = CircleShape,
        onClick = onDeleteClicked
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_delete_round_24),
            contentDescription = stringResource(R.string.voice_recording_delete),
            tint = MaterialTheme.colorScheme.error
        )
    }
}
