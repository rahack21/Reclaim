package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.example.StillnessApp
import com.example.data.model.AlertType
import com.example.system.AppBlockerEngine
import com.example.util.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class UsageMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var timerJob: Job? = null
    private var monitorJob: Job? = null

    private val alertedPackagesToday = mutableSetOf<String>()
    private val warningPackagesToday = mutableSetOf<String>()
    private var lastAlertDay: Long = -1L
    private var lastBlockedNotifyMs: Long = 0L

    companion object {
        const val ACTION_START_GUARD = "com.example.action.START_GUARD"
        const val ACTION_STOP_GUARD = "com.example.action.STOP_GUARD"
        const val ACTION_START_FOCUS = "com.example.action.START_FOCUS"
        const val ACTION_STOP_FOCUS = "com.example.action.STOP_FOCUS"
        const val EXTRA_FOCUS_TITLE = "extra_focus_title"
        const val EXTRA_FOCUS_MINUTES = "extra_focus_minutes"

        fun startGuard(context: Context) {
            val intent = Intent(context, UsageMonitorService::class.java).apply {
                action = ACTION_START_GUARD
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun startFocus(context: Context, title: String, minutes: Int) {
            val intent = Intent(context, UsageMonitorService::class.java).apply {
                action = ACTION_START_FOCUS
                putExtra(EXTRA_FOCUS_TITLE, title)
                putExtra(EXTRA_FOCUS_MINUTES, minutes)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopFocus(context: Context) {
            val intent = Intent(context, UsageMonitorService::class.java).apply {
                action = ACTION_STOP_FOCUS
            }
            context.startService(intent)
        }

        fun stopGuard(context: Context) {
            val intent = Intent(context, UsageMonitorService::class.java).apply {
                action = ACTION_STOP_GUARD
            }
            context.stopService(intent)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as StillnessApp
        val notificationHelper = app.container.notificationHelper

        when (intent?.action) {
            ACTION_START_FOCUS -> {
                val title = intent.getStringExtra(EXTRA_FOCUS_TITLE) ?: "Focus Session"
                val minutes = intent.getIntExtra(EXTRA_FOCUS_MINUTES, 25)
                FocusSessionManager.start(title, minutes)
                startForeground(
                    com.example.system.NotificationHelper.MONITOR_NOTIFICATION_ID,
                    notificationHelper.buildMonitorNotification(
                        title = "Focus Mode • $title",
                        content = "${DateUtils.formatCountdown(minutes * 60)} remaining"
                    )
                )
                ensureTimerLoop()
                ensureMonitorLoop()
            }

            ACTION_STOP_FOCUS -> {
                val previous = FocusSessionManager.stop()
                timerJob?.cancel()
                if (previous.elapsedMinutes >= 1) {
                    serviceScope.launch(Dispatchers.IO) {
                        app.container.repository.recordFocusSession(
                            title = previous.sessionTitle,
                            durationMinutes = previous.totalSeconds / 60,
                            completedMinutes = previous.elapsedMinutes,
                            startedAtMs = if (previous.startedAtMs > 0) previous.startedAtMs else System.currentTimeMillis(),
                            endedAtMs = System.currentTimeMillis(),
                            completed = false
                        )
                    }
                }
                serviceScope.launch {
                    val prefs = app.container.repository.getPreferences()
                    if (!prefs.monitoringEnabled) {
                        stopSelf()
                    } else {
                        startForeground(
                            com.example.system.NotificationHelper.MONITOR_NOTIFICATION_ID,
                            notificationHelper.buildMonitorNotification(
                                title = "Reclaim Guard Active",
                                content = "Watching app limits and curfew schedules"
                            )
                        )
                    }
                }
            }

            ACTION_STOP_GUARD -> {
                stopSelf()
            }

            else -> {
                startForeground(
                    com.example.system.NotificationHelper.MONITOR_NOTIFICATION_ID,
                    notificationHelper.buildMonitorNotification(
                        title = "Reclaim Guard Active",
                        content = "Watching app limits and curfew schedules"
                    )
                )
                ensureMonitorLoop()
            }
        }
        return START_STICKY
    }

    private fun ensureTimerLoop() {
        if (timerJob?.isActive == true) return
        val app = application as StillnessApp
        val notificationHelper = app.container.notificationHelper
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager

        timerJob = serviceScope.launch {
            while (isActive && FocusSessionManager.state.value.isRunning) {
                delay(1000L)
                val finished = FocusSessionManager.tick()
                val snapshot = FocusSessionManager.state.value
                if (finished) {
                    val totalMin = (snapshot.totalSeconds / 60).coerceAtLeast(1)
                    FocusSessionManager.stop()
                    app.container.repository.recordFocusSession(
                        title = snapshot.sessionTitle,
                        durationMinutes = totalMin,
                        completedMinutes = totalMin,
                        startedAtMs = if (snapshot.startedAtMs > 0) snapshot.startedAtMs else System.currentTimeMillis(),
                        endedAtMs = System.currentTimeMillis(),
                        completed = true
                    )
                    notificationHelper.sendUsageAlert(
                        title = "Focus Complete",
                        message = "Great work! You completed ${totalMin}m of ${snapshot.sessionTitle}."
                    )
                    val prefs = app.container.repository.getPreferences()
                    if (!prefs.monitoringEnabled) {
                        stopSelf()
                    }
                    break
                } else {
                    val statusText = if (snapshot.isPaused) {
                        "Paused • ${DateUtils.formatCountdown(snapshot.remainingSeconds)}"
                    } else {
                        "${DateUtils.formatCountdown(snapshot.remainingSeconds)} remaining"
                    }
                    manager.notify(
                        com.example.system.NotificationHelper.MONITOR_NOTIFICATION_ID,
                        notificationHelper.buildMonitorNotification(
                            title = "Focus Mode • ${snapshot.sessionTitle}",
                            content = statusText
                        )
                    )
                }
            }
        }
    }

    private fun ensureMonitorLoop() {
        if (monitorJob?.isActive == true) return
        val app = application as StillnessApp
        val repository = app.container.repository
        val notificationHelper = app.container.notificationHelper

        monitorJob = serviceScope.launch(Dispatchers.IO) {
            var tickCount = 0
            while (isActive) {
                val today = DateUtils.todayEpochDay()
                if (today != lastAlertDay) {
                    lastAlertDay = today
                    alertedPackagesToday.clear()
                    warningPackagesToday.clear()
                }

                if (repository.hasUsageStatsPermission()) {
                    if (tickCount % 6 == 0) {
                        repository.syncDeviceUsageStats()
                    }
                    val prefs = repository.getPreferences()
                    val monitored = repository.getAllMonitoredApps()
                    val rules = repository.getAllCategoryRules()
                    val usage = repository.getTodayUsage()
                    val isFocus = FocusSessionManager.state.value.isRunning && !FocusSessionManager.state.value.isPaused

                    // 80% warning check
                    if (prefs.notificationsEnabled) {
                        for (item in monitored.filter { it.isEnabled && it.dailyLimitMinutes > 0 }) {
                            val used = usage.filter { it.packageName == item.packageName }.sumOf { it.usageMinutes }
                            val ratio = used.toFloat() / item.dailyLimitMinutes.toFloat()
                            if (ratio in 0.8f..0.999f && warningPackagesToday.add(item.packageName)) {
                                val msg = "You've used ${DateUtils.formatDuration(used)} of ${DateUtils.formatDuration(item.dailyLimitMinutes)} on ${item.appName}."
                                repository.logAlert("Approaching Limit", msg, AlertType.LIMIT_WARNING)
                                notificationHelper.sendUsageAlert("Approaching Limit • ${item.appName}", msg)
                            }
                        }
                    }

                    // Foreground app blocking check
                    val fgPkg = repository.getCurrentForegroundPackage()
                    if (!fgPkg.isNullOrBlank() && fgPkg != packageName) {
                        val block = AppBlockerEngine.evaluate(
                            packageName = fgPkg,
                            isFocusModeActive = isFocus,
                            monitoredApps = monitored,
                            categoryRules = rules,
                            todayUsage = usage
                        )
                        val now = System.currentTimeMillis()
                        if (block.isBlocked && now - lastBlockedNotifyMs > 30_000L) {
                            lastBlockedNotifyMs = now
                            val reason = block.reason
                            if (reason != null && alertedPackagesToday.add("${fgPkg}_${reason.name}")) {
                                val alertType = when (reason) {
                                    com.example.data.model.BlockReasonType.CURFEW -> AlertType.CURFEW_ACTIVE
                                    else -> AlertType.LIMIT_EXCEEDED
                                }
                                repository.logAlert(
                                    title = "${block.appName}: ${reason.title}",
                                    message = block.detail,
                                    type = alertType
                                )
                            }
                            if (prefs.notificationsEnabled && reason != null) {
                                notificationHelper.sendUsageAlert(
                                    title = "${reason.title} • ${block.appName}",
                                    message = "${block.detail} Tap to open Focus Shield.",
                                    openBlockShield = true,
                                    blockedAppName = block.appName,
                                    blockedReasonTitle = reason.title,
                                    blockedDetail = block.detail
                                )
                            }
                        }
                    }
                }
                tickCount++
                delay(5000L)
            }
        }
    }

    override fun onDestroy() {
        timerJob?.cancel()
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
