package dev.meloda.fast.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.meloda.fast.model.api.domain.VkAudioDomain
import dev.meloda.fast.ui.R

/** Whether this track sounds now, for the button next to it. */
@Composable
fun isTrackPlaying(track: VkAudioDomain): Boolean {
    val state = MusicPlayer.state.collectAsStateWithLifecycle()
    val isPlaying by remember(track.key) {
        derivedStateOf { state.value.isPlaying && state.value.current?.key == track.key }
    }
    return isPlaying
}

/** Takes no place while there is no music. A tap opens the whole player. */
@Composable
fun MiniPlayer(modifier: Modifier = Modifier) {
    val state by MusicPlayer.state.collectAsStateWithLifecycle()
    val track = state.current ?: return
    val progress = rememberMusicProgress(state)

    Column(
        modifier = modifier
            .padding(horizontal = 12.dp)
            .padding(bottom = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = MusicPlayer::open)
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Cover(url = track.coverUrl, cornerSize = 8.dp, modifier = Modifier.size(40.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = MusicPlayer::togglePlaying) {
                Icon(
                    painter = painterResource(
                        if (state.isPlaying) R.drawable.ic_pause_round_24
                        else R.drawable.ic_play_arrow_fill_round_24
                    ),
                    contentDescription = stringResource(
                        if (state.isPlaying) R.string.music_pause else R.string.music_play
                    ),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(onClick = MusicPlayer::stop) {
                Icon(
                    painter = painterResource(R.drawable.ic_close_round_24),
                    contentDescription = stringResource(R.string.music_stop),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth(
                    (progress.positionMs.toFloat() / progress.durationMs.coerceAtLeast(1))
                        .coerceIn(0f, 1f)
                )
                .height(2.dp)
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}
