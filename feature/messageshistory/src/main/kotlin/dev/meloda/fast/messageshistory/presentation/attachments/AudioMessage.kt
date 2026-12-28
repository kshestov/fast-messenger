package dev.meloda.fast.messageshistory.presentation.attachments

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.meloda.fast.messageshistory.voice.LocalVoicePlayer
import dev.meloda.fast.messageshistory.voice.formatVoiceDuration
import dev.meloda.fast.messageshistory.voice.isLocal
import dev.meloda.fast.messageshistory.voice.key
import dev.meloda.fast.model.api.domain.VkAudioMessageDomain
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.components.RippledClickContainer

private const val BARS_COUNT = 40

/**
 * A voice message. [onClick] plays and pauses it; a tap on the waveform of the message
 * that is already on goes to that place.
 */
@Composable
fun AudioMessage(
    item: VkAudioMessageDomain,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {}
) {
    val player = LocalVoicePlayer.current
    val key = item.key
    val isCurrent = player != null && player.currentKey == key

    if (item.isLocal) {
        // The bubble gets another key once the message is sent, and nothing could stop this one
        DisposableEffect(key) {
            onDispose { if (player?.currentKey == key) player.stop() }
        }
    }

    val bars = remember(item.waveform) { item.waveform.toBars(BARS_COUNT) }
    val contentColor = LocalContentColor.current

    val currentIsActive by rememberUpdatedState(isCurrent)
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongClick by rememberUpdatedState(onLongClick)

    Row(
        modifier = modifier.padding(start = 8.dp, end = 12.dp, top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RippledClickContainer(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            shape = CircleShape,
            onClick = onClick,
            onLongClick = onLongClick
        ) {
            Icon(
                painter = painterResource(
                    if (isCurrent && player?.isPlaying == true) R.drawable.ic_pause_round_24
                    else R.drawable.ic_play_arrow_fill_round_24
                ),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary
            )
        }

        Column {
            Canvas(
                modifier = Modifier
                    .width((BARS_COUNT * 4).dp)
                    .height(28.dp)
                    .pointerInput(player) {
                        detectTapGestures(
                            onLongPress = { currentOnLongClick() },
                            onTap = { offset ->
                                if (currentIsActive) player?.seekTo(offset.x / size.width)
                                else currentOnClick()
                            }
                        )
                    }
            ) {
                val step = size.width / bars.size
                val stroke = step / 2
                val played = if (isCurrent) (player?.progress ?: 0f) * bars.size else 0f

                bars.forEachIndexed { index, value ->
                    val x = (index + 0.5f) * step
                    val halfLength = (size.height - stroke) / 2 * value
                    drawLine(
                        color = if (index < played) contentColor
                        else contentColor.copy(alpha = 0.4f),
                        start = Offset(x, center.y - halfLength),
                        end = Offset(x, center.y + halfLength),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                }
            }

            Text(
                text = formatVoiceDuration(
                    if (isCurrent) ((player?.positionMs ?: 0L) / 1000).toInt() else item.duration
                ),
                color = contentColor,
                fontSize = 13.sp,
                lineHeight = 16.sp
            )
        }
    }
}

/** Averages the waveform into [count] bars; the loudest one is 1. */
internal fun List<Int>.toBars(count: Int): List<Float> {
    if (isEmpty()) return List(count) { 0f }
    val averages = List(count) { index ->
        val from = index * size / count
        val to = ((index + 1) * size / count).coerceAtLeast(from + 1)
        subList(from, to).average().toFloat()
    }
    val loudest = averages.max()
    return if (loudest > 0f) averages.map { it / loudest } else averages
}
