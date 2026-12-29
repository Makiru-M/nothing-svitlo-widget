package com.svitlo.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.svitlo.core.DayTab
import com.svitlo.core.QueueCycler
import com.svitlo.core.RegionCatalog
import com.svitlo.core.ScheduleParser
import com.svitlo.core.SlotState
import com.svitlo.core.WidgetStateMapper
import com.svitlo.core.WidgetUiState

class SvitloWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        NotificationHelper.ensureChannels(context)
        ScheduleSyncWorker.enqueuePeriodic(context)
        ScheduleSyncWorker.enqueueNow(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val prefs = SvitloPrefs(context)
        when (intent.action) {
            ACTION_CYCLE_QUEUE -> {
                val schedule = prefs.lastRawJsonForDiff?.let { runCatching { ScheduleParser.parse(it) }.getOrNull() }
                val available = schedule?.availableQueues() ?: QueueCycler.ALL_QUEUES
                val next = QueueCycler.nextQueue(prefs.selectedQueue, available)
                prefs.selectedQueue = next
                renderFromCurrentOrRefresh(context)
            }
            ACTION_TOGGLE_DAY -> {
                prefs.selectedDay = if (prefs.selectedDay == DayTab.TODAY) DayTab.TOMORROW else DayTab.TODAY
                renderFromCurrentOrRefresh(context)
            }
            ACTION_REFRESH -> {
                ScheduleSyncWorker.enqueueNow(context)
            }
        }
    }

    private fun renderFromCurrentOrRefresh(context: Context) {
        val prefs = SvitloPrefs(context)
        if (prefs.lastError != null) {
            updateAllWidgets(context, SvitloRepository.FetchResult.Failure(prefs.lastError!!))
            return
        }
        val raw = prefs.lastRawJsonForDiff
        val schedule = raw?.let { runCatching { ScheduleParser.parse(it) }.getOrNull() }
        if (schedule != null) {
            if (prefs.notificationsEnabled) {
                AlertScheduler.scheduleUpcoming(context, schedule, prefs.selectedQueue)
            }
            updateAllWidgets(context, SvitloRepository.FetchResult.Success(schedule))
        } else {
            ScheduleSyncWorker.enqueueNow(context)
        }
    }

    companion object {
        const val ACTION_CYCLE_QUEUE = "com.svitlo.widget.ACTION_CYCLE_QUEUE"
        const val ACTION_TOGGLE_DAY = "com.svitlo.widget.ACTION_TOGGLE_DAY"
        const val ACTION_REFRESH = "com.svitlo.widget.ACTION_REFRESH"

        fun refreshDisplayFromCache(context: Context) {
            val prefs = SvitloPrefs(context)
            if (prefs.lastError != null) {
                updateAllWidgets(context, SvitloRepository.FetchResult.Failure(prefs.lastError!!))
                return
            }
            val raw = prefs.lastRawJsonForDiff
            val schedule = raw?.let { runCatching { ScheduleParser.parse(it) }.getOrNull() }
            if (schedule != null) {
                updateAllWidgets(context, SvitloRepository.FetchResult.Success(schedule))
            } else {
                ScheduleSyncWorker.enqueueNow(context)
            }
        }

        fun updateAllWidgets(context: Context, result: SvitloRepository.FetchResult) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, SvitloWidgetProvider::class.java))
            if (ids.isEmpty()) return

            val prefs = SvitloPrefs(context)
            val isGlass = prefs.glassStyleEnabled
            val layoutId = if (isGlass) R.layout.widget_svitlo_glass else R.layout.widget_svitlo
            val uiState: WidgetUiState = when (result) {
                is SvitloRepository.FetchResult.Success -> WidgetStateMapper.toContentState(
                    schedule = result.schedule,
                    queueKey = prefs.selectedQueue,
                    selectedDay = prefs.selectedDay,
                    nowEpochMillis = System.currentTimeMillis(),
                )
                is SvitloRepository.FetchResult.Failure -> WidgetStateMapper.toErrorState(
                    queueKey = prefs.selectedQueue,
                    message = result.message,
                )
            }

            val region = RegionCatalog.findById(prefs.selectedRegionId)
            val openAppIntent = PendingIntent.getActivity(
                context,
                5,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            for (id in ids) {
                val views = RemoteViews(context.packageName, layoutId)
                views.setOnClickPendingIntent(R.id.btn_region, openAppIntent)
                views.setOnClickPendingIntent(R.id.btn_queue, broadcastIntent(context, ACTION_CYCLE_QUEUE, 1))
                views.setOnClickPendingIntent(R.id.btn_day, broadcastIntent(context, ACTION_TOGGLE_DAY, 2))
                views.setOnClickPendingIntent(R.id.btn_refresh, broadcastIntent(context, ACTION_REFRESH, 3))
                views.setOnClickPendingIntent(R.id.btn_retry, broadcastIntent(context, ACTION_REFRESH, 4))

                when (uiState) {
                    is WidgetUiState.Content -> {
                        views.setViewVisibility(R.id.content_container, View.VISIBLE)
                        views.setViewVisibility(R.id.error_container, View.GONE)

                        views.setTextViewText(R.id.tv_status, uiState.status.statusLabel)
                        val statusColor = when (uiState.status.currentState) {
                            SlotState.ON -> context.getColor(
                                if (isGlass) R.color.glass_text_primary else R.color.widget_text_primary,
                            )
                            SlotState.OFF -> context.getColor(
                                if (isGlass) R.color.glass_outage_red else R.color.nothing_red,
                            )
                            SlotState.MAYBE_OFF -> context.getColor(
                                if (isGlass) R.color.glass_maybe_off else R.color.maybe_off,
                            )
                        }
                        views.setTextColor(R.id.tv_status, statusColor)

                        val nextChange = uiState.status.nextChangeEpochMillis
                        val prefix = uiState.status.nextActionPrefix
                        if (nextChange != null && prefix != null && nextChange > System.currentTimeMillis()) {
                            val base = SystemClock.elapsedRealtime() + (nextChange - System.currentTimeMillis())
                            views.setViewVisibility(R.id.chrono_countdown, View.VISIBLE)
                            views.setViewVisibility(R.id.tv_countdown_static, View.GONE)
                            views.setChronometerCountDown(R.id.chrono_countdown, true)
                            views.setChronometer(R.id.chrono_countdown, base, "$prefix in %s", true)
                        } else {
                            views.setViewVisibility(R.id.chrono_countdown, View.GONE)
                            views.setViewVisibility(R.id.tv_countdown_static, View.VISIBLE)
                            views.setTextViewText(R.id.tv_countdown_static, uiState.status.countdownLabel)
                        }

                        views.setTextViewText(R.id.btn_region, region.shortCode)
                        views.setTextViewText(R.id.btn_queue, uiState.queueBadge)

                        val dayLabel = if (uiState.selectedDay == DayTab.TOMORROW) "TMRW" else "TODAY"
                        views.setTextViewText(R.id.btn_day, dayLabel)
                        views.setTextViewText(R.id.tv_intervals, uiState.intervalsSummary)
                        views.setTextViewText(R.id.btn_refresh, uiState.updatedLabel)

                        val bitmap = TimelineBitmapRenderer.render(
                            context = context,
                            slots = uiState.displayedSlots,
                            currentSlotIndex = uiState.currentSlotIndex,
                            isGlass = isGlass,
                        )
                        views.setImageViewBitmap(R.id.iv_timeline, bitmap)
                    }
                    is WidgetUiState.Error -> {
                        views.setViewVisibility(R.id.content_container, View.GONE)
                        views.setViewVisibility(R.id.error_container, View.VISIBLE)
                        views.setTextViewText(
                            R.id.tv_error_message,
                            "${region.name} · ${uiState.queueBadge} · ${uiState.message}",
                        )
                    }
                }

                manager.updateAppWidget(id, views)
            }

            if (uiState is WidgetUiState.Content) {
                WidgetTickScheduler.scheduleNextTick(context, uiState.status.nextChangeEpochMillis)
            }
        }

        private fun broadcastIntent(context: Context, action: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, SvitloWidgetProvider::class.java).apply { this.action = action }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
