package com.svitlo.widget

import android.content.Context
import com.svitlo.core.NotificationPlanner
import com.svitlo.core.RegionSchedule
import com.svitlo.core.ScheduleParser
import java.net.HttpURLConnection
import java.net.URL

object SvitloRepository {
    const val DATA_URL =
        "https://raw.githubusercontent.com/yaroslav2901/OE_OUTAGE_DATA/main/data/Chernihivoblenergo.json"

    sealed interface FetchResult {
        data class Success(val schedule: RegionSchedule) : FetchResult
        data class Failure(val message: String) : FetchResult
    }

    fun fetchAndProcess(context: Context): FetchResult {
        val prefs = SvitloPrefs(context)
        val rawJson = try {
            downloadText(DATA_URL)
        } catch (e: Exception) {
            val message = e.message?.take(60) ?: "Network error"
            prefs.lastError = message
            return FetchResult.Failure(message)
        }

        val current = try {
            ScheduleParser.parse(rawJson)
        } catch (e: Exception) {
            val message = e.message?.take(60) ?: "Parse error"
            prefs.lastError = message
            return FetchResult.Failure(message)
        }

        val previous = prefs.lastRawJsonForDiff?.let {
            runCatching { ScheduleParser.parse(it) }.getOrNull()
        }

        prefs.lastRawJsonForDiff = rawJson
        prefs.lastError = null

        if (prefs.notificationsEnabled) {
            val queue = prefs.selectedQueue
            NotificationPlanner.detectScheduleChange(previous, current, queue)?.let { alert ->
                NotificationHelper.showNotification(context, alert)
            }
            AlertScheduler.scheduleUpcoming(context, current, queue)
        } else {
            AlertScheduler.cancelAll(context)
        }

        return FetchResult.Success(current)
    }

    private fun downloadText(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 15_000
            setRequestProperty("Cache-Control", "no-cache")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
