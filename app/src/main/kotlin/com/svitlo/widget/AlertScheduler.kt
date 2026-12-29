package com.svitlo.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.svitlo.core.NotificationPlanner
import com.svitlo.core.RegionSchedule

object AlertScheduler {
    private const val MAX_ALARMS = 16

    fun scheduleUpcoming(context: Context, schedule: RegionSchedule, queueKey: String) {
        cancelAll(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val alerts = NotificationPlanner.planUpcomingAlerts(
            schedule = schedule,
            queueKey = queueKey,
            nowEpochMillis = System.currentTimeMillis(),
            leadTimeMinutes = 15,
        ).take(MAX_ALARMS)

        alerts.forEachIndexed { index, alert ->
            val intent = Intent(context, AlertAlarmReceiver::class.java).apply {
                putExtra(AlertAlarmReceiver.EXTRA_TITLE, alert.title)
                putExtra(AlertAlarmReceiver.EXTRA_BODY, alert.body)
                putExtra(AlertAlarmReceiver.EXTRA_CHANNEL_ID, alert.channel.id)
                putExtra(AlertAlarmReceiver.EXTRA_KIND, alert.kind.name)
                putExtra(AlertAlarmReceiver.EXTRA_TRIGGER_AT, alert.triggerAtEpochMillis)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                index,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alert.triggerAtEpochMillis, pi)
        }
    }

    fun cancelAll(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (index in 0 until MAX_ALARMS) {
            val intent = Intent(context, AlertAlarmReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context,
                index,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (pi != null) {
                alarmManager.cancel(pi)
                pi.cancel()
            }
        }
    }
}
