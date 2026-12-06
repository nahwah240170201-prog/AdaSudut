package com.adasudut.app.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.adasudut.app.R
import com.adasudut.app.data.repository.AuthRepository
import com.adasudut.app.data.repository.DailyTopicRepository
import com.adasudut.app.util.NotificationHelper
import com.adasudut.app.util.Resource

/** Mengambil Topik Hari Ini dari Firestore lalu menampilkannya sebagai notifikasi. */
class DailyTopicWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // Tanpa sesi login, data topik tidak bisa dibaca, jadi tidak ada notifikasi
        if (!AuthRepository().isLoggedIn) return Result.success()

        return when (val result = DailyTopicRepository().getTodayTopicTitle()) {
            is Resource.Success -> {
                showNotification(result.data)
                Result.success()
            }
            is Resource.Error -> {
                if (runAttemptCount < MAX_ATTEMPTS) {
                    Result.retry()
                } else {
                    // Tetap ingatkan pengguna walau topik gagal dimuat
                    showNotification(null)
                    Result.success()
                }
            }
            Resource.Loading -> Result.success()
        }
    }

    private fun showNotification(title: String?) {
        val text = if (title.isNullOrBlank()) {
            applicationContext.getString(R.string.notif_text_generic)
        } else {
            applicationContext.getString(R.string.notif_text_topic, title)
        }
        NotificationHelper.show(applicationContext, text)
    }

    private companion object {
        const val MAX_ATTEMPTS = 2
    }
}