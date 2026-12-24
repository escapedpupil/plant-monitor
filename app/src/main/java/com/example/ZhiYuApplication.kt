package com.example

import android.app.Application
import com.example.data.local.SettingsDataStore
import com.example.data.local.ZhiYuDatabase
import com.example.data.repository.PlantGardenRepository
import com.example.service.NotificationHelper

class ZhiYuApplication : Application() {
    val database: ZhiYuDatabase by lazy { ZhiYuDatabase.getInstance(this) }
    val settingsStore: SettingsDataStore by lazy { SettingsDataStore(this) }
    val repository: PlantGardenRepository by lazy {
        PlantGardenRepository(
            context = this,
            database = database,
            settingsStore = settingsStore
        )
    }

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannel(this)
    }
}
