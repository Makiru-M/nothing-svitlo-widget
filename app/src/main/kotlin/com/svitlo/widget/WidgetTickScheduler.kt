package com.svitlo.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.svitlo.core.StatusCalculator

object WidgetTickScheduler {
    private const val REQUEST_CODE = 4001

    fun scheduleNextTick(context: Context, nextChangeEpochMillis: Long?) {
        val now = System.currentTimeMillis()
        val nextSlotBoundary = StatusCalculator.nextSlotBoundaryEpochMillis(now)
        val triggerAt = minOf(
            nextSlotBoundary,
            nextChangeEpochMillis?.takeIf { it > now } ?: Long.MAX_VALUE,
        ) + 2_000L

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, WidgetTickReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC, triggerAt, pi)
    }
}
