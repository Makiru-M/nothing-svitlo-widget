package com.svitlo.widget

import android.content.Context
import com.svitlo.core.DayTab
import com.svitlo.core.QueueCycler
import com.svitlo.core.RegionCatalog

class SvitloPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("svitlo_prefs", Context.MODE_PRIVATE)

    var selectedRegionId: String
        get() = RegionCatalog.findById(prefs.getString(KEY_REGION, RegionCatalog.DEFAULT_REGION_ID)).id
        set(value) = prefs.edit().putString(KEY_REGION, RegionCatalog.findById(value).id).apply()

    var selectedQueue: String
        get() = prefs.getString(KEY_QUEUE, QueueCycler.ALL_QUEUES.first()) ?: QueueCycler.ALL_QUEUES.first()
        set(value) = prefs.edit().putString(KEY_QUEUE, value).apply()

    var selectedDay: DayTab
        get() = if (prefs.getString(KEY_DAY, DayTab.TODAY.name) == DayTab.TOMORROW.name) {
            DayTab.TOMORROW
        } else {
            DayTab.TODAY
        }
        set(value) = prefs.edit().putString(KEY_DAY, value.name).apply()

    var notificationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIFICATIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_NOTIFICATIONS, value).apply()

    var glassStyleEnabled: Boolean
        get() = prefs.getBoolean(KEY_GLASS_STYLE, true)
        set(value) = prefs.edit().putBoolean(KEY_GLASS_STYLE, value).apply()

    var lastRawJsonForDiff: String?
        get() = prefs.getString(KEY_LAST_JSON, null)
        set(value) = prefs.edit().putString(KEY_LAST_JSON, value).apply()

    var lastError: String?
        get() = prefs.getString(KEY_LAST_ERROR, null)
        set(value) = prefs.edit().putString(KEY_LAST_ERROR, value).apply()

    private companion object {
        const val KEY_REGION = "selected_region"
        const val KEY_QUEUE = "selected_queue"
        const val KEY_DAY = "selected_day"
        const val KEY_NOTIFICATIONS = "notifications_enabled"
        const val KEY_GLASS_STYLE = "glass_style_enabled"
        const val KEY_LAST_JSON = "last_raw_json"
        const val KEY_LAST_ERROR = "last_error"
    }
}
