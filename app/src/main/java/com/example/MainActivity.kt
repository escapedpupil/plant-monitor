package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.AppCategory
import com.example.service.UsagePermissionHelper
import com.example.ui.MainViewModel
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.DiaryScreen
import com.example.ui.screens.GardenScreen
import com.example.ui.screens.PermissionOnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.theme.ZhiYuTheme

private const val ROUTE_GARDEN = "garden"
private const val ROUTE_STATS = "stats"
private const val ROUTE_CATEGORIES = "categories"
private const val ROUTE_DIARY = "diary"
private const val ROUTE_SETTINGS = "settings"

private data class TopDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val topDestinations = listOf(
    TopDestination(ROUTE_GARDEN, R.string.nav_garden, Icons.Rounded.Spa, Icons.Outlined.Spa),
    TopDestination(ROUTE_STATS, R.string.nav_stats, Icons.Rounded.BarChart, Icons.Outlined.BarChart),
    TopDestination(ROUTE_CATEGORIES, R.string.nav_categories, Icons.Rounded.Category, Icons.Outlined.Category),
    TopDestination(ROUTE_DIARY, R.string.nav_diary, Icons.Rounded.AutoStories, Icons.Outlined.AutoStories)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as ZhiYuApplication).repository
        setContent {
            val vm: MainViewModel = viewModel(factory = MainViewModel.Factory(repository))
            val settings by vm.settings.collectAsStateWithLifecycle()

            ZhiYuTheme(themeMode = settings.themeMode) {
                ZhiYuAppRoot(viewModel = vm)
            }
        }
    }
}

@Composable
private fun ZhiYuAppRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // 每次返回前台立即重新校验使用情况访问权限并增量同步解锁时长
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsAndSync(lookbackDays = 7, showZeroFeedback = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hasUsagePermission by viewModel.hasUsagePermission.collectAsStateWithLifecycle()
    val hasNotificationPermission by viewModel.hasNotificationPermission.collectAsStateWithLifecycle()
    val profile by viewModel.plantProfile.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val syncBannerText by viewModel.syncBannerText.collectAsStateWithLifecycle()
    val statsPeriod by viewModel.statsPeriod.collectAsStateWithLifecycle()
    val recentUsageRows by viewModel.recentUsageRows.collectAsStateWithLifecycle()
    val todayUsageRows by viewModel.todayUsageRows.collectAsStateWithLifecycle()
    val appCatalogWithUsage by viewModel.appCatalogWithUsage.collectAsStateWithLifecycle()
    val diaryEntries by viewModel.diaryEntries.collectAsStateWithLifecycle()

    val todayTotalMs = remember(todayUsageRows) { todayUsageRows.sumOf { it.durationMs } }
    val todayByCategory = remember(todayUsageRows) {
        AppCategory.entries.associateWith { cat ->
            todayUsageRows.filter { it.category == cat }.sumOf { it.durationMs }
        }
    }

    val openUsageSettings: () -> Unit = {
        runCatching {
            context.startActivity(UsagePermissionHelper.createUsageAccessSettingsIntent(context))
        }
    }

    // 首次未授权且尚未产生任何本地成长数据时，展示治愈系权限引导页
    if (!hasUsagePermission && profile.totalDurationMs == 0L) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            PermissionOnboardingScreen(
                onGrantPermissionClick = openUsageSettings,
                onCheckAgainClick = { viewModel.refreshPermissionsAndSync(lookbackDays = 7, showZeroFeedback = true) },
                modifier = Modifier.padding(innerPadding)
            )
        }
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_GARDEN
    val showNavigationChrome = currentRoute in topDestinations.map { it.route }

    val navigateToTop: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (showNavigationChrome && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTop(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showNavigationChrome && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTop(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_GARDEN,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_GARDEN) {
                        GardenScreen(
                            profile = profile,
                            todayTotalMs = todayTotalMs,
                            todayByCategory = todayByCategory,
                            settings = settings,
                            hasUsagePermission = hasUsagePermission,
                            isSyncing = isSyncing,
                            syncBannerText = syncBannerText,
                            onSyncNow = { viewModel.syncNow() },
                            onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
                            onOpenPermissionSettings = openUsageSettings,
                            onUpdateNickname = { viewModel.updatePlantNickname(it) },
                            onOpenStatsTab = { navigateToTop(ROUTE_STATS) }
                        )
                    }

                    composable(ROUTE_STATS) {
                        StatsScreen(
                            period = statsPeriod,
                            onPeriodSelected = { viewModel.setStatsPeriod(it) },
                            recentUsageRows = recentUsageRows,
                            todayUsageRows = todayUsageRows,
                            settings = settings,
                            loadAppIcon = { pkg -> viewModel.repository.loadAppIcon(pkg) },
                            onReclassifyApp = { pkg, _, newCat ->
                                viewModel.setManualCategory(pkg, newCat)
                            }
                        )
                    }

                    composable(ROUTE_CATEGORIES) {
                        CategoriesScreen(
                            items = appCatalogWithUsage,
                            loadAppIcon = { pkg -> viewModel.repository.loadAppIcon(pkg) },
                            onSetCategory = { pkg, cat -> viewModel.setManualCategory(pkg, cat) },
                            onResetAutoCategory = { pkg -> viewModel.resetAppToAutoCategory(pkg) }
                        )
                    }

                    composable(ROUTE_DIARY) {
                        DiaryScreen(
                            entries = diaryEntries,
                            themeMode = settings.themeMode
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            profile = profile,
                            settings = settings,
                            hasUsagePermission = hasUsagePermission,
                            hasNotificationPermission = hasNotificationPermission,
                            onBack = { navController.popBackStack() },
                            onUpdateNickname = { viewModel.updatePlantNickname(it) },
                            onUpdateDailyGoal = { viewModel.setDailyGoalMinutes(it) },
                            onToggleNotifications = { viewModel.setNotificationsEnabled(it) },
                            onNotificationPermissionResult = { viewModel.refreshNotificationPermissionState() },
                            onUpdateCategoryThreshold = { cat, mins ->
                                viewModel.setCategoryThreshold(cat, mins)
                            },
                            onUpdateDndHours = { start, end -> viewModel.setDndHours(start, end) },
                            onUpdateThemeMode = { viewModel.setThemeMode(it) },
                            onOpenUsagePermissionSettings = openUsageSettings,
                            onSyncNow = { viewModel.syncNow() }
                        )
                    }
                }
            }
        }
    }
}
