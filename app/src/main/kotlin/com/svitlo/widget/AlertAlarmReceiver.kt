package com.svitlo.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.svitlo.core.AlertChannel
import com.svitlo.core.AlertKind
import com.svitlo.core.ScheduledAlert

class AlertAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!SvitloPrefs(context).notificationsEnabled) return
        val title = intent.getStringExtra(EXTRA_TITLE) ?: return
        val body = intent.getStringExtra(EXTRA_BODY) ?: return
        val channelId = intent.getStringExtra(EXTRA_CHANNEL_ID)
        val kindName = intent.getStringExtra(EXTRA_KIND)
        val triggerAt = intent.getLongExtra(EXTRA_TRIGGER_AT, System.currentTimeMillis())

        val channel = AlertChannel.entries.firstOrNull { it.id == channelId } ?: AlertChannel.OUTAGE_ALERTS
        val kind = AlertKind.entries.firstOrNull { it.name == kindName } ?: AlertKind.OUTAGE_SOON

        NotificationHelper.showNotification(
            context,
            ScheduledAlert(triggerAt, kind, channel, title, body),
        )
    }

    companion object {
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
        const val EXTRA_CHANNEL_ID = "extra_channel_id"
        const val EXTRA_KIND = "extra_kind"
        const val EXTRA_TRIGGER_AT = "extra_trigger_at"
    }
}
