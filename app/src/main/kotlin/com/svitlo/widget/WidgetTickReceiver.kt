package com.svitlo.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class WidgetTickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        SvitloWidgetProvider.refreshDisplayFromCache(context)
    }
}
