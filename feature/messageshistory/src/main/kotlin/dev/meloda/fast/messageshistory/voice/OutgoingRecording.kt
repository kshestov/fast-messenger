package dev.meloda.fast.messageshistory.voice

import java.io.File

/** Something recorded in the chat that makes a message of its own. */
interface OutgoingRecording {
    val file: File

    fun delete() {
        file.delete()
    }
}
