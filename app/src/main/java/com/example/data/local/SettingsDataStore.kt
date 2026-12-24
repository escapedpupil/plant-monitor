package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppCategory
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "zhiyu_settings")

data class GoalSettings(
    val dailyGoalMinutes: Int = 180,
    val notificationsEnabled: Boolean = false,
    val dndStartHour: Int = 22,
    val dndEndHour: Int = 8,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val categoryThresholdMinutes: Map<AppCategory, Int> = mapOf(
        AppCategory.STUDY_PRODUCTIVITY to 0,
        AppCategory.SOCIAL_COMMUNICATION to 0,
        AppCategory.MEDIA_ENTERTAINMENT to 0,
        AppCategory.GAMES to 0,
        AppCategory.NEWS_READING_TOOLS to 0
    ),
    val lastNotifiedDailyKey: Int = 0,
    val lastNotifiedCategoryKeys: Map<AppCategory, Int> = emptyMap()
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val DND_START_HOUR = intPreferencesKey("dnd_start_hour")
        val DND_END_HOUR = intPreferencesKey("dnd_end_hour")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LAST_NOTIFIED_DAILY_KEY = intPreferencesKey("last_notified_daily_key")

        fun categoryThreshold(category: AppCategory) =
            intPreferencesKey("cat_threshold_${category.id}")

        fun categoryNotifiedKey(category: AppCategory) =
            intPreferencesKey("cat_notified_key_${category.id}")
    }

    val settingsFlow: Flow<GoalSettings> = context.settingsDataStore.data.map { prefs ->
        GoalSettings(
            dailyGoalMinutes = prefs[Keys.DAILY_GOAL_MINUTES] ?: 180,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: false,
            dndStartHour = prefs[Keys.DND_START_HOUR] ?: 22,
            dndEndHour = prefs[Keys.DND_END_HOUR] ?: 8,
            themeMode = ThemeMode.fromId(prefs[Keys.THEME_MODE]),
            categoryThresholdMinutes = AppCategory.entries.associateWith { cat ->
                prefs[Keys.categoryThreshold(cat)] ?: 0
            },
            lastNotifiedDailyKey = prefs[Keys.LAST_NOTIFIED_DAILY_KEY] ?: 0,
            lastNotifiedCategoryKeys = AppCategory.entries.associateWith { cat ->
                prefs[Keys.categoryNotifiedKey(cat)] ?: 0
            }
        )
    }

    suspend fun getSettings(): GoalSettings = settingsFlow.first()

    suspend fun setDailyGoalMinutes(minutes: Int) {
        context.settingsDataStore.edit { it[Keys.DAILY_GOAL_MINUTES] = minutes.coerceIn(15, 720) }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setDndHours(startHour: Int, endHour: Int) {
        context.settingsDataStore.edit {
            it[Keys.DND_START_HOUR] = startHour.coerceIn(0, 23)
            it[Keys.DND_END_HOUR] = endHour.coerceIn(0, 23)
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.id }
    }

    suspend fun setCategoryThreshold(category: AppCategory, minutes: Int) {
        context.settingsDataStore.edit {
            it[Keys.categoryThreshold(category)] = minutes.coerceIn(0, 360)
        }
    }

    suspend fun markDailyNotified(dayKey: Int) {
        context.settingsDataStore.edit { it[Keys.LAST_NOTIFIED_DAILY_KEY] = dayKey }
    }

    suspend fun markCategoryNotified(category: AppCategory, dayKey: Int) {
        context.settingsDataStore.edit { it[Keys.categoryNotifiedKey(category)] = dayKey }
    }
}
