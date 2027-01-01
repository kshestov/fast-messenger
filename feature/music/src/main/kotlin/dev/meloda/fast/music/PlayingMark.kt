package dev.meloda.fast.music

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.meloda.fast.ui.R

/** The bars take different time, so they do not move together. */
private val BAR_MILLIS = listOf(420, 560, 360, 490)
private val PAUSED_BARS = listOf(0.35f, 0.6f, 0.45f, 0.3f)

/** Jumping bars on the track that plays; they stand still on pause. */
@Composable
internal fun PlayingMark(isPlaying: Boolean, modifier: Modifier = Modifier) {
    val title = stringResource(if (isPlaying) R.string.music_now_playing else R.string.music_pause)
    val heights = if (isPlaying) movingBars() else null

    Box(
        modifier = modifier.semantics { contentDescription = title },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            val barWidth = size.width / (BAR_MILLIS.size * 2 - 1)
            BAR_MILLIS.indices.forEach { index ->
                val height = size.height * (heights?.get(index)?.value ?: PAUSED_BARS[index])
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(index * 2 * barWidth, size.height - height),
                    size = Size(barWidth, height),
                    cornerRadius = CornerRadius(barWidth / 2)
                )
            }
        }
    }
}

@Composable
private fun movingBars(): List<State<Float>> {
    val transition = rememberInfiniteTransition(label = "playing")
    return BAR_MILLIS.mapIndexed { index, millis ->
        transition.animateFloat(
            initialValue = if (index % 2 == 0) 0.25f else 1f,
            targetValue = if (index % 2 == 0) 1f else 0.25f,
            animationSpec = infiniteRepeatable(
                animation = tween(millis, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar$index"
        )
    }
}
