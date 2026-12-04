package com.cse489.landmarks.data.remote

import com.cse489.landmarks.data.remote.dto.JobStatusDto
import com.cse489.landmarks.data.remote.dto.LandmarkDto
import com.cse489.landmarks.data.remote.dto.VisitJobDto
import com.cse489.landmarks.data.remote.dto.VisitRequest
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

/**
 * Thin wrapper around [ApiService].
 *  - adds the API key to every request
 *  - turns HTTP errors / {"error": ...} bodies into [ApiException]
 *  - parses JSON leniently into our nullable DTOs
 * Network problems (no internet, timeout) are thrown as IOException by OkHttp.
 */
class ApiClient {

    private val gson = Gson()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    /** Appends ?key=... to every request. The key is never logged. */
    private val keyInterceptor = Interceptor { chain ->
        val original = chain.request()
        val url = original.url.newBuilder()
            .addQueryParameter("key", ApiConfig.API_KEY)
            .build()
        chain.proceed(original.newBuilder().url(url).build())
    }

    private val okHttp = OkHttpClient.Builder()
        .addInterceptor(keyInterceptor)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS) // image uploads can be slow
        .build()

    private val service: ApiService = Retrofit.Builder()
        .baseUrl(ApiConfig.BASE_URL)
        .client(okHttp)
        .build()
        .create(ApiService::class.java)

    // ---------------------------------------------------------------- endpoints

    /** GET get_landmarks. Accepts a plain array or an object that wraps the array. */
    suspend fun getLandmarks(): List<LandmarkDto> {
        val json = readJson(service.getLandmarks())
        val array: JsonArray = when {
            json == null -> JsonArray()
            json.isJsonArray -> json.asJsonArray
            json.isJsonObject -> {
                val obj = json.asJsonObject
                // e.g. {"landmarks":[...]} or {"data":[...]} -> take the first array we find
                obj.entrySet().firstOrNull { it.value.isJsonArray }?.value?.asJsonArray ?: JsonArray()
            }
            else -> JsonArray()
        }
        // Parse item by item so one bad item does not break the whole list.
        return array.mapNotNull { item ->
            runCatching { gson.fromJson(item, LandmarkDto::class.java) }.getOrNull()
        }.filter { it.id != null }
    }

    /** POST visit_landmark. Returns the server job (normally status "pending"). */
    suspend fun visitLandmark(landmarkId: Int, lat: Double, lon: Double): VisitJobDto {
        val body = gson.toJson(VisitRequest(landmarkId, lat, lon)).toRequestBody(jsonType)
        val json = readJson(service.visitLandmark(body))
        return gson.fromJson(json, VisitJobDto::class.java)
            ?: throw ApiException(200, "empty_response")
    }

    /** GET get_job_status. Unknown job -> ApiException(404, "job_not_found"). */
    suspend fun getJobStatus(jobId: Long): JobStatusDto {
        val json = readJson(service.getJobStatus(jobId))
        return gson.fromJson(json, JobStatusDto::class.java)
            ?: throw ApiException(200, "empty_response")
    }

    /** POST create_landmark as multipart/form-data with a JPEG file. */
    suspend fun createLandmark(title: String, lat: Double, lon: Double, jpeg: ByteArray): JsonElement? {
        val imagePart = MultipartBody.Part.createFormData(
            "image", "landmark.jpg", jpeg.toRequestBody("image/jpeg".toMediaType())
        )
        return readJson(
            service.createLandmark(
                title = MultipartBody.Part.createFormData("title", title),
                lat = MultipartBody.Part.createFormData("lat", lat.toString()),
                lon = MultipartBody.Part.createFormData("lon", lon.toString()),
                image = imagePart,
            )
        )
    }

    suspend fun deleteLandmark(id: Int) = postId("delete_landmark", id)

    suspend fun restoreLandmark(id: Int) = postId("restore_landmark", id)

    /**
     * Sends {id} for delete/restore. The body format is undocumented, so we first try form fields
     * ($_POST) and, if the server answers 400/422 (bad request), retry once as a JSON body.
     */
    private suspend fun postId(action: String, id: Int): JsonElement? {
        return try {
            readJson(service.postIdForm(action, id))
        } catch (e: ApiException) {
            if (e.httpCode == 400 || e.httpCode == 422) {
                val body = gson.toJson(mapOf("id" to id, "landmark_id" to id)).toRequestBody(jsonType)
                readJson(service.postIdJson(action, body))
            } else {
                throw e
            }
        }
    }

    // ---------------------------------------------------------------- helpers

    /**
     * Reads the body as JSON. Throws [ApiException] for non-2xx codes or for a JSON object that
     * contains an "error" field. Returns null for an empty / non-JSON 2xx body.
     */
    private fun readJson(response: Response<ResponseBody>): JsonElement? {
        val raw = if (response.isSuccessful) {
            response.body()?.string()
        } else {
            response.errorBody()?.string()
        }
        val json = raw?.let { runCatching { JsonParser.parseString(it) }.getOrNull() }
        val errorText = json?.takeIf { it.isJsonObject }?.asJsonObject?.get("error")
            ?.takeIf { !it.isJsonNull }
            ?.let { if (it.isJsonPrimitive) it.asString else it.toString() }

        // Some PHP APIs answer {"success": false, "message": "..."} with HTTP 200.
        val successFalse = json?.takeIf { it.isJsonObject }?.asJsonObject?.get("success")
            ?.let { it.isJsonPrimitive && (it.asString == "false" || it.asString == "0") } == true
        val message = json?.takeIf { it.isJsonObject }?.asJsonObject?.get("message")
            ?.takeIf { it.isJsonPrimitive }?.asString

        if (!response.isSuccessful) throw ApiException(response.code(), errorText ?: message)
        if (errorText != null) throw ApiException(response.code(), errorText)
        if (successFalse) throw ApiException(response.code(), message ?: "request_failed")
        return json
    }
}
