package com.svitlo.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ScheduleParserTest {

    private fun buildSampleJson(
        todayEpoch: Long = 1798495200L,
        tomorrowEpoch: Long? = null,
    ): String {
        val hours = (1..24).associateWith { "yes" }.toMutableMap()
        hours[4] = "second"   // 03:00-03:30 ON, 03:30-04:00 OFF
        hours[5] = "no"       // 04:00-05:00 OFF
        hours[11] = "first"   // 10:00-10:30 OFF, 10:30-11:00 ON
        hours[15] = "mfirst"  // 14:00-14:30 MAYBE_OFF, 14:30-15:00 ON
        hours[18] = "msecond" // 17:00-17:30 ON, 17:30-18:00 MAYBE_OFF

        val hoursJson = hours.entries.joinToString(",") { (h, v) -> """"$h": "$v"""" }
        val queuesJson = QueueCycler.ALL_QUEUES.joinToString(",") { q -> """"$q": { $hoursJson }""" }

        val tomorrowBlock = if (tomorrowEpoch != null) {
            ""","$tomorrowEpoch": { $queuesJson }"""
        } else {
            ""
        }

        return """
        {
          "regionId": "Chernihivoblenergo",
          "lastUpdated": "2026-12-29T15:33:36.586236Z",
          "fact": {
            "today": $todayEpoch,
            "data": {
              "$todayEpoch": { $queuesJson }
              $tomorrowBlock
            }
          }
        }
        """.trimIndent()
    }

    @Test
    fun `parses all six time types into 48 half-hour slots`() {
        val schedule = ScheduleParser.parse(buildSampleJson())

        assertEquals("Chernihivoblenergo", schedule.regionId)
        assertEquals("2026-12-29T15:33:36.586236Z", schedule.lastUpdatedIso)
        assertEquals(1798495200L, schedule.todayEpochSeconds)

        val day = schedule.queuesByDay[1798495200L]?.get("GPV1.1")!!
        assertEquals(48, day.slots.size)

        // Hour 1 ("yes") -> slots 0, 1
        assertEquals(SlotState.ON, day.slots[0])
        assertEquals(SlotState.ON, day.slots[1])

        // Hour 4 ("second") -> slot 6 ON, slot 7 OFF
        assertEquals(SlotState.ON, day.slots[6])
        assertEquals(SlotState.OFF, day.slots[7])

        // Hour 5 ("no") -> slots 8, 9 OFF
        assertEquals(SlotState.OFF, day.slots[8])
        assertEquals(SlotState.OFF, day.slots[9])

        // Hour 11 ("first") -> slot 20 OFF, slot 21 ON
        assertEquals(SlotState.OFF, day.slots[20])
        assertEquals(SlotState.ON, day.slots[21])

        // Hour 15 ("mfirst") -> slot 28 MAYBE_OFF, slot 29 ON
        assertEquals(SlotState.MAYBE_OFF, day.slots[28])
        assertEquals(SlotState.ON, day.slots[29])

        // Hour 18 ("msecond") -> slot 34 ON, slot 35 MAYBE_OFF
        assertEquals(SlotState.ON, day.slots[34])
        assertEquals(SlotState.MAYBE_OFF, day.slots[35])
    }

    @Test
    fun `parses all 12 subqueues and optional tomorrow day`() {
        val today = 1798495200L
        val tomorrow = today + 86400L
        val schedule = ScheduleParser.parse(buildSampleJson(today, tomorrow))

        assertEquals(2, schedule.queuesByDay.size)
        assertTrue(schedule.queuesByDay.containsKey(tomorrow))
        assertEquals(12, schedule.queuesByDay[today]!!.size)
        assertEquals(12, schedule.queuesByDay[tomorrow]!!.size)
    }

    @Test
    fun `throws IllegalArgumentException on invalid json or missing fact data`() {
        assertThrows(IllegalArgumentException::class.java) {
            ScheduleParser.parse("{}")
        }
        assertThrows(IllegalArgumentException::class.java) {
            ScheduleParser.parse("not json")
        }
    }
}
