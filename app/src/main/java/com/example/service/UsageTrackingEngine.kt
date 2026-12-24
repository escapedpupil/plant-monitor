package com.example.service

import android.app.KeyguardManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import com.example.util.DateUtil

data class DayPackageUsage(
    val dateKey: Int,
    val packageName: String,
    val durationMs: Long,
    val sessionCount: Int
)

/**
 * 精确「解锁亮屏 + 前台运行」事件级统计引擎。
 * 通过回放 UsageEvents 状态机，严格过滤息屏、锁屏、桌面 Launcher、系统应用及本应用自身。
 */
class UsageTrackingEngine(
    private val context: Context,
    private val classifier: AppClassifier
) {
    private val usageStatsManager: UsageStatsManager?
        get() = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

    private val powerManager: PowerManager?
        get() = context.getSystemService(Context.POWER_SERVICE) as? PowerManager

    private val keyguardManager: KeyguardManager?
        get() = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager

    /**
     * 统计指定时间窗口内所有「解锁亮屏 + 前台活跃」的 App 使用时长，并按自然日拆分。
     */
    fun queryUnlockedUsage(
        windowStartMs: Long,
        windowEndMs: Long
    ): Map<Pair<Int, String>, DayPackageUsage> {
        val manager = usageStatsManager ?: return emptyMap()
        if (windowEndMs <= windowStartMs) return emptyMap()

        val excluded = classifier.getExcludedPackages()
        val events = try {
            manager.queryEvents(windowStartMs, windowEndMs)
        } catch (_: Exception) {
            return emptyMap()
        } ?: return emptyMap()

        val accumulator = mutableMapOf<Pair<Int, String>, MutableAccum>()

        // 初始状态：默认认为亮屏且未锁屏（如果窗口内存在锁屏/息屏事件会立即校准）
        var isScreenInteractive = true
        var isUnlocked = true
        var activePackage: String? = null
        var activeStartMs: Long = 0L

        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val ts = event.timeStamp.coerceIn(windowStartMs, windowEndMs)
            val pkg = event.packageName

            when (event.eventType) {
                EVENT_SCREEN_INTERACTIVE -> {
                    isScreenInteractive = true
                }
                EVENT_SCREEN_NON_INTERACTIVE -> {
                    // 息屏瞬间结束当前会话
                    closeActiveSession(activePackage, activeStartMs, ts, excluded, accumulator)
                    activePackage = null
                    activeStartMs = 0L
                    isScreenInteractive = false
                }
                EVENT_KEYGUARD_SHOWN -> {
                    // 回到锁屏瞬间结束当前会话
                    closeActiveSession(activePackage, activeStartMs, ts, excluded, accumulator)
                    activePackage = null
                    activeStartMs = 0L
                    isUnlocked = false
                }
                EVENT_KEYGUARD_HIDDEN -> {
                    isUnlocked = true
                    if (isScreenInteractive && activePackage != null && activeStartMs == 0L) {
                        activeStartMs = ts
                    }
                }
                EVENT_ACTIVITY_RESUMED -> {
                    if (activePackage != null && activePackage != pkg) {
                        closeActiveSession(activePackage, activeStartMs, ts, excluded, accumulator)
                        activeStartMs = 0L
                    }
                    activePackage = pkg
                    activeStartMs = if (isScreenInteractive && isUnlocked) ts else 0L
                }
                EVENT_ACTIVITY_PAUSED, EVENT_ACTIVITY_STOPPED -> {
                    if (activePackage == pkg) {
                        closeActiveSession(activePackage, activeStartMs, ts, excluded, accumulator)
                        activePackage = null
                        activeStartMs = 0L
                    }
                }
                EVENT_DEVICE_SHUTDOWN -> {
                    closeActiveSession(activePackage, activeStartMs, ts, excluded, accumulator)
                    activePackage = null
                    activeStartMs = 0L
                    isScreenInteractive = false
                }
            }
        }

        // 若窗口结束时仍有应用处于当前亮屏解锁前台，结算至 windowEndMs
        val currentlyInteractive = powerManager?.isInteractive ?: false
        val currentlyLocked = keyguardManager?.isKeyguardLocked ?: false
        if (activePackage != null && activeStartMs > 0L && isScreenInteractive && isUnlocked) {
            val tailEnd = if (currentlyInteractive && !currentlyLocked) windowEndMs else activeStartMs
            closeActiveSession(activePackage, activeStartMs, tailEnd, excluded, accumulator)
        }

        return accumulator.mapValues { (key, value) ->
            DayPackageUsage(
                dateKey = key.first,
                packageName = key.second,
                durationMs = value.durationMs,
                sessionCount = value.sessionCount
            )
        }
    }

    private fun closeActiveSession(
        packageName: String?,
        startMs: Long,
        endMs: Long,
        excluded: Set<String>,
        accumulator: MutableMap<Pair<Int, String>, MutableAccum>
    ) {
        if (packageName.isNullOrBlank() || packageName in excluded) return
        if (startMs <= 0L || endMs <= startMs) return

        val rawDuration = endMs - startMs
        // 忽略极短抖动(<1s)，并对缺失息屏事件的异常长会话做保护截断(4h)
        if (rawDuration < MIN_SESSION_MS) return
        val safeEndMs = if (rawDuration > MAX_SINGLE_SESSION_MS) {
            startMs + MAX_SINGLE_SESSION_MS
        } else {
            endMs
        }

        // 跨零点拆分至对应自然日
        var cursor = startMs
        while (cursor < safeEndMs) {
            val dayKey = DateUtil.toDayKey(cursor)
            val endOfThisDay = DateUtil.endOfDayMs(dayKey)
            val sliceEnd = minOf(safeEndMs, endOfThisDay + 1L)
            val sliceDuration = (sliceEnd - cursor).coerceAtLeast(0L)
            if (sliceDuration > 0L) {
                val entryKey = dayKey to packageName
                val accum = accumulator.getOrPut(entryKey) { MutableAccum() }
                accum.durationMs += sliceDuration
                if (cursor == startMs) {
                    accum.sessionCount += 1
                }
            }
            cursor = sliceEnd
        }
    }

    private data class MutableAccum(
        var durationMs: Long = 0L,
        var sessionCount: Int = 0
    )

    companion object {
        private const val MIN_SESSION_MS = 1_000L
        private const val MAX_SINGLE_SESSION_MS = 4 * 60 * 60 * 1_000L

        // 与 UsageEvents.Event 常量保持一致，兼容低版本编译
        private val EVENT_ACTIVITY_RESUMED =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                UsageEvents.Event.ACTIVITY_RESUMED
            } else {
                @Suppress("DEPRECATION")
                UsageEvents.Event.MOVE_TO_FOREGROUND
            }

        private val EVENT_ACTIVITY_PAUSED =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                UsageEvents.Event.ACTIVITY_PAUSED
            } else {
                @Suppress("DEPRECATION")
                UsageEvents.Event.MOVE_TO_BACKGROUND
            }

        private val EVENT_ACTIVITY_STOPPED =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                UsageEvents.Event.ACTIVITY_STOPPED
            } else {
                23
            }

        private val EVENT_SCREEN_INTERACTIVE = UsageEvents.Event.SCREEN_INTERACTIVE
        private val EVENT_SCREEN_NON_INTERACTIVE = UsageEvents.Event.SCREEN_NON_INTERACTIVE
        private val EVENT_KEYGUARD_SHOWN = UsageEvents.Event.KEYGUARD_SHOWN
        private val EVENT_KEYGUARD_HIDDEN = UsageEvents.Event.KEYGUARD_HIDDEN
        private val EVENT_DEVICE_SHUTDOWN = UsageEvents.Event.DEVICE_SHUTDOWN
    }
}
