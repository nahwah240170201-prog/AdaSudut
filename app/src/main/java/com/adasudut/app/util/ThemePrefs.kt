package com.adasudut.app.util

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

/** Menyimpan dan menerapkan pilihan tema aplikasi (terang atau gelap). */
object ThemePrefs {

    private const val PREFS_NAME = "adasudut_prefs"
    private const val KEY_DARK_MODE = "dark_mode_enabled"

    fun isDarkEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_DARK_MODE, false)

    fun setDarkEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DARK_MODE, enabled)
            .apply()
        applyMode(enabled)
    }

    fun apply(context: Context) {
        applyMode(isDarkEnabled(context))
    }

    private fun applyMode(darkEnabled: Boolean) {
        AppCompatDelegate.setDefaultNightMode(
            if (darkEnabled) {
                AppCompatDelegate.MODE_NIGHT_YES
            } else {
                AppCompatDelegate.MODE_NIGHT_NO
            }
        )
    }
}
