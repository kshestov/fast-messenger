package dev.meloda.fast.messageshistory.presentation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.meloda.fast.messageshistory.presentation.attachments.VideoMessage
import dev.meloda.fast.messageshistory.video.VideoMessageRecorder
import dev.meloda.fast.messageshistory.video.VideoRecorderError
import dev.meloda.fast.messageshistory.video.VideoRecorderStage
import dev.meloda.fast.messageshistory.video.VideoRecording
import dev.meloda.fast.messageshistory.voice.LocalVoicePlayer
import dev.meloda.fast.messageshistory.voice.formatVoiceDuration
import dev.meloda.fast.model.api.domain.VkVideoMessageDomain
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.common.LocalLogger
import dev.meloda.fast.ui.components.RippledClickContainer
import java.io.File

/**
 * Covers the chat while a video message is recorded. The camera and the microphone must be
 * allowed already. [onRecording] runs every second of the recording.
 */
@Composable
internal fun VideoMessageRecorderScreen(
    onRecording: () -> Unit,
    onSend: (VideoRecording) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val logger = LocalLogger.current
    val scope = rememberCoroutineScope()
    val currentOnSend by rememberUpdatedState(onSend)
    val currentOnClose by rememberUpdatedState(onClose)
    val currentOnRecording by rememberUpdatedState(onRecording)

    val recorder = remember {
        VideoMessageRecorder(
            context = context.applicationContext,
            directory = File(context.cacheDir, "uploads"),
            logger = logger,
            scope = scope,
            onError = { error ->
                val text = when (error) {
                    VideoRecorderError.CAMERA -> R.string.video_message_camera_failed
                    VideoRecorderError.RECORDING -> R.string.video_message_record_failed
                    VideoRecorderError.TOO_SHORT -> R.string.video_message_too_short
                }
                Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                if (error == VideoRecorderError.CAMERA) currentOnClose()
            },
            onReadyToSend = { currentOnSend(it) }
        )
    }

    val previewView = remember {
        PreviewView(context).apply {
            // A SurfaceView can't be cut to a circle
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(recorder) {
        recorder.open(lifecycleOwner, previewView)
        onDispose(recorder::release)
    }

    // In the background the camera is taken away; what is recorded stays
    LifecycleResumeEffect(recorder) {
        onPauseOrDispose { recorder.stop() }
    }

    // A turn of the screen would recreate the activity and lose the recording
    DisposableEffect(Unit) {
        val activity = context.findActivity()
        val orientation = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        onDispose {
            if (orientation != null) activity.requestedOrientation = orientation
        }
    }

    val focusManager = LocalFocusManager.current
    val voicePlayer = LocalVoicePlayer.current
    LaunchedEffect(Unit) {
        focusManager.clearFocus()
        voicePlayer?.pause()
    }

    val isRecording = recorder.stage == VideoRecorderStage.RECORDING
    val seconds = recorder.recordedMs / 1000
    LaunchedEffect(isRecording, seconds) {
        if (isRecording) currentOnRecording()
    }

    BackHandler {
        when (recorder.stage) {
            // One wrong swipe must not delete a long recording
            VideoRecorderStage.RECORDING -> recorder.stop()
            VideoRecorderStage.FINISHING -> Unit
            else -> onClose()
        }
    }

    VideoMessageRecorderContent(
        stage = recorder.stage,
        recordedMs = recorder.recordedMs,
        canSwitchCamera = recorder.canSwitchCamera,
        result = recorder.result,
        onStart = recorder::start,
        onSend = recorder::send,
        onSwitchCamera = recorder::switchCamera,
        onClose = onClose,
        cameraPreview = {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        }
    )
}

@Composable
internal fun VideoMessageRecorderContent(
    stage: VideoRecorderStage,
    recordedMs: Long,
    canSwitchCamera: Boolean,
    result: VideoRecording?,
    onStart: () -> Unit,
    onSend: () -> Unit,
    onSwitchCamera: () -> Unit,
    onClose: () -> Unit,
    cameraPreview: @Composable () -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f))
            // The chat under it must not get the taps
            .pointerInput(Unit) { detectTapGestures { } }
            .systemBarsPadding()
    ) {
        val circleSize = minOf(maxWidth - 48.dp, maxHeight * 0.55f, 400.dp)

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(circleSize),
                contentAlignment = Alignment.Center
            ) {
                if (result != null) {
                    VideoMessage(item = remember(result) { result.asAttachment(id = 0) })
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                            .clip(CircleShape)
                            .background(Color.DarkGray)
                    ) {
                        cameraPreview()
                    }
                    RecordingProgress(recordedMs)
                    if (stage == VideoRecorderStage.PREPARING ||
                        stage == VideoRecorderStage.FINISHING
                    ) {
                        CircularProgressIndicator(color = Color.White)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (stage == VideoRecorderStage.RECORDING) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(MaterialTheme.colorScheme.error, CircleShape)
                    )
                }
                Text(
                    text = formatVoiceDuration((recordedMs / 1000).toInt()),
                    color = Color.White,
                    fontSize = 17.sp
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val hasRecording = stage == VideoRecorderStage.RECORDING ||
                        stage == VideoRecorderStage.STOPPED

                RoundButton(
                    iconResId = if (hasRecording) R.drawable.ic_delete_round_24
                    else R.drawable.ic_close_round_24,
                    description = stringResource(
                        if (hasRecording) R.string.voice_recording_delete
                        else R.string.video_message_close
                    ),
                    onClick = onClose
                )

                MainButton(stage = stage, onStart = onStart, onSend = onSend)

                val isCameraOn = stage == VideoRecorderStage.READY ||
                        stage == VideoRecorderStage.RECORDING
                if (canSwitchCamera && isCameraOn) {
                    RoundButton(
                        iconResId = R.drawable.ic_switch_camera_round_24,
                        description = stringResource(R.string.video_message_switch_camera),
                        onClick = onSwitchCamera
                    )
                } else {
                    Spacer(modifier = Modifier.size(SideButtonSize))
                }
            }
        }
    }
}

