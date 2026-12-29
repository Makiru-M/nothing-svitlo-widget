package com.svitlo.widget

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.svitlo.core.AlertChannel
import com.svitlo.core.ScheduledAlert

object NotificationHelper {
    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val outageChannel = NotificationChannel(
            AlertChannel.OUTAGE_ALERTS.id,
            AlertChannel.OUTAGE_ALERTS.displayName,
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Alerts 15 minutes before outages, possible outages, and power restoration."
        }

        val updatesChannel = NotificationChannel(
            AlertChannel.SCHEDULE_UPDATES.id,
            AlertChannel.SCHEDULE_UPDATES.displayName,
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Alerts when today or tomorrow outage schedule changes."
        }

        manager.createNotificationChannel(outageChannel)
        manager.createNotificationChannel(updatesChannel)
    }

    fun showNotification(context: Context, alert: ScheduledAlert) {
        ensureChannels(context)
        val notification = NotificationCompat.Builder(context, alert.channel.id)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(alert.title)
            .setContentText(alert.body)
            .setPriority(
                if (alert.channel == AlertChannel.OUTAGE_ALERTS) {
                    NotificationCompat.PRIORITY_HIGH
                } else {
                    NotificationCompat.PRIORITY_DEFAULT
                },
            )
            .setAutoCancel(true)
            .build()

        val id = (alert.kind.ordinal + 1) * 1000 + (alert.triggerAtEpochMillis % 997).toInt()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS not granted yet on Android 13+.
        }
    }
}
