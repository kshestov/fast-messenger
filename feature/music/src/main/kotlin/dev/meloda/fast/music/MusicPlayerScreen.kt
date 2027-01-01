package dev.meloda.fast.music

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import coil.compose.AsyncImage
import dev.meloda.fast.ui.R
import kotlinx.coroutines.delay

private val Background = Color(0xFF1B1B1D)
private val CoverPlaceholder = Color(0xFF3A3A3D)

/** What the player can be asked for. */
internal class MusicActions(
    val onClose: () -> Unit = {},
    val onPlayingToggled: () -> Unit = {},
    val onPrevious: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onTrackPicked: (index: Int) -> Unit = {},
    val onSeek: (positionMs: Long) -> Unit = {},
    val onShuffleToggled: () -> Unit = {},
    val onRepeatToggled: () -> Unit = {},
    val onShare: (MusicTrack) -> Unit = {}
)

/** Shows the player over the other screens when it is open. */
@Composable
fun MusicPlayerHost() {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val isOpen by MusicPlayer.isOpen.collectAsStateWithLifecycle()
    val state by MusicPlayer.state.collectAsStateWithLifecycle()

    LaunchedEffect(isOpen) { if (isOpen) keyboard?.hide() }

    AnimatedVisibility(
        visible = isOpen,
        enter = slideInVertically { it },
        exit = slideOutVertically { it }
    ) {
        BackHandler(onBack = MusicPlayer::close)

        val progress = rememberMusicProgress(state)
        val actions = remember(context) {
            MusicActions(
                onClose = MusicPlayer::close,
                onPlayingToggled = MusicPlayer::togglePlaying,
                onPrevious = { MusicPlayer.previous() },
                onNext = { MusicPlayer.next() },
                onTrackPicked = { MusicPlayer.playAt(it) },
                onSeek = { MusicPlayer.seekTo(it) },
                onShuffleToggled = { MusicPlayer.toggleShuffle() },
                onRepeatToggled = { MusicPlayer.toggleRepeat() },
                onShare = { context.share(it) }
            )
        }
        MusicPlayerScreen(state = state, progress = progress, actions = actions)
    }
}

/** Follows the player while it is on the screen. */
@Composable
internal fun rememberMusicProgress(state: MusicState): MusicProgress {
    var progress by remember { mutableStateOf(MusicPlayer.progress) }
    // The buffer grows and a seek moves the track on pause too
    LaunchedEffect(state) {
        while (true) {
            progress = MusicPlayer.progress
            delay(if (state.isPlaying) 250 else 1000)
        }
    }
    return progress
}

@Composable
internal fun MusicPlayerScreen(
    state: MusicState,
    progress: MusicProgress,
    actions: MusicActions
) {
    var isQueueShown by rememberSaveable { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Background,
        contentColor = Color.White
    ) {
        Backdrop(coverUrl = state.current?.coverUrl)

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .closeOnSwipeDown(actions.onClose)
                .systemBarsPadding()
        ) {
            if (maxWidth > maxHeight) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Covers(
                        state = state,
                        onTrackPicked = actions.onTrackPicked,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Header(state = state, actions = actions)
                        Controls(state, progress, actions, spacing = 4.dp)
                        QueueButton(state.queue.size) { isQueueShown = true }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Header(state = state, actions = actions)
                    Covers(
                        state = state,
                        onTrackPicked = actions.onTrackPicked,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                    Controls(state, progress, actions, spacing = 20.dp)
                    Spacer(modifier = Modifier.height(24.dp))
                    QueueButton(state.queue.size) { isQueueShown = true }
                }
            }
        }
    }

    if (isQueueShown) {
        Queue(
            state = state,
            onTrackPicked = actions.onTrackPicked,
            onDismiss = { isQueueShown = false }
        )
    }
}

private fun Modifier.closeOnSwipeDown(onClose: () -> Unit) = pointerInput(onClose) {
    var dragged = 0f
    detectVerticalDragGestures(
        onDragStart = { dragged = 0f },
        onDragEnd = { if (dragged > 96.dp.toPx()) onClose() },
        onVerticalDrag = { _, amount -> dragged += amount }
    )
}

