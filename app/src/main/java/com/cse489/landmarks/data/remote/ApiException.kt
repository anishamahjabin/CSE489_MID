package com.cse489.landmarks.data.remote

/**
 * Thrown when the server answers with an error (non-2xx status or an "error" field in the JSON).
 * [httpCode] is the HTTP status (or 200 when the error came inside a 2xx body).
 * [serverError] is the server's "error" value when present, e.g. "invalid_or_expired_key".
 */
class ApiException(
    val httpCode: Int,
    val serverError: String?,
) : Exception("HTTP $httpCode ${serverError ?: ""}".trim()) {

    val isInvalidKey: Boolean get() = httpCode == 403 || serverError == "invalid_or_expired_key"
    val isServerError: Boolean get() = httpCode >= 500
}
