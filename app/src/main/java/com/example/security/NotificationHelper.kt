package com.example.security

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.service.AntiTheftForegroundService

class NotificationHelper(private val context: Context) {

    private val manager = context.getSystemService(NotificationManager::class.java)

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val captureChannel = NotificationChannel(
                CHANNEL_CAPTURE,
                context.getString(R.string.notif_channel_capture_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notif_channel_capture_desc)
                setShowBadge(false)
            }
            val alertChannel = NotificationChannel(
                CHANNEL_ALERTS,
                context.getString(R.string.notif_channel_alert_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_alert_desc)
            }
            manager?.createNotificationChannel(captureChannel)
            manager?.createNotificationChannel(alertChannel)
        }
    }

    private fun mainActivityIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun buildCaptureNotification(text: String): Notification {
        ensureChannels()
        return NotificationCompat.Builder(context, CHANNEL_CAPTURE)
            .setSmallIcon(R.drawable.ic_stat_sentinelle)
            .setContentTitle(context.getString(R.string.notif_capture_title))
            .setContentText(text)
            .setContentIntent(mainActivityIntent())
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    fun showCancelableDelayNotification(delaySeconds: Int) {
        if (!PermissionHelper.hasNotifications(context)) return
        ensureChannels()
        val cancelIntent = Intent(context, AntiTheftForegroundService::class.java).apply {
            action = AntiTheftForegroundService.ACTION_CANCEL_PENDING
        }
        val cancelPending = PendingIntent.getService(
            context,
            101,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_sentinelle)
            .setContentTitle(context.getString(R.string.notif_delay_title))
            .setContentText("Envoi prévu dans ${delaySeconds}s. Déverrouillez pour annuler.")
            .setContentIntent(mainActivityIntent())
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(0, context.getString(R.string.action_cancel_alert), cancelPending)
            .build()
        manager?.notify(NOTIF_ID_DELAY, notification)
    }

    fun dismissDelayNotification() {
        manager?.cancel(NOTIF_ID_DELAY)
    }

    fun showAlertNotification(id: Int, title: String, body: String) {
        if (!PermissionHelper.hasNotifications(context)) return
        ensureChannels()
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_sentinelle)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(mainActivityIntent())
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        manager?.notify(id, notification)
    }

    companion object {
        const val CHANNEL_CAPTURE = "sentinelle_capture"
        const val CHANNEL_ALERTS = "sentinelle_alerts"
        const val NOTIF_ID_CAPTURE = 4001
        const val NOTIF_ID_DELAY = 4002
        const val NOTIF_ID_BOOT = 4003
        const val NOTIF_ID_SIM = 4004
        const val NOTIF_ID_STATUS = 4005
    }
}
