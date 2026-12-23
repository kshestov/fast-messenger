package dev.meloda.fast.messageshistory.presentation.attachments

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory

// VK's video CDN answers 400 to any user agent that mentions Android,
// and the default one is "<app>/<version> (Linux;Android ...) AndroidXMedia3/..."
private const val VIDEO_USER_AGENT = "FastMessenger"

/** An ExoPlayer that VK's video CDN agrees to serve. */
@OptIn(UnstableApi::class)
internal fun buildVkExoPlayer(context: Context): ExoPlayer {
    val dataSourceFactory = DefaultDataSource.Factory(
        context,
        DefaultHttpDataSource.Factory().setUserAgent(VIDEO_USER_AGENT)
    )
    return ExoPlayer.Builder(context)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
        .build()
}

/**
 * Starts [url] and, if it fails, tries [failoverUrl] once: the main host rejects requests
 * from an IP other than the one that called the API. [onFailed] runs when both fail.
 */
internal fun ExoPlayer.playVkVideo(url: String, failoverUrl: String?, onFailed: () -> Unit) {
    var isOnFailover = false
    addListener(object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
            if (!isOnFailover && failoverUrl != null) {
                isOnFailover = true
                setMediaItem(MediaItem.fromUri(failoverUrl))
                prepare()
                play()
            } else {
                onFailed()
            }
        }
    })
    setMediaItem(MediaItem.fromUri(url))
    prepare()
    play()
}
