package com.svitlo.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class NotificationPlannerTest {

    private val kyiv = ZoneId.of("Europe/Kyiv")

    private fun epochSeconds(date: String): Long =
        LocalDate.parse(date).atStartOfDay(kyiv).toEpochSecond()

    private fun epochMillis(dateTime: String): Long =
        LocalDateTime.parse(dateTime).atZone(kyiv).toInstant().toEpochMilli()

    private fun scheduleOf(
        lastUpdated: String,
        todaySlots: List<SlotState>,
        tomorrowSlots: List<SlotState>? = null,
    ): RegionSchedule {
        val todayEpoch = epochSeconds("2026-12-29")
        val map = mutableMapOf<Long, Map<String, DaySchedule>>(
            todayEpoch to mapOf("GPV1.1" to DaySchedule(todayEpoch, todaySlots)),
        )
        if (tomorrowSlots != null) {
            val tmrwEpoch = epochSeconds("2026-12-30")
            map[tmrwEpoch] = mapOf("GPV1.1" to DaySchedule(tmrwEpoch, tomorrowSlots))
        }
        return RegionSchedule("Chernihivoblenergo", lastUpdated, todayEpoch, map)
    }

    private fun slotsOf(vararg ranges: Pair<IntRange, SlotState>): List<SlotState> {
        val list = MutableList(48) { SlotState.ON }
        for ((range, state) in ranges) {
            for (i in range) list[i] = state
        }
        return list
    }

    @Test
    fun `plans 15m lead alerts for outage, possible outage, and power restoration`() {
        val slots = slotsOf(
            20..21 to SlotState.OFF,       // OFF 10:00 -> ON 11:00
            28..28 to SlotState.MAYBE_OFF, // MAYBE_OFF 14:00 -> ON 14:30
        )
        val schedule = scheduleOf("2026-12-29T08:00:00Z", slots)
        val alerts = NotificationPlanner.planUpcomingAlerts(
            schedule = schedule,
            queueKey = "GPV1.1",
            nowEpochMillis = epochMillis("2026-12-29T09:00:00"),
            leadTimeMinutes = 15,
        )

        assertEquals(4, alerts.size)

        assertEquals(AlertKind.OUTAGE_SOON, alerts[0].kind)
        assertEquals(AlertChannel.OUTAGE_ALERTS, alerts[0].channel)
        assertEquals(epochMillis("2026-12-29T09:45:00"), alerts[0].triggerAtEpochMillis)

        assertEquals(AlertKind.POWER_RESTORED_SOON, alerts[1].kind)
        assertEquals(epochMillis("2026-12-29T10:45:00"), alerts[1].triggerAtEpochMillis)

        assertEquals(AlertKind.POSSIBLE_OUTAGE_SOON, alerts[2].kind)
        assertEquals(AlertChannel.OUTAGE_ALERTS, alerts[2].channel)
        assertEquals(epochMillis("2026-12-29T13:45:00"), alerts[2].triggerAtEpochMillis)
        assertTrue(alerts[2].title.contains("Possible outage", ignoreCase = true))

        assertEquals(AlertKind.POWER_RESTORED_SOON, alerts[3].kind)
        assertEquals(epochMillis("2026-12-29T14:15:00"), alerts[3].triggerAtEpochMillis)
    }

    @Test
    fun `skips alerts whose trigger time is in the past`() {
        val slots = slotsOf(20..21 to SlotState.OFF) // OFF at 10:00, lead trigger 09:45
        val schedule = scheduleOf("2026-12-29T09:50:00Z", slots)
        val alerts = NotificationPlanner.planUpcomingAlerts(
            schedule = schedule,
            queueKey = "GPV1.1",
            nowEpochMillis = epochMillis("2026-12-29T09:50:00"),
        )

        assertEquals(1, alerts.size)
        assertEquals(AlertKind.POWER_RESTORED_SOON, alerts[0].kind)
    }

    @Test
    fun `detectScheduleChange ignores initial load and unchanged slots`() {
        val slots = slotsOf(20..23 to SlotState.OFF)
        val prev = scheduleOf("2026-12-29T08:00:00Z", slots)
        val sameWithNewTimestamp = scheduleOf("2026-12-29T09:00:00Z", slots)

        assertNull(NotificationPlanner.detectScheduleChange(null, prev, "GPV1.1"))
        assertNull(NotificationPlanner.detectScheduleChange(prev, sameWithNewTimestamp, "GPV1.1"))
    }

    @Test
    fun `detectScheduleChange fires on SCHEDULE_UPDATES when slots change or tomorrow appears`() {
        val s1 = scheduleOf("2026-12-29T08:00:00Z", slotsOf(20..23 to SlotState.OFF))
        val s2 = scheduleOf("2026-12-29T09:00:00Z", slotsOf(20..25 to SlotState.OFF))

        val changed = NotificationPlanner.detectScheduleChange(s1, s2, "GPV1.1")
        assertNotNull(changed)
        assertEquals(AlertKind.SCHEDULE_CHANGED, changed!!.kind)
        assertEquals(AlertChannel.SCHEDULE_UPDATES, changed.channel)

        val s3 = scheduleOf("2026-12-29T18:00:00Z", slotsOf(20..25 to SlotState.OFF), slotsOf(0..3 to SlotState.OFF))
        val tomorrowAdded = NotificationPlanner.detectScheduleChange(s2, s3, "GPV1.1")
        assertNotNull(tomorrowAdded)
        assertEquals(AlertChannel.SCHEDULE_UPDATES, tomorrowAdded!!.channel)
    }
}