/** The cover of the track, blurred all over the screen. */
@Composable
private fun Backdrop(coverUrl: String?) {
    // Older versions cannot blur, and a sharp picture would get in the way of the text
    if (coverUrl != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        AsyncImage(
            model = coverUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .scale(1.3f)
                .blur(90.dp)
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.55f),
                    0.25f to Color.Black.copy(alpha = 0.3f),
                    0.6f to Color.Black.copy(alpha = 0.5f),
                    1f to Color.Black.copy(alpha = 0.85f)
                )
            )
    )
}

@Composable
private fun Header(state: MusicState, actions: MusicActions) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = actions.onClose) {
            Icon(
                painter = painterResource(R.drawable.ic_keyboard_arrow_up_round_24),
                contentDescription = stringResource(R.string.music_close),
                modifier = Modifier
                    .size(32.dp)
                    .rotate(180f)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(
                    if (state.source != null) R.string.music_playlist else R.string.music_now_playing
                ).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.6f)
            )
            state.source?.let { source ->
                Text(
                    text = source,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(onClick = { state.current?.let(actions.onShare) }) {
            Icon(
                painter = painterResource(R.drawable.ic_forward_round_24),
                contentDescription = stringResource(R.string.music_share)
            )
        }
    }
}

/** A swipe to the side plays the neighbour. */
@Composable
private fun Covers(
    state: MusicState,
    onTrackPicked: (index: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(initialPage = state.currentIndex) { state.queue.size }
    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()
    // The pager also moves on its own after the track, and that must not pick anything
    var isMovedByUser by remember { mutableStateOf(false) }
    val currentIndex by rememberUpdatedState(state.currentIndex)

    LaunchedEffect(isDragged) { if (isDragged) isMovedByUser = true }
    LaunchedEffect(pagerState.isScrollInProgress, isDragged) {
        if (isMovedByUser && !isDragged && !pagerState.isScrollInProgress) {
            isMovedByUser = false
            if (pagerState.currentPage != currentIndex) onTrackPicked(pagerState.currentPage)
        }
    }
    LaunchedEffect(state.currentIndex, state.queue) {
        if (pagerState.currentPage != state.currentIndex) {
            pagerState.animateScrollToPage(state.currentIndex)
        }
    }

    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val coverSize = minOf(maxWidth - 96.dp, maxHeight - 32.dp, 420.dp).coerceAtLeast(0.dp)
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = (maxWidth - coverSize) / 2),
            pageSpacing = 16.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val isCurrent = page == pagerState.currentPage
            Cover(
                url = state.queue.getOrNull(page)?.coverUrl,
                cornerSize = 20.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .scale(if (isCurrent) 1f else 0.9f)
            )
        }
    }
}

@Composable
internal fun Cover(
    url: String?,
    cornerSize: Dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerSize))
            .background(CoverPlaceholder),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_music_note_round_24),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxSize(0.4f)
        )
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun Controls(
    state: MusicState,
    progress: MusicProgress,
    actions: MusicActions,
    spacing: Dp
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        Column {
            Text(
                text = state.current?.title.orEmpty(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = state.current?.artist.orEmpty(),
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        SeekBar(trackKey = state.current?.key, progress = progress, onSeek = actions.onSeek)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ModeButton(
                iconResId = R.drawable.ic_shuffle_round_24,
                title = stringResource(R.string.music_shuffle),
                isOn = state.isShuffled,
                onClick = actions.onShuffleToggled
            )
            IconButton(onClick = actions.onPrevious, modifier = Modifier.size(56.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_skip_previous_round_24),
                    contentDescription = stringResource(R.string.music_previous),
                    modifier = Modifier.size(44.dp)
                )
            }
            IconButton(onClick = actions.onPlayingToggled, modifier = Modifier.size(72.dp)) {
                Icon(
                    painter = painterResource(
                        if (state.isPlaying) R.drawable.ic_pause_round_24
                        else R.drawable.ic_play_arrow_fill_round_24
                    ),
                    contentDescription = stringResource(
                        if (state.isPlaying) R.string.music_pause else R.string.music_play
                    ),
                    modifier = Modifier.size(64.dp)
                )
            }
            IconButton(onClick = actions.onNext, modifier = Modifier.size(56.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_skip_next_round_24),
                    contentDescription = stringResource(R.string.music_next),
                    modifier = Modifier.size(44.dp)
                )
            }
            ModeButton(
                iconResId = if (state.repeatMode == Player.REPEAT_MODE_ONE) {
                    R.drawable.ic_repeat_one_round_24
                } else {
                    R.drawable.ic_repeat_round_24
                },
                title = stringResource(R.string.music_repeat),
                isOn = state.repeatMode != Player.REPEAT_MODE_OFF,
                onClick = actions.onRepeatToggled
            )
        }
    }
}

