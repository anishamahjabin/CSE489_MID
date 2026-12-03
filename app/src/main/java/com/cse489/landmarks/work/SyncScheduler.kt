package com.cse489.landmarks.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/** Enqueues the single, unique visit-sync worker. */
class SyncScheduler(private val context: Context) {

    fun enqueueVisitSync() {
        val request = OneTimeWorkRequestBuilder<VisitSyncWorker>()
            // Only run with internet. WorkManager starts it automatically when we reconnect.
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            // Result.retry() -> wait 10s, 20s, 40s ... before the next attempt.
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .build()

        // One unique chain. APPEND_OR_REPLACE: if a worker is already running, the new one runs
        // after it (so a visit added during polling is never lost); a failed/cancelled chain is replaced.
        WorkManager.getInstance(context)
            .enqueueUniqueWork(UNIQUE_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    companion object {
        const val UNIQUE_NAME = "visit_sync"
    }
}
