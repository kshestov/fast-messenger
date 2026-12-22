package dev.meloda.fast.model.database

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * The first page of an API response saved as it came, so a screen can show it
 * at once on the next start and then refresh it from the network.
 */
@Entity(tableName = "response_snapshots")
data class ResponseSnapshotEntity(
    @PrimaryKey val key: String,
    val json: String,
    val savedAt: Long
)
