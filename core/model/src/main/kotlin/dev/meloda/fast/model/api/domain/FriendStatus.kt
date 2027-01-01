package dev.meloda.fast.model.api.domain

/** What another user is to the current one. */
enum class FriendStatus {
    NONE,

    /** The current user has asked to be friends and has no answer yet. */
    REQUEST_SENT,

    /** The other one has asked, or has stayed a follower. Adding them makes them a friend. */
    REQUEST_RECEIVED,
    FRIEND;

    companion object {
        /** Null for a code that is not known. */
        fun parse(code: Int): FriendStatus? = entries.getOrNull(code)
    }
}
