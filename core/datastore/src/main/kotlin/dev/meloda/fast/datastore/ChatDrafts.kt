package dev.meloda.fast.datastore

/** Unsent text of the chats. It is kept on the device only. */
object ChatDrafts {

    fun get(userId: Long, peerId: Long): String =
        AppSettings.getString(key(userId, peerId), null).orEmpty()

    fun save(userId: Long, peerId: Long, text: String) {
        AppSettings.edit {
            if (text.isBlank()) remove(key(userId, peerId))
            else putString(key(userId, peerId), text)
        }
    }

    private fun key(userId: Long, peerId: Long) = "draft_${userId}_$peerId"
}
