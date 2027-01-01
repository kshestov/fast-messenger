package dev.meloda.fast.music

import android.app.PendingIntent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ShuffleOrder
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.components.buildVkExoPlayer
import kotlin.random.Random

/** Keeps the music playing in the background and shows its notification. */
@OptIn(UnstableApi::class)
class MusicService : MediaSessionService() {

    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build()
                .apply { setSmallIcon(R.drawable.ic_music_note_round_24) }
        )

        val player = buildVkExoPlayer(this).apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true
            )
            setHandleAudioBecomingNoisy(true)
            setWakeMode(C.WAKE_MODE_NETWORK)
            shuffleFromCurrent()
        }

        session = MediaSession.Builder(this, player)
            .setCallback(Callback)
            .apply {
                packageManager.getLaunchIntentForPackage(packageName)?.let { intent ->
                    setSessionActivity(
                        PendingIntent.getActivity(
                            this@MusicService, 0, intent, PendingIntent.FLAG_IMMUTABLE
                        )
                    )
                }
            }
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onDestroy() {
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    private object Callback : MediaSession.Callback {

        /** Links do not get here in the items themselves, only in what was requested. */
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>
        ): ListenableFuture<List<MediaItem>> = Futures.immediateFuture(
            mediaItems.map(MediaItem::withLink)
        )
    }
}

/** The track that plays goes first in a shuffled queue, otherwise a part of it would not play. */
@OptIn(UnstableApi::class)
internal fun ExoPlayer.shuffleFromCurrent() {
    addListener(object : Player.Listener {
        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            if (!shuffleModeEnabled || mediaItemCount == 0) return
            val current = currentMediaItemIndex
            val others = (0 until mediaItemCount).filter { it != current }.shuffled()
            setShuffleOrder(
                ShuffleOrder.DefaultShuffleOrder(
                    (listOf(current) + others).toIntArray(), Random.nextLong()
                )
            )
        }
    })
}
