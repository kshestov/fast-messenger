package dev.meloda.fast.music

import androidx.compose.runtime.Immutable
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline

@Immutable
data class MusicTrack(
    /** Owner and id, as in the links of VK. */
    val key: String,
    val title: String,
    val artist: String,
    val coverUrl: String?,
    val durationMs: Long
)

@Immutable
data class MusicState(
    /** In the order of playing, so a shuffled queue is shown as it will sound. */
    val queue: List<MusicTrack> = emptyList(),
    val currentIndex: Int = 0,
    /** Also true while the track loads: the button has to pause it. */
    val isPlaying: Boolean = false,
    val isShuffled: Boolean = false,
    val repeatMode: @Player.RepeatMode Int = Player.REPEAT_MODE_OFF,
    /** Name of the playlist, null for the music of a chat. */
    val source: String? = null
) {
    val current: MusicTrack? get() = queue.getOrNull(currentIndex)
}

@Immutable
data class MusicProgress(
    val positionMs: Long = 0,
    val bufferedMs: Long = 0,
    val durationMs: Long = 0
)

/** Places of the tracks in the playlist, in the order of playing. */
internal fun Player.playingOrder(): List<Int> {
    val timeline: Timeline = currentTimeline
    val order = mutableListOf<Int>()
    var index = timeline.getFirstWindowIndex(shuffleModeEnabled)
    while (index != C.INDEX_UNSET) {
        order += index
        index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, shuffleModeEnabled)
    }
    return order
}

internal fun Player.toMusicState(order: List<Int>, source: String?) = MusicState(
    queue = order.map { getMediaItemAt(it).toTrack() },
    currentIndex = order.indexOf(currentMediaItemIndex).coerceAtLeast(0),
    isPlaying = playWhenReady &&
            playbackState != Player.STATE_IDLE && playbackState != Player.STATE_ENDED,
    isShuffled = shuffleModeEnabled,
    repeatMode = repeatMode,
    source = source
)

internal fun Player.toMusicProgress() = MusicProgress(
    positionMs = currentPosition.coerceAtLeast(0),
    bufferedMs = bufferedPosition.coerceAtLeast(0),
    durationMs = duration.takeIf { it > 0 }
        ?: currentMediaItem?.mediaMetadata?.durationMs
        ?: 0
)

private fun MediaItem.toTrack() = MusicTrack(
    key = mediaId,
    title = mediaMetadata.title?.toString().orEmpty(),
    artist = mediaMetadata.artist?.toString().orEmpty(),
    coverUrl = mediaMetadata.artworkUri?.toString(),
    durationMs = mediaMetadata.durationMs ?: 0
)
