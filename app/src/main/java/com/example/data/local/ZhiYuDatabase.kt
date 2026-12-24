package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        AppCategoryEntity::class,
        DailyAppUsageEntity::class,
        PlantProfileEntity::class,
        GrowthDiaryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ZhiYuDatabase : RoomDatabase() {
    abstract fun appCategoryDao(): AppCategoryDao
    abstract fun dailyUsageDao(): DailyUsageDao
    abstract fun plantProfileDao(): PlantProfileDao
    abstract fun growthDiaryDao(): GrowthDiaryDao

    companion object {
        @Volatile
        private var INSTANCE: ZhiYuDatabase? = null

        fun getInstance(context: Context): ZhiYuDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZhiYuDatabase::class.java,
                    "zhiyu_garden.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
