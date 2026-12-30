package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

object DateUtils {
    fun todayEpochDay(): Long {
        val cal = Calendar.getInstance()
        return epochDayFor(cal)
    }

    fun epochDayFor(timestampMs: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        return epochDayFor(cal)
    }

    private fun epochDayFor(cal: Calendar): Long {
        val normalized = Calendar.getInstance().apply {
            set(Calendar.YEAR, cal.get(Calendar.YEAR))
            set(Calendar.MONTH, cal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, cal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return TimeUnit.MILLISECONDS.toDays(normalized.timeInMillis)
    }

    fun startOfDayMillis(epochDay: Long): Long {
        val cal = calendarForEpochDay(epochDay).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfDayMillis(epochDay: Long): Long {
        return startOfDayMillis(epochDay) + TimeUnit.DAYS.toMillis(1) - 1L
    }

    fun calendarForEpochDay(epochDay: Long): Calendar {
        return Calendar.getInstance().apply {
            timeInMillis = TimeUnit.DAYS.toMillis(epochDay)
        }
    }

    fun dayShortLabel(epochDay: Long): String {
        val fmt = SimpleDateFormat("EEE", Locale.getDefault())
        return fmt.format(calendarForEpochDay(epochDay).time).take(3)
    }

    fun dateMonthLabel(epochDay: Long): String {
        val fmt = SimpleDateFormat("MMM d", Locale.getDefault())
        return fmt.format(calendarForEpochDay(epochDay).time)
    }

    fun formatTimestampShort(timestampMs: Long): String {
        val fmt = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
        return fmt.format(timestampMs)
    }

    fun currentMinutesFromMidnight(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun isWithinCurfew(nowMinutes: Int, startMinutes: Int, endMinutes: Int): Boolean {
        return if (startMinutes <= endMinutes) {
            nowMinutes in startMinutes until endMinutes
        } else {
            nowMinutes >= startMinutes || nowMinutes < endMinutes
        }
    }

    fun formatTimeOfDay(minutesFromMidnight: Int): String {
        val normalized = ((minutesFromMidnight % 1440) + 1440) % 1440
        val hour24 = normalized / 60
        val minute = normalized % 60
        val suffix = if (hour24 >= 12) "PM" else "AM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.getDefault(), "%d:%02d %s", hour12, minute, suffix)
    }

    fun formatDuration(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val hours = safe / 60
        val mins = safe % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }

    fun formatCountdown(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
    }
}
