package dev.meloda.fast.messageshistory.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Build
import dev.meloda.fast.logger.FastLogger
import java.io.File
import java.io.IOException

/** The microphone. */
interface VoiceInput {
    val mimeType: String
    val fileExtension: String

    /** Returns false when the microphone can't be used. */
    fun start(file: File): Boolean

    /** The loudest sample since the last call, 0..32767. */
    fun maxAmplitude(): Int

    /** Finishes the file. Returns false when nothing was recorded. */
    fun stop(): Boolean
}

class MediaRecorderVoiceInput(
    private val context: Context,
    private val logger: FastLogger
) : VoiceInput {

    // VK asks for Ogg with Opus, 16 kHz mono. Android writes it since version 10.
    private val isOpusSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    override val mimeType = if (isOpusSupported) "audio/ogg" else "audio/mp4"
    override val fileExtension = if (isOpusSupported) "ogg" else "m4a"

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var focusRequest: AudioFocusRequest? = null
    private var recorder: MediaRecorder? = null

    override fun start(file: File): Boolean {
        val newRecorder = createRecorder()
        return try {
            newRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    setOutputFormat(MediaRecorder.OutputFormat.OGG)
                    setAudioEncoder(MediaRecorder.AudioEncoder.OPUS)
                } else {
                    setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                    setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                }
                setAudioChannels(1)
                setAudioSamplingRate(16_000)
                setAudioEncodingBitRate(32_000)
                setOutputFile(file.path)
                prepare()
                // Music and voice messages must not get into the recording
                requestFocus()
                start()
            }
            recorder = newRecorder
            true
        } catch (e: IOException) {
            fail(newRecorder, e)
        } catch (e: RuntimeException) {
            // The microphone is busy or not allowed
            fail(newRecorder, e)
        }
    }

    override fun maxAmplitude(): Int = try {
        recorder?.maxAmplitude ?: 0
    } catch (_: IllegalStateException) {
        0
    }

    override fun stop(): Boolean {
        val current = recorder ?: return false
        recorder = null
        return try {
            current.stop()
            true
        } catch (_: RuntimeException) {
            // Thrown when it was stopped before the first sound got into the file
            false
        } finally {
            current.release()
            abandonFocus()
        }
    }

    private fun fail(recorder: MediaRecorder, error: Exception): Boolean {
        logger.error(this::class, "Cannot record a voice message", error)
        recorder.release()
        abandonFocus()
        return false
    }

    @Suppress("DEPRECATION")
    private fun createRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context)
        else MediaRecorder()

    @Suppress("DEPRECATION")
    private fun requestFocus() {
        val gain = AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(gain)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .build()
            focusRequest = request
            audioManager.requestAudioFocus(request)
        } else {
            audioManager.requestAudioFocus(null, AudioManager.STREAM_MUSIC, gain)
        }
    }

    @Suppress("DEPRECATION")
    private fun abandonFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let(audioManager::abandonAudioFocusRequest)
            focusRequest = null
        } else {
            audioManager.abandonAudioFocus(null)
        }
    }
}
