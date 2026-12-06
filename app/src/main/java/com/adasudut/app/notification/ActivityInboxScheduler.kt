package com.adasudut.app.notification

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.adasudut.app.util.NotificationPrefs
import java.util.concurrent.TimeUnit

/** Menjadwalkan pemeriksaan pemberitahuan aktivitas debat setiap 15 menit (batas minimum WorkManager). */
object ActivityInboxScheduler {

    private const val WORK_INBOX = "activity_inbox_check"

    /** Aman dipanggil berulang: jadwal yang sudah ada dipertahankan. */
    fun ensureScheduled(context: Context) {
        // Pemberitahuan sebelum jadwal pertama dibuat tidak perlu dikirim ulang
        if (NotificationPrefs.lastInboxCheck(context) == 0L) {
            NotificationPrefs.setLastInboxCheck(context, System.currentTimeMillis())
        }
        val request = PeriodicWorkRequestBuilder<ActivityInboxWorker>(15, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_INBOX,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}