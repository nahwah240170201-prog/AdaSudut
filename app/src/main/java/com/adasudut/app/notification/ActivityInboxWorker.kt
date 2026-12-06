package com.adasudut.app.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.adasudut.app.R
import com.adasudut.app.data.model.InboxItem
import com.adasudut.app.data.repository.AuthRepository
import com.adasudut.app.data.repository.InboxRepository
import com.adasudut.app.util.NotificationHelper
import com.adasudut.app.util.NotificationPrefs
import com.adasudut.app.util.displayHandle

/**
 * Memeriksa berkala apakah ada argumenmu yang disanggah atau sanggahanmu yang dibalas,
 * lalu menampilkannya sebagai notifikasi. Tanpa server push, ini dilakukan dengan polling
 * WorkManager (paling cepat setiap 15 menit).
 */
class ActivityInboxWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (!AuthRepository().isLoggedIn) return Result.success()

        val since = NotificationPrefs.lastInboxCheck(applicationContext)
        val items = try {
            InboxRepository().getSince(since)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            return if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.success()
        }
        if (items.isEmpty()) return Result.success()

        showNotification(items)
        NotificationPrefs.setLastInboxCheck(applicationContext, items.maxOf { it.dibuat })
        return Result.success()
    }

    private fun showNotification(items: List<InboxItem>) {
        val last = items.last()
        val text = if (items.size == 1) {
            val who = displayHandle(last.dari).ifBlank {
                applicationContext.getString(R.string.topic_creator_unknown)
            }
            val res = if (last.tipe == InboxItem.TYPE_REPLY) {
                R.string.notif_activity_reply
            } else {
                R.string.notif_activity_rebuttal
            }
            applicationContext.getString(res, who, last.klaim)
        } else {
            applicationContext.getString(R.string.notif_activity_many, items.size)
        }
        NotificationHelper.showActivity(applicationContext, text, last.topicId, last.argId)
    }

    private companion object {
        const val MAX_ATTEMPTS = 2
    }
}