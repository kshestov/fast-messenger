package dev.meloda.fast.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import dev.meloda.fast.model.database.ResponseSnapshotEntity

@Dao
abstract class ResponseSnapshotDao {

    @Query("SELECT json FROM response_snapshots WHERE `key` = :key")
    abstract suspend fun getJson(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insert(value: ResponseSnapshotEntity)

    /** Keeps only the [keep] most recently saved snapshots. */
    @Query(
        "DELETE FROM response_snapshots WHERE `key` NOT IN " +
                "(SELECT `key` FROM response_snapshots ORDER BY savedAt DESC LIMIT :keep)"
    )
    abstract suspend fun trim(keep: Int): Int
}
