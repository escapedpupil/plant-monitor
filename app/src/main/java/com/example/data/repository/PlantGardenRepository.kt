package com.example.data.repository

import android.content.Context
import android.graphics.drawable.Drawable
import com.example.data.local.AppCategoryEntity
import com.example.data.local.DailyAppUsageEntity
import com.example.data.local.GoalSettings
import com.example.data.local.GrowthDiaryEntity
import com.example.data.local.PlantProfileEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.ZhiYuDatabase
import com.example.data.model.AppCategory
import com.example.data.model.DiaryEntryType
import com.example.data.model.PlantStage
import com.example.data.model.ThemeMode
import com.example.service.AppClassifier
import com.example.service.NotificationHelper
import com.example.service.UsagePermissionHelper
import com.example.service.UsageTrackingEngine
import com.example.util.DateUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class SyncOutcome(
    val deltaMs: Long,
    val dominantDeltaCategory: AppCategory?,
    val stageUpTo: PlantStage?,
    val permissionGranted: Boolean
)

/**
 * 「植屿」单一可信数据源：整合本地 Room 数据库、DataStore 偏好、
 * 解锁亮屏精确统计引擎、自动分类器与离线通知提醒。
 */
class PlantGardenRepository(
    private val context: Context,
    private val database: ZhiYuDatabase,
    private val settingsStore: SettingsDataStore
) {
    private val categoryDao = database.appCategoryDao()
    private val usageDao = database.dailyUsageDao()
    private val profileDao = database.plantProfileDao()
    private val diaryDao = database.growthDiaryDao()

    val classifier = AppClassifier(context)
    private val trackingEngine = UsageTrackingEngine(context, classifier)
    private val syncMutex = Mutex()

    val settingsFlow: Flow<GoalSettings> = settingsStore.settingsFlow

    val plantProfileFlow: Flow<PlantProfileEntity> = profileDao.observeProfile().map {
        it ?: PlantProfileEntity()
    }

    val allAppCategoriesFlow: Flow<List<AppCategoryEntity>> = categoryDao.observeAll()

    val diaryEntriesFlow: Flow<List<GrowthDiaryEntity>> = diaryDao.observeAll()

    fun observeUsageForDay(dayKey: Int): Flow<List<DailyAppUsageEntity>> =
        usageDao.observeForDay(dayKey)

    fun observeUsageRange(startKey: Int, endKey: Int): Flow<List<DailyAppUsageEntity>> =
        usageDao.observeRange(startKey, endKey)

    fun hasUsagePermission(): Boolean = UsagePermissionHelper.hasUsageStatsPermission(context)

    fun hasNotificationPermission(): Boolean = UsagePermissionHelper.hasNotificationPermission(context)

    fun loadAppIcon(packageName: String): Drawable? = classifier.loadAppIcon(packageName)

    suspend fun ensureInitialized() = withContext(Dispatchers.IO) {
        if (profileDao.getProfile() == null) {
            val now = System.currentTimeMillis()
            val today = DateUtil.todayKey(now)
            profileDao.upsert(PlantProfileEntity(plantedAt = now))
            diaryDao.upsert(
                GrowthDiaryEntity(
                    dateKey = today,
                    typeId = DiaryEntryType.MILESTONE.id,
                    title = "种下了第一颗种子「小屿」",
                    summary = "在这里，每一次解锁后的学习、交流、观影、游玩与阅读都不会被扣分，只会成为不同的生长途径，陪它安静长大。",
                    dominantCategoryId = null,
                    totalMinutes = 0L,
                    uniqueKey = "milestone_planted",
                    createdAt = now
                )
            )
        }
    }

    /**
     * 自动同步近 N 天（含今日）的解锁亮屏前台使用事件，并实时结算植物经验值与成长日记。
     */
    suspend fun syncUsageAndSettle(lookbackDays: Int = 7): SyncOutcome =
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                ensureInitialized()
                if (!hasUsagePermission()) {
                    return@withLock SyncOutcome(0L, null, null, permissionGranted = false)
                }

                val nowMs = System.currentTimeMillis()
                val todayKey = DateUtil.todayKey(nowMs)
                val existingCategories = refreshAppCatalog()
                val previousProfile = profileDao.getProfile() ?: PlantProfileEntity(plantedAt = nowMs)
                val prevStage = PlantStage.fromXp(previousProfile.totalXp)
                val prevByCategory = AppCategory.entries.associateWith { previousProfile.msForCategory(it) }

                val startDayKey = DateUtil.shiftDayKey(todayKey, -(lookbackDays - 1).coerceAtLeast(0))
                val windowStartMs = DateUtil.startOfDayMs(startDayKey)
                val tracked = trackingEngine.queryUnlockedUsage(windowStartMs, nowMs)

                // 按天更新使用记录，保留较高或最新精确值，确保重算幂等无重复累加
                val affectedDays = tracked.values.map { it.dateKey }.toSet()
                val toUpsert = mutableListOf<DailyAppUsageEntity>()

                for (day in affectedDays) {
                    val dayEntries = tracked.values.filter { it.dateKey == day }
                    for (item in dayEntries) {
                        val catEntity = existingCategories[item.packageName]
                            ?: classifier.classifyPackage(item.packageName).let { classified ->
                                AppCategoryEntity(
                                    packageName = classified.packageName,
                                    appLabel = classified.appLabel,
                                    categoryId = classified.category.id,
                                    isManual = false,
                                    isUnconfirmed = classified.isUnconfirmed,
                                    updatedAt = nowMs
                                ).also { categoryDao.upsert(it) }
                            }
                        toUpsert.add(
                            DailyAppUsageEntity(
                                dateKey = day,
                                packageName = item.packageName,
                                appLabel = catEntity.appLabel,
                                categoryId = catEntity.categoryId,
                                durationMs = item.durationMs,
                                sessionCount = item.sessionCount,
                                lastUpdatedAt = nowMs
                            )
                        )
                    }
                }
                if (toUpsert.isNotEmpty()) {
                    usageDao.upsertAll(toUpsert)
                }

                // 由全量每日明细重建单株植物五维经验，保证重分类与多次同步绝对幂等且不扣减
                val updatedProfile = recalculatePlantProfile(previousProfile, nowMs)
                val newStage = PlantStage.fromXp(updatedProfile.totalXp)
                val deltaTotal = (updatedProfile.totalDurationMs - previousProfile.totalDurationMs).coerceAtLeast(0L)
                val dominantDelta = if (deltaTotal > 0L) {
                    AppCategory.entries.maxByOrNull { cat ->
                        updatedProfile.msForCategory(cat) - (prevByCategory[cat] ?: 0L)
                    }
                } else {
                    null
                }

                // 阶段跃迁里程碑日记
                val stageUpTo = if (newStage.level > prevStage.level) {
                    for (level in (prevStage.level + 1)..newStage.level) {
                        val stage = PlantStage.entries.first { it.level == level }
                        val key = "stage_up_${stage.level}"
                        if (diaryDao.findByUniqueKey(key) == null) {
                            val dominant = updatedProfile.dominantCategory()
                            diaryDao.upsert(
                                GrowthDiaryEntity(
                                    dateKey = todayKey,
                                    typeId = DiaryEntryType.STAGE_UP.id,
                                    title = "「${updatedProfile.nickname}」晋升为${stage.title}",
                                    summary = "累计相伴 ${DateUtil.formatMinutes(updatedProfile.totalXp)}，近期「${dominant.displayName}」尤为活跃，为它${dominant.growthVerb}。",
                                    dominantCategoryId = dominant.id,
                                    totalMinutes = updatedProfile.totalXp,
                                    uniqueKey = key,
                                    createdAt = nowMs
                                )
                            )
                        }
                    }
                    newStage
                } else {
                    null
                }

                // 自动生成每日摘要日记（覆盖历史天与今日）
                generateDailyDiaries(todayKey, updatedProfile.nickname, nowMs)

                // 检查每日目标与分分类提醒阈值
                checkAndDispatchReminders(todayKey, nowMs)

                SyncOutcome(
                    deltaMs = deltaTotal,
                    dominantDeltaCategory = dominantDelta,
                    stageUpTo = stageUpTo,
                    permissionGranted = true
                )
            }
        }

    suspend fun refreshAppCatalog(): Map<String, AppCategoryEntity> = withContext(Dispatchers.IO) {
        val existing = categoryDao.getAll().associateBy { it.packageName }.toMutableMap()
        val launchable = classifier.getLaunchableApps()
        val now = System.currentTimeMillis()
        val updates = mutableListOf<AppCategoryEntity>()

        for (app in launchable) {
            val current = existing[app.packageName]
            if (current == null) {
                val created = AppCategoryEntity(
                    packageName = app.packageName,
                    appLabel = app.appLabel,
                    categoryId = app.category.id,
                    isManual = false,
                    isUnconfirmed = app.isUnconfirmed,
                    updatedAt = now
                )
                existing[app.packageName] = created
                updates.add(created)
            } else if (!current.isManual && current.appLabel != app.appLabel) {
                val refreshed = current.copy(appLabel = app.appLabel, updatedAt = now)
                existing[app.packageName] = refreshed
                updates.add(refreshed)
            }
        }
        if (updates.isNotEmpty()) {
            categoryDao.upsertAll(updates)
        }
        existing
    }

    suspend fun setManualCategory(packageName: String, category: AppCategory) =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val existing = categoryDao.getByPackage(packageName)
            val label = existing?.appLabel ?: classifier.classifyPackage(packageName).appLabel
            categoryDao.upsert(
                AppCategoryEntity(
                    packageName = packageName,
                    appLabel = label,
                    categoryId = category.id,
                    isManual = true,
                    isUnconfirmed = false,
                    updatedAt = now
                )
            )
            usageDao.updateCategoryForPackage(packageName, category.id)
            val profile = profileDao.getProfile() ?: PlantProfileEntity(plantedAt = now)
            recalculatePlantProfile(profile, now)
        }

    suspend fun resetAppToAutoCategory(packageName: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val classified = classifier.classifyPackage(packageName)
        categoryDao.upsert(
            AppCategoryEntity(
                packageName = packageName,
                appLabel = classified.appLabel,
                categoryId = classified.category.id,
                isManual = false,
                isUnconfirmed = classified.isUnconfirmed,
                updatedAt = now
            )
        )
        usageDao.updateCategoryForPackage(packageName, classified.category.id)
        val profile = profileDao.getProfile() ?: PlantProfileEntity(plantedAt = now)
        recalculatePlantProfile(profile, now)
    }

    suspend fun updatePlantNickname(nickname: String) = withContext(Dispatchers.IO) {
        val trimmed = nickname.trim().take(12).ifBlank { "小屿" }
        val profile = profileDao.getProfile() ?: PlantProfileEntity()
        profileDao.upsert(profile.copy(nickname = trimmed))
    }

    suspend fun setDailyGoalMinutes(minutes: Int) {
        settingsStore.setDailyGoalMinutes(minutes)
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        settingsStore.setNotificationsEnabled(enabled)
        NotificationHelper.schedulePeriodicCheck(context, enabled)
    }

    suspend fun setDndHours(startHour: Int, endHour: Int) {
        settingsStore.setDndHours(startHour, endHour)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        settingsStore.setThemeMode(mode)
    }

    suspend fun setCategoryThreshold(category: AppCategory, minutes: Int) {
        settingsStore.setCategoryThreshold(category, minutes)
    }

    private suspend fun recalculatePlantProfile(
        previous: PlantProfileEntity,
        nowMs: Long
    ): PlantProfileEntity {
        val allUsage = usageDao.getAll()
        var study = 0L
        var social = 0L
        var media = 0L
        var game = 0L
        var reading = 0L
        for (entry in allUsage) {
            when (entry.category) {
                AppCategory.STUDY_PRODUCTIVITY -> study += entry.durationMs
                AppCategory.SOCIAL_COMMUNICATION -> social += entry.durationMs
                AppCategory.MEDIA_ENTERTAINMENT -> media += entry.durationMs
                AppCategory.GAMES -> game += entry.durationMs
                AppCategory.NEWS_READING_TOOLS -> reading += entry.durationMs
            }
        }
        val total = study + social + media + game + reading
        val stageLevel = PlantStage.fromXp(total / 60_000L).level
        val updated = previous.copy(
            totalDurationMs = total,
            studyMs = study,
            socialMs = social,
            mediaMs = media,
            gameMs = game,
            readingToolsMs = reading,
            currentStageLevel = stageLevel,
            lastSettledAt = nowMs
        )
        profileDao.upsert(updated)
        return updated
    }

    private suspend fun generateDailyDiaries(todayKey: Int, nickname: String, nowMs: Long) {
        val allUsage = usageDao.getAll().filter { it.durationMs > 0L }
        val byDay = allUsage.groupBy { it.dateKey }
        val settings = settingsStore.getSettings()

        for ((dayKey, rows) in byDay) {
            val totalMs = rows.sumOf { it.durationMs }
            val totalMins = totalMs / 60_000L
            if (totalMins < 1L) continue

            val categorySums = rows.groupBy { it.category }.mapValues { it.value.sumOf { r -> r.durationMs } }
            val dominant = categorySums.maxByOrNull { it.value }?.key ?: AppCategory.NEWS_READING_TOOLS
            val dayLabel = if (dayKey == todayKey) "今日" else DateUtil.formatShortDate(dayKey)
            val summary = "${dayLabel}解锁陪伴 ${DateUtil.formatMinutes(totalMins)}，主导途径为「${dominant.displayName}」，为「${nickname}」${dominant.growthVerb}。"

            val uniqueKey = "daily_$dayKey"
            val existing = diaryDao.findByUniqueKey(uniqueKey)
            diaryDao.upsert(
                GrowthDiaryEntity(
                    id = existing?.id ?: 0L,
                    dateKey = dayKey,
                    typeId = DiaryEntryType.DAILY_SUMMARY.id,
                    title = "${dayLabel}成长摘录 · ${dominant.pathwayName}",
                    summary = summary,
                    dominantCategoryId = dominant.id,
                    totalMinutes = totalMins,
                    uniqueKey = uniqueKey,
                    createdAt = existing?.createdAt ?: DateUtil.endOfDayMs(dayKey).coerceAtMost(nowMs)
                )
            )

            if (totalMins >= settings.dailyGoalMinutes && dayKey == todayKey) {
                val goalKey = "goal_$dayKey"
                if (diaryDao.findByUniqueKey(goalKey) == null) {
                    diaryDao.upsert(
                        GrowthDiaryEntity(
                            dateKey = dayKey,
                            typeId = DiaryEntryType.GOAL_REACHED.id,
                            title = "今日陪伴已达温柔目标",
                            summary = "今日总时长达到 ${DateUtil.formatMinutes(settings.dailyGoalMinutes.toLong())}，不妨抬头远眺一下，让「${nickname}」在窗边静静歇息。",
                            dominantCategoryId = dominant.id,
                            totalMinutes = totalMins,
                            uniqueKey = goalKey,
                            createdAt = nowMs
                        )
                    )
                }
            }
        }
    }

    private suspend fun checkAndDispatchReminders(todayKey: Int, nowMs: Long) {
        val settings = settingsStore.getSettings()
        if (!settings.notificationsEnabled) return
        if (!hasNotificationPermission()) return

        val hour = DateUtil.currentHour(nowMs)
        if (DateUtil.isInDndWindow(hour, settings.dndStartHour, settings.dndEndHour)) return

        val todayRows = usageDao.getForDay(todayKey)
        val totalMs = todayRows.sumOf { it.durationMs }
        val totalMins = totalMs / 60_000L

        if (settings.dailyGoalMinutes > 0 &&
            totalMins >= settings.dailyGoalMinutes &&
            settings.lastNotifiedDailyKey != todayKey
        ) {
            NotificationHelper.sendDailyGoalReminder(context, totalMs)
            settingsStore.markDailyNotified(todayKey)
        }

        val byCat = todayRows.groupBy { it.category }.mapValues { it.value.sumOf { r -> r.durationMs } }
        for (cat in AppCategory.entries) {
            val threshold = settings.categoryThresholdMinutes[cat] ?: 0
            val catMs = byCat[cat] ?: 0L
            val lastDay = settings.lastNotifiedCategoryKeys[cat] ?: 0
            if (threshold > 0 && (catMs / 60_000L) >= threshold && lastDay != todayKey) {
                NotificationHelper.sendCategoryThresholdReminder(context, cat, catMs)
                settingsStore.markCategoryNotified(cat, todayKey)
            }
        }
    }
}
