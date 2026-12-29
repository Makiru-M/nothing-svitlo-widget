package com.svitlo.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class WidgetStateMapperTest {

    private val kyiv = ZoneId.of("Europe/Kyiv")

    private fun epochSeconds(date: String): Long =
        LocalDate.parse(date).atStartOfDay(kyiv).toEpochSecond()

    private fun epochMillis(dateTime: String): Long =
        LocalDateTime.parse(dateTime).atZone(kyiv).toInstant().toEpochMilli()

    @Test
    fun `maps TODAY state when tomorrow is unavailable and formats UPD time in Kyiv`() {
        val today = epochSeconds("2026-12-29")
        val slots = MutableList(48) { SlotState.ON }.apply {
            for (i in 28..31) this[i] = SlotState.OFF
        }
        val schedule = RegionSchedule(
            regionId = "Chernihivoblenergo",
            lastUpdatedIso = "2026-12-29T12:05:00Z", // 14:05 in Kyiv (UTC+2)
            todayEpochSeconds = today,
            queuesByDay = mapOf(today to mapOf("GPV2.1" to DaySchedule(today, slots))),
        )

        val state = WidgetStateMapper.toContentState(
            schedule = schedule,
            queueKey = "GPV2.1",
            selectedDay = DayTab.TOMORROW,
            nowEpochMillis = epochMillis("2026-12-29T14:10:00"),
        )

        assertEquals("Q 2.1", state.queueBadge)
        assertFalse(state.tomorrowAvailable)
        assertEquals(DayTab.TODAY, state.selectedDay)
        assertNotNull(state.currentSlotIndex)
        assertEquals("UPD 14:05", state.updatedLabel)
    }

    @Test
    fun `maps TOMORROW tab without current slot marker`() {
        val today = epochSeconds("2026-12-29")
        val tomorrow = epochSeconds("2026-12-30")
        val onSlots = List(48) { SlotState.ON }
        val tmrwSlots = MutableList(48) { SlotState.ON }.apply {
            for (i in 0..5) this[i] = SlotState.OFF
        }
        val schedule = RegionSchedule(
            regionId = "Chernihivoblenergo",
            lastUpdatedIso = "2026-12-29T15:30:00Z",
            todayEpochSeconds = today,
            queuesByDay = mapOf(
                today to mapOf("GPV1.1" to DaySchedule(today, onSlots)),
                tomorrow to mapOf("GPV1.1" to DaySchedule(tomorrow, tmrwSlots)),
            ),
        )

        val state = WidgetStateMapper.toContentState(
            schedule = schedule,
            queueKey = "GPV1.1",
            selectedDay = DayTab.TOMORROW,
            nowEpochMillis = epochMillis("2026-12-29T18:00:00"),
        )

        assertTrue(state.tomorrowAvailable)
        assertEquals(DayTab.TOMORROW, state.selectedDay)
        assertNull(state.currentSlotIndex)
        assertEquals("00:00–03:00", state.intervalsSummary)
    }

    @Test
    fun `maps error state with queue badge and retry message`() {
        val error = WidgetStateMapper.toErrorState("GPV3.2", "No connection")
        assertEquals("Q 3.2", error.queueBadge)
        assertEquals("No connection", error.message)
    }

    @Test
    fun `formats Baskerville lastUpdated format and dynamic queues`() {
        val today = epochSeconds("2026-12-29")
        val slots = List(48) { SlotState.ON }
        val schedule = RegionSchedule(
            regionId = "dnipro",
            lastUpdatedIso = "12/29/2026 17:41:07",
            todayEpochSeconds = today,
            queuesByDay = mapOf(today to mapOf("GPV18.1" to DaySchedule(today, slots))),
        )
        val state = WidgetStateMapper.toContentState(
            schedule = schedule,
            queueKey = "GPV18.1",
            selectedDay = DayTab.TODAY,
            nowEpochMillis = epochMillis("2026-12-29T18:00:00"),
        )
        assertEquals("Q 18.1", state.queueBadge)
        assertEquals("UPD 17:41", state.updatedLabel)
    }
}
