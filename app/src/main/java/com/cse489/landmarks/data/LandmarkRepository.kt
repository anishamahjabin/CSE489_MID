package com.cse489.landmarks.data

import com.cse489.landmarks.data.local.LandmarkDao
import com.cse489.landmarks.data.local.LandmarkEntity
import com.cse489.landmarks.data.local.VisitDao
import com.cse489.landmarks.data.local.VisitEntity
import com.cse489.landmarks.data.remote.ApiClient
import com.cse489.landmarks.data.remote.ApiConfig
import com.cse489.landmarks.data.remote.dto.LandmarkDto
import com.cse489.landmarks.work.SyncScheduler
import com.google.gson.JsonElement
import kotlinx.coroutines.flow.Flow

/**
 * Single entry point for data. Pattern:
 *   network -> Room -> Flow -> ViewModel -> UI
 * The UI never shows network results directly; it observes Room, so cached data
 * is shown offline and every screen updates when the worker writes a result.
 */
class LandmarkRepository(
    private val api: ApiClient,
    private val landmarkDao: LandmarkDao,
    private val visitDao: VisitDao,
    private val scheduler: SyncScheduler,
) {
    // ----------------------------------------------------------------- observe (from Room)

    val activeLandmarks: Flow<List<LandmarkEntity>> = landmarkDao.observeActive()
    val deletedLandmarks: Flow<List<LandmarkEntity>> = landmarkDao.observeDeleted()
    val visits: Flow<List<VisitEntity>> = visitDao.observeAll()
    val unshownResults: Flow<List<VisitEntity>> = visitDao.observeUnshownResults()

    // ----------------------------------------------------------------- landmarks

    /** Downloads landmarks and replaces the cache in one transaction. Throws on failure. */
    suspend fun refreshLandmarks() {
        val entities = api.getLandmarks().mapNotNull { it.toEntity() }
        landmarkDao.replaceAll(entities)
    }

    /** Uploads a new landmark (needs internet), then refreshes the cache. */
    suspend fun createLandmark(title: String, lat: Double, lon: Double, jpeg: ByteArray) {
        api.createLandmark(title, lat, lon, jpeg)
        refreshQuietly()
    }

    /** Soft delete on the server, then hide it locally. */
    suspend fun deleteLandmark(id: Int) {
        api.deleteLandmark(id)
        landmarkDao.setDeleted(id, true)
        refreshQuietly()
    }

    /** Restore on the server, then show it again locally. */
    suspend fun restoreLandmark(id: Int) {
        api.restoreLandmark(id)
        landmarkDao.setDeleted(id, false)
        refreshQuietly()
    }

    private suspend fun refreshQuietly() {
        runCatching { refreshLandmarks() }
    }

    // ----------------------------------------------------------------- visits

    /**
     * Saves the visit as QUEUED and hands it to WorkManager. Works online and offline:
     * the worker only runs when the network is connected.
     */
    suspend fun queueVisit(landmark: LandmarkEntity, lat: Double, lon: Double) {
        visitDao.insert(
            VisitEntity(
                landmarkId = landmark.id,
                landmarkTitle = landmark.title,
                userLat = lat,
                userLon = lon,
                createdAt = System.currentTimeMillis(),
            )
        )
        scheduler.enqueueVisitSync()
    }

    /** Called on app start: restart the worker if something is still waiting. */
    suspend fun resumePendingWork() {
        if (visitDao.countUnfinished() > 0) scheduler.enqueueVisitSync()
    }

    suspend fun markResultShown(localId: Long) = visitDao.markResultShown(localId)

    // ----------------------------------------------------------------- mapping

    private fun LandmarkDto.toEntity(): LandmarkEntity? {
        val safeId = id ?: return null
        // If the server marks it deleted, hide it (LandmarkDao.replaceAll also keeps local deletes).
        val serverSaysDeleted = isServerDeleted()
        return LandmarkEntity(
            id = safeId,
            title = title?.takeIf { it.isNotBlank() } ?: "Untitled #$safeId",
            lat = lat,
            lon = lon,
            imageUrl = resolveImageUrl(image),
            score = score,
            visitCount = visitCount,
            avgDistance = avgDistance,
            isDeleted = serverSaysDeleted,
        )
    }

    /** Accepts any of: deleted / is_deleted = true|1|"1", deleted_at = <date>, status = "deleted". */
    private fun LandmarkDto.isServerDeleted(): Boolean {
        fun JsonElement?.truthy(): Boolean {
            if (this == null || isJsonNull || !isJsonPrimitive) return false
            val s = asString.trim().lowercase()
            return s == "1" || s == "true" || s == "yes"
        }
        val deletedAtSet = deletedAt?.takeIf { it.isJsonPrimitive }?.asString
            ?.let { it.isNotBlank() && it != "0" && !it.startsWith("0000") } == true
        val statusDeleted = status?.takeIf { it.isJsonPrimitive }?.asString
            ?.equals("deleted", ignoreCase = true) == true
        return deleted.truthy() || isDeleted.truthy() || deletedAtSet || statusDeleted
    }

    companion object {
        /** Turns "images/a.jpg", "/cse489/.../a.jpg" or a full URL into a full URL. */
        fun resolveImageUrl(raw: String?): String? {
            val path = raw?.trim().orEmpty()
            return when {
                path.isEmpty() -> null
                path.startsWith("http://") || path.startsWith("https://") -> path
                path.startsWith("/") -> ApiConfig.HOST_URL + path
                else -> ApiConfig.BASE_URL + path
            }
        }
    }
}
