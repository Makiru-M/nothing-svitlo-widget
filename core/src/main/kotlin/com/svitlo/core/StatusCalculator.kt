package com.svitlo.core

import java.time.Instant
import java.time.ZoneId
import kotlin.math.ceil

object StatusCalculator {
    val KYIV_ZONE: ZoneId = ZoneId.of("Europe/Kyiv")

    fun nextSlotBoundaryEpochMillis(nowEpochMillis: Long): Long {
        val nowZoned = Instant.ofEpochMilli(nowEpochMillis).atZone(KYIV_ZONE)
        val minute = nowZoned.minute
        val nextBoundary = if (minute < 30) {
            nowZoned.withMinute(30).withSecond(0).withNano(0)
        } else {
            nowZoned.plusHours(1).withMinute(0).withSecond(0).withNano(0)
        }
        return nextBoundary.toInstant().toEpochMilli()
    }

    fun calculate(
        schedule: RegionSchedule,
        queueKey: String,
        nowEpochMillis: Long,
    ): PowerStatus {
        val normalizedQueue = QueueCycler.normalizeQueue(queueKey, schedule.availableQueues())
        val nowZoned = Instant.ofEpochMilli(nowEpochMillis).atZone(KYIV_ZONE)
        val currentMinute = nowZoned.hour * 60 + nowZoned.minute
        val currentSlotIndex = (currentMinute / 30).coerceIn(0, 47)

        val todayDay = schedule.queuesByDay[schedule.todayEpochSeconds]?.get(normalizedQueue)
            ?: return PowerStatus(
                currentState = SlotState.ON,
                statusLabel = "NO DATA",
                countdownLabel = "Check schedule",
                nextChangeEpochMillis = null,
                currentSlotIndex = currentSlotIndex,
            )

        val todayDate = Instant.ofEpochSecond(schedule.todayEpochSeconds).atZone(KYIV_ZONE).toLocalDate()
        val tomorrowEpoch = schedule.queuesByDay.keys.firstOrNull { it > schedule.todayEpochSeconds }
        val tomorrowDay = tomorrowEpoch?.let { schedule.queuesByDay[it]?.get(normalizedQueue) }

        val currentState = todayDay.slots.getOrElse(currentSlotIndex) { SlotState.ON }
        val statusLabel = when (currentState) {
            SlotState.ON -> "POWER ON"
            SlotState.OFF -> "OUTAGE"
            SlotState.MAYBE_OFF -> "MAYBE OFF"
        }

        val timeline = mutableListOf<Triple<Long, SlotState, Int>>()
        for (i in (currentSlotIndex + 1) until 48) {
            val epochMillis = slotStartEpochMillis(todayDate, i)
            timeline.add(Triple(epochMillis, todayDay.slots[i], i))
        }
        if (tomorrowDay != null) {
            val tomorrowDate = Instant.ofEpochSecond(tomorrowDay.dateEpochSeconds).atZone(KYIV_ZONE).toLocalDate()
            for (i in 0 until 48) {
                val epochMillis = slotStartEpochMillis(tomorrowDate, i)
                timeline.add(Triple(epochMillis, tomorrowDay.slots[i], i))
            }
        }

        val nextTransition = timeline.firstOrNull { it.second != currentState }
        if (nextTransition == null) {
            return PowerStatus(
                currentState = currentState,
                statusLabel = statusLabel,
                countdownLabel = "Until 24:00",
                nextChangeEpochMillis = null,
                currentSlotIndex = currentSlotIndex,
            )
        }

        val (changeEpochMillis, nextState, _) = nextTransition
        val diffMillis = (changeEpochMillis - nowEpochMillis).coerceAtLeast(0L)
        val totalMinutes = ceil(diffMillis / 60_000.0).toInt()
        val actionWord = when (nextState) {
            SlotState.ON -> "ON"
            SlotState.OFF -> "OFF"
            SlotState.MAYBE_OFF -> "MAYBE OFF"
        }
        val countdownLabel = "$actionWord in ${formatDuration(totalMinutes)}"

        return PowerStatus(
            currentState = currentState,
            statusLabel = statusLabel,
            countdownLabel = countdownLabel,
            nextChangeEpochMillis = changeEpochMillis,
            currentSlotIndex = currentSlotIndex,
            nextActionPrefix = actionWord,
        )
    }

    fun extractOutageIntervals(day: DaySchedule): List<OutageInterval> {
        val result = mutableListOf<OutageInterval>()
        var i = 0
        while (i < day.slots.size) {
            val state = day.slots[i]
            if (state == SlotState.ON) {
                i++
                continue
            }
            val start = i * 30
            var j = i + 1
            while (j < day.slots.size && day.slots[j] == state) {
                j++
            }
            result.add(
                OutageInterval(
                    startMinute = start,
                    endMinute = j * 30,
                    isPossible = state == SlotState.MAYBE_OFF,
                ),
            )
            i = j
        }
        return result
    }

    fun formatUpcomingIntervals(
        intervals: List<OutageInterval>,
        currentMinuteOfDay: Int,
        maxItems: Int = 3,
    ): String {
        val upcoming = intervals.filter { it.endMinute > currentMinuteOfDay }.take(maxItems)
        if (upcoming.isEmpty()) return "No outages"
        return upcoming.joinToString(", ") { interval ->
            if (interval.isPossible) "${interval.format()}?" else interval.format()
        }
    }

    private fun slotStartEpochMillis(date: java.time.LocalDate, slotIndex: Int): Long {
        val hour = slotIndex / 2
        val minute = (slotIndex % 2) * 30
        return date.atTime(hour, minute).atZone(KYIV_ZONE).toInstant().toEpochMilli()
    }

    private fun formatDuration(totalMinutes: Int): String {
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            else -> "${minutes}m"
        }
    }
}
