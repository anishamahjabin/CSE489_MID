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

    // Per the API doc a bad key answers 403 {"error":"invalid_or_expired_key"}. Any other 403 (e.g.
    // the web server's HTML "403 Forbidden" page) is a different refusal, not a key problem.
    val isInvalidKey: Boolean get() = serverError == "invalid_or_expired_key"
    val isServerError: Boolean get() = httpCode >= 500
}
