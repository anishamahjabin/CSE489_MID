package com.cse489.landmarks.data.remote

import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query

/**
 * Retrofit definition of the faculty API. Every call goes to api.php with an "action" query.
 * The "key" query parameter is added automatically by an OkHttp interceptor (see ApiClient).
 *
 * We return the raw ResponseBody and parse it ourselves in ApiClient. That way we can read the
 * "error" field from error responses and accept small format differences without crashing.
 */
interface ApiService {

    @GET("api.php")
    suspend fun getLandmarks(
        @Query("action") action: String = "get_landmarks",
    ): Response<ResponseBody>

    /** Body is JSON: {"landmark_id":1,"user_lat":23.7,"user_lon":90.4} */
    @POST("api.php")
    suspend fun visitLandmark(
        @Body jsonBody: RequestBody,
        @Query("action") action: String = "visit_landmark",
    ): Response<ResponseBody>

    @GET("api.php")
    suspend fun getJobStatus(
        @Query("job_id") jobId: Long,
        @Query("action") action: String = "get_job_status",
    ): Response<ResponseBody>

    /**
     * Must be multipart/form-data, otherwise $_FILES is empty on the server.
     * All parts are prebuilt MultipartBody.Part values (plain form-data fields, like Postman's
     * Body -> form-data). @Part("name") RequestBody would add a "Content-Transfer-Encoding: binary"
     * header to each field, which the server's web firewall rejects with an nginx 403.
     */
    @Multipart
    @POST("api.php")
    suspend fun createLandmark(
        @Part title: MultipartBody.Part,
        @Part lat: MultipartBody.Part,
        @Part lon: MultipartBody.Part,
        @Part image: MultipartBody.Part,
        @Query("action") action: String = "create_landmark",
    ): Response<ResponseBody>

    /** Soft delete / restore as form fields. The id field name is not documented, so both are sent. */
    @FormUrlEncoded
    @POST("api.php")
    suspend fun postIdForm(
        @Query("action") action: String,
        @Field("id") id: Int,
        @Field("landmark_id") landmarkId: Int = id,
    ): Response<ResponseBody>

    /** Same as above but as a JSON body (fallback if the server reads php://input). */
    @POST("api.php")
    suspend fun postIdJson(
        @Query("action") action: String,
        @Body jsonBody: RequestBody,
    ): Response<ResponseBody>
}
