package com.svitlo.core

enum class SlotState {
    ON,
    OFF,
    MAYBE_OFF,
}

enum class DayTab {
    TODAY,
    TOMORROW,
}

enum class AlertChannel(val id: String, val displayName: String) {
    OUTAGE_ALERTS("outage_alerts", "Outage Alerts"),
    SCHEDULE_UPDATES("schedule_updates", "Schedule Updates"),
}

enum class AlertKind {
    OUTAGE_SOON,
    POSSIBLE_OUTAGE_SOON,
    POWER_RESTORED_SOON,
    SCHEDULE_CHANGED,
}

data class OutageInterval(
    val startMinute: Int,
    val endMinute: Int,
    val isPossible: Boolean,
) {
    fun format(): String = "${formatMinute(startMinute)}–${formatMinute(endMinute)}"

    private fun formatMinute(minute: Int): String {
        val h = minute / 60
        val m = minute % 60
        return "%02d:%02d".format(h, m)
    }
}

data class DaySchedule(
    val dateEpochSeconds: Long,
    val slots: List<SlotState>,
)

data class RegionSchedule(
    val regionId: String,
    val lastUpdatedIso: String,
    val todayEpochSeconds: Long,
    val queuesByDay: Map<Long, Map<String, DaySchedule>>,
) {
    fun availableQueues(): List<String> {
        val raw = queuesByDay[todayEpochSeconds]?.keys
            ?: queuesByDay.values.firstOrNull()?.keys
            ?: return QueueCycler.ALL_QUEUES
        val sorted = QueueCycler.sortQueues(raw)
        return sorted.ifEmpty { QueueCycler.ALL_QUEUES }
    }
}

data class PowerStatus(
    val currentState: SlotState,
    val statusLabel: String,
    val countdownLabel: String,
    val nextChangeEpochMillis: Long?,
    val currentSlotIndex: Int,
    val nextActionPrefix: String? = null,
)

data class ScheduledAlert(
    val triggerAtEpochMillis: Long,
    val kind: AlertKind,
    val channel: AlertChannel,
    val title: String,
    val body: String,
)

sealed interface WidgetUiState {
    data class Content(
        val queueKey: String,
        val queueBadge: String,
        val selectedDay: DayTab,
        val tomorrowAvailable: Boolean,
        val status: PowerStatus,
        val displayedSlots: List<SlotState>,
        val currentSlotIndex: Int?,
        val intervals: List<OutageInterval>,
        val intervalsSummary: String,
        val updatedLabel: String,
    ) : WidgetUiState

    data class Error(
        val queueBadge: String,
        val message: String,
    ) : WidgetUiState
}
