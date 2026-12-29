package com.svitlo.widget

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.Switch
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.svitlo.core.QueueCycler
import com.svitlo.core.ScheduleParser
import com.svitlo.core.StatusCalculator

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: SvitloPrefs
    private lateinit var tvStatus: TextView
    private lateinit var btnQueue: Button

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* handled silently */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = SvitloPrefs(this)
        NotificationHelper.ensureChannels(this)
        requestNotificationPermissionIfNeeded()

        tvStatus = findViewById(R.id.tv_app_status)
        btnQueue = findViewById(R.id.btn_app_cycle_queue)
        val switchGlass = findViewById<Switch>(R.id.switch_glass_style)
        val switchNotifications = findViewById<Switch>(R.id.switch_notifications)
        val btnRefresh = findViewById<Button>(R.id.btn_app_refresh)

        switchGlass.isChecked = prefs.glassStyleEnabled
        switchGlass.setOnCheckedChangeListener { _, isChecked ->
            prefs.glassStyleEnabled = isChecked
            SvitloWidgetProvider.refreshDisplayFromCache(this)
        }

        switchNotifications.isChecked = prefs.notificationsEnabled
        switchNotifications.setOnCheckedChangeListener { _, isChecked ->
            prefs.notificationsEnabled = isChecked
            if (!isChecked) {
                AlertScheduler.cancelAll(this)
            } else {
                ScheduleSyncWorker.enqueueNow(this)
            }
        }

        btnQueue.setOnClickListener {
            prefs.selectedQueue = QueueCycler.nextQueue(prefs.selectedQueue)
            renderSummary()
            ScheduleSyncWorker.enqueueNow(this)
        }

        btnRefresh.setOnClickListener {
            ScheduleSyncWorker.enqueueNow(this)
            tvStatus.text = "Refreshing..."
        }

        ScheduleSyncWorker.enqueuePeriodic(this)
        renderSummary()
    }

    private fun renderSummary() {
        val badge = QueueCycler.formatBadge(prefs.selectedQueue)
        btnQueue.text = "$badge (TAP TO CHANGE)"
        val raw = prefs.lastRawJsonForDiff
        val schedule = raw?.let { runCatching { ScheduleParser.parse(it) }.getOrNull() }
        if (schedule != null) {
            val status = StatusCalculator.calculate(schedule, prefs.selectedQueue, System.currentTimeMillis())
            tvStatus.text = "${status.statusLabel} · ${status.countdownLabel}"
        } else {
            tvStatus.text = prefs.lastError?.let { "Error: $it" } ?: "Tap REFRESH NOW to load schedule."
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
