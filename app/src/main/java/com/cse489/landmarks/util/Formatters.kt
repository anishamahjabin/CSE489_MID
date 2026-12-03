package com.cse489.landmarks.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Small text helpers so every screen formats values the same way. */
object Formatters {

    /** Score is computed by the server; we only display it. */
    fun score(score: Double?): String =
        if (score == null) "Score: —" else "Score: " + String.format(Locale.US, "%.2f", score)

    /** Distance from get_job_status / avg_distance. Assumed to be metres (see README). */
    fun distance(meters: Double?): String =
        if (meters == null) "—" else String.format(Locale.US, "%.2f m", meters)

    fun dateTime(millis: Long): String =
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(millis))

    fun coords(lat: Double?, lon: Double?): String =
        if (lat == null || lon == null) "No location"
        else String.format(Locale.US, "%.5f, %.5f", lat, lon)
}
