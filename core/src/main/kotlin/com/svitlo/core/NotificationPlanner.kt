package com.svitlo.core

import java.time.Instant

object NotificationPlanner {
    fun planUpcomingAlerts(
        schedule: RegionSchedule,
        queueKey: String,
        nowEpochMillis: Long,
        leadTimeMinutes: Int = 15,
    ): List<ScheduledAlert> {
        val normalizedQueue = QueueCycler.normalizeQueue(queueKey, schedule.availableQueues())
        val badge = QueueCycler.formatBadge(normalizedQueue)
        val leadMillis = leadTimeMinutes * 60_000L

        val dayEntries = schedule.queuesByDay.entries
            .filter { it.key >= schedule.todayEpochSeconds }
            .sortedBy { it.key }
            .mapNotNull { (_, queues) -> queues[normalizedQueue] }

        if (dayEntries.isEmpty()) return emptyList()

        val transitions = mutableListOf<Pair<Long, SlotState>>()
        var previousState: SlotState? = null
        for (day in dayEntries) {
            val date = Instant.ofEpochSecond(day.dateEpochSeconds).atZone(StatusCalculator.KYIV_ZONE).toLocalDate()
            for (slotIndex in day.slots.indices) {
                val state = day.slots[slotIndex]
                if (previousState != null && state != previousState) {
                    val hour = slotIndex / 2
                    val minute = (slotIndex % 2) * 30
                    val epochMillis = date.atTime(hour, minute).atZone(StatusCalculator.KYIV_ZONE).toInstant().toEpochMilli()
                    transitions.add(epochMillis to state)
                }
                previousState = state
            }
        }

        return transitions.mapNotNull { (transitionMillis, nextState) ->
            val triggerAt = transitionMillis - leadMillis
            if (triggerAt <= nowEpochMillis) return@mapNotNull null

            val (kind, title, body) = when (nextState) {
                SlotState.OFF -> Triple(
                    AlertKind.OUTAGE_SOON,
                    "Outage in $leadTimeMinutes min",
                    "$badge: power turns off soon.",
                )
                SlotState.MAYBE_OFF -> Triple(
                    AlertKind.POSSIBLE_OUTAGE_SOON,
                    "Possible outage in $leadTimeMinutes min",
                    "$badge: power may turn off soon.",
                )
                SlotState.ON -> Triple(
                    AlertKind.POWER_RESTORED_SOON,
                    "Power ON in $leadTimeMinutes min",
                    "$badge: electricity is scheduled to return.",
                )
            }

            ScheduledAlert(
                triggerAtEpochMillis = triggerAt,
                kind = kind,
                channel = AlertChannel.OUTAGE_ALERTS,
                title = title,
                body = body,
            )
        }
    }

    fun detectScheduleChange(
        previous: RegionSchedule?,
        current: RegionSchedule,
        queueKey: String,
    ): ScheduledAlert? {
        if (previous == null) return null
        val normalizedQueue = QueueCycler.normalizeQueue(queueKey, current.availableQueues())

        val prevToday = previous.queuesByDay[previous.todayEpochSeconds]?.get(normalizedQueue)?.slots
        val currToday = current.queuesByDay[current.todayEpochSeconds]?.get(normalizedQueue)?.slots

        val prevTomorrowEpoch = previous.queuesByDay.keys.firstOrNull { it > previous.todayEpochSeconds }
        val currTomorrowEpoch = current.queuesByDay.keys.firstOrNull { it > current.todayEpochSeconds }

        val prevTomorrow = prevTomorrowEpoch?.let { previous.queuesByDay[it]?.get(normalizedQueue)?.slots }
        val currTomorrow = currTomorrowEpoch?.let { current.queuesByDay[it]?.get(normalizedQueue)?.slots }

        val todayChanged = prevToday != currToday
        val tomorrowChanged = prevTomorrow != currTomorrow

        if (!todayChanged && !tomorrowChanged) return null

        val badge = QueueCycler.formatBadge(normalizedQueue)
        val detail = when {
            todayChanged && tomorrowChanged -> "Today and tomorrow schedules updated."
            tomorrowChanged -> if (prevTomorrow == null) "Tomorrow's schedule is now available." else "Tomorrow's schedule updated."
            else -> "Today's schedule updated."
        }

        return ScheduledAlert(
            triggerAtEpochMillis = System.currentTimeMillis(),
            kind = AlertKind.SCHEDULE_CHANGED,
            channel = AlertChannel.SCHEDULE_UPDATES,
            title = "Schedule updated ($badge)",
            body = detail,
        )
    }
}
