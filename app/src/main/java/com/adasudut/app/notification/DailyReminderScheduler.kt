package com.adasudut.app.notification

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Mengatur jadwal notifikasi harian dengan WorkManager. */
object DailyReminderScheduler {

    private const val WORK_DAILY = "daily_topic_reminder"
    private const val WORK_TEST = "daily_topic_test"
    private const val REMINDER_HOUR = 7

    /** Menjadwalkan notifikasi setiap hari pukul 07.00. */
    fun enable(context: Context) {
        val request = PeriodicWorkRequestBuilder<DailyTopicWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(millisUntilNextReminder(), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_DAILY,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun disable(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_DAILY)
    }

    /** Mengirim notifikasi sekarang juga, untuk pengujian dan demo. */
    fun sendNow(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_TEST,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<DailyTopicWorker>().build()
        )
    }

    private fun millisUntilNextReminder(): Long {
        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, REMINDER_HOUR)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) add(Calendar.DAY_OF_YEAR, 1)
        }
        return next.timeInMillis - now.timeInMillis
    }
}