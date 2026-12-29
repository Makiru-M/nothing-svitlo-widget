package com.svitlo.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class StatusCalculatorTest {

    private val kyiv = ZoneId.of("Europe/Kyiv")

    private fun epochSeconds(date: String): Long =
        LocalDate.parse(date).atStartOfDay(kyiv).toEpochSecond()

    private fun epochMillis(dateTime: String): Long =
        LocalDateTime.parse(dateTime).atZone(kyiv).toInstant().toEpochMilli()

    private fun scheduleOf(
        todayDate: String,
        todaySlots: List<SlotState>,
        tomorrowDate: String? = null,
        tomorrowSlots: List<SlotState>? = null,
    ): RegionSchedule {
        val todayEpoch = epochSeconds(todayDate)
        val map = mutableMapOf<Long, Map<String, DaySchedule>>(
            todayEpoch to mapOf("GPV1.1" to DaySchedule(todayEpoch, todaySlots)),
        )
        if (tomorrowDate != null && tomorrowSlots != null) {
            val tmrwEpoch = epochSeconds(tomorrowDate)
            map[tmrwEpoch] = mapOf("GPV1.1" to DaySchedule(tmrwEpoch, tomorrowSlots))
        }
        return RegionSchedule(
            regionId = "Chernihivoblenergo",
            lastUpdatedIso = "2026-12-29T10:00:00Z",
            todayEpochSeconds = todayEpoch,
            queuesByDay = map,
        )
    }

    private fun slotsOf(vararg ranges: Pair<IntRange, SlotState>): List<SlotState> {
        val list = MutableList(48) { SlotState.ON }
        for ((range, state) in ranges) {
            for (i in range) list[i] = state
        }
        return list
    }

    @Test
    fun `POWER ON with confirmed OFF ahead shows OFF countdown`() {
        // OFF from 14:00 (slot 28) to 16:00 (slot 31)
        val schedule = scheduleOf("2026-12-29", slotsOf(28..31 to SlotState.OFF))
        val status = StatusCalculator.calculate(schedule, "GPV1.1", epochMillis("2026-12-29T12:35:00"))

        assertEquals(SlotState.ON, status.currentState)
        assertEquals("POWER ON", status.statusLabel)
        assertEquals("OFF in 1h 25m", status.countdownLabel)
        assertEquals(25, status.currentSlotIndex)
    }

    @Test
    fun `POWER ON with MAYBE_OFF ahead shows MAYBE OFF countdown separately`() {
        // MAYBE_OFF at 14:00 (slot 28)
        val schedule = scheduleOf("2026-12-29", slotsOf(28..28 to SlotState.MAYBE_OFF, 29..31 to SlotState.OFF))
        val status = StatusCalculator.calculate(schedule, "GPV1.1", epochMillis("2026-12-29T13:20:00"))

        assertEquals(SlotState.ON, status.currentState)
        assertEquals("POWER ON", status.statusLabel)
        assertEquals("MAYBE OFF in 40m", status.countdownLabel)
    }

    @Test
    fun `OUTAGE with ON ahead shows ON countdown`() {
        // OFF from 10:00 (slot 20) to 14:00 (slot 27)
        val schedule = scheduleOf("2026-12-29", slotsOf(20..27 to SlotState.OFF))
        val status = StatusCalculator.calculate(schedule, "GPV1.1", epochMillis("2026-12-29T11:50:00"))

        assertEquals(SlotState.OFF, status.currentState)
        assertEquals("OUTAGE", status.statusLabel)
        assertEquals("ON in 2h 10m", status.countdownLabel)
    }

    @Test
    fun `MAYBE OFF transitions cleanly to OFF or ON`() {
        val scheduleToOff = scheduleOf("2026-12-29", slotsOf(28..28 to SlotState.MAYBE_OFF, 29..31 to SlotState.OFF))
        val s1 = StatusCalculator.calculate(scheduleToOff, "GPV1.1", epochMillis("2026-12-29T14:10:00"))
        assertEquals("MAYBE OFF", s1.statusLabel)
        assertEquals("OFF in 20m", s1.countdownLabel)

        val scheduleToOn = scheduleOf("2026-12-29", slotsOf(28..28 to SlotState.MAYBE_OFF))
        val s2 = StatusCalculator.calculate(scheduleToOn, "GPV1.1", epochMillis("2026-12-29T14:15:00"))
        assertEquals("MAYBE OFF", s2.statusLabel)
        assertEquals("ON in 15m", s2.countdownLabel)
    }

    @Test
    fun `crosses midnight into tomorrow schedule for countdown`() {
        val today = slotsOf(42..47 to SlotState.OFF) // 21:00 - 24:00 OFF
        val tomorrow = slotsOf(0..3 to SlotState.OFF) // 00:00 - 02:00 OFF
        val schedule = scheduleOf("2026-12-29", today, "2026-12-30", tomorrow)

        val status = StatusCalculator.calculate(schedule, "GPV1.1", epochMillis("2026-12-29T23:15:00"))
        assertEquals(SlotState.OFF, status.currentState)
        assertEquals("ON in 2h 45m", status.countdownLabel)
    }

    @Test
    fun `uses Europe_Kyiv timezone during summer DST`() {
        val schedule = scheduleOf("2026-07-15", slotsOf(20..23 to SlotState.OFF))
        // 10:05 Kyiv time in summer (UTC+3) = slot 20
        val status = StatusCalculator.calculate(schedule, "GPV1.1", epochMillis("2026-07-15T10:05:00"))
        assertEquals(20, status.currentSlotIndex)
        assertEquals(SlotState.OFF, status.currentState)
    }

    @Test
    fun `extracts merged outage intervals distinguishing possible outages`() {
        val day = DaySchedule(
            dateEpochSeconds = epochSeconds("2026-12-29"),
            slots = slotsOf(
                7..20 to SlotState.OFF,        // 03:30 - 10:30
                28..28 to SlotState.MAYBE_OFF, // 14:00 - 14:30
                42..47 to SlotState.OFF,       // 21:00 - 24:00
            ),
        )
        val intervals = StatusCalculator.extractOutageIntervals(day)

        assertEquals(
            listOf(
                OutageInterval(210, 630, isPossible = false),
                OutageInterval(840, 870, isPossible = true),
                OutageInterval(1260, 1440, isPossible = false),
            ),
            intervals,
        )
        assertEquals("03:30–10:30, 14:00–14:30?, 21:00–24:00", StatusCalculator.formatUpcomingIntervals(intervals, 0))
    }

    @Test
    fun `computes next 30-minute slot boundary in Europe_Kyiv`() {
        assertEquals(
            epochMillis("2026-12-29T12:30:00"),
            StatusCalculator.nextSlotBoundaryEpochMillis(epochMillis("2026-12-29T12:12:00")),
        )
        assertEquals(
            epochMillis("2026-12-29T13:00:00"),
            StatusCalculator.nextSlotBoundaryEpochMillis(epochMillis("2026-12-29T12:45:00")),
        )
    }
}
