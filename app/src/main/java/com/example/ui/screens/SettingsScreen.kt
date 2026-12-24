package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.GoalSettings
import com.example.data.local.PlantProfileEntity
import com.example.data.model.AppCategory
import com.example.data.model.ThemeMode
import com.example.ui.components.CategoryDot
import com.example.ui.components.PaperCard
import com.example.ui.theme.LocalBotanicalColors
import com.example.util.DateUtil
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    profile: PlantProfileEntity,
    settings: GoalSettings,
    hasUsagePermission: Boolean,
    hasNotificationPermission: Boolean,
    onBack: () -> Unit,
    onUpdateNickname: (String) -> Unit,
    onUpdateDailyGoal: (Int) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onNotificationPermissionResult: () -> Unit,
    onUpdateCategoryThreshold: (AppCategory, Int) -> Unit,
    onUpdateDndHours: (Int, Int) -> Unit,
    onUpdateThemeMode: (ThemeMode) -> Unit,
    onOpenUsagePermissionSettings: () -> Unit,
    onSyncNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val palette = LocalBotanicalColors.current
    var nicknameDraft by remember(profile.nickname) { mutableStateOf(profile.nickname) }
    var goalSlider by remember(settings.dailyGoalMinutes) { mutableFloatStateOf(settings.dailyGoalMinutes.toFloat()) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onNotificationPermissionResult()
        if (granted) {
            onToggleNotifications(true)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.settings_back_cd)
                        )
                    }
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // 植物昵称
            item {
                PaperCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_plant_nickname),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = nicknameDraft,
                                onValueChange = { nicknameDraft = it.take(12) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { onUpdateNickname(nicknameDraft) },
                                modifier = Modifier.testTag("settings_save_nickname")
                            ) {
                                Text("保存")
                            }
                        }
                    }
                }
            }

            // 每日总使用目标
            item {
                PaperCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.settings_daily_goal),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = DateUtil.formatMinutes(goalSlider.roundToInt().toLong()),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = goalSlider,
                            onValueChange = { goalSlider = it },
                            onValueChangeFinished = {
                                val snapped = ((goalSlider / 15f).roundToInt() * 15).coerceIn(15, 480)
                                goalSlider = snapped.toFloat()
                                onUpdateDailyGoal(snapped)
                            },
                            valueRange = 15f..480f,
                            modifier = Modifier.testTag("daily_goal_slider")
                        )
                        Text(
                            text = stringResource(R.string.settings_daily_goal_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 本地温柔提醒开关与免打扰时段
            item {
                PaperCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Notifications,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.settings_notification_master),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_notification_permission_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = settings.notificationsEnabled && hasNotificationPermission,
                                onCheckedChange = { wantEnable ->
                                    if (wantEnable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        onToggleNotifications(wantEnable)
                                    }
                                },
                                modifier = Modifier.testTag("notification_master_switch")
                            )
                        }

                        // 免打扰时段调节
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.settings_dnd_title),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TextButton(onClick = {
                                    onUpdateDndHours((settings.dndStartHour + 1) % 24, settings.dndEndHour)
                                }) {
                                    Text("始 ${DateUtil.formatHourLabel(settings.dndStartHour)}")
                                }
                                Text("–", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                TextButton(onClick = {
                                    onUpdateDndHours(settings.dndStartHour, (settings.dndEndHour + 1) % 24)
                                }) {
                                    Text("止 ${DateUtil.formatHourLabel(settings.dndEndHour)}")
                                }
                            }
                        }
                    }
                }
            }

            // 分分类提醒阈值
            item {
                PaperCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_category_thresholds),
                            style = MaterialTheme.typography.titleMedium
                        )
                        AppCategory.entries.forEach { cat ->
                            val saved = settings.categoryThresholdMinutes[cat] ?: 0
                            var sliderVal by remember(saved) { mutableFloatStateOf(saved.toFloat()) }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CategoryDot(color = palette.colorFor(cat), size = 9.dp)
                                        Text(
                                            text = cat.displayName,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    Text(
                                        text = if (sliderVal.roundToInt() == 0) "不提醒" else DateUtil.formatMinutes(sliderVal.roundToInt().toLong()),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = if (sliderVal.roundToInt() == 0) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            palette.colorFor(cat)
                                        }
                                    )
                                }
                                Slider(
                                    value = sliderVal,
                                    onValueChange = { sliderVal = it },
                                    onValueChangeFinished = {
                                        val snapped = ((sliderVal / 15f).roundToInt() * 15).coerceIn(0, 240)
                                        sliderVal = snapped.toFloat()
                                        onUpdateCategoryThreshold(cat, snapped)
                                    },
                                    valueRange = 0f..240f
                                )
                            }
                        }
                    }
                }
            }

            // 外观主题
            item {
                PaperCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.settings_theme_label),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ThemeMode.entries.forEachIndexed { idx, mode ->
                                SegmentedButton(
                                    selected = settings.themeMode == mode,
                                    onClick = { onUpdateThemeMode(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = idx,
                                        count = ThemeMode.entries.size
                                    )
                                ) {
                                    Text(text = mode.label, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            // 隐私与权限状态
            item {
                PaperCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.settings_privacy_section),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.settings_usage_perm_label),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (hasUsagePermission) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                }
                            ) {
                                TextButton(
                                    onClick = onOpenUsagePermissionSettings,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (hasUsagePermission) R.string.settings_perm_granted
                                            else R.string.settings_perm_missing
                                        ),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                        Text(
                            text = stringResource(R.string.settings_offline_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onSyncNow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_sync_now_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(stringResource(R.string.settings_sync_now))
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}
