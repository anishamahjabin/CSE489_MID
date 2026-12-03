package com.cse489.landmarks.data.remote.dto

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName

/*
 * Network DTOs. Every field is nullable so a missing/renamed field never crashes parsing.
 * Gson ignores JSON fields that are not declared here.
 * Numbers sent as strings ("12.5") are also accepted by Gson for Double/Int fields.
 */

/** One item of get_landmarks. */
data class LandmarkDto(
    @SerializedName("id") val id: Int?,
    @SerializedName("title") val title: String?,
    @SerializedName("lat") val lat: Double?,
    @SerializedName("lon") val lon: Double?,
    @SerializedName("image") val image: String?,
    @SerializedName("score") val score: Double?,
    @SerializedName("visit_count") val visitCount: Int?,
    @SerializedName("avg_distance") val avgDistance: Double?,
    // Possible soft-delete markers. The server format is not documented, so we accept several
    // and read them as loose JsonElements (could be bool, int, string or null).
    @SerializedName("deleted") val deleted: JsonElement?,
    @SerializedName("is_deleted") val isDeleted: JsonElement?,
    @SerializedName("deleted_at") val deletedAt: JsonElement?,
    @SerializedName("status") val status: JsonElement?,
)

/** Body of visit_landmark (sent as JSON). */
data class VisitRequest(
    @SerializedName("landmark_id") val landmarkId: Int,
    @SerializedName("user_lat") val userLat: Double,
    @SerializedName("user_lon") val userLon: Double,
)

/** Response of visit_landmark: {"job_id": 42, "status": "pending"} */
data class VisitJobDto(
    @SerializedName("job_id") val jobId: Long?,
    @SerializedName("status") val status: String?,
    @SerializedName("error") val error: String?,
)

/** Response of get_job_status: {"job_id":42,"status":"done","distance":123.45} */
data class JobStatusDto(
    @SerializedName("job_id") val jobId: Long?,
    @SerializedName("status") val status: String?,
    @SerializedName("distance") val distance: Double?,
    @SerializedName("error") val error: String?,
)
