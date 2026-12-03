package com.cse489.landmarks.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VisitDao {

    /** Activity screen: newest first. */
    @Query("SELECT * FROM visits ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<VisitEntity>>

    /** Finished visits whose result message has not been shown yet. */
    @Query("SELECT * FROM visits WHERE status IN ('DONE','FAILED') AND resultShown = 0")
    fun observeUnshownResults(): Flow<List<VisitEntity>>

    @Insert
    suspend fun insert(visit: VisitEntity): Long

    @Query("SELECT * FROM visits WHERE status = :status ORDER BY createdAt")
    suspend fun getByStatus(status: String): List<VisitEntity>

    @Query("SELECT COUNT(*) FROM visits WHERE status IN ('QUEUED','PENDING')")
    suspend fun countUnfinished(): Int

    @Query("UPDATE visits SET status = 'PENDING', jobId = :jobId WHERE localId = :localId")
    suspend fun markPending(localId: Long, jobId: Long)

    @Query("UPDATE visits SET status = 'DONE', distance = :distance WHERE localId = :localId")
    suspend fun markDone(localId: Long, distance: Double?)

    @Query("UPDATE visits SET status = 'FAILED', errorMessage = :message WHERE localId = :localId")
    suspend fun markFailed(localId: Long, message: String)

    @Query("UPDATE visits SET resultShown = 1 WHERE localId = :localId")
    suspend fun markResultShown(localId: Long)
}
