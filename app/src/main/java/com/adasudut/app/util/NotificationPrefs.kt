package com.adasudut.app.util

import android.content.Context

/** Menyimpan pilihan pengguna: apakah notifikasi harian dinyalakan. */
object NotificationPrefs {

    private const val PREFS_NAME = "adasudut_prefs"
    private const val KEY_DAILY = "daily_notification_enabled"
    private const val KEY_INBOX_CHECK = "inbox_last_check"

    fun isDailyEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DAILY, false)

    fun setDailyEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_DAILY, enabled).apply()
    }

    /** Waktu terakhir pemberitahuan aktivitas debat diperiksa (0 = belum pernah). */
    fun lastInboxCheck(context: Context): Long = prefs(context).getLong(KEY_INBOX_CHECK, 0L)

    fun setLastInboxCheck(context: Context, millis: Long) {
        prefs(context).edit().putLong(KEY_INBOX_CHECK, millis).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}