@Composable
private fun ModeButton(iconResId: Int, title: String, isOn: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            painter = painterResource(iconResId),
            contentDescription = title,
            modifier = Modifier.alpha(if (isOn) 1f else 0.5f)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeekBar(
    trackKey: String?,
    progress: MusicProgress,
    onSeek: (positionMs: Long) -> Unit
) {
    // Follows the finger and not the track until it is lifted
    var draggedTo by remember(trackKey) { mutableStateOf<Float?>(null) }
    var released by remember(trackKey) { mutableFloatStateOf(0f) }

    val duration = progress.durationMs.coerceAtLeast(1)
    val played = (draggedTo ?: (progress.positionMs.toFloat() / duration)).coerceIn(0f, 1f)
    val buffered = (progress.bufferedMs.toFloat() / duration).coerceIn(0f, 1f)
    val positionMs = (played * duration).toLong()

    Column {
        Slider(
            value = played,
            onValueChange = {
                draggedTo = it
                released = it
            },
            onValueChangeFinished = {
                onSeek((released * duration).toLong())
                draggedTo = null
            },
            enabled = progress.durationMs > 0,
            thumb = {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .background(Color.White, CircleShape)
                )
            },
            track = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(buffered)
                            .fillMaxHeight()
                            .background(Color.White.copy(alpha = 0.3f))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(played)
                            .fillMaxHeight()
                            .background(Color.White)
                    )
                }
            }
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = formatMusicTime(positionMs),
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "-" + formatMusicTime(progress.durationMs - positionMs),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun QueueButton(count: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(Color.White.copy(alpha = 0.15f))
            .clickable(onClick = onClick)
            .padding(vertical = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.music_queue),
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .background(Color.White.copy(alpha = 0.15f), CircleShape)
                .padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Queue(
    state: MusicState,
    onTrackPicked: (index: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (state.currentIndex - 1).coerceAtLeast(0)
    )
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(state = listState) {
            itemsIndexed(state.queue) { index, track ->
                MusicTrackRow(
                    title = track.title,
                    artist = track.artist,
                    coverUrl = track.coverUrl,
                    durationMs = track.durationMs,
                    isCurrent = index == state.currentIndex,
                    isPlaying = state.isPlaying,
                    onClick = { onTrackPicked(index) }
                )
            }
        }
    }
}

@Composable
internal fun MusicTrackRow(
    title: String,
    artist: String,
    coverUrl: String?,
    durationMs: Long,
    isCurrent: Boolean,
    /** Whether the player plays now; matters for the current track only. */
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(48.dp)) {
            Cover(url = coverUrl, cornerSize = 8.dp, modifier = Modifier.fillMaxSize())
            if (isCurrent) {
                PlayingMark(
                    isPlaying = isPlaying,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = artist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = formatMusicTime(durationMs),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

internal fun formatMusicTime(ms: Long): String {
    val seconds = ms.coerceAtLeast(0) / 1000
    return if (seconds < 3600) "%d:%02d".format(seconds / 60, seconds % 60)
    else "%d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60)
}

private fun Context.share(track: MusicTrack) {
    val text = "${track.artist} — ${track.title}\nhttps://vk.com/audio${track.key}"
    startActivity(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
            null
        )
    )
}
