package com.example.system

import com.example.data.local.CategoryRuleEntity
import com.example.data.local.DailyUsageEntity
import com.example.data.local.MonitoredAppEntity
import com.example.data.model.AppCategory
import com.example.data.model.BlockCheckResult
import com.example.data.model.BlockReasonType
import com.example.util.DateUtils

object AppBlockerEngine {

    fun evaluate(
        packageName: String,
        isFocusModeActive: Boolean,
        monitoredApps: List<MonitoredAppEntity>,
        categoryRules: List<CategoryRuleEntity>,
        todayUsage: List<DailyUsageEntity>,
        nowMinutesFromMidnight: Int = DateUtils.currentMinutesFromMidnight()
    ): BlockCheckResult {
        val monitored = monitoredApps.find { it.packageName == packageName && it.isEnabled }
            ?: return BlockCheckResult(isBlocked = false)

        val rule = categoryRules.find { it.category == monitored.category }

        // 1. Focus mode blocks monitored apps opted into focus blocking
        if (isFocusModeActive && monitored.isBlockedInFocus) {
            return BlockCheckResult(
                isBlocked = true,
                reason = BlockReasonType.FOCUS_MODE,
                appName = monitored.appName,
                detail = "${monitored.category.label} is paused during your focus session."
            )
        }

        // 2. Curfew window check
        if (rule != null && rule.curfewEnabled &&
            DateUtils.isWithinCurfew(nowMinutesFromMidnight, rule.curfewStartMinutes, rule.curfewEndMinutes)
        ) {
            return BlockCheckResult(
                isBlocked = true,
                reason = BlockReasonType.CURFEW,
                appName = monitored.appName,
                detail = "${rule.category.label} curfew: ${DateUtils.formatTimeOfDay(rule.curfewStartMinutes)} – ${DateUtils.formatTimeOfDay(rule.curfewEndMinutes)}"
            )
        }

        // 3. Per-app daily limit check
        val appUsedMinutes = todayUsage
            .filter { it.packageName == packageName }
            .sumOf { it.usageMinutes }
        if (monitored.dailyLimitMinutes > 0 && appUsedMinutes >= monitored.dailyLimitMinutes) {
            return BlockCheckResult(
                isBlocked = true,
                reason = BlockReasonType.APP_LIMIT,
                appName = monitored.appName,
                detail = "Used ${DateUtils.formatDuration(appUsedMinutes)} of ${DateUtils.formatDuration(monitored.dailyLimitMinutes)} limit today."
            )
        }

        // 4. Category daily limit check (when auto-block enabled)
        if (rule != null && rule.autoBlockEnabled && rule.dailyLimitMinutes > 0) {
            val categoryUsed = todayUsage
                .filter { it.category == monitored.category }
                .sumOf { it.usageMinutes }
            if (categoryUsed >= rule.dailyLimitMinutes) {
                return BlockCheckResult(
                    isBlocked = true,
                    reason = BlockReasonType.CATEGORY_LIMIT,
                    appName = monitored.appName,
                    detail = "${rule.category.label} reached ${DateUtils.formatDuration(categoryUsed)} / ${DateUtils.formatDuration(rule.dailyLimitMinutes)} today."
                )
            }
        }

        return BlockCheckResult(isBlocked = false, appName = monitored.appName)
    }

    fun isCategoryCurfewActive(
        category: AppCategory,
        categoryRules: List<CategoryRuleEntity>,
        nowMinutesFromMidnight: Int = DateUtils.currentMinutesFromMidnight()
    ): Boolean {
        val rule = categoryRules.find { it.category == category } ?: return false
        return rule.curfewEnabled &&
            DateUtils.isWithinCurfew(nowMinutesFromMidnight, rule.curfewStartMinutes, rule.curfewEndMinutes)
    }
}
