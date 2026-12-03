package com.cse489.landmarks.util

import com.cse489.landmarks.data.remote.ApiConfig
import com.cse489.landmarks.data.remote.ApiException
import com.google.gson.JsonParseException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Converts any exception into a short message a user can understand. */
fun Throwable.toUserMessage(): String = when (this) {
    is ApiException -> when {
        isInvalidKey -> if (ApiConfig.isKeyMissing) {
            "No API key set. Add landmark.apiKey=YOUR_KEY to local.properties and rebuild."
        } else {
            "Your API key is invalid or expired (HTTP 403)."
        }
        httpCode == 404 -> "Not found on server (404): ${serverError ?: "unknown item"}"
        isServerError -> "Server error (HTTP $httpCode). Please try again later."
        else -> "Request failed: ${serverError ?: "HTTP $httpCode"}"
    }
    is SocketTimeoutException -> "The server took too long to respond (timeout)."
    is UnknownHostException, is ConnectException ->
        "Cannot reach the server. Check your internet connection."
    is IOException -> "Network error: ${message ?: "unknown"}"
    is JsonParseException -> "The server sent an unexpected response."
    else -> message ?: "Something went wrong."
}

/** True for errors caused by missing connectivity / unreachable server (safe to retry later). */
fun Throwable.isNetworkProblem(): Boolean = this is IOException
