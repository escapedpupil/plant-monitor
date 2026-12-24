package com.example.util

import java.util.Calendar
import java.util.Locale

/**
 * 兼容 minSdk 24 的本地日期工具（避免依赖 API 26 java.time）。
 * 使用 YYYYMMDD 整数作为稳定、可排序的日键值，避免时区夏令时漂移。
 */
object DateUtil {
    fun toDayKey(timestampMs: Long): Int {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestampMs
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return year * 10000 + month * 100 + day
    }

    fun todayKey(nowMs: Long = System.currentTimeMillis()): Int = toDayKey(nowMs)

    fun startOfDayMs(dayKey: Int): Long {
        val cal = calendarFromDayKey(dayKey)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun endOfDayMs(dayKey: Int): Long {
        val cal = calendarFromDayKey(dayKey)
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        return cal.timeInMillis
    }

    fun shiftDayKey(dayKey: Int, offsetDays: Int): Int {
        val cal = calendarFromDayKey(dayKey)
        cal.add(Calendar.DAY_OF_YEAR, offsetDays)
        return toDayKey(cal.timeInMillis)
    }

    fun startOfMonthDayKey(dayKey: Int): Int {
        return (dayKey / 100) * 100 + 1
    }

    fun daysBetweenInclusive(startDayKey: Int, endDayKey: Int): List<Int> {
        if (startDayKey > endDayKey) return emptyList()
        val result = mutableListOf<Int>()
        var cursor = startDayKey
        var safety = 0
        while (cursor <= endDayKey && safety < 400) {
            result.add(cursor)
            cursor = shiftDayKey(cursor, 1)
            safety++
        }
        return result
    }

    fun formatShortDate(dayKey: Int): String {
        val month = (dayKey / 100) % 100
        val day = dayKey % 100
        return "${month}月${day}日"
    }

    fun formatAxisDate(dayKey: Int): String {
        val month = (dayKey / 100) % 100
        val day = dayKey % 100
        return "$month/$day"
    }

    fun formatMonthLabel(dayKey: Int): String {
        val year = dayKey / 10000
        val month = (dayKey / 100) % 100
        return "${year}年${month}月"
    }

    fun formatWeekday(dayKey: Int): String {
        val cal = calendarFromDayKey(dayKey)
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "周一"
            Calendar.TUESDAY -> "周二"
            Calendar.WEDNESDAY -> "周三"
            Calendar.THURSDAY -> "周四"
            Calendar.FRIDAY -> "周五"
            Calendar.SATURDAY -> "周六"
            else -> "周日"
        }
    }

    fun currentHour(nowMs: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance()
        cal.timeInMillis = nowMs
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    fun isInDndWindow(hour: Int, dndStartHour: Int, dndEndHour: Int): Boolean {
        if (dndStartHour == dndEndHour) return false
        return if (dndStartHour < dndEndHour) {
            hour in dndStartHour until dndEndHour
        } else {
            hour >= dndStartHour || hour < dndEndHour
        }
    }

    private fun calendarFromDayKey(dayKey: Int): Calendar {
        val year = dayKey / 10000
        val month = ((dayKey / 100) % 100) - 1
        val day = dayKey % 100
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    fun formatDurationMs(durationMs: Long): String {
        val totalMinutes = (durationMs / 60_000L).coerceAtLeast(0L)
        return formatMinutes(totalMinutes)
    }

    fun formatMinutes(totalMinutes: Long): String {
        if (totalMinutes < 60L) return "${totalMinutes} 分钟"
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return if (mins == 0L) "${hours} 小时" else "${hours} 小时 ${mins} 分钟"
    }

    fun formatDurationCompact(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        if (totalSeconds < 60L) return "${totalSeconds}s"
        val totalMinutes = totalSeconds / 60L
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return if (hours == 0L) "${mins}m" else String.format(Locale.US, "%dh %02dm", hours, mins)
    }

    fun formatHourLabel(hour: Int): String = String.format(Locale.US, "%02d:00", hour)

    fun dayGreeting(nowMs: Long = System.currentTimeMillis()): String {
        return when (currentHour(nowMs)) {
            in 5..10 -> "早安，晨光正好"
            in 11..13 -> "午安，歇一歇眼睛"
            in 14..17 -> "午后，微风拂叶"
            in 18..22 -> "晚上好，静享此刻"
            else -> "夜深了，早点休息"
        }
    }
}
