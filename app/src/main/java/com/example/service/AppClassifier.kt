package com.example.service

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import com.example.data.model.AppCategory

data class ClassifiedAppInfo(
    val packageName: String,
    val appLabel: String,
    val category: AppCategory,
    val isUnconfirmed: Boolean
)

/**
 * 仅使用 Manifest <queries> 精准查询桌面可见应用、桌面 Launcher 与输入法，
 * 不依赖 QUERY_ALL_PACKAGES，严格遵循最小权限隐私规范。
 */
class AppClassifier(private val context: Context) {

    private val pm: PackageManager get() = context.packageManager

    fun getExcludedPackages(): Set<String> {
        val excluded = mutableSetOf(
            context.packageName,
            "com.android.systemui",
            "com.android.settings",
            "com.android.launcher",
            "com.android.launcher3",
            "com.google.android.apps.nexuslauncher",
            "com.google.android.permissioncontroller",
            "com.android.permissioncontroller",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.android.vending.billing",
            "android"
        )

        // 动态识别所有桌面 Launcher
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        resolvePackages(homeIntent).forEach { excluded.add(it) }

        // 动态识别所有输入法
        val imeIntent = Intent("android.view.InputMethod")
        resolveServicePackages(imeIntent).forEach { excluded.add(it) }

        return excluded
    }

    fun getLaunchableApps(): List<ClassifiedAppInfo> {
        val excluded = getExcludedPackages()
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val packages = resolvePackages(mainIntent)
            .filter { it !in excluded }
            .distinct()

        return packages.map { pkg -> classifyPackage(pkg) }
            .sortedBy { it.appLabel.lowercase() }
    }

    fun classifyPackage(packageName: String): ClassifiedAppInfo {
        return try {
            val info = getApplicationInfoSafe(packageName)
            val label = pm.getApplicationLabel(info).toString().ifBlank { packageName }
            val systemMapped = mapSystemCategory(info)
            if (systemMapped != null) {
                ClassifiedAppInfo(
                    packageName = packageName,
                    appLabel = label,
                    category = systemMapped,
                    isUnconfirmed = false
                )
            } else {
                val heuristic = mapHeuristicByPackage(packageName, label)
                if (heuristic != null) {
                    ClassifiedAppInfo(
                        packageName = packageName,
                        appLabel = label,
                        category = heuristic,
                        isUnconfirmed = false
                    )
                } else {
                    ClassifiedAppInfo(
                        packageName = packageName,
                        appLabel = label,
                        category = AppCategory.NEWS_READING_TOOLS,
                        isUnconfirmed = true
                    )
                }
            }
        } catch (_: Exception) {
            ClassifiedAppInfo(
                packageName = packageName,
                appLabel = packageName.substringAfterLast('.'),
                category = AppCategory.NEWS_READING_TOOLS,
                isUnconfirmed = true
            )
        }
    }

    fun loadAppIcon(packageName: String): Drawable? {
        return try {
            pm.getApplicationIcon(packageName)
        } catch (_: Exception) {
            null
        }
    }

    private fun mapSystemCategory(info: ApplicationInfo): AppCategory? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return when (info.category) {
                ApplicationInfo.CATEGORY_GAME -> AppCategory.GAMES
                ApplicationInfo.CATEGORY_SOCIAL -> AppCategory.SOCIAL_COMMUNICATION
                ApplicationInfo.CATEGORY_AUDIO,
                ApplicationInfo.CATEGORY_VIDEO,
                ApplicationInfo.CATEGORY_IMAGE -> AppCategory.MEDIA_ENTERTAINMENT
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> AppCategory.STUDY_PRODUCTIVITY
                ApplicationInfo.CATEGORY_NEWS,
                ApplicationInfo.CATEGORY_MAPS -> AppCategory.NEWS_READING_TOOLS
                ApplicationInfo.CATEGORY_ACCESSIBILITY -> AppCategory.NEWS_READING_TOOLS
                else -> null
            }
        }
        @Suppress("DEPRECATION")
        return if ((info.flags and ApplicationInfo.FLAG_IS_GAME) != 0) AppCategory.GAMES else null
    }

    private fun mapHeuristicByPackage(packageName: String, label: String): AppCategory? {
        val pkg = packageName.lowercase()
        val name = label.lowercase()

        // 社交通讯
        val socialKeys = listOf(
            "tencent.mm", "tencent.mobileqq", "whatsapp", "telegram", "discord",
            "slack", "signal", "weibo", "xiaohongshu", "zhihu", "douban",
            "instagram", "facebook", "twitter", "x.android", "snapchat", "line.android",
            "messenger", "contacts", "messaging", "mms", "dialer", "phone"
        )
        if (socialKeys.any { pkg.contains(it) }) return AppCategory.SOCIAL_COMMUNICATION

        // 学习与效率
        val studyKeys = listOf(
            "notion", "obsidian", "anki", "duolingo", "docs", "sheets", "slides",
            "microsoft.office", "wps", "evernote", "todoist", "ticktick", "calendar",
            "keep", "notes", "calculator", "clock", "mail", "gmail", "outlook",
            "zoom", "teams", "feishu", "dingtalk", "classroom", "coursera", "udemy",
            "translate", "dict", "baicizhan", "shanbay", "forest", "pomodoro"
        )
        if (studyKeys.any { pkg.contains(it) } ||
            listOf("笔记", "日历", "词典", "学习", "邮箱", "办公", "待办").any { name.contains(it) }
        ) return AppCategory.STUDY_PRODUCTIVITY

        // 影音娱乐
        val mediaKeys = listOf(
            "bilibili", "youtube", "netflix", "spotify", "music", "video",
            "iqiyi", "youku", "qqlive", "douyin", "tiktok", "kuaishou",
            "twitch", "podcast", "cloudmusic", "qqmusic", "kugou", "gallery",
            "photos", "camera", "movie", "tv", "radio", "hulu", "disney"
        )
        if (mediaKeys.any { pkg.contains(it) } ||
            listOf("音乐", "视频", "影", "相机", "相册", "广播").any { name.contains(it) }
        ) return AppCategory.MEDIA_ENTERTAINMENT

        // 游戏
        val gameKeys = listOf(
            "game", "mihoyo", "genshin", "honkai", "tencent.tmgp", "supercell",
            "minecraft", "roblox", "unity", "riotgames", "pubg", "steam", "chess"
        )
        if (gameKeys.any { pkg.contains(it) } ||
            listOf("游戏", "王者", "原神", "棋", "消除").any { name.contains(it) }
        ) return AppCategory.GAMES

        // 新闻阅读与工具
        val readingToolKeys = listOf(
            "chrome", "browser", "firefox", "edge", "safari", "news", "toutiao",
            "kindle", "weread", "reader", "book", "pdf", "maps", "amap", "baidu.baidumap",
            "weather", "files", "filemanager", "alipay", "taobao", "jd", "meituan", "uber"
        )
        if (readingToolKeys.any { pkg.contains(it) } ||
            listOf("浏览器", "阅读", "书", "新闻", "地图", "天气", "文件").any { name.contains(it) }
        ) return AppCategory.NEWS_READING_TOOLS

        return null
    }

    private fun resolvePackages(intent: Intent): List<String> {
        return try {
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
            resolved.mapNotNull { it.activityInfo?.packageName }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun resolveServicePackages(intent: Intent): List<String> {
        return try {
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentServices(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentServices(intent, 0)
            }
            resolved.mapNotNull { it.serviceInfo?.packageName }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun getApplicationInfoSafe(packageName: String): ApplicationInfo {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getApplicationInfo(packageName, 0)
        }
    }
}
