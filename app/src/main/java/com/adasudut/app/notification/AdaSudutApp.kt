package com.adasudut.app

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.adasudut.app.util.NotificationHelper

class AdaSudutApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // Mockup hanya punya tampilan terang
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        NotificationHelper.createChannel(this)
    }
}