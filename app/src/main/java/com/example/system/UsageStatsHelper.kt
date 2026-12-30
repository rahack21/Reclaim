package com.example.system

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.example.data.local.DailyUsageEntity
import com.example.data.model.AppCategory
import com.example.data.model.InstalledAppInfo
import com.example.util.DateUtils
import java.util.concurrent.TimeUnit

class UsageStatsHelper(private val context: Context) {

    private val usageStatsManager: UsageStatsManager?
        get() = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

    private val packageManager: PackageManager
        get() = context.packageManager

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openUsageAccessSettingsIntent(): Intent {
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
    }

    fun getCurrentForegroundPackage(): String? {
        if (!hasUsageStatsPermission()) return null
        val usm = usageStatsManager ?: return null
        val end = System.currentTimeMillis()
        val start = end - TimeUnit.MINUTES.toMillis(5)
        return try {
            val events = usm.queryEvents(start, end)
            val event = UsageEvents.Event()
            var lastPackage: String? = null
            var lastTime = 0L
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val isForegroundEvent =
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                        @Suppress("DEPRECATION")
                        (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND)
                if (isForegroundEvent && event.timeStamp >= lastTime) {
                    lastTime = event.timeStamp
                    lastPackage = event.packageName
                }
            }
            lastPackage
        } catch (_: Exception) {
            null
        }
    }

    fun getUsageForEpochDay(
        epochDay: Long,
        categoryLookup: (String) -> AppCategory
    ): List<DailyUsageEntity> {
        if (!hasUsageStatsPermission()) return emptyList()
        val usm = usageStatsManager ?: return emptyList()
        val startMs = DateUtils.startOfDayMillis(epochDay)
        val nowMs = System.currentTimeMillis()
        val endMs = minOf(DateUtils.endOfDayMillis(epochDay), nowMs)
        if (endMs <= startMs) return emptyList()

        return try {
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startMs, endMs)
                ?: return emptyList()
            val merged = mutableMapOf<String, Long>()
            for (item in stats) {
                val pkg = item.packageName ?: continue
                if (pkg == context.packageName) continue
                val fgTime = item.totalTimeInForeground
                if (fgTime >= 60_000L) {
                    merged[pkg] = maxOf(merged[pkg] ?: 0L, fgTime)
                }
            }
            merged.entries
                .mapNotNull { (pkg, millis) ->
                    val minutes = TimeUnit.MILLISECONDS.toMinutes(millis).toInt()
                    if (minutes <= 0) return@mapNotNull null
                    val label = resolveAppLabel(pkg)
                    DailyUsageEntity(
                        dateEpochDay = epochDay,
                        packageName = pkg,
                        appName = label,
                        category = categoryLookup(pkg),
                        usageMinutes = minutes,
                        lastUpdatedMs = nowMs
                    )
                }
                .sortedByDescending { it.usageMinutes }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getInstalledLaunchableApps(): List<InstalledAppInfo> {
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.queryIntentActivities(intent, 0)
            }
        } catch (_: Exception) {
            emptyList()
        }

        return resolveInfos
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(packageManager)?.toString()?.trim().orEmpty()
                    .ifBlank { resolveAppLabel(pkg) }
                val category = inferCategory(pkg, info.activityInfo.applicationInfo)
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    suggestedCategory = category
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun resolveAppLabel(packageName: String): String {
        return try {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getApplicationInfo(
                    packageName,
                    PackageManager.ApplicationInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(packageName, 0)
            }
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }

    fun inferCategory(packageName: String, appInfo: ApplicationInfo? = null): AppCategory {
        val lower = packageName.lowercase()
        val socialHints = listOf(
            "instagram", "facebook", "whatsapp", "snapchat", "twitter", "musically",
            "tiktok", "reddit", "telegram", "discord", "threads", "pinterest", "linkedin",
            "youtube", "sharechat", "moj"
        )
        val gameHints = listOf(
            "game", "pubg", "bgmi", "freefire", "roblox", "supercell", "clash", "candy",
            "minecraft", "codm", "unity3d", "unreal", "mojang", "garena", "ludo", "chess"
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo != null) {
            if (appInfo.category == ApplicationInfo.CATEGORY_GAME) return AppCategory.GAMES
            if (appInfo.category == ApplicationInfo.CATEGORY_SOCIAL) return AppCategory.SOCIAL
        }
        return when {
            gameHints.any { lower.contains(it) } -> AppCategory.GAMES
            socialHints.any { lower.contains(it) } -> AppCategory.SOCIAL
            else -> AppCategory.OTHER
        }
    }
}
