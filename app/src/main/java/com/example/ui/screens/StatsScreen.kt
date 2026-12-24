package com.example.ui.screens

import android.graphics.drawable.Drawable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DailyAppUsageEntity
import com.example.data.local.GoalSettings
import com.example.data.model.AppCategory
import com.example.ui.DailyBucket
import com.example.ui.StatsPeriod
import com.example.ui.components.AppIconImage
import com.example.ui.components.CategoryDot
import com.example.ui.components.PaperCard
import com.example.ui.theme.LocalBotanicalColors
import com.example.util.DateUtil
import kotlin.math.max

@Composable
fun StatsScreen(
    period: StatsPeriod,
    onPeriodSelected: (StatsPeriod) -> Unit,
    recentUsageRows: List<DailyAppUsageEntity>,
    todayUsageRows: List<DailyAppUsageEntity>,
    settings: GoalSettings,
    loadAppIcon: (String) -> Drawable?,
    onReclassifyApp: (String, String, AppCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalBotanicalColors.current
    val todayKey = remember { DateUtil.todayKey() }
    var highlightedCategory by remember { mutableStateOf<AppCategory?>(null) }
    var selectedDayKey by remember { mutableStateOf<Int?>(null) }
    var sheetApp by remember { mutableStateOf<DailyAppUsageEntity?>(null) }

    val rangeDays = remember(period, todayKey) {
        when (period) {
            StatsPeriod.TODAY -> listOf(todayKey)
            StatsPeriod.WEEK -> DateUtil.daysBetweenInclusive(DateUtil.shiftDayKey(todayKey, -6), todayKey)
            StatsPeriod.MONTH -> DateUtil.daysBetweenInclusive(DateUtil.startOfMonthDayKey(todayKey), todayKey)
        }
    }

    val rangeSet = remember(rangeDays) { rangeDays.toSet() }
    val filteredRows = remember(recentUsageRows, rangeSet) {
        recentUsageRows.filter { it.dateKey in rangeSet && it.durationMs > 0L }
    }

    val totalPeriodMs = remember(filteredRows) { filteredRows.sumOf { it.durationMs } }
    val avgDailyMs = remember(totalPeriodMs, rangeDays) {
        val activeDays = max(1, rangeDays.size)
        totalPeriodMs / activeDays
    }

    val byCategory = remember(filteredRows) {
        val map = mutableMapOf<AppCategory, Long>()
        AppCategory.entries.forEach { map[it] = 0L }
        filteredRows.forEach { row ->
            map[row.category] = (map[row.category] ?: 0L) + row.durationMs
        }
        map
    }

    val dominantCategory = remember(byCategory) {
        byCategory.maxByOrNull { it.value }?.takeIf { it.value > 0L }?.key
    }

    val buckets = remember(rangeDays, filteredRows) {
        val grouped = filteredRows.groupBy { it.dateKey }
        rangeDays.map { day ->
            val rows = grouped[day].orEmpty()
            val catMap = AppCategory.entries.associateWith { cat ->
                rows.filter { it.category == cat }.sumOf { it.durationMs }
            }
            DailyBucket(
                dayKey = day,
                totalMs = rows.sumOf { it.durationMs },
                byCategory = catMap
            )
        }
    }

    val appRanking = remember(filteredRows, period, todayUsageRows) {
        if (period == StatsPeriod.TODAY) {
            todayUsageRows
        } else {
            filteredRows.groupBy { it.packageName }
                .map { (pkg, list) ->
                    DailyAppUsageEntity(
                        dateKey = todayKey,
                        packageName = pkg,
                        appLabel = list.first().appLabel,
                        categoryId = list.first().categoryId,
                        durationMs = list.sumOf { it.durationMs },
                        sessionCount = list.sumOf { it.sessionCount },
                        lastUpdatedAt = list.maxOf { it.lastUpdatedAt }
                    )
                }
                .sortedByDescending { it.durationMs }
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.stats_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        StatsPeriod.entries.forEachIndexed { index, item ->
                            SegmentedButton(
                                selected = period == item,
                                onClick = {
                                    selectedDayKey = null
                                    onPeriodSelected(item)
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = StatsPeriod.entries.size
                                ),
                                modifier = Modifier.testTag("stats_period_${item.name.lowercase()}")
                            ) {
                                Text(text = item.label, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            // 摘要指标行
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryMetricCard(
                        label = stringResource(R.string.stats_total_period),
                        value = DateUtil.formatDurationCompact(totalPeriodMs),
                        modifier = Modifier.weight(1f)
                    )
                    if (period != StatsPeriod.TODAY) {
                        SummaryMetricCard(
                            label = stringResource(R.string.stats_avg_daily),
                            value = DateUtil.formatDurationCompact(avgDailyMs),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    SummaryMetricCard(
                        label = stringResource(R.string.stats_dominant_pathway),
                        value = dominantCategory?.pathwayName ?: "静待萌发",
                        accent = dominantCategory?.let { palette.colorFor(it) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 近7天 / 本月堆叠柱状趋势图
            if (period != StatsPeriod.TODAY) {
                item {
                    PaperCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.stats_trend_title),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "虚线为每日目标",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            StackedBarTrendChart(
                                buckets = buckets,
                                dailyGoalMs = settings.dailyGoalMinutes * 60_000L,
                                selectedDayKey = selectedDayKey,
                                onSelectDay = { selectedDayKey = if (selectedDayKey == it) null else it }
                            )

                            val picked = buckets.firstOrNull { it.dayKey == selectedDayKey }
                            if (picked != null) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.background,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "${DateUtil.formatShortDate(picked.dayKey)} (${DateUtil.formatWeekday(picked.dayKey)}) · ${DateUtil.formatDurationMs(picked.totalMs)}",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        val topCats = AppCategory.entries
                                            .map { it to (picked.byCategory[it] ?: 0L) }
                                            .filter { it.second > 0L }
                                            .sortedByDescending { it.second }
                                            .joinToString(" · ") { "${it.first.pathwayName} ${DateUtil.formatDurationCompact(it.second)}" }
                                        Text(
                                            text = topCats.ifBlank { "当日无解锁前台记录" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 分类占比环形图
            item {
                PaperCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.stats_category_share),
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (totalPeriodMs <= 0L) {
                            EmptyStatsHint()
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(136.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CategoryDonutChart(
                                        byCategory = byCategory,
                                        totalMs = totalPeriodMs,
                                        highlighted = highlightedCategory,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        val centerVal = highlightedCategory?.let { byCategory[it] ?: 0L } ?: totalPeriodMs
                                        val centerLabel = highlightedCategory?.pathwayName ?: "总计"
                                        Text(
                                            text = centerLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = DateUtil.formatDurationCompact(centerVal),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    AppCategory.entries.forEach { cat ->
                                        val ms = byCategory[cat] ?: 0L
                                        val pct = if (totalPeriodMs > 0L) {
                                            (ms * 100f / totalPeriodMs).toInt()
                                        } else 0
                                        val isSelected = highlightedCategory == cat
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (isSelected) palette.softColorFor(cat)
                                                    else MaterialTheme.colorScheme.surface
                                                )
                                                .clickable {
                                                    highlightedCategory = if (isSelected) null else cat
                                                }
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                CategoryDot(color = palette.colorFor(cat), size = 9.dp)
                                                Text(
                                                    text = cat.displayName,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = "$pct%",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 应用运行时长排行
            item {
                Text(
                    text = stringResource(R.string.stats_top_apps),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (appRanking.isEmpty()) {
                item {
                    PaperCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyStatsHint(modifier = Modifier.padding(24.dp))
                    }
                }
            } else {
                items(appRanking, key = { it.packageName }) { row ->
                    val cat = row.category
                    val catColor = palette.colorFor(cat)
                    val ratio = if (totalPeriodMs > 0L) {
                        (row.durationMs.toFloat() / (appRanking.first().durationMs.coerceAtLeast(1L))).coerceIn(0f, 1f)
                    } else 0f

                    PaperCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { sheetApp = row }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AppIconImage(
                                drawable = loadAppIcon(row.packageName),
                                label = row.appLabel,
                                accentColor = catColor,
                                size = 40.dp
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = row.appLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = DateUtil.formatDurationCompact(row.durationMs),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(palette.softColorFor(cat))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(ratio)
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(catColor)
                                        )
                                    }
                                    Text(
                                        text = cat.pathwayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = catColor
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    sheetApp?.let { target ->
        CategoryPickerBottomSheet(
            appLabel = target.appLabel,
            currentCategory = target.category,
            isManual = false,
            onSelectCategory = { newCat ->
                onReclassifyApp(target.packageName, target.appLabel, newCat)
                sheetApp = null
            },
            onResetAuto = null,
            onDismiss = { sheetApp = null }
        )
    }
}

@Composable
private fun SummaryMetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: androidx.compose.ui.graphics.Color? = null
) {
    PaperCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.SemiBold,
                color = accent ?: MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CategoryDonutChart(
    byCategory: Map<AppCategory, Long>,
    totalMs: Long,
    highlighted: AppCategory?,
    modifier: Modifier = Modifier
) {
    val palette = LocalBotanicalColors.current
    Canvas(modifier = modifier) {
        val strokeW = size.minDimension * 0.16f
        val pad = strokeW * 0.6f
        val diameter = size.minDimension - pad * 2f
        val arcSize = Size(diameter, diameter)
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)

        var startAngle = -90f
        AppCategory.entries.forEach { cat ->
            val value = byCategory[cat] ?: 0L
            if (value > 0L && totalMs > 0L) {
                val sweep = (value.toFloat() / totalMs.toFloat()) * 360f
                val isDimmed = highlighted != null && highlighted != cat
                drawArc(
                    color = palette.colorFor(cat).copy(alpha = if (isDimmed) 0.25f else 1f),
                    startAngle = startAngle,
                    sweepAngle = (sweep - 1.5f).coerceAtLeast(1f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(
                        width = if (highlighted == cat) strokeW * 1.18f else strokeW,
                        cap = StrokeCap.Butt
                    )
                )
                startAngle += sweep
            }
        }
    }
}

@Composable
private fun StackedBarTrendChart(
    buckets: List<DailyBucket>,
    dailyGoalMs: Long,
    selectedDayKey: Int?,
    onSelectDay: (Int) -> Unit
) {
    val palette = LocalBotanicalColors.current
    val maxMs = max(
        buckets.maxOfOrNull { it.totalMs } ?: 0L,
        dailyGoalMs
    ).coerceAtLeast(60_000L * 30L)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val goalLineColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.72f)
    val showAllLabels = buckets.size <= 7

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val goalRatio = (dailyGoalMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
                val goalY = size.height * (1f - goalRatio)
                drawLine(
                    color = goalLineColor,
                    start = Offset(0f, goalY),
                    end = Offset(size.width, goalY),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(if (showAllLabels) 8.dp else 2.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                buckets.forEach { bucket ->
                    val isSelected = selectedDayKey == bucket.dayKey
                    val barAlpha = if (selectedDayKey != null && !isSelected) 0.42f else 1f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable { onSelectDay(bucket.dayKey) },
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = if (showAllLabels) 4.dp else 0.5.dp)
                        ) {
                            val barW = size.width
                            // 淡淡底轨
                            drawRoundRect(
                                color = trackColor.copy(alpha = 0.35f),
                                topLeft = Offset(0f, 0f),
                                size = Size(barW, size.height),
                                cornerRadius = CornerRadius(6f, 6f)
                            )
                            var bottomY = size.height
                            AppCategory.entries.forEach { cat ->
                                val ms = bucket.byCategory[cat] ?: 0L
                                if (ms > 0L) {
                                    val segH = (ms.toFloat() / maxMs.toFloat()) * size.height
                                    val topY = (bottomY - segH).coerceAtLeast(0f)
                                    drawRoundRect(
                                        color = palette.colorFor(cat).copy(alpha = barAlpha),
                                        topLeft = Offset(0f, topY),
                                        size = Size(barW, (bottomY - topY).coerceAtLeast(2f)),
                                        cornerRadius = CornerRadius(4f, 4f)
                                    )
                                    bottomY = topY
                                }
                            }
                        }
                    }
                }
            }
        }

        // X 轴日期标签
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (showAllLabels) 8.dp else 2.dp)
        ) {
            buckets.forEachIndexed { idx, bucket ->
                val showLabel = showAllLabels || idx == 0 || idx == buckets.lastIndex || idx % 5 == 0
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (showLabel) {
                        Text(
                            text = if (showAllLabels) DateUtil.formatWeekday(bucket.dayKey) else "${bucket.dayKey % 100}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selectedDayKey == bucket.dayKey) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStatsHint(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.BarChart,
            contentDescription = null,
            modifier = Modifier.size(32.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
        )
        Text(
            text = stringResource(R.string.stats_empty_today),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
