package dev.meloda.fast.ui.components

import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import dev.meloda.fast.model.api.domain.VkVideoDomain
import dev.meloda.fast.ui.R
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Plays [video] full screen with the standard media3 controls. A swipe to the side goes to
 * the next one of [videos], a swipe up or down closes the player. Videos without a file
 * can't be played here and are skipped.
 */
@Composable
fun VideoPlayerDialog(
    video: VkVideoDomain,
    videos: List<VkVideoDomain>,
    onDismiss: () -> Unit
) {
    val playable = remember(video, videos) {
        videos.filter { it.videoUrl != null }.ifEmpty { listOf(video) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val pagerState = rememberPagerState(
            // By reference: the same video may have been sent more than once
            initialPage = playable.indexOfFirst { it === video }.coerceAtLeast(0),
            pageCount = playable::size
        )
        val scope = rememberCoroutineScope()
        val offsetY = remember { Animatable(0f) }
        val height = LocalWindowInfo.current.containerSize.height.coerceAtLeast(1)
        val flingVelocity = with(LocalDensity.current) { DISMISS_VELOCITY.toPx() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val dragged = abs(offsetY.value) / height
                    drawRect(Color.Black, alpha = (1f - dragged).coerceIn(0f, 1f))
                }
                .draggable(
                    state = rememberDraggableState { delta ->
                        scope.launch { offsetY.snapTo(offsetY.value + delta) }
                    },
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity ->
                        // A flick back towards the middle keeps the player open
                        val isFlicked = abs(velocity) > flingVelocity &&
                                velocity * offsetY.value > 0
                        if (isFlicked || abs(offsetY.value) > height * DISMISS_FRACTION) {
                            onDismiss()
                        } else {
                            scope.launch { offsetY.animateTo(0f) }
                        }
                    }
                )
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationY = offsetY.value }
            ) { page ->
                Box(modifier = Modifier.fillMaxSize()) {
                    // One player at a time: the next video starts when its page has stopped
                    if (page == pagerState.settledPage) VideoPage(video = playable[page])
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .safeDrawingPadding()
                    .padding(4.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_close_round_24),
                    contentDescription = null,
                    tint = Color.White
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPage(video: VkVideoDomain) {
    val url = video.videoUrl ?: return
    val context = LocalContext.current

    val player = remember(url) {
        buildVkExoPlayer(context).apply {
            playVkVideo(url, video.failoverVideoUrl, onFailed = {})
        }
    }

    DisposableEffect(player) {
        onDispose { player.release() }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) player.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { viewContext ->
            val view = LayoutInflater.from(viewContext)
                .inflate(R.layout.video_player, null) as PlayerView
            view.apply {
                setShowNextButton(false)
                setShowPreviousButton(false)
            }
        },
        update = { view -> view.player = player },
        onRelease = { view -> view.player = null }
    )
}

private const val DISMISS_FRACTION = 0.2f
private val DISMISS_VELOCITY = 600.dp
