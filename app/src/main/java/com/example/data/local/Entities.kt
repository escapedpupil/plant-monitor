package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.AppCategory
import com.example.data.model.DiaryEntryType

/**
 * 桌面可见应用的分类缓存与用户手动覆盖表。
 */
@Entity(tableName = "app_category_overrides")
data class AppCategoryEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val categoryId: String,
    val isManual: Boolean,
    val isUnconfirmed: Boolean,
    val updatedAt: Long
) {
    val category: AppCategory get() = AppCategory.fromId(categoryId)
}

/**
 * 每日每款应用经过「解锁亮屏 + 前台」精确过滤后的使用时长。
 */
@Entity(
    tableName = "daily_app_usage",
    primaryKeys = ["dateKey", "packageName"]
)
data class DailyAppUsageEntity(
    val dateKey: Int,
    val packageName: String,
    val appLabel: String,
    val categoryId: String,
    val durationMs: Long,
    val sessionCount: Int,
    val lastUpdatedAt: Long
) {
    val category: AppCategory get() = AppCategory.fromId(categoryId)
}

/**
 * 单株长期陪伴植物的核心成长档案（固定单行 id = 1）。
 * 经验值严格按解锁前台分钟数实时累加，只增不减，永不枯萎。
 */
@Entity(tableName = "plant_profile")
data class PlantProfileEntity(
    @PrimaryKey val id: Int = 1,
    val nickname: String = "小屿",
    val plantedAt: Long = System.currentTimeMillis(),
    val totalDurationMs: Long = 0L,
    val studyMs: Long = 0L,
    val socialMs: Long = 0L,
    val mediaMs: Long = 0L,
    val gameMs: Long = 0L,
    val readingToolsMs: Long = 0L,
    val currentStageLevel: Int = 1,
    val lastSettledAt: Long = 0L
) {
    val totalXp: Long get() = totalDurationMs / 60_000L

    fun msForCategory(category: AppCategory): Long = when (category) {
        AppCategory.STUDY_PRODUCTIVITY -> studyMs
        AppCategory.SOCIAL_COMMUNICATION -> socialMs
        AppCategory.MEDIA_ENTERTAINMENT -> mediaMs
        AppCategory.GAMES -> gameMs
        AppCategory.NEWS_READING_TOOLS -> readingToolsMs
    }

    fun xpForCategory(category: AppCategory): Long = msForCategory(category) / 60_000L

    fun shareForCategory(category: AppCategory): Float {
        if (totalDurationMs <= 0L) return 0f
        return (msForCategory(category).toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
    }

    fun dominantCategory(): AppCategory {
        val pairs = AppCategory.entries.map { it to msForCategory(it) }
        val max = pairs.maxByOrNull { it.second }
        return if (max != null && max.second > 0L) max.first else AppCategory.STUDY_PRODUCTIVITY
    }
}

/**
 * 植物成长日记时间轴记录。
 */
@Entity(tableName = "growth_diary_entries")
data class GrowthDiaryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateKey: Int,
    val typeId: String,
    val title: String,
    val summary: String,
    val dominantCategoryId: String?,
    val totalMinutes: Long,
    val uniqueKey: String,
    val createdAt: Long
) {
    val type: DiaryEntryType get() = DiaryEntryType.fromId(typeId)
    val dominantCategory: AppCategory? get() = dominantCategoryId?.let { AppCategory.fromId(it) }
}
