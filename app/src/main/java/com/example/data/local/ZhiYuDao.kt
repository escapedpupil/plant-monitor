package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AppCategoryDao {
    @Query("SELECT * FROM app_category_overrides ORDER BY appLabel ASC")
    fun observeAll(): Flow<List<AppCategoryEntity>>

    @Query("SELECT * FROM app_category_overrides")
    suspend fun getAll(): List<AppCategoryEntity>

    @Query("SELECT * FROM app_category_overrides WHERE packageName = :packageName LIMIT 1")
    suspend fun getByPackage(packageName: String): AppCategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AppCategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<AppCategoryEntity>)
}

@Dao
interface DailyUsageDao {
    @Query("SELECT * FROM daily_app_usage WHERE dateKey = :dateKey AND durationMs > 0 ORDER BY durationMs DESC")
    fun observeForDay(dateKey: Int): Flow<List<DailyAppUsageEntity>>

    @Query("SELECT * FROM daily_app_usage WHERE dateKey BETWEEN :startKey AND :endKey AND durationMs > 0 ORDER BY dateKey ASC, durationMs DESC")
    fun observeRange(startKey: Int, endKey: Int): Flow<List<DailyAppUsageEntity>>

    @Query("SELECT * FROM daily_app_usage WHERE dateKey = :dateKey")
    suspend fun getForDay(dateKey: Int): List<DailyAppUsageEntity>

    @Query("SELECT * FROM daily_app_usage WHERE dateKey BETWEEN :startKey AND :endKey")
    suspend fun getRange(startKey: Int, endKey: Int): List<DailyAppUsageEntity>

    @Query("SELECT * FROM daily_app_usage")
    suspend fun getAll(): List<DailyAppUsageEntity>

    @Query("SELECT * FROM daily_app_usage WHERE dateKey = :dateKey AND packageName = :packageName LIMIT 1")
    suspend fun getEntry(dateKey: Int, packageName: String): DailyAppUsageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DailyAppUsageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<DailyAppUsageEntity>)

    @Query("UPDATE daily_app_usage SET categoryId = :newCategoryId WHERE packageName = :packageName")
    suspend fun updateCategoryForPackage(packageName: String, newCategoryId: String)

    @Query("DELETE FROM daily_app_usage WHERE dateKey = :dateKey")
    suspend fun deleteDay(dateKey: Int)
}

@Dao
interface PlantProfileDao {
    @Query("SELECT * FROM plant_profile WHERE id = 1 LIMIT 1")
    fun observeProfile(): Flow<PlantProfileEntity?>

    @Query("SELECT * FROM plant_profile WHERE id = 1 LIMIT 1")
    suspend fun getProfile(): PlantProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: PlantProfileEntity)
}

@Dao
interface GrowthDiaryDao {
    @Query("SELECT * FROM growth_diary_entries ORDER BY dateKey DESC, createdAt DESC")
    fun observeAll(): Flow<List<GrowthDiaryEntity>>

    @Query("SELECT * FROM growth_diary_entries WHERE uniqueKey = :uniqueKey LIMIT 1")
    suspend fun findByUniqueKey(uniqueKey: String): GrowthDiaryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: GrowthDiaryEntity)
}
