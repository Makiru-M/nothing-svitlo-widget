package com.svitlo.core

import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object WidgetStateMapper {
    private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val BASKERVILLE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm:ss")

    fun toContentState(
        schedule: RegionSchedule,
        queueKey: String,
        selectedDay: DayTab,
        nowEpochMillis: Long,
    ): WidgetUiState.Content {
        val normalizedQueue = QueueCycler.normalizeQueue(queueKey, schedule.availableQueues())
        val badge = QueueCycler.formatBadge(normalizedQueue)
        val status = StatusCalculator.calculate(schedule, normalizedQueue, nowEpochMillis)

        val tomorrowEpoch = schedule.queuesByDay.keys.firstOrNull { it > schedule.todayEpochSeconds }
        val tomorrowAvailable = tomorrowEpoch != null && schedule.queuesByDay[tomorrowEpoch]?.containsKey(normalizedQueue) == true
        val effectiveDay = if (selectedDay == DayTab.TOMORROW && tomorrowAvailable) DayTab.TOMORROW else DayTab.TODAY

        val displayedDay = when (effectiveDay) {
            DayTab.TODAY -> schedule.queuesByDay[schedule.todayEpochSeconds]?.get(normalizedQueue)
            DayTab.TOMORROW -> tomorrowEpoch?.let { schedule.queuesByDay[it]?.get(normalizedQueue) }
        }

        val slots = displayedDay?.slots ?: List(48) { SlotState.ON }
        val intervals = displayedDay?.let { StatusCalculator.extractOutageIntervals(it) } ?: emptyList()

        val nowZoned = Instant.ofEpochMilli(nowEpochMillis).atZone(StatusCalculator.KYIV_ZONE)
        val currentMinute = if (effectiveDay == DayTab.TODAY) nowZoned.hour * 60 + nowZoned.minute else 0
        val currentSlotIndex = if (effectiveDay == DayTab.TODAY) status.currentSlotIndex else null

        val updatedLabel = formatUpdatedLabel(schedule.lastUpdatedIso)

        return WidgetUiState.Content(
            queueKey = normalizedQueue,
            queueBadge = badge,
            selectedDay = effectiveDay,
            tomorrowAvailable = tomorrowAvailable,
            status = status,
            displayedSlots = slots,
            currentSlotIndex = currentSlotIndex,
            intervals = intervals,
            intervalsSummary = StatusCalculator.formatUpcomingIntervals(intervals, currentMinute),
            updatedLabel = updatedLabel,
        )
    }

    fun toErrorState(
        queueKey: String,
        message: String,
    ): WidgetUiState.Error = WidgetUiState.Error(
        queueBadge = QueueCycler.formatBadge(queueKey),
        message = message,
    )

    private fun formatUpdatedLabel(lastUpdatedIso: String): String {
        if (lastUpdatedIso.isBlank()) return "UPD --:--"
        return try {
            val time = Instant.parse(lastUpdatedIso).atZone(StatusCalculator.KYIV_ZONE).toLocalTime()
            "UPD ${time.format(TIME_FMT)}"
        } catch (_: Exception) {
            try {
                val time = LocalDateTime.parse(lastUpdatedIso, BASKERVILLE_FMT).toLocalTime()
                "UPD ${time.format(TIME_FMT)}"
            } catch (_: Exception) {
                "UPD --:--"
            }
        }
    }
}
