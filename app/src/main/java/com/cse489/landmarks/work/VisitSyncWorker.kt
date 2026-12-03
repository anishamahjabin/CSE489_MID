package com.cse489.landmarks.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.cse489.landmarks.ServiceLocator
import com.cse489.landmarks.data.local.VisitEntity
import com.cse489.landmarks.data.remote.ApiException
import com.cse489.landmarks.util.toUserMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.io.IOException

/**
 * The single background worker (requirement 10). It runs only when the network is connected,
 * survives app restarts (WorkManager persists it), and does two jobs:
 *
 *  1. Flush the offline queue: POST visit_landmark for every QUEUED visit, store the job_id,
 *     mark it PENDING.
 *  2. Poll get_job_status for every PENDING visit every ~2.5 s for up to ~60 s.
 *     done -> save distance, mark DONE, refresh landmarks (score may change).
 *
 * Error policy:
 *  - no internet / timeout / HTTP 5xx  -> Result.retry() (exponential backoff)
 *  - HTTP 403, 404, other 4xx, deleted landmark -> mark the visit FAILED (no retry)
 *  - still pending after ~60 s -> Result.retry() and keep polling on the next run
 */
class VisitSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val api get() = ServiceLocator.api
    private val visitDao get() = ServiceLocator.database.visitDao()
    private val landmarkDao get() = ServiceLocator.database.landmarkDao()

    /** Set when a temporary problem happened, so we should try again later. */
    private var needsRetry = false
    private var anyDone = false

    override suspend fun doWork(): Result {
        ServiceLocator.init(applicationContext) // safe to call twice

        val deadline = System.currentTimeMillis() + POLL_WINDOW_MS
        while (true) {
            flushQueuedVisits()
            if (needsRetry) break

            pollPendingJobs()
            if (needsRetry) break

            val stillPending = visitDao.getByStatus(VisitEntity.STATUS_PENDING).isNotEmpty()
            if (!stillPending || System.currentTimeMillis() >= deadline) break
            delay(POLL_INTERVAL_MS) // suspends the worker coroutine, not the UI thread
        }

        // Visits change the server-side score, so refresh the cached landmarks.
        if (anyDone) runCatching { ServiceLocator.repository.refreshLandmarks() }

        val unfinished = visitDao.countUnfinished() > 0
        return if (needsRetry || unfinished) Result.retry() else Result.success()
    }

    /** Step 1: send every QUEUED visit. */
    private suspend fun flushQueuedVisits() {
        for (visit in visitDao.getByStatus(VisitEntity.STATUS_QUEUED)) {
            val landmark = landmarkDao.getById(visit.landmarkId)
            if (landmark?.isDeleted == true) {
                visitDao.markFailed(visit.localId, "Landmark was deleted before the visit was sent.")
                continue
            }
            try {
                val job = api.visitLandmark(visit.landmarkId, visit.userLat, visit.userLon)
                val jobId = job.jobId
                if (jobId == null) {
                    visitDao.markFailed(visit.localId, "Server did not return a job id.")
                } else {
                    visitDao.markPending(visit.localId, jobId)
                }
            } catch (e: Exception) {
                if (handleError(visit, e)) return // stop: no network / server down
            }
        }
    }

    /** Step 2: ask the server once about every PENDING job. */
    private suspend fun pollPendingJobs() {
        for (visit in visitDao.getByStatus(VisitEntity.STATUS_PENDING)) {
            val jobId = visit.jobId
            if (jobId == null) {
                visitDao.markFailed(visit.localId, "Missing job id.")
                continue
            }
            try {
                val status = api.getJobStatus(jobId)
                when (status.status?.lowercase()) {
                    "done" -> {
                        visitDao.markDone(visit.localId, status.distance)
                        anyDone = true
                    }
                    "failed", "error" ->
                        visitDao.markFailed(visit.localId, status.error ?: "The server could not process this visit.")
                    else -> Unit // "pending" (or unknown): ask again on the next round
                }
            } catch (e: Exception) {
                if (handleError(visit, e)) return
            }
        }
    }

    /**
     * Decides between "retry later" and "permanent failure".
     * Returns true if the caller should stop the current loop (temporary problem).
     */
    private suspend fun handleError(visit: VisitEntity, e: Exception): Boolean {
        if (e is CancellationException) throw e // WorkManager stopped us; state is already saved
        val temporary = when (e) {
            is IOException -> true                                  // offline, timeout, DNS
            is ApiException -> e.isServerError || e.httpCode == 429 || e.httpCode == 408
            else -> false
        }
        if (temporary) {
            needsRetry = true
            return true
        }
        val message = if (e is ApiException && e.httpCode == 404) {
            if (visit.status == VisitEntity.STATUS_PENDING) "Job not found on the server (404)."
            else "Landmark not found on the server (404). It may have been deleted."
        } else {
            e.toUserMessage()
        }
        visitDao.markFailed(visit.localId, message)
        return false
    }

    companion object {
        private const val POLL_INTERVAL_MS = 2_500L
        private const val POLL_WINDOW_MS = 60_000L
    }
}
