package dev.meloda.fast.domain

import dev.meloda.fast.data.State
import dev.meloda.fast.data.UserConfig
import dev.meloda.fast.datastore.AppSettings
import dev.meloda.fast.datastore.SettingsKeys
import dev.meloda.fast.model.ConvosFilter
import dev.meloda.fast.model.api.domain.VkConvo
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * VK takes a chat with notifications out of the archive when a message comes to it. This puts
 * such a chat back, if the user has asked for it in the settings.
 *
 * For every archived chat the last message is remembered. A chat that left the archive with a
 * newer one was returned by VK, and without it by the user, here or on another device.
 */
class ArchiveKeeper(private val convoUseCase: ConvoUseCase) {

    private val mutex = Mutex()

    /** VK reports its own return of the chat also after the chat was put back. */
    private val putBackAt = mutableMapOf<Long, TimeSource.Monotonic.ValueTimeMark>()

    private var learnedUserId: Long? = null

    suspend fun remember(convoId: Long, lastCmId: Long) = mutex.withLock {
        save(load() + (convoId to lastCmId))
    }

    /** The user takes the chat out of the archive. */
    suspend fun forget(convoId: Long) = mutex.withLock {
        putBackAt -= convoId
        save(load() - convoId)
    }

    /** Returns whether the chat, which is out of the archive now, belongs there and is back. */
    suspend fun putBackIfReturned(convoId: Long, lastCmId: Long): Boolean = mutex.withLock {
        val archived = load()
        val knownCmId = archived[convoId] ?: return false

        if (lastCmId <= knownCmId) {
            val isEcho = putBackAt[convoId]?.let { it.elapsedNow() < ECHO_TIME } == true
            if (!isEcho) save(archived - convoId)
            return isEcho
        }

        if (!AppSettings.General.keepChatsInArchive) {
            save(archived - convoId)
            return false
        }

        val result = convoUseCase.changeArchivedState(peerId = convoId, archive = true)
            .first { it !is State.Loading }
        if (result !is State.Success) return false

        putBackAt[convoId] = TimeSource.Monotonic.markNow()
        save(archived + (convoId to lastCmId))
        true
    }

    /** Finds out once what is in the archive: chats could get there on another device. */
    suspend fun learn() {
        if (!AppSettings.General.keepChatsInArchive) return

        val userId = UserConfig.userId
        if (learnedUserId == userId) return

        val result = convoUseCase.getConvos(
            count = LEARN_COUNT,
            offset = 0,
            filter = ConvosFilter.ARCHIVE
        ).first { it !is State.Loading }

        if (result is State.Success) {
            learnedUserId = userId
            rememberAll(result.data)
        }
    }

    suspend fun rememberAll(convos: List<VkConvo>) = mutex.withLock {
        save(load() + convos.associate { it.id to it.lastCmId })
    }

    private fun key() = "${SettingsKeys.KEY_ARCHIVED_CONVOS}_${UserConfig.userId}"

    private fun load(): Map<Long, Long> =
        AppSettings.getString(key(), null).orEmpty().split(',').mapNotNull { entry ->
            val (convoId, cmId) = entry.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
            (convoId.toLongOrNull() ?: return@mapNotNull null) to
                    (cmId.toLongOrNull() ?: return@mapNotNull null)
        }.toMap()

    private fun save(convos: Map<Long, Long>) = AppSettings.edit {
        putString(key(), convos.entries.joinToString(",") { "${it.key}:${it.value}" })
    }

    private companion object {
        // Limit of messages.getConversations.
        const val LEARN_COUNT = 200
        val ECHO_TIME = 10.seconds
    }
}
