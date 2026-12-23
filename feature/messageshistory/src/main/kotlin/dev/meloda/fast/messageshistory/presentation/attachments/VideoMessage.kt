package dev.meloda.fast.messageshistory.presentation.attachments

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import coil.compose.AsyncImage
import dev.meloda.fast.model.api.domain.VkVideoMessageDomain
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.theme.LocalThemeConfig
import kotlinx.coroutines.delay

private const val PROGRESS_TICK_MS = 50L
private const val VIDEO_USER_AGENT = "FastMessenger"
private const val PAUSE_BUTTON_VISIBLE_MS = 1500L

/**
 * A round video message. A tap starts it inline with sound and enlarges the circle,
 * the next tap pauses it; when it ends the circle goes back to the preview.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoMessage(
    item: VkVideoMessageDomain,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var player by remember { mutableStateOf<ExoPlayer?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var isFirstFrameRendered by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var isOnFailover by remember { mutableStateOf(false) }

    fun release() {
        player?.release()
        player = null
        isPlaying = false
        isFirstFrameRendered = false
        progress = 0f
        positionMs = 0L
        isOnFailover = false
    }

    fun onClick() {
        val current = player
        val url = item.videoUrl
        when {
            current != null -> if (current.isPlaying) current.pause() else current.play()

            url != null -> {
                // VK's video CDN answers 400 to any user agent that mentions Android,
                // and the default one is "<app>/<version> (Linux;Android ...) AndroidXMedia3/..."
                val dataSourceFactory = DefaultDataSource.Factory(
                    context,
                    DefaultHttpDataSource.Factory().setUserAgent(VIDEO_USER_AGENT)
                )
                player = ExoPlayer.Builder(context)
                    .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
                    .build()
                    .apply {
                    addListener(object : Player.Listener {
                        override fun onIsPlayingChanged(playing: Boolean) {
                            isPlaying = playing
                        }

                        override fun onRenderedFirstFrame() {
                            isFirstFrameRendered = true
                        }

                        override fun onPlaybackStateChanged(playbackState: Int) {
                            if (playbackState == Player.STATE_ENDED) release()
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            val failoverUrl = item.failoverVideoUrl
                            if (!isOnFailover && failoverUrl != null) {
                                isOnFailover = true
                                setMediaItem(MediaItem.fromUri(failoverUrl))
                                prepare()
                                play()
                            } else {
                                release()
                            }
                        }
                    })
                    setMediaItem(MediaItem.fromUri(url))
                    prepare()
                    play()
                }
            }
        }
    }

    // The player lives only while the bubble is on screen
    DisposableEffect(Unit) {
        onDispose { release() }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) player?.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(player, isPlaying) {
        val current = player ?: return@LaunchedEffect
        while (isPlaying) {
            positionMs = current.currentPosition
            val duration = current.duration
            progress = if (duration > 0) positionMs.toFloat() / duration else 0f
            delay(PROGRESS_TICK_MS)
        }
    }

    val isActive = player != null
    val size by animateDpAsState(
        targetValue = if (isActive) 256.dp else 192.dp,
        label = "video message size",
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    )

    val ringColor = MaterialTheme.colorScheme.primary

    // Only the circle is clipped: the duration pill sits in the square's corner, outside it
    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(ringColor)
                .clickable(onClick = ::onClick)
                .padding(1.dp)
                .clip(CircleShape)
        ) {
            player?.let { current ->
                PlayerSurface(
                    player = current,
                    surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Keeps the preview over the surface until the video has a frame to show
            if (!isFirstFrameRendered) {
                AsyncImage(
                    model = item.image,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
        }

        if (isActive) {
            Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                drawArc(
                    color = Color.White,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        // Play is always shown while the video stands; pause shows up for a moment after
        // playback starts, so it does not cover the video, and a tap anywhere still pauses.
        var showPauseButton by remember { mutableStateOf(false) }
        LaunchedEffect(isPlaying) {
            showPauseButton = isPlaying
            if (isPlaying) {
                delay(PAUSE_BUTTON_VISIBLE_MS)
                showPauseButton = false
            }
        }

        AnimatedVisibility(
            visible = !isPlaying || showPauseButton,
            enter = fadeIn() + scaleIn(initialScale = 0.8f),
            exit = fadeOut() + scaleOut(targetScale = 0.8f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(onClick = ::onClick)
            ) {
                Icon(
                    painter = painterResource(
                        if (isPlaying) R.drawable.ic_pause_round_24
                        else R.drawable.ic_play_arrow_fill_round_24
                    ),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        val totalSeconds = item.durationSeconds
        val shownSeconds = when {
            isActive -> (positionMs / 1000).toInt()
            else -> totalSeconds
        }

        // Mirrors the message time badge the bubble draws at the bottom end:
        // same pill, same 12 dp text, same 6 dp inset, so the two sit on one line.
        if (shownSeconds != null) {
            val isDark = LocalThemeConfig.current.darkMode
            val density = LocalDensity.current
            val textStyle = remember(density) {
                with(density) { TextStyle(fontSize = 12.dp.toSp(), lineHeight = 14.dp.toSp()) }
            }

            Text(
                text = formatDuration(shownSeconds),
                style = MaterialTheme.typography.labelSmall.merge(textStyle),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 6.dp, bottom = 6.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        if (isDark) Color.Black.copy(alpha = 0.5f)
                        else Color.White.copy(alpha = 0.5f)
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

private fun formatDuration(seconds: Int): String = "%d:%02d".format(seconds / 60, seconds % 60)
