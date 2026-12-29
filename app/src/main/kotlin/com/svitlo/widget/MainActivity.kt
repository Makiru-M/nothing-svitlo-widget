package com.svitlo.widget

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.Switch
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.svitlo.core.QueueCycler
import com.svitlo.core.RegionCatalog
import com.svitlo.core.ScheduleParser
import com.svitlo.core.StatusCalculator

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: SvitloPrefs
    private lateinit var tvStatus: TextView
    private lateinit var btnRegion: Button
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
        btnRegion = findViewById(R.id.btn_app_region)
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

        btnRegion.setOnClickListener { showRegionPicker() }
        btnQueue.setOnClickListener { showQueuePicker() }

        btnRefresh.setOnClickListener {
            ScheduleSyncWorker.enqueueNow(this)
            tvStatus.text = "Refreshing..."
        }

        ScheduleSyncWorker.enqueuePeriodic(this)
        renderSummary()
    }

    private fun showRegionPicker() {
        val regions = RegionCatalog.ALL_REGIONS
        val labels = regions.map { "${it.name} (${it.shortCode})" }.toTypedArray()
        val currentIndex = regions.indexOfFirst { it.id == prefs.selectedRegionId }.coerceAtLeast(0)

        AlertDialog.Builder(this)
            .setTitle("Select region")
            .setSingleChoiceItems(labels, currentIndex) { dialog, which ->
                val chosen = regions[which]
                if (chosen.id != prefs.selectedRegionId) {
                    prefs.selectedRegionId = chosen.id
                    prefs.lastRawJsonForDiff = null
                    prefs.lastError = null
                    renderSummary()
                    tvStatus.text = "Loading ${chosen.name}..."
                    ScheduleSyncWorker.enqueueNow(this)
                }
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showQueuePicker() {
        val schedule = prefs.lastRawJsonForDiff?.let { runCatching { ScheduleParser.parse(it) }.getOrNull() }
        val queues = schedule?.availableQueues() ?: QueueCycler.ALL_QUEUES
        val labels = queues.map { QueueCycler.formatBadge(it) }.toTypedArray()
        val currentIndex = queues.indexOf(prefs.selectedQueue).coerceAtLeast(0)

        AlertDialog.Builder(this)
            .setTitle("Select queue")
            .setSingleChoiceItems(labels, currentIndex) { dialog, which ->
                prefs.selectedQueue = queues[which]
                renderSummary()
                SvitloWidgetProvider.refreshDisplayFromCache(this)
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun renderSummary() {
        val region = RegionCatalog.findById(prefs.selectedRegionId)
        btnRegion.text = "${region.name} (${region.shortCode})"
        val badge = QueueCycler.formatBadge(prefs.selectedQueue)
        btnQueue.text = "$badge (TAP TO CHANGE)"
        val raw = prefs.lastRawJsonForDiff
        val schedule = raw?.let { runCatching { ScheduleParser.parse(it) }.getOrNull() }
        if (schedule != null) {
            val status = StatusCalculator.calculate(schedule, prefs.selectedQueue, System.currentTimeMillis())
            tvStatus.text = "${region.name} · ${status.statusLabel} · ${status.countdownLabel}"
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
