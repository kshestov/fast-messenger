package dev.meloda.fast.music

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.core.content.ContextCompat
import com.google.common.util.concurrent.ListenableFuture
import dev.meloda.fast.model.api.domain.VkAudioDomain
import dev.meloda.fast.ui.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The music of the app: one queue for all the screens. The player itself lives in
 * [MusicService]. Has to be called from the main thread.
 */
object MusicPlayer {

    private val _state = MutableStateFlow(MusicState())
    val state: StateFlow<MusicState> = _state.asStateFlow()

    private val _isOpen = MutableStateFlow(false)

    /** Whether the player is shown over the other screens. */
    val isOpen: StateFlow<Boolean> = _isOpen.asStateFlow()

    private var connection: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var order: List<Int> = emptyList()
    private var source: String? = null

    val progress: MusicProgress get() = controller?.toMusicProgress() ?: MusicProgress()

    fun open() {
        _isOpen.value = true
    }

    fun close() {
        _isOpen.value = false
    }

    /** Makes [tracks] the queue and starts [track], or pauses and resumes the current one. */
    fun toggle(
        context: Context,
        track: VkAudioDomain,
        tracks: List<VkAudioDomain> = listOf(track),
        source: String? = null
    ) {
        if (track.key == state.value.current?.key) togglePlaying()
        else start(context.applicationContext, track, tracks, source)
    }

    /** Shows the player with [track], starting it unless it is the current one. */
    fun open(
        context: Context,
        track: VkAudioDomain,
        tracks: List<VkAudioDomain> = listOf(track),
        source: String? = null
    ) {
        if (track.url.isNotBlank()) open()
        if (track.key != state.value.current?.key) {
            start(context.applicationContext, track, tracks, source)
        }
    }

    fun togglePlaying() {
        val player = controller ?: return
        when {
            state.value.isPlaying -> player.pause()
            player.playbackState == Player.STATE_ENDED -> {
                player.seekToDefaultPosition(order.firstOrNull() ?: 0)
                player.play()
            }

            else -> player.resume()
        }
    }

    fun next() = controller?.run {
        seekToNext()
        resume()
    }

    fun previous() = controller?.run {
        seekToPrevious()
        resume()
    }

    /** Plays the track at [index] of [MusicState.queue]. */
    fun playAt(index: Int) = controller?.run {
        seekToDefaultPosition(order.getOrNull(index) ?: return@run)
        resume()
    }

    fun seekTo(positionMs: Long) = controller?.seekTo(positionMs)

    fun toggleShuffle() = controller?.run { shuffleModeEnabled = !shuffleModeEnabled }

    fun toggleRepeat() = controller?.run {
        repeatMode = when (repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    /** Ends the music and empties the queue. */
    fun stop() {
        close()
        controller?.run {
            stop()
            clearMediaItems()
        }
    }

    private fun start(
        context: Context,
        track: VkAudioDomain,
        tracks: List<VkAudioDomain>,
        source: String?
    ) {
        if (track.url.isBlank()) {
            showFailure(context)
            return
        }
        // VK gives no links to the tracks it has closed
        val playable = tracks.filter { it.url.isNotBlank() }

        connect(context) { player ->
            this.source = source
            player.shuffleModeEnabled = false
            player.setMediaItems(
                playable.map(VkAudioDomain::toMediaItem),
                playable.indexOfFirst { it.key == track.key }.coerceAtLeast(0),
                0L
            )
            player.resume()
        }
    }

    private fun connect(context: Context, action: (MediaController) -> Unit) {
        controller?.let { return action(it) }

        val future = connection ?: MediaController.Builder(
            context, SessionToken(context, ComponentName(context, MusicService::class.java))
        ).setListener(object : MediaController.Listener {
            override fun onDisconnected(controller: MediaController) {
                connection = null
                this@MusicPlayer.controller = null
                _state.value = MusicState()
                close()
            }
        }).buildAsync().also { connection = it }

        future.addListener({
            val player = runCatching { future.get() }.getOrElse {
                connection = null
                showFailure(context)
                return@addListener
            }
            if (controller == null) {
                controller = player
                player.addListener(Listener(context, player))
            }
            action(player)
        }, ContextCompat.getMainExecutor(context))
    }

    private class Listener(
        private val context: Context,
        private val player: Player
    ) : Player.Listener {

        override fun onEvents(player: Player, events: Player.Events) {
            if (events.containsAny(
                    Player.EVENT_TIMELINE_CHANGED, Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED
                )
            ) {
                order = player.playingOrder()
            }
            _state.value = player.toMusicState(order, source)
            if (order.isEmpty()) close()
        }

        override fun onPlayerError(error: PlaybackException) = showFailure(context)
    }

    /** After a failure the player has to be prepared again. */
    private fun Player.resume() {
        if (playbackState == Player.STATE_IDLE) prepare()
        play()
    }

    private fun showFailure(context: Context) =
        Toast.makeText(context, R.string.music_play_failed, Toast.LENGTH_SHORT).show()
}

val VkAudioDomain.key: String get() = "${ownerId}_$id"

internal fun VkAudioDomain.toMediaItem(): MediaItem = MediaItem.Builder()
    .setMediaId(key)
    .setRequestMetadata(
        MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(url)).build()
    )
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setArtworkUri(coverUrl?.let(Uri::parse))
            .setDurationMs(duration * 1000L)
            .build()
    )
    .build()

/** Makes an item that came through the session playable. */
internal fun MediaItem.withLink(): MediaItem {
    val link = requestMetadata.mediaUri
    return buildUpon()
        .setUri(link)
        .setMimeType(
            MimeTypes.APPLICATION_M3U8.takeIf { link?.path.orEmpty().endsWith(".m3u8") }
        )
        .build()
}
