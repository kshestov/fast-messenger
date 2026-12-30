package dev.meloda.fast.messageshistory.voice

import android.os.SystemClock
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/** What the input bar shows while a voice message is recorded. */
@Immutable
data class VoiceRecordingState(
    val seconds: Int = 0,
    /** Loudness right now, 0..1. */
    val level: Float = 0f,
    /** The recording has ended and waits to be sent or deleted. */
    val isStopped: Boolean = false
)

class VoiceRecording(
    override val file: File,
    val mimeType: String,
    val seconds: Int,
    /** 128 values 0..31, like VK makes them. */
    val waveform: List<Int>
) : OutgoingRecording

/** Records one voice message at a time into [directory]. */
class VoiceRecorder(
    private val input: VoiceInput,
    private val directory: File,
    private val scope: CoroutineScope
) {

    private val _state = MutableStateFlow<VoiceRecordingState?>(null)

    /** Null when nothing is recorded. */
    val state: StateFlow<VoiceRecordingState?> = _state.asStateFlow()

    private var file: File? = null
    private var startedAt = 0L
    private var lengthMs = 0L
    private val amplitudes = mutableListOf<Int>()
    private var ticker: Job? = null

    /** Returns false when the microphone can't be used. */
    fun start(): Boolean {
        if (_state.value != null) return true

        directory.mkdirs()
        val newFile = File(directory, "voice_${System.nanoTime()}.${input.fileExtension}")
        if (!input.start(newFile)) {
            newFile.delete()
            return false
        }

        file = newFile
        startedAt = SystemClock.elapsedRealtime()
        lengthMs = 0L
        amplitudes.clear()
        _state.value = VoiceRecordingState()
        ticker = scope.launch {
            while (isActive) {
                delay(TICK_MS)
                val amplitude = input.maxAmplitude()
                amplitudes += amplitude
                _state.value = VoiceRecordingState(
                    seconds = ((SystemClock.elapsedRealtime() - startedAt) / 1000).toInt(),
                    level = (amplitude.toFloat() / MAX_AMPLITUDE).coerceIn(0f, 1f)
                )
            }
        }
        return true
    }

    /**
     * Ends the recording but keeps it to be sent later: Android gives an app in the
     * background only silence. A recording that is too short is deleted.
     */
    fun stop() {
        val current = _state.value ?: return
        if (current.isStopped) return

        ticker?.cancel()
        ticker = null
        lengthMs = SystemClock.elapsedRealtime() - startedAt
        val isRecorded = input.stop()
        if (!isRecorded || lengthMs < MIN_LENGTH_MS) {
            discard()
        } else {
            _state.value = current.copy(level = 0f, isStopped = true)
        }
    }

    /** Ends the recording and gives it away, or returns null when it is too short. */
    fun finish(): VoiceRecording? {
        stop()
        val recorded = file ?: return null
        file = null
        _state.value = null
        return VoiceRecording(
            file = recorded,
            mimeType = input.mimeType,
            seconds = ((lengthMs + 500) / 1000).toInt().coerceAtLeast(1),
            waveform = toWaveform(amplitudes)
        )
    }

    fun cancel() {
        stop()
        discard()
    }

    private fun discard() {
        file?.delete()
        file = null
        _state.value = null
    }

    private companion object {
        const val TICK_MS = 100L
        const val MIN_LENGTH_MS = 700L
        const val MAX_AMPLITUDE = 32767
    }
}

private const val WAVEFORM_SIZE = 128
private const val WAVEFORM_MAX = 31

/** Fits any number of [amplitudes] into the size of VK's waveform; the loudest one is 31. */
internal fun toWaveform(amplitudes: List<Int>): List<Int> {
    val loudest = amplitudes.maxOrNull()?.takeIf { it > 0 } ?: return List(WAVEFORM_SIZE) { 0 }
    return List(WAVEFORM_SIZE) { index ->
        val from = index * amplitudes.size / WAVEFORM_SIZE
        val to = ((index + 1) * amplitudes.size / WAVEFORM_SIZE).coerceAtLeast(from + 1)
        amplitudes.subList(from, to).max() * WAVEFORM_MAX / loudest
    }
}
