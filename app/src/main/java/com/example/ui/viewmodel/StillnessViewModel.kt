package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.StillnessApp
import com.example.data.local.AlertLogEntity
import com.example.data.local.AppPreferencesEntity
import com.example.data.local.CategoryRuleEntity
import com.example.data.local.DailyUsageEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.MonitoredAppEntity
import com.example.data.local.QuoteEntity
import com.example.data.model.AppCategory
import com.example.data.model.CategoryUsageSummary
import com.example.data.model.InstalledAppInfo
import com.example.data.model.ThemeMode
import com.example.data.model.TopAppUsage
import com.example.data.model.WeeklyReportSummary
import com.example.service.ActiveFocusState
import com.example.service.FocusSessionManager
import com.example.service.UsageMonitorService
import com.example.system.AppBlockerEngine
import com.example.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StillnessUiState(
    val preferences: AppPreferencesEntity = AppPreferencesEntity(),
    val categoryRules: List<CategoryRuleEntity> = emptyList(),
    val monitoredApps: List<MonitoredAppEntity> = emptyList(),
    val todayUsage: List<DailyUsageEntity> = emptyList(),
    val focusSessions: List<FocusSessionEntity> = emptyList(),
    val alerts: List<AlertLogEntity> = emptyList(),
    val unreadAlertCount: Int = 0,
    val quotes: List<QuoteEntity> = emptyList(),
    val activeQuoteIndex: Int = 0,
    val activeFocus: ActiveFocusState = ActiveFocusState(),
    val weeklyReport: WeeklyReportSummary = WeeklyReportSummary(
        days = emptyList(),
        totalScreenMinutes = 0,
        averageDailyMinutes = 0,
        totalFocusMinutes = 0,
        completedSessions = 0,
        socialMinutes = 0,
        gamesMinutes = 0,
        otherMinutes = 0,
        topApps = emptyList(),
        daysUnderGoal = 0,
        goalMinutes = 180
    ),
    val hasUsagePermission: Boolean = false,
    val hasNotificationPermission: Boolean = false,
    val isRefreshingUsage: Boolean = false
) {
    val totalTodayMinutes: Int
        get() = todayUsage.sumOf { it.usageMinutes }

    val todayFocusMinutes: Int
        get() {
            val today = DateUtils.todayEpochDay()
            return focusSessions
                .filter { DateUtils.epochDayFor(it.startedAtMs) == today }
                .sumOf { it.completedMinutes }
        }

    val currentQuote: QuoteEntity?
        get() = if (quotes.isEmpty()) null else quotes[activeQuoteIndex.mod(quotes.size)]

    val categorySummaries: List<CategoryUsageSummary>
        get() = AppCategory.entries.map { cat ->
            val rule = categoryRules.find { it.category == cat }
            val used = todayUsage.filter { it.category == cat }.sumOf { it.usageMinutes }
            val count = monitoredApps.count { it.category == cat && it.isEnabled }
            CategoryUsageSummary(
                category = cat,
                usedMinutes = used,
                limitMinutes = rule?.dailyLimitMinutes ?: 60,
                appCount = count,
                curfewActive = AppBlockerEngine.isCategoryCurfewActive(cat, categoryRules),
                autoBlockEnabled = rule?.autoBlockEnabled ?: true
            )
        }

    val todayTopApps: List<TopAppUsage>
        get() {
            val limitMap = monitoredApps.associateBy { it.packageName }
            return todayUsage
                .sortedByDescending { it.usageMinutes }
                .take(5)
                .map {
                    TopAppUsage(
                        packageName = it.packageName,
                        appName = it.appName,
                        category = it.category,
                        usedMinutes = it.usageMinutes,
                        limitMinutes = limitMap[it.packageName]?.dailyLimitMinutes?.takeIf { l -> l > 0 }
                    )
                }
        }
}

class StillnessViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as StillnessApp
    private val repository = app.container.repository
    private val usageStatsHelper = app.container.usageStatsHelper
    private val notificationHelper = app.container.notificationHelper

    private val _activeQuoteIndex = MutableStateFlow(0)
    private val _hasUsagePermission = MutableStateFlow(usageStatsHelper.hasUsageStatsPermission())
    private val _hasNotificationPermission = MutableStateFlow(notificationHelper.hasNotificationPermission())
    private val _isRefreshingUsage = MutableStateFlow(false)
    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps

    private val _messageEvent = MutableStateFlow<String?>(null)
    val messageEvent: StateFlow<String?> = _messageEvent

    private data class CoreData(
        val prefs: AppPreferencesEntity,
        val rules: List<CategoryRuleEntity>,
        val apps: List<MonitoredAppEntity>,
        val todayUsage: List<DailyUsageEntity>,
        val weekUsage: List<DailyUsageEntity>
    )

    private data class SecondaryData(
        val sessions: List<FocusSessionEntity>,
        val alerts: List<AlertLogEntity>,
        val unread: Int,
        val quotes: List<QuoteEntity>,
        val focusState: ActiveFocusState
    )

    private val coreFlow = combine(
        repository.preferences,
        repository.categoryRules,
        repository.monitoredApps,
        repository.observeTodayUsage(),
        repository.observeLast7DaysUsage()
    ) { prefs, rules, apps, today, week ->
        CoreData(prefs, rules, apps, today, week)
    }

    private val secondaryFlow = combine(
        repository.focusSessions,
        repository.alerts,
        repository.unreadAlertCount,
        repository.quotes,
        FocusSessionManager.state
    ) { sessions, alerts, unread, quotes, focusState ->
        SecondaryData(sessions, alerts, unread, quotes, focusState)
    }

    private data class MetaData(
        val quoteIdx: Int,
        val hasUsage: Boolean,
        val hasNotif: Boolean,
        val refreshing: Boolean
    )

    private val metaFlow = combine(
        _activeQuoteIndex,
        _hasUsagePermission,
        _hasNotificationPermission,
        _isRefreshingUsage
    ) { quoteIdx, hasUsage, hasNotif, refreshing ->
        MetaData(quoteIdx, hasUsage, hasNotif, refreshing)
    }

    val uiState: StateFlow<StillnessUiState> = combine(
        coreFlow,
        secondaryFlow,
        metaFlow
    ) { core, sec, meta ->
        val quoteIdx = meta.quoteIdx
        val hasUsage = meta.hasUsage
        val hasNotif = meta.hasNotif
        val refreshing = meta.refreshing

        val report = repository.buildWeeklyReport(
            usageEntries = core.weekUsage,
            sessions = sec.sessions,
            monitoredApps = core.apps,
            goalMinutes = core.prefs.globalDailyLimitMinutes
        )

        StillnessUiState(
            preferences = core.prefs,
            categoryRules = core.rules,
            monitoredApps = core.apps,
            todayUsage = core.todayUsage,
            focusSessions = sec.sessions,
            alerts = sec.alerts,
            unreadAlertCount = sec.unread,
            quotes = sec.quotes,
            activeQuoteIndex = quoteIdx,
            activeFocus = sec.focusState,
            weeklyReport = report,
            hasUsagePermission = hasUsage,
            hasNotificationPermission = hasNotif,
            isRefreshingUsage = refreshing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StillnessUiState()
    )

    init {
        refreshPermissionsAndSync()
        loadInstalledApps()
    }

    fun clearMessage() {
        _messageEvent.value = null
    }

    fun refreshPermissionsAndSync() {
        val usageGranted = usageStatsHelper.hasUsageStatsPermission()
        val notifGranted = notificationHelper.hasNotificationPermission()
        _hasUsagePermission.value = usageGranted
        _hasNotificationPermission.value = notifGranted

        if (usageGranted) {
            viewModelScope.launch {
                _isRefreshingUsage.value = true
                repository.syncDeviceUsageStats()
                _isRefreshingUsage.value = false
            }
        }
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        _hasNotificationPermission.value = granted
    }

    fun openUsageAccessSettings(): Intent = usageStatsHelper.openUsageAccessSettingsIntent()

    fun loadInstalledApps() {
        viewModelScope.launch {
            _installedApps.value = repository.loadInstalledApps()
        }
    }

    fun shuffleQuote() {
        val total = uiState.value.quotes.size
        if (total > 1) {
            _activeQuoteIndex.value = (_activeQuoteIndex.value + 1) % total
        }
    }

    fun toggleFavoriteQuote(quote: QuoteEntity) {
        viewModelScope.launch {
            repository.toggleQuoteFavorite(quote)
        }
    }

    fun updateCategoryRule(rule: CategoryRuleEntity) {
        viewModelScope.launch {
            repository.upsertCategoryRule(rule)
        }
    }

    fun upsertMonitoredApp(appEntity: MonitoredAppEntity) {
        viewModelScope.launch {
            repository.upsertMonitoredApp(appEntity)
            _messageEvent.value = "Saved rule for ${appEntity.appName}"
        }
    }

    fun removeMonitoredApp(packageName: String) {
        viewModelScope.launch {
            repository.deleteMonitoredApp(packageName)
            _messageEvent.value = "Removed app from monitor list"
        }
    }

    fun selectFocusDuration(title: String, minutes: Int) {
        FocusSessionManager.selectDuration(title, minutes)
    }

    fun startFocusSession(title: String, minutes: Int) {
        runCatching {
            UsageMonitorService.startFocus(getApplication(), title, minutes)
        }.onFailure {
            FocusSessionManager.start(title, minutes)
        }
        _messageEvent.value = "Focus Mode started for ${minutes}m"
    }

    fun togglePauseFocus() {
        if (FocusSessionManager.state.value.isPaused) {
            FocusSessionManager.resume()
        } else {
            FocusSessionManager.pause()
        }
    }

    fun stopFocusSession() {
        val prev = FocusSessionManager.state.value
        runCatching {
            UsageMonitorService.stopFocus(getApplication())
        }.onFailure {
            FocusSessionManager.stop()
        }
        if (prev.elapsedMinutes >= 1) {
            _messageEvent.value = "Session saved (${prev.elapsedMinutes}m focused)"
        }
    }

    fun markAllAlertsRead() {
        viewModelScope.launch { repository.markAllAlertsRead() }
    }

    fun clearAlerts() {
        viewModelScope.launch { repository.clearAlerts() }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.updateThemeMode(mode) }
    }

    fun setGlobalDailyLimit(minutes: Int) {
        viewModelScope.launch { repository.updateGlobalDailyLimit(minutes) }
    }

    fun setStrictMode(enabled: Boolean) {
        viewModelScope.launch { repository.updateStrictMode(enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updateNotificationsEnabled(enabled) }
    }

    fun setMonitoringEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateMonitoringEnabled(enabled)
            runCatching {
                if (enabled) {
                    UsageMonitorService.startGuard(getApplication())
                } else if (!FocusSessionManager.state.value.isRunning) {
                    UsageMonitorService.stopGuard(getApplication())
                }
            }
        }
    }

    fun setSettingsPin(pin: String) {
        viewModelScope.launch {
            repository.setPin(pin)
            _messageEvent.value = "Settings PIN enabled"
        }
    }

    fun clearSettingsPin() {
        viewModelScope.launch {
            repository.clearPin()
            _messageEvent.value = "Settings PIN removed"
        }
    }

    suspend fun verifyPin(pin: String): Boolean = repository.verifyPin(pin)

    fun resetLocalData() {
        viewModelScope.launch {
            repository.resetAllLogsAndStats()
            _messageEvent.value = "Local usage history cleared"
        }
    }

    fun buildShareReportText(): String {
        val report = uiState.value.weeklyReport
        val topLine = if (report.topApps.isEmpty()) {
            "No app usage tracked yet."
        } else {
            report.topApps.take(3).joinToString("\n") {
                "• ${it.appName}: ${DateUtils.formatDuration(it.usedMinutes)}"
            }
        }
        return """
            Reclaim — Weekly Digital Wellbeing Report
            Total Screen Time: ${DateUtils.formatDuration(report.totalScreenMinutes)}
            Daily Average: ${DateUtils.formatDuration(report.averageDailyMinutes)}
            Focus Time Completed: ${DateUtils.formatDuration(report.totalFocusMinutes)} (${report.completedSessions} sessions)
            Days Under Goal (${DateUtils.formatDuration(report.goalMinutes)}): ${report.daysUnderGoal}/7

            Category Breakdown:
            • Social Media: ${DateUtils.formatDuration(report.socialMinutes)}
            • Games: ${DateUtils.formatDuration(report.gamesMinutes)}
            • Other Apps: ${DateUtils.formatDuration(report.otherMinutes)}

            Top Apps:
            $topLine
        """.trimIndent()
    }
}
