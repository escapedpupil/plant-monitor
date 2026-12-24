package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppCategoryEntity
import com.example.data.local.DailyAppUsageEntity
import com.example.data.local.GoalSettings
import com.example.data.local.GrowthDiaryEntity
import com.example.data.local.PlantProfileEntity
import com.example.data.model.AppCategory
import com.example.data.model.ThemeMode
import com.example.data.repository.PlantGardenRepository
import com.example.util.DateUtil
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class StatsPeriod(val label: String) {
    TODAY("今日"),
    WEEK("近7天"),
    MONTH("本月")
}

data class DailyBucket(
    val dayKey: Int,
    val totalMs: Long,
    val byCategory: Map<AppCategory, Long>
)

data class AppUsageDisplayItem(
    val packageName: String,
    val appLabel: String,
    val category: AppCategory,
    val isManual: Boolean,
    val isUnconfirmed: Boolean,
    val todayDurationMs: Long
)

class MainViewModel(val repository: PlantGardenRepository) : ViewModel() {

    private val todayKey = MutableStateFlow(DateUtil.todayKey())

    private val _hasUsagePermission = MutableStateFlow(repository.hasUsagePermission())
    val hasUsagePermission: StateFlow<Boolean> = _hasUsagePermission.asStateFlow()

    private val _hasNotificationPermission = MutableStateFlow(repository.hasNotificationPermission())
    val hasNotificationPermission: StateFlow<Boolean> = _hasNotificationPermission.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncBannerText = MutableStateFlow<String?>(null)
    val syncBannerText: StateFlow<String?> = _syncBannerText.asStateFlow()

    private val _statsPeriod = MutableStateFlow(StatsPeriod.TODAY)
    val statsPeriod: StateFlow<StatsPeriod> = _statsPeriod.asStateFlow()

    val plantProfile: StateFlow<PlantProfileEntity> = repository.plantProfileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlantProfileEntity())

    val settings: StateFlow<GoalSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GoalSettings())

    val diaryEntries: StateFlow<List<GrowthDiaryEntity>> = repository.diaryEntriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val recentStartKey = DateUtil.shiftDayKey(DateUtil.todayKey(), -35)
    private val recentEndKey = DateUtil.todayKey()

    val recentUsageRows: StateFlow<List<DailyAppUsageEntity>> =
        repository.observeUsageRange(recentStartKey, recentEndKey)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayUsageRows: StateFlow<List<DailyAppUsageEntity>> =
        combine(recentUsageRows, todayKey) { rows, today ->
            rows.filter { it.dateKey == today && it.durationMs > 0L }
                .sortedByDescending { it.durationMs }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val appCatalogWithUsage: StateFlow<List<AppUsageDisplayItem>> =
        combine(repository.allAppCategoriesFlow, todayUsageRows) { catalog, todayRows ->
            val usageMap = todayRows.associateBy { it.packageName }
            catalog.map { entity ->
                AppUsageDisplayItem(
                    packageName = entity.packageName,
                    appLabel = entity.appLabel,
                    category = entity.category,
                    isManual = entity.isManual,
                    isUnconfirmed = entity.isUnconfirmed,
                    todayDurationMs = usageMap[entity.packageName]?.durationMs ?: 0L
                )
            }.sortedWith(
                compareByDescending<AppUsageDisplayItem> { it.todayDurationMs }
                    .thenBy { it.appLabel.lowercase() }
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
            repository.refreshAppCatalog()
            refreshPermissionsAndSync(lookbackDays = 7, showZeroFeedback = false)
        }
        // 在应用停留前台期间，每 20 秒温和增量同步一次解锁时长
        viewModelScope.launch {
            while (true) {
                delay(20_000L)
                val nowDay = DateUtil.todayKey()
                if (nowDay != todayKey.value) todayKey.value = nowDay
                if (repository.hasUsagePermission()) {
                    performSync(lookbackDays = 2, showZeroFeedback = false)
                }
            }
        }
    }

    fun refreshPermissionsAndSync(lookbackDays: Int = 7, showZeroFeedback: Boolean = false) {
        val usageGranted = repository.hasUsagePermission()
        val notifGranted = repository.hasNotificationPermission()
        _hasUsagePermission.value = usageGranted
        _hasNotificationPermission.value = notifGranted
        todayKey.value = DateUtil.todayKey()
        if (usageGranted) {
            performSync(lookbackDays = lookbackDays, showZeroFeedback = showZeroFeedback)
        }
    }

    fun refreshNotificationPermissionState() {
        _hasNotificationPermission.value = repository.hasNotificationPermission()
    }

    fun syncNow() {
        refreshPermissionsAndSync(lookbackDays = 7, showZeroFeedback = true)
    }

    private fun performSync(lookbackDays: Int, showZeroFeedback: Boolean) {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val outcome = repository.syncUsageAndSettle(lookbackDays = lookbackDays)
                _hasUsagePermission.value = outcome.permissionGranted
                val message = when {
                    outcome.stageUpTo != null -> "突破！已晋升为「${outcome.stageUpTo.title}」"
                    outcome.deltaMs >= 60_000L -> {
                        val catName = outcome.dominantDeltaCategory?.pathwayName ?: "自然"
                        "刚刚同步 · +${DateUtil.formatDurationCompact(outcome.deltaMs)} ${catName}养分"
                    }
                    outcome.deltaMs > 0L -> "刚刚同步 · 解锁时光已悄然化作养分"
                    showZeroFeedback -> "已同步至最新状态"
                    else -> null
                }
                if (message != null) {
                    _syncBannerText.value = message
                    delay(3200L)
                    if (_syncBannerText.value == message) {
                        _syncBannerText.value = null
                    }
                }
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun setStatsPeriod(period: StatsPeriod) {
        _statsPeriod.value = period
    }

    fun setManualCategory(packageName: String, category: AppCategory) {
        viewModelScope.launch {
            repository.setManualCategory(packageName, category)
        }
    }

    fun resetAppToAutoCategory(packageName: String) {
        viewModelScope.launch {
            repository.resetAppToAutoCategory(packageName)
        }
    }

    fun updatePlantNickname(nickname: String) {
        viewModelScope.launch {
            repository.updatePlantNickname(nickname)
        }
    }

    fun setDailyGoalMinutes(minutes: Int) {
        viewModelScope.launch { repository.setDailyGoalMinutes(minutes) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setNotificationsEnabled(enabled) }
    }

    fun setDndHours(startHour: Int, endHour: Int) {
        viewModelScope.launch { repository.setDndHours(startHour, endHour) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setCategoryThreshold(category: AppCategory, minutes: Int) {
        viewModelScope.launch { repository.setCategoryThreshold(category, minutes) }
    }

    class Factory(private val repository: PlantGardenRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
