package com.adasudut.app.util

import android.content.Context
import com.adasudut.app.R

object TimeFormat {

    private const val MINUTE = 60_000L
    private const val HOUR = 60 * MINUTE
    private const val DAY = 24 * HOUR

    /** Sisa waktu, misalnya "14 jam" atau "45 menit". */
    fun remaining(context: Context, millis: Long): String {
        val value = millis.coerceAtLeast(MINUTE)
        return when {
            value >= DAY -> context.getString(R.string.duration_days, value / DAY)
            value >= HOUR -> context.getString(R.string.duration_hours, value / HOUR)
            else -> context.getString(R.string.duration_minutes, value / MINUTE)
        }
    }

    /** Waktu yang sudah berlalu, misalnya "2 jam lalu". */
    fun ago(context: Context, timeMillis: Long): String {
        val diff = (System.currentTimeMillis() - timeMillis).coerceAtLeast(0L)
        return when {
            diff < MINUTE -> context.getString(R.string.ago_now)
            diff < HOUR -> context.getString(R.string.ago_minutes, diff / MINUTE)
            diff < DAY -> context.getString(R.string.ago_hours, diff / HOUR)
            else -> context.getString(R.string.ago_days, diff / DAY)
        }
    }
}