@Composable
private fun RecordingProgress(recordedMs: Long) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * recordedMs / VideoMessageRecorder.MAX_LENGTH_MS,
            useCenter = false,
            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

/** Starts the recording, then sends it. */
@Composable
private fun MainButton(stage: VideoRecorderStage, onStart: () -> Unit, onSend: () -> Unit) {
    val isReady = stage == VideoRecorderStage.READY
    val isEnabled = isReady || stage == VideoRecorderStage.RECORDING ||
            stage == VideoRecorderStage.STOPPED
    if (!isEnabled) {
        Spacer(modifier = Modifier.size(MainButtonSize))
        return
    }

    RippledClickContainer(
        modifier = Modifier
            .size(MainButtonSize)
            .background(
                color = if (isReady) Color.White else MaterialTheme.colorScheme.primary,
                shape = CircleShape
            ),
        shape = CircleShape,
        onClick = if (isReady) onStart else onSend
    ) {
        if (isReady) {
            val description = stringResource(R.string.video_message_start)
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(Color(0xFFE53935), CircleShape)
                    .semantics { contentDescription = description }
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_send_round_24),
                contentDescription = stringResource(R.string.video_message_send),
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(32.dp)
            )
        }
    }
}

@Composable
private fun RoundButton(iconResId: Int, description: String, onClick: () -> Unit) {
    RippledClickContainer(
        modifier = Modifier
            .size(SideButtonSize)
            .background(Color.White.copy(alpha = 0.15f), CircleShape),
        shape = CircleShape,
        onClick = onClick
    ) {
        Icon(
            painter = painterResource(iconResId),
            contentDescription = description,
            tint = Color.White
        )
    }
}

/** The recording as it is shown until VK gives its own links. */
internal fun VideoRecording.asAttachment(id: Long, ownerId: Long = 0) = VkVideoMessageDomain(
    id = id,
    image = Uri.fromFile(preview).toString(),
    videoUrl = Uri.fromFile(file).toString(),
    durationSeconds = seconds,
    ownerId = ownerId
)

private fun Context.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private val MainButtonSize = 72.dp
private val SideButtonSize = 52.dp
