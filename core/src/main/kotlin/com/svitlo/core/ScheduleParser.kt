package com.svitlo.core

import org.json.JSONException
import org.json.JSONObject

object ScheduleParser {
    fun parse(jsonString: String): RegionSchedule {
        if (jsonString.isBlank()) {
            throw IllegalArgumentException("Schedule JSON is empty")
        }

        val root = try {
            JSONObject(jsonString)
        } catch (e: JSONException) {
            throw IllegalArgumentException("Invalid schedule JSON: ${e.message}", e)
        }

        val fact = root.optJSONObject("fact")
            ?: throw IllegalArgumentException("Missing 'fact' object in schedule JSON")
        val data = fact.optJSONObject("data")
            ?: throw IllegalArgumentException("Missing 'fact.data' object in schedule JSON")

        val regionId = root.optString("regionId", "Chernihivoblenergo")
        val lastUpdatedIso = root.optString("lastUpdated", "")
        val todayEpoch = if (fact.has("today")) {
            fact.getLong("today")
        } else {
            data.keys().asSequence().mapNotNull { it.toLongOrNull() }.minOrNull()
                ?: throw IllegalArgumentException("No day keys found in 'fact.data'")
        }

        val queuesByDay = mutableMapOf<Long, Map<String, DaySchedule>>()
        val dayKeys = data.keys()
        while (dayKeys.hasNext()) {
            val dayKeyStr = dayKeys.next()
            val dayEpoch = dayKeyStr.toLongOrNull() ?: continue
            val dayObj = data.optJSONObject(dayKeyStr) ?: continue

            val queuesMap = mutableMapOf<String, DaySchedule>()
            val queueKeys = dayObj.keys()
            while (queueKeys.hasNext()) {
                val queueKey = queueKeys.next()
                val hoursObj = dayObj.optJSONObject(queueKey) ?: continue
                val slots = ArrayList<SlotState>(48)
                for (hour in 1..24) {
                    val raw = hoursObj.optString(hour.toString(), "yes")
                    val (firstHalf, secondHalf) = mapHourValue(raw)
                    slots.add(firstHalf)
                    slots.add(secondHalf)
                }
                queuesMap[queueKey] = DaySchedule(dayEpoch, slots)
            }
            queuesByDay[dayEpoch] = queuesMap
        }

        if (queuesByDay.isEmpty()) {
            throw IllegalArgumentException("No valid day schedules found in 'fact.data'")
        }

        return RegionSchedule(
            regionId = regionId,
            lastUpdatedIso = lastUpdatedIso,
            todayEpochSeconds = todayEpoch,
            queuesByDay = queuesByDay.toSortedMap(),
        )
    }

    private fun mapHourValue(raw: String): Pair<SlotState, SlotState> = when (raw.lowercase()) {
        "yes" -> SlotState.ON to SlotState.ON
        "no" -> SlotState.OFF to SlotState.OFF
        "first" -> SlotState.OFF to SlotState.ON
        "second" -> SlotState.ON to SlotState.OFF
        "mfirst" -> SlotState.MAYBE_OFF to SlotState.ON
        "msecond" -> SlotState.ON to SlotState.MAYBE_OFF
        else -> SlotState.ON to SlotState.ON
    }
}
