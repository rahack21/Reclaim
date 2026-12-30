package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.AlertType
import com.example.data.model.AppCategory
import com.example.data.model.ThemeMode

@Entity(tableName = "monitored_apps")
data class MonitoredAppEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val category: AppCategory,
    val dailyLimitMinutes: Int, // 0 means inherit category limit only
    val isBlockedInFocus: Boolean = true,
    val isCustomAdded: Boolean = false,
    val isEnabled: Boolean = true
)

@Entity(tableName = "category_rules")
data class CategoryRuleEntity(
    @PrimaryKey val category: AppCategory,
    val dailyLimitMinutes: Int,
    val curfewEnabled: Boolean,
    val curfewStartMinutes: Int, // minutes from midnight, e.g. 22:30 = 1350
    val curfewEndMinutes: Int,   // minutes from midnight, e.g. 07:00 = 420
    val autoBlockEnabled: Boolean = true
)

@Entity(
    tableName = "daily_usage",
    primaryKeys = ["dateEpochDay", "packageName"],
    indices = [Index("dateEpochDay"), Index("category")]
)
data class DailyUsageEntity(
    val dateEpochDay: Long,
    val packageName: String,
    val appName: String,
    val category: AppCategory,
    val usageMinutes: Int,
    val lastUpdatedMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val durationMinutes: Int,
    val completedMinutes: Int,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val completed: Boolean
)

@Entity(tableName = "alert_logs")
data class AlertLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val message: String,
    val type: AlertType,
    val timestampMs: Long = System.currentTimeMillis(),
    val isRead: Boolean = false
)

@Entity(tableName = "quotes")
data class QuoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val author: String,
    val tag: String,
    val isFavorite: Boolean = false
)

@Entity(tableName = "app_preferences")
data class AppPreferencesEntity(
    @PrimaryKey val id: Int = 1,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val globalDailyLimitMinutes: Int = 180,
    val strictMode: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val monitoringEnabled: Boolean = true,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val currentStreakDays: Int = 0,
    val lastStreakEpochDay: Long = 0L,
    val userGreetingName: String = ""
)
