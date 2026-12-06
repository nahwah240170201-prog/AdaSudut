package com.adasudut.app.util

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.adasudut.app.R
import com.adasudut.app.ui.main.MainActivity

object NotificationHelper {

    private const val CHANNEL_ID = "topik_harian"
    private const val NOTIFICATION_ID = 1001
    private const val ACTIVITY_CHANNEL_ID = "aktivitas_debat"
    private const val ACTIVITY_NOTIFICATION_ID = 1002

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_channel_description)
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)

        val activityChannel = NotificationChannel(
            ACTIVITY_CHANNEL_ID,
            context.getString(R.string.notif_activity_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_activity_channel_description)
        }
        manager.createNotificationChannel(activityChannel)
    }

    /** Android 13 ke atas mewajibkan izin POST_NOTIFICATIONS yang diminta saat runtime. */
    fun needsRuntimePermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED

    private fun canPost(context: Context): Boolean =
        !needsRuntimePermission(context) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Menampilkan notifikasi. Jika izin belum ada, tidak melakukan apa-apa (tanpa crash). */
    @SuppressLint("MissingPermission")
    fun show(context: Context, text: String) {
        if (!canPost(context)) return
        createChannel(context)

        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notif_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    /**
     * Notifikasi aktivitas debat (argumen disanggah, sanggahan dibalas). Mengetuknya membuka
     * langsung layar detail argumen terkait.
     */
    @SuppressLint("MissingPermission")
    fun showActivity(context: Context, text: String, topicId: String, argId: String) {
        if (!canPost(context)) return
        createChannel(context)

        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra(MainActivity.EXTRA_TOPIC_ID, topicId)
            .putExtra(MainActivity.EXTRA_ARG_ID, argId)
        val pendingIntent = PendingIntent.getActivity(
            context,
            ACTIVITY_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, ACTIVITY_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notif_activity_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        NotificationManagerCompat.from(context).notify(ACTIVITY_NOTIFICATION_ID, notification)
    }
}