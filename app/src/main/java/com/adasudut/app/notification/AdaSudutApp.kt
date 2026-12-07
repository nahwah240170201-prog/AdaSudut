package com.adasudut.app

import android.app.Application
import com.adasudut.app.util.NotificationHelper
import com.adasudut.app.util.ThemePrefs

class AdaSudutApp : Application() {

    override fun onCreate() {
        super.onCreate()
        ThemePrefs.apply(this)
        NotificationHelper.createChannel(this)
    }
}