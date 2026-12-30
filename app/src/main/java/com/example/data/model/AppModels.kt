package com.example.data.model

enum class AppCategory(val label: String, val shortLabel: String) {
    SOCIAL("Social Media", "Social"),
    GAMES("Games", "Games"),
    OTHER("Other Apps", "Other")
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class FocusPreset(val label: String, val minutes: Int, val subtitle: String) {
    POMODORO("Pomodoro", 25, "Quick sprint"),
    DEEP_WORK("Deep Work", 45, "Uninterrupted flow"),
    STUDY("Study", 60, "Extended focus"),
    CUSTOM("Custom", 30, "Your own pace")
}

enum class AlertType {
    LIMIT_WARNING,
    LIMIT_EXCEEDED,
    CURFEW_ACTIVE,
    FOCUS_COMPLETE,
    STREAK
}

enum class BlockReasonType(val title: String, val subtitle: String) {
    FOCUS_MODE("Focus Mode Active", "This distraction is paused while you focus."),
    APP_LIMIT("Daily App Limit Reached", "You have reached today's time limit for this app."),
    CATEGORY_LIMIT("Category Limit Reached", "Today's allowance for this category is used up."),
    CURFEW("Curfew Hours Active", "Wind down — this app is blocked during curfew.")
}

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val suggestedCategory: AppCategory
)

data class DayReportPoint(
    val epochDay: Long,
    val dayShort: String,
    val dateLabel: String,
    val totalMinutes: Int,
    val socialMinutes: Int,
    val gamesMinutes: Int,
    val otherMinutes: Int,
    val focusMinutes: Int
)

data class CategoryUsageSummary(
    val category: AppCategory,
    val usedMinutes: Int,
    val limitMinutes: Int,
    val appCount: Int,
    val curfewActive: Boolean,
    val autoBlockEnabled: Boolean
)

data class TopAppUsage(
    val packageName: String,
    val appName: String,
    val category: AppCategory,
    val usedMinutes: Int,
    val limitMinutes: Int?
)

data class WeeklyReportSummary(
    val days: List<DayReportPoint>,
    val totalScreenMinutes: Int,
    val averageDailyMinutes: Int,
    val totalFocusMinutes: Int,
    val completedSessions: Int,
    val socialMinutes: Int,
    val gamesMinutes: Int,
    val otherMinutes: Int,
    val topApps: List<TopAppUsage>,
    val daysUnderGoal: Int,
    val goalMinutes: Int
)

data class BlockCheckResult(
    val isBlocked: Boolean,
    val reason: BlockReasonType? = null,
    val appName: String = "",
    val detail: String = ""
)
