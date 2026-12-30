package dev.meloda.fast.messageshistory.video

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.Rational
import android.view.Surface
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.MirrorMode
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.ViewPort
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.ExperimentalPersistentRecording
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import dev.meloda.fast.logger.FastLogger
import dev.meloda.fast.messageshistory.voice.RecordingAudioFocus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class VideoRecorderStage {
    /** The camera is being turned on. */
    PREPARING,
    READY,
    RECORDING,

    /** The file is being completed. */
    FINISHING,

    /** The recording has ended and waits to be sent or deleted. */
    STOPPED
}

/** Records one round video message: a square video that every client cuts to a circle. */
@Stable
class VideoMessageRecorder(
    private val context: Context,
    private val directory: File,
    private val logger: FastLogger,
    private val scope: CoroutineScope,
    private val onError: (VideoRecorderError) -> Unit,
    private val onReadyToSend: (VideoRecording) -> Unit
) {

    var stage by mutableStateOf(VideoRecorderStage.PREPARING)
        private set
    var recordedMs by mutableLongStateOf(0L)
        private set
    var canSwitchCamera by mutableStateOf(false)
        private set

    /** Not null when [stage] is STOPPED. */
    var result by mutableStateOf<VideoRecording?>(null)
        private set

    private val mainExecutor = ContextCompat.getMainExecutor(context)
    private val audioFocus = RecordingAudioFocus(context)

    private var provider: ProcessCameraProvider? = null
    private var owner: LifecycleOwner? = null
    private var previewView: PreviewView? = null
    private var isFrontCamera = true

    private val preview = Preview.Builder().build()

    // About what VK's own clients record: 480x480, 1 Mbit/s
    private val videoCapture = VideoCapture.Builder(
        Recorder.Builder()
            .setQualitySelector(
                QualitySelector.from(
                    Quality.SD,
                    FallbackStrategy.higherQualityOrLowerThan(Quality.SD)
                )
            )
            .setTargetVideoEncodingBitRate(BIT_RATE)
            .build()
    )
        .setMirrorMode(MirrorMode.MIRROR_MODE_ON_FRONT_ONLY)
        .build()

    private var recording: Recording? = null
    private var sendWhenFinished = false
    private var isStopRequested = false
    private var isReleased = false

    /** Files that go away with the recorder unless the recording is sent. */
    private val ownFiles = mutableListOf<File>()

    fun open(owner: LifecycleOwner, previewView: PreviewView) {
        this.owner = owner
        this.previewView = previewView

        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (isReleased) return@addListener
            try {
                val provider = future.get()
                this.provider = provider
                val hasFront = provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                val hasBack = provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                isFrontCamera = hasFront
                canSwitchCamera = hasFront && hasBack
                bind()
                stage = VideoRecorderStage.READY
            } catch (e: Exception) {
                logger.error(this::class, "Cannot open the camera", e)
                onError(VideoRecorderError.CAMERA)
            }
        }, mainExecutor)
    }

    private fun bind() {
        val provider = provider ?: return
        val owner = owner ?: return
        val view = previewView ?: return

        provider.unbind(preview, videoCapture)
        preview.surfaceProvider = view.surfaceProvider

        // The view port makes both the preview and the file square
        val rotation = view.display?.rotation ?: Surface.ROTATION_0
        provider.bindToLifecycle(
            owner,
            if (isFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA
            else CameraSelector.DEFAULT_BACK_CAMERA,
            UseCaseGroup.Builder()
                .setViewPort(ViewPort.Builder(Rational(1, 1), rotation).build())
                .addUseCase(preview)
                .addUseCase(videoCapture)
                .build()
        )
    }

    /** Works during a recording too: it goes on with the other camera. */
    fun switchCamera() {
        if (!canSwitchCamera) return
        if (stage != VideoRecorderStage.READY && stage != VideoRecorderStage.RECORDING) return

        isFrontCamera = !isFrontCamera
        try {
            bind()
        } catch (e: Exception) {
            logger.error(this::class, "Cannot switch the camera", e)
            isFrontCamera = !isFrontCamera
            canSwitchCamera = false
            try {
                bind()
            } catch (e: Exception) {
                logger.error(this::class, "Cannot return to the camera", e)
                if (recording != null) stop() else onError(VideoRecorderError.CAMERA)
            }
        }
    }

    // The screen opens only when the camera and the microphone are allowed
    @SuppressLint("MissingPermission")
    @OptIn(ExperimentalPersistentRecording::class)
    fun start() {
        if (stage != VideoRecorderStage.READY) return

        directory.mkdirs()
        val file = File(directory, "video_message_${System.nanoTime()}.mp4")
        ownFiles += file
        recordedMs = 0L
        sendWhenFinished = false
        isStopRequested = false
        audioFocus.request()
        try {
            recording = videoCapture.output
                .prepareRecording(
                    context,
                    FileOutputOptions.Builder(file).setDurationLimitMillis(MAX_LENGTH_MS).build()
                )
                .withAudioEnabled()
                // Without this a change of the camera would end the recording
                .asPersistentRecording()
                .start(mainExecutor) { event -> onEvent(event, file) }
            stage = VideoRecorderStage.RECORDING
        } catch (e: Exception) {
            logger.error(this::class, "Cannot record a video message", e)
            audioFocus.abandon()
            file.delete()
            onError(VideoRecorderError.RECORDING)
        }
    }

    /** Ends the recording but keeps it to be watched and sent. */
    fun stop() {
        if (stage != VideoRecorderStage.RECORDING) return
        stage = VideoRecorderStage.FINISHING
        isStopRequested = true
        recording?.stop()
    }

    /** Sends what is recorded; a recording that still goes ends first. */
    fun send() {
        when (stage) {
            VideoRecorderStage.RECORDING -> {
                sendWhenFinished = true
                stop()
            }

            VideoRecorderStage.STOPPED -> result?.let(::handOver)
            else -> Unit
        }
    }

    /** Turns the camera off and deletes what was not sent. */
    fun release() {
        isReleased = true
        recording?.stop()
        recording = null
        audioFocus.abandon()
        closeCamera()
        ownFiles.forEach(File::delete)
    }

    private fun onEvent(event: VideoRecordEvent, file: File) {
        if (isReleased) {
            if (event is VideoRecordEvent.Finalize) file.delete()
            return
        }

        recordedMs = event.recordingStats.recordedDurationNanos / 1_000_000
        if (event is VideoRecordEvent.Finalize) onFinished(event, file)
    }

    private fun onFinished(event: VideoRecordEvent.Finalize, file: File) {
        recording = null
        audioFocus.abandon()
        stage = VideoRecorderStage.FINISHING

        // An error doesn't always spoil the file: the length limit is an error too
        if (recordedMs < MIN_LENGTH_MS || file.length() == 0L) {
            if (!isStopRequested) {
                logger.error(this::class, "Recording failed: ${event.error}", event.cause)
            }
            discard(
                file,
                if (isStopRequested) VideoRecorderError.TOO_SHORT else VideoRecorderError.RECORDING
            )
            return
        }

        scope.launch {
            val previewFile = File(directory, "${file.nameWithoutExtension}.jpg")
            ownFiles += previewFile
            val isReadable = withContext(Dispatchers.IO) { savePreview(file, previewFile) }
            if (isReleased) return@launch
            if (!isReadable) {
                discard(file, VideoRecorderError.RECORDING)
                return@launch
            }

            val finished = VideoRecording(
                file = file,
                preview = previewFile,
                seconds = ((recordedMs + 500) / 1000).toInt()
            )
            closeCamera()
            if (sendWhenFinished) {
                handOver(finished)
            } else {
                result = finished
                stage = VideoRecorderStage.STOPPED
            }
        }
    }

    private fun handOver(recording: VideoRecording) {
        ownFiles.clear()
        onReadyToSend(recording)
    }

    private fun discard(file: File, error: VideoRecorderError) {
        file.delete()
        recordedMs = 0L
        stage = VideoRecorderStage.READY
        onError(error)
    }

    private fun closeCamera() {
        provider?.unbind(preview, videoCapture)
    }

    /** Returns false when the video can't be read. */
    private fun savePreview(video: File, preview: File): Boolean {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(video.path)
            val frame = retriever.getFrameAtTime(0) ?: return false
            preview.outputStream().use { frame.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        } catch (e: Exception) {
            logger.error(this::class, "Cannot read the recorded video", e)
            false
        } finally {
            retriever.release()
        }
    }

    companion object {
        /** The limit of VK's own clients. */
        const val MAX_LENGTH_MS = 180_000L
        private const val MIN_LENGTH_MS = 1_000L
        private const val BIT_RATE = 1_000_000
    }
}

enum class VideoRecorderError { CAMERA, RECORDING, TOO_SHORT }
