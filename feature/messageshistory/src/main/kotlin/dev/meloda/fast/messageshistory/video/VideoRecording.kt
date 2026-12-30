package dev.meloda.fast.messageshistory.video

import dev.meloda.fast.messageshistory.voice.OutgoingRecording
import java.io.File

class VideoRecording(
    override val file: File,
    /** The first frame. */
    val preview: File,
    val seconds: Int
) : OutgoingRecording {

    override fun delete() {
        file.delete()
        preview.delete()
    }
}
