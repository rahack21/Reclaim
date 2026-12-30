package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.TypeConverter
import com.example.data.model.AlertType
import com.example.data.model.AppCategory
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow

class StillnessConverters {
    @TypeConverter
    fun fromCategory(value: AppCategory): String = value.name

    @TypeConverter
    fun toCategory(value: String): AppCategory =
        runCatching { AppCategory.valueOf(value) }.getOrDefault(AppCategory.OTHER)

    @TypeConverter
    fun fromThemeMode(value: ThemeMode): String = value.name

    @TypeConverter
    fun toThemeMode(value: String): ThemeMode =
        runCatching { ThemeMode.valueOf(value) }.getOrDefault(ThemeMode.DARK)

    @TypeConverter
    fun fromAlertType(value: AlertType): String = value.name

    @TypeConverter
    fun toAlertType(value: String): AlertType =
        runCatching { AlertType.valueOf(value) }.getOrDefault(AlertType.LIMIT_WARNING)
}

@Dao
interface StillnessDao {

    // Monitored Apps
    @Query("SELECT * FROM monitored_apps ORDER BY category ASC, appName ASC")
    fun observeMonitoredApps(): Flow<List<MonitoredAppEntity>>

    @Query("SELECT * FROM monitored_apps")
    suspend fun getAllMonitoredApps(): List<MonitoredAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMonitoredApp(app: MonitoredAppEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMonitoredAppsIgnore(apps: List<MonitoredAppEntity>)

    @Delete
    suspend fun deleteMonitoredApp(app: MonitoredAppEntity)

    @Query("DELETE FROM monitored_apps WHERE packageName = :packageName")
    suspend fun deleteMonitoredAppByPackage(packageName: String)

    // Category Rules
    @Query("SELECT * FROM category_rules ORDER BY CASE category WHEN 'SOCIAL' THEN 0 WHEN 'GAMES' THEN 1 ELSE 2 END")
    fun observeCategoryRules(): Flow<List<CategoryRuleEntity>>

    @Query("SELECT * FROM category_rules")
    suspend fun getAllCategoryRules(): List<CategoryRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategoryRule(rule: CategoryRuleEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategoryRulesIgnore(rules: List<CategoryRuleEntity>)

    // Daily Usage
    @Query("SELECT * FROM daily_usage WHERE dateEpochDay = :epochDay ORDER BY usageMinutes DESC")
    fun observeUsageForDay(epochDay: Long): Flow<List<DailyUsageEntity>>

    @Query("SELECT * FROM daily_usage WHERE dateEpochDay BETWEEN :startDay AND :endDay ORDER BY dateEpochDay ASC, usageMinutes DESC")
    fun observeUsageBetween(startDay: Long, endDay: Long): Flow<List<DailyUsageEntity>>

    @Query("SELECT * FROM daily_usage WHERE dateEpochDay = :epochDay")
    suspend fun getUsageForDay(epochDay: Long): List<DailyUsageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyUsage(entries: List<DailyUsageEntity>)

    @Query("DELETE FROM daily_usage WHERE dateEpochDay < :cutoffDay")
    suspend fun pruneOldUsage(cutoffDay: Long)

    // Focus Sessions
    @Query("SELECT * FROM focus_sessions ORDER BY startedAtMs DESC LIMIT 50")
    fun observeFocusSessions(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE startedAtMs >= :sinceMs ORDER BY startedAtMs DESC")
    fun observeFocusSessionsSince(sinceMs: Long): Flow<List<FocusSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFocusSession(session: FocusSessionEntity): Long

    // Alerts
    @Query("SELECT * FROM alert_logs ORDER BY timestampMs DESC LIMIT 100")
    fun observeAlerts(): Flow<List<AlertLogEntity>>

    @Query("SELECT COUNT(*) FROM alert_logs WHERE isRead = 0")
    fun observeUnreadAlertCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: AlertLogEntity): Long

    @Query("UPDATE alert_logs SET isRead = 1 WHERE isRead = 0")
    suspend fun markAllAlertsRead()

    @Query("DELETE FROM alert_logs")
    suspend fun clearAlerts()

    // Quotes
    @Query("SELECT * FROM quotes ORDER BY id ASC")
    fun observeQuotes(): Flow<List<QuoteEntity>>

    @Query("SELECT COUNT(*) FROM quotes")
    suspend fun getQuotesCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuotes(quotes: List<QuoteEntity>)

    @Query("UPDATE quotes SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setQuoteFavorite(id: Long, isFavorite: Boolean)

    // Preferences
    @Query("SELECT * FROM app_preferences WHERE id = 1")
    fun observePreferences(): Flow<AppPreferencesEntity?>

    @Query("SELECT * FROM app_preferences WHERE id = 1")
    suspend fun getPreferences(): AppPreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreferences(prefs: AppPreferencesEntity)

    // Clear user logs
    @Query("DELETE FROM daily_usage")
    suspend fun clearDailyUsage()

    @Query("DELETE FROM focus_sessions")
    suspend fun clearFocusSessions()
}
