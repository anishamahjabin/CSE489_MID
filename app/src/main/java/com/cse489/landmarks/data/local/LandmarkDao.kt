package com.cse489.landmarks.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface LandmarkDao {

    /** Visible landmarks (not soft-deleted). The UI observes this Flow. */
    @Query("SELECT * FROM landmarks WHERE isDeleted = 0 ORDER BY id")
    fun observeActive(): Flow<List<LandmarkEntity>>

    @Query("SELECT * FROM landmarks WHERE isDeleted = 1 ORDER BY title")
    fun observeDeleted(): Flow<List<LandmarkEntity>>

    @Query("SELECT * FROM landmarks WHERE isDeleted = 1")
    suspend fun getDeleted(): List<LandmarkEntity>

    @Query("SELECT * FROM landmarks WHERE id = :id")
    suspend fun getById(id: Int): LandmarkEntity?

    @Query("UPDATE landmarks SET isDeleted = :deleted WHERE id = :id")
    suspend fun setDeleted(id: Int, deleted: Boolean)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<LandmarkEntity>)

    @Query("DELETE FROM landmarks")
    suspend fun clear()

    /**
     * Replaces the whole cache in ONE transaction (observers never see an empty table).
     * Locally deleted rows that the server no longer returns are kept, so they can be restored.
     */
    @Transaction
    suspend fun replaceAll(fromServer: List<LandmarkEntity>) {
        val serverIds = fromServer.map { it.id }.toSet()
        val keepDeleted = getDeleted().filter { it.id !in serverIds }
        clear()
        insertAll(fromServer + keepDeleted)
    }
}
