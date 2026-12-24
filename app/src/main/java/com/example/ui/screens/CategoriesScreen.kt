package com.example.ui.screens

import android.graphics.drawable.Drawable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppCategory
import com.example.ui.AppUsageDisplayItem
import com.example.ui.components.AppIconImage
import com.example.ui.components.CategoryDot
import com.example.ui.components.PaperCard
import com.example.ui.theme.LocalBotanicalColors
import com.example.util.DateUtil

private enum class CategoryFilterKey {
    ALL,
    UNCONFIRMED,
    STUDY,
    SOCIAL,
    MEDIA,
    GAMES,
    READING_TOOLS
}

@Composable
fun CategoriesScreen(
    items: List<AppUsageDisplayItem>,
    loadAppIcon: (String) -> Drawable?,
    onSetCategory: (String, AppCategory) -> Unit,
    onResetAutoCategory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalBotanicalColors.current
    var query by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(CategoryFilterKey.ALL) }
    var editingItem by remember { mutableStateOf<AppUsageDisplayItem?>(null) }

    val unconfirmedCount = remember(items) { items.count { it.isUnconfirmed && !it.isManual } }

    val filtered = remember(items, query, activeFilter) {
        items.filter { app ->
            val matchesQuery = query.isBlank() ||
                app.appLabel.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true)
            val matchesFilter = when (activeFilter) {
                CategoryFilterKey.ALL -> true
                CategoryFilterKey.UNCONFIRMED -> app.isUnconfirmed && !app.isManual
                CategoryFilterKey.STUDY -> app.category == AppCategory.STUDY_PRODUCTIVITY
                CategoryFilterKey.SOCIAL -> app.category == AppCategory.SOCIAL_COMMUNICATION
                CategoryFilterKey.MEDIA -> app.category == AppCategory.MEDIA_ENTERTAINMENT
                CategoryFilterKey.GAMES -> app.category == AppCategory.GAMES
                CategoryFilterKey.READING_TOOLS -> app.category == AppCategory.NEWS_READING_TOOLS
            }
            matchesQuery && matchesFilter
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.categories_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "默认自动读取 Android 系统分类，点击任意应用即可调整其生长途径。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(stringResource(R.string.categories_search_hint)) },
                        leadingIcon = {
                            Icon(imageVector = Icons.Outlined.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(imageVector = Icons.Rounded.Close, contentDescription = "清除搜索")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("category_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = activeFilter == CategoryFilterKey.ALL,
                            onClick = { activeFilter = CategoryFilterKey.ALL },
                            label = { Text("${stringResource(R.string.categories_filter_all)} (${items.size})") }
                        )
                        if (unconfirmedCount > 0) {
                            FilterChip(
                                selected = activeFilter == CategoryFilterKey.UNCONFIRMED,
                                onClick = { activeFilter = CategoryFilterKey.UNCONFIRMED },
                                label = { Text("${stringResource(R.string.categories_filter_unconfirmed)} ($unconfirmedCount)") }
                            )
                        }
                        AppCategory.entries.forEach { cat ->
                            val key = when (cat) {
                                AppCategory.STUDY_PRODUCTIVITY -> CategoryFilterKey.STUDY
                                AppCategory.SOCIAL_COMMUNICATION -> CategoryFilterKey.SOCIAL
                                AppCategory.MEDIA_ENTERTAINMENT -> CategoryFilterKey.MEDIA
                                AppCategory.GAMES -> CategoryFilterKey.GAMES
                                AppCategory.NEWS_READING_TOOLS -> CategoryFilterKey.READING_TOOLS
                            }
                            FilterChip(
                                selected = activeFilter == key,
                                onClick = { activeFilter = key },
                                leadingIcon = { CategoryDot(color = palette.colorFor(cat), size = 8.dp) },
                                label = { Text(cat.displayName) }
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    PaperCard(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.categories_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.packageName }) { app ->
                    val catColor = palette.colorFor(app.category)
                    val catSoft = palette.softColorFor(app.category)
                    PaperCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_category_row_${app.packageName}"),
                        onClick = { editingItem = app }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AppIconImage(
                                drawable = loadAppIcon(app.packageName),
                                label = app.appLabel,
                                accentColor = catColor,
                                size = 42.dp
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = app.appLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    val badgeText = when {
                                        app.isManual -> stringResource(R.string.categories_badge_manual)
                                        app.isUnconfirmed -> stringResource(R.string.categories_badge_unconfirmed)
                                        else -> stringResource(R.string.categories_badge_auto)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (app.isManual) {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        }
                                    ) {
                                        Text(
                                            text = badgeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (app.isManual) {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = if (app.todayDurationMs > 0L) {
                                        "今日 ${DateUtil.formatDurationCompact(app.todayDurationMs)}"
                                    } else {
                                        app.packageName
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = catSoft
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    CategoryDot(color = catColor, size = 7.dp)
                                    Text(
                                        text = app.category.pathwayName,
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

    editingItem?.let { app ->
        CategoryPickerBottomSheet(
            appLabel = app.appLabel,
            currentCategory = app.category,
            isManual = app.isManual,
            onSelectCategory = { cat ->
                onSetCategory(app.packageName, cat)
                editingItem = null
            },
            onResetAuto = {
                onResetAutoCategory(app.packageName)
                editingItem = null
            },
            onDismiss = { editingItem = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryPickerBottomSheet(
    appLabel: String,
    currentCategory: AppCategory,
    isManual: Boolean,
    onSelectCategory: (AppCategory) -> Unit,
    onResetAuto: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val palette = LocalBotanicalColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.categories_sheet_title),
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "为「$appLabel」选择对应的生长途径，变更后将同步更新图表与植物比例。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(4.dp))

            AppCategory.entries.forEach { cat ->
                val selected = cat == currentCategory
                val catColor = palette.colorFor(cat)
                val catSoft = palette.softColorFor(cat)
                PaperCard(
                    containerColor = if (selected) catSoft else MaterialTheme.colorScheme.background,
                    onClick = { onSelectCategory(cat) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CategoryDot(color = catColor, size = 12.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${cat.displayName} · ${cat.pathwayName}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = cat.traitDescription,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "已选中",
                                tint = catColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (isManual && onResetAuto != null) {
                TextButton(
                    onClick = onResetAuto,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Restore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(stringResource(R.string.categories_reset_auto))
                }
            }
        }
    }
}
