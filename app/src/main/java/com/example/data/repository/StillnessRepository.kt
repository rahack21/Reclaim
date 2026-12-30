package com.example.data.repository

import com.example.data.local.AlertLogEntity
import com.example.data.local.AppPreferencesEntity
import com.example.data.local.CategoryRuleEntity
import com.example.data.local.DailyUsageEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.MonitoredAppEntity
import com.example.data.local.QuoteEntity
import com.example.data.local.StillnessDao
import com.example.data.model.AlertType
import com.example.data.model.AppCategory
import com.example.data.model.DayReportPoint
import com.example.data.model.InstalledAppInfo
import com.example.data.model.ThemeMode
import com.example.data.model.TopAppUsage
import com.example.data.model.WeeklyReportSummary
import com.example.system.UsageStatsHelper
import com.example.util.DateUtils
import com.example.util.PinHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class StillnessRepository(
    private val dao: StillnessDao,
    private val usageStatsHelper: UsageStatsHelper
) {
    val monitoredApps: Flow<List<MonitoredAppEntity>> = dao.observeMonitoredApps()
    val categoryRules: Flow<List<CategoryRuleEntity>> = dao.observeCategoryRules()
    val focusSessions: Flow<List<FocusSessionEntity>> = dao.observeFocusSessions()
    val alerts: Flow<List<AlertLogEntity>> = dao.observeAlerts()
    val unreadAlertCount: Flow<Int> = dao.observeUnreadAlertCount()
    val quotes: Flow<List<QuoteEntity>> = dao.observeQuotes()
    val preferences: Flow<AppPreferencesEntity> = dao.observePreferences().map { it ?: AppPreferencesEntity() }

    fun observeTodayUsage(): Flow<List<DailyUsageEntity>> =
        dao.observeUsageForDay(DateUtils.todayEpochDay())

    fun observeLast7DaysUsage(): Flow<List<DailyUsageEntity>> {
        val today = DateUtils.todayEpochDay()
        return dao.observeUsageBetween(today - 6, today)
    }

    suspend fun getAllMonitoredApps(): List<MonitoredAppEntity> = dao.getAllMonitoredApps()
    suspend fun getAllCategoryRules(): List<CategoryRuleEntity> = dao.getAllCategoryRules()
    suspend fun getTodayUsage(): List<DailyUsageEntity> = dao.getUsageForDay(DateUtils.todayEpochDay())
    suspend fun getPreferences(): AppPreferencesEntity = dao.getPreferences() ?: AppPreferencesEntity()

    fun hasUsageStatsPermission(): Boolean = usageStatsHelper.hasUsageStatsPermission()
    fun getCurrentForegroundPackage(): String? = usageStatsHelper.getCurrentForegroundPackage()

    suspend fun loadInstalledApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        usageStatsHelper.getInstalledLaunchableApps()
    }

    suspend fun syncDeviceUsageStats(): Boolean = withContext(Dispatchers.IO) {
        if (!usageStatsHelper.hasUsageStatsPermission()) return@withContext false

        val monitoredMap = dao.getAllMonitoredApps().associateBy { it.packageName }
        val categoryLookup: (String) -> AppCategory = { pkg ->
            monitoredMap[pkg]?.category ?: usageStatsHelper.inferCategory(pkg)
        }

        val today = DateUtils.todayEpochDay()
        for (day in (today - 6)..today) {
            val dayStats = usageStatsHelper.getUsageForEpochDay(day, categoryLookup)
            if (dayStats.isNotEmpty()) {
                dao.upsertDailyUsage(dayStats)
            }
        }
        dao.pruneOldUsage(today - 30)
        updateStreakIfEligible()
        true
    }

    suspend fun upsertMonitoredApp(app: MonitoredAppEntity) {
        dao.upsertMonitoredApp(app)
    }

    suspend fun deleteMonitoredApp(packageName: String) {
        dao.deleteMonitoredAppByPackage(packageName)
    }

    suspend fun upsertCategoryRule(rule: CategoryRuleEntity) {
        dao.upsertCategoryRule(rule)
    }

    suspend fun recordFocusSession(
        title: String,
        durationMinutes: Int,
        completedMinutes: Int,
        startedAtMs: Long,
        endedAtMs: Long,
        completed: Boolean
    ) {
        dao.insertFocusSession(
            FocusSessionEntity(
                title = title,
                durationMinutes = durationMinutes,
                completedMinutes = completedMinutes,
                startedAtMs = startedAtMs,
                endedAtMs = endedAtMs,
                completed = completed
            )
        )
        if (completed) {
            logAlert(
                title = "Focus Session Complete",
                message = "You stayed focused for $completedMinutes min during \"$title\".",
                type = AlertType.FOCUS_COMPLETE
            )
            updateStreakIfEligible()
        }
    }

    suspend fun logAlert(title: String, message: String, type: AlertType) {
        dao.insertAlert(
            AlertLogEntity(
                title = title,
                message = message,
                type = type,
                timestampMs = System.currentTimeMillis(),
                isRead = false
            )
        )
    }

    suspend fun markAllAlertsRead() = dao.markAllAlertsRead()
    suspend fun clearAlerts() = dao.clearAlerts()

    suspend fun toggleQuoteFavorite(quote: QuoteEntity) {
        dao.setQuoteFavorite(quote.id, !quote.isFavorite)
    }

    suspend fun updateThemeMode(themeMode: ThemeMode) {
        val current = getPreferences()
        dao.upsertPreferences(current.copy(themeMode = themeMode))
    }

    suspend fun updateGlobalDailyLimit(minutes: Int) {
        val current = getPreferences()
        dao.upsertPreferences(current.copy(globalDailyLimitMinutes = minutes.coerceIn(30, 720)))
    }

    suspend fun updateStrictMode(enabled: Boolean) {
        val current = getPreferences()
        dao.upsertPreferences(current.copy(strictMode = enabled))
    }

    suspend fun updateNotificationsEnabled(enabled: Boolean) {
        val current = getPreferences()
        dao.upsertPreferences(current.copy(notificationsEnabled = enabled))
    }

    suspend fun updateMonitoringEnabled(enabled: Boolean) {
        val current = getPreferences()
        dao.upsertPreferences(current.copy(monitoringEnabled = enabled))
    }

    suspend fun setPin(pin: String) {
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.hashPin(pin, salt)
        val current = getPreferences()
        dao.upsertPreferences(current.copy(pinHash = hash, pinSalt = salt))
    }

    suspend fun clearPin() {
        val current = getPreferences()
        dao.upsertPreferences(current.copy(pinHash = null, pinSalt = null))
    }

    suspend fun verifyPin(pin: String): Boolean {
        val current = getPreferences()
        return PinHasher.verify(pin, current.pinSalt, current.pinHash)
    }

    suspend fun resetAllLogsAndStats() {
        dao.clearDailyUsage()
        dao.clearFocusSessions()
        dao.clearAlerts()
        val prefs = getPreferences()
        dao.upsertPreferences(prefs.copy(currentStreakDays = 0, lastStreakEpochDay = 0L))
    }

    private suspend fun updateStreakIfEligible() {
        val prefs = getPreferences()
        val today = DateUtils.todayEpochDay()
        if (prefs.lastStreakEpochDay == today) return

        val todayUsage = dao.getUsageForDay(today).sumOf { it.usageMinutes }
        val hasActivity = todayUsage > 0
        if (hasActivity && todayUsage <= prefs.globalDailyLimitMinutes) {
            val nextStreak = if (prefs.lastStreakEpochDay == today - 1) prefs.currentStreakDays + 1 else 1
            dao.upsertPreferences(
                prefs.copy(
                    currentStreakDays = nextStreak,
                    lastStreakEpochDay = today
                )
            )
        }
    }

    fun buildWeeklyReport(
        usageEntries: List<DailyUsageEntity>,
        sessions: List<FocusSessionEntity>,
        monitoredApps: List<MonitoredAppEntity>,
        goalMinutes: Int
    ): WeeklyReportSummary {
        val today = DateUtils.todayEpochDay()
        val dayRange = ((today - 6)..today).toList()

        val usageByDay = usageEntries.groupBy { it.dateEpochDay }
        val focusByDay = sessions.groupBy { DateUtils.epochDayFor(it.startedAtMs) }

        val points = dayRange.map { day ->
            val items = usageByDay[day].orEmpty()
            val social = items.filter { it.category == AppCategory.SOCIAL }.sumOf { it.usageMinutes }
            val games = items.filter { it.category == AppCategory.GAMES }.sumOf { it.usageMinutes }
            val other = items.filter { it.category == AppCategory.OTHER }.sumOf { it.usageMinutes }
            val focus = focusByDay[day].orEmpty().sumOf { it.completedMinutes }
            DayReportPoint(
                epochDay = day,
                dayShort = DateUtils.dayShortLabel(day),
                dateLabel = DateUtils.dateMonthLabel(day),
                totalMinutes = social + games + other,
                socialMinutes = social,
                gamesMinutes = games,
                otherMinutes = other,
                focusMinutes = focus
            )
        }

        val totalScreen = points.sumOf { it.totalMinutes }
        val activeDays = points.count { it.totalMinutes > 0 }.coerceAtLeast(1)
        val totalFocus = points.sumOf { it.focusMinutes }
        val weekStartMs = DateUtils.startOfDayMillis(today - 6)
        val completedSessions = sessions.count { it.completed && it.startedAtMs >= weekStartMs }

        val limitMap = monitoredApps.associateBy { it.packageName }
        val topApps = usageEntries
            .groupBy { it.packageName }
            .map { (pkg, rows) ->
                val sample = rows.first()
                TopAppUsage(
                    packageName = pkg,
                    appName = sample.appName,
                    category = sample.category,
                    usedMinutes = rows.sumOf { it.usageMinutes },
                    limitMinutes = limitMap[pkg]?.dailyLimitMinutes?.takeIf { it > 0 }
                )
            }
            .sortedByDescending { it.usedMinutes }
            .take(6)

        val daysUnderGoal = points.count { it.totalMinutes in 1..goalMinutes }

        return WeeklyReportSummary(
            days = points,
            totalScreenMinutes = totalScreen,
            averageDailyMinutes = totalScreen / activeDays,
            totalFocusMinutes = totalFocus,
            completedSessions = completedSessions,
            socialMinutes = points.sumOf { it.socialMinutes },
            gamesMinutes = points.sumOf { it.gamesMinutes },
            otherMinutes = points.sumOf { it.otherMinutes },
            topApps = topApps,
            daysUnderGoal = daysUnderGoal,
            goalMinutes = goalMinutes
        )
    }
}
