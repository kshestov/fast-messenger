package dev.meloda.fast.messageshistory.voice

import android.content.Context
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import dev.meloda.fast.model.api.domain.VkAudioMessageDomain
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.components.buildVkExoPlayer
import dev.meloda.fast.ui.components.playVkVideo
import kotlinx.coroutines.delay

/** Null in previews and tests: voice messages are drawn, but don't play. */
val LocalVoicePlayer = staticCompositionLocalOf<VoicePlayer?> { null }

/**
 * Plays the voice messages of a chat, one at a time. It belongs to the screen and not to
 * a bubble, so a message goes on playing when it is scrolled away.
 */
@Stable
class VoicePlayer(private val context: Context) {

    private var player: ExoPlayer? = null
    private var durationMs = 0L

    /** Key of the message that plays or stands on pause. */
    var currentKey by mutableStateOf<String?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set

    val progress: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    /** Starts [item] from the beginning, or pauses and resumes it if it is the current one. */
    fun toggle(item: VkAudioMessageDomain) {
        val current = player
        when {
            current == null || currentKey != item.key -> start(item)
            current.playWhenReady -> current.pause()
            else -> current.play()
        }
    }

    /** Moves the current message to [fraction] of its length. */
    fun seekTo(fraction: Float) {
        val current = player ?: return
        val position = (durationMs * fraction.coerceIn(0f, 1f)).toLong()
        current.seekTo(position)
        positionMs = position
    }

    fun pause() {
        player?.pause()
    }

    fun stop() {
        player?.release()
        player = null
        currentKey = null
        isPlaying = false
        positionMs = 0L
        durationMs = 0L
    }

    internal fun updatePosition() {
        val current = player ?: return
        positionMs = current.currentPosition
        // The real length is a bit different from the rounded seconds VK gives
        current.duration.takeIf { it > 0 }?.let { durationMs = it }
    }

    @OptIn(UnstableApi::class)
    private fun start(item: VkAudioMessageDomain) {
        stop()
        currentKey = item.key
        durationMs = item.duration * 1000L
        player = buildVkExoPlayer(context).apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                    .build(),
                /* handleAudioFocus = */ true
            )
            setHandleAudioBecomingNoisy(true)
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    this@VoicePlayer.isPlaying = playing
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) this@VoicePlayer.stop()
                }
            })
            playVkVideo(
                url = item.linkOgg.ifEmpty { item.linkMp3 },
                failoverUrl = item.linkMp3.takeIf { it.isNotEmpty() },
                onFailed = {
                    this@VoicePlayer.stop()
                    Toast.makeText(context, R.string.voice_play_failed, Toast.LENGTH_SHORT).show()
                }
            )
        }
    }
}

val VkAudioMessageDomain.key: String get() = "${ownerId}_$id"

/** Recorded here and not uploaded to VK yet; the links lead to the file. */
val VkAudioMessageDomain.isLocal: Boolean get() = id <= 0

internal fun formatVoiceDuration(seconds: Int): String =
    "%d:%02d".format(seconds / 60, seconds % 60)

/** Gives [content] a player that pauses in the background and stops when the chat is closed. */
@Composable
fun ProvideVoicePlayer(isRecording: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val player = remember { VoicePlayer(context.applicationContext) }

    DisposableEffect(player) {
        onDispose(player::stop)
    }
    LifecycleStartEffect(player) {
        onStopOrDispose { player.pause() }
    }
    LaunchedEffect(player.isPlaying) {
        while (player.isPlaying) {
            player.updatePosition()
            delay(PROGRESS_TICK_MS)
        }
    }

    // A dark screen would pause the message and cut the recording
    val view = LocalView.current
    val keepScreenOn = player.isPlaying || isRecording
    DisposableEffect(view, keepScreenOn) {
        view.keepScreenOn = keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    CompositionLocalProvider(LocalVoicePlayer provides player, content = content)
}

private const val PROGRESS_TICK_MS = 50L
