package com.cse489.landmarks.data.remote

import com.cse489.landmarks.BuildConfig

/**
 * All API settings live here.
 *
 * API_KEY comes from BuildConfig, which Gradle fills from local.properties
 * (line: landmark.apiKey=YOUR_KEY). local.properties is git-ignored, so the key is never
 * committed. It is never logged; ApiClient's interceptor attaches it to every request.
 */
object ApiConfig {
    val API_KEY: String = BuildConfig.API_KEY

    /** Folder that contains api.php. Relative image paths are resolved against this. */
    const val BASE_URL = "https://labs.anontech.info/cse489/exm3/"

    /** Host root, used for image paths that start with "/". */
    const val HOST_URL = "https://labs.anontech.info"

    /** True while the placeholder above has not been replaced. */
    val isKeyMissing: Boolean get() = API_KEY.isBlank() || API_KEY == "PASTE_YOUR_KEY_HERE"
}
