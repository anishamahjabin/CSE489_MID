package com.cse489.landmarks.data.remote

/**
 * All API settings live here.
 *
 * API_KEY: paste your personal key here before building. It is the ONLY place the key exists.
 * It is never logged; it is attached to every request by the interceptor in ApiClient.
 */
object ApiConfig {
    const val API_KEY = "PASTE_YOUR_KEY_HERE"

    /** Folder that contains api.php. Relative image paths are resolved against this. */
    const val BASE_URL = "https://labs.anontech.info/cse489/exm3/"

    /** Host root, used for image paths that start with "/". */
    const val HOST_URL = "https://labs.anontech.info"

    /** True while the placeholder above has not been replaced. */
    val isKeyMissing: Boolean get() = API_KEY.isBlank() || API_KEY == "PASTE_YOUR_KEY_HERE"
}
