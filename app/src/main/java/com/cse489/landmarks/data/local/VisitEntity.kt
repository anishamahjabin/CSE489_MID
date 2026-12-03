package com.cse489.landmarks.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One visit attempt. Lifecycle:
 *   QUEUED  -> saved locally, not sent yet (e.g. offline)
 *   PENDING -> sent, server gave us [jobId]; waiting for get_job_status = done
 *   DONE    -> server returned [distance]
 *   FAILED  -> permanent error (403, 404, deleted landmark...), see [errorMessage]
 * [resultShown] makes sure the "done"/"failed" message is shown to the user only once.
 */
@Entity(tableName = "visits")
data class VisitEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0,
    val landmarkId: Int,
    val landmarkTitle: String,   // copied so history still works if the landmark disappears
    val userLat: Double,
    val userLon: Double,
    val createdAt: Long,         // epoch millis when the user tapped Visit
    val status: String = STATUS_QUEUED,
    val jobId: Long? = null,
    val distance: Double? = null,
    val errorMessage: String? = null,
    val resultShown: Boolean = false,
) {
    companion object {
        const val STATUS_QUEUED = "QUEUED"
        const val STATUS_PENDING = "PENDING"
        const val STATUS_DONE = "DONE"
        const val STATUS_FAILED = "FAILED"
    }
}
