package dev.meloda.fast.data

import android.util.Log
import com.squareup.moshi.Moshi
import dev.meloda.fast.database.dao.ResponseSnapshotDao
import dev.meloda.fast.model.database.ResponseSnapshotEntity

/**
 * Saves the first page of an API response per account and screen, and reads
 * it back, so the chat list and a chat open at once from the last known state.
 */
class ResponseSnapshots(
    private val dao: ResponseSnapshotDao,
    private val moshi: Moshi
) {

    suspend fun <T> save(key: String, value: T, type: Class<T>) {
        runCatching {
            val json = moshi.adapter(type).toJson(value)
            dao.insert(
                ResponseSnapshotEntity(
                    key = accountKey(key),
                    json = json,
                    savedAt = System.currentTimeMillis()
                )
            )
            dao.trim(MAX_SNAPSHOTS)
        }.onFailure { Log.e(TAG, "save $key failed", it) }
    }

    suspend fun <T> load(key: String, type: Class<T>): T? =
        runCatching {
            dao.getJson(accountKey(key))?.let { moshi.adapter(type).fromJson(it) }
        }.onFailure { Log.e(TAG, "load $key failed", it) }.getOrNull()

    private fun accountKey(key: String) = "${UserConfig.currentUserId}:$key"

    private companion object {
        const val TAG = "ResponseSnapshots"
        const val MAX_SNAPSHOTS = 300
    }
}
