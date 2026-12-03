package com.cse489.landmarks.util

import android.graphics.Color
import androidx.core.graphics.ColorUtils

/**
 * Marker colour from score: red (lowest) -> yellow (middle) -> green (highest).
 * The score is normalised between the min and max score present in the current data,
 * so the colours adapt to whatever range the server uses for this student.
 */
object ScoreColors {
    private const val RED = 0xFFD32F2F.toInt()
    private const val YELLOW = 0xFFFBC02D.toInt()
    private const val GREEN = 0xFF388E3C.toInt()
    const val UNKNOWN = Color.GRAY

    fun colorFor(score: Double?, min: Double?, max: Double?): Int {
        if (score == null || min == null || max == null) return UNKNOWN
        // All scores equal -> nothing to compare, use the middle colour.
        val t = if (max - min < 1e-9) 0.5 else ((score - min) / (max - min)).coerceIn(0.0, 1.0)
        return if (t < 0.5) {
            ColorUtils.blendARGB(RED, YELLOW, (t / 0.5).toFloat())
        } else {
            ColorUtils.blendARGB(YELLOW, GREEN, ((t - 0.5) / 0.5).toFloat())
        }
    }
}
