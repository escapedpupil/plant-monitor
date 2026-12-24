package com.example.data.model

/**
 * 五大软件分类，每类对应「植屿」中一条独立的非惩罚植物生长途径。
 * 所有解锁前台时长都会化为对应途径的养分，不存在扣分或枯萎。
 */
enum class AppCategory(
    val id: String,
    val displayName: String,
    val pathwayName: String,
    val shortTrait: String,
    val traitDescription: String,
    val growthVerb: String
) {
    STUDY_PRODUCTIVITY(
        id = "STUDY_PRODUCTIVITY",
        displayName = "学习与效率",
        pathwayName = "青叶枝",
        shortTrait = "挺拔抽叶",
        traitDescription = "主干向上舒展，抽发出更多清朗的翠绿新叶",
        growthVerb = "抽出了清朗新叶"
    ),
    SOCIAL_COMMUNICATION(
        id = "SOCIAL_COMMUNICATION",
        displayName = "社交通讯",
        pathwayName = "暖花簇",
        shortTrait = "暖花绽放",
        traitDescription = "枝梢点缀柔和的粉杏小花与温柔花蕾",
        growthVerb = "绽开了暖杏小花"
    ),
    MEDIA_ENTERTAINMENT(
        id = "MEDIA_ENTERTAINMENT",
        displayName = "影音娱乐",
        pathwayName = "霞露果",
        shortTrait = "凝露挂果",
        traitDescription = "叶片与枝头凝结半透明露珠与柔润浆果",
        growthVerb = "凝结了霞光露珠"
    ),
    GAMES(
        id = "GAMES",
        displayName = "游戏",
        pathwayName = "奇藤芽",
        shortTrait = "奇藤星菌",
        traitDescription = "盆边缠绕灵动卷须奇藤，苔土生长星点小菌",
        growthVerb = "舒展了灵动奇藤"
    ),
    NEWS_READING_TOOLS(
        id = "NEWS_READING_TOOLS",
        displayName = "新闻阅读与工具",
        pathwayName = "磐根脉",
        shortTrait = "厚脉固根",
        traitDescription = "底叶更加厚实宽大，叶脉清晰稳固且根系丰盈",
        growthVerb = "夯实了磐根叶脉"
    );

    companion object {
        fun fromId(id: String?): AppCategory {
            return entries.firstOrNull { it.id == id } ?: NEWS_READING_TOOLS
        }
    }
}

enum class DiaryEntryType(val id: String, val label: String) {
    DAILY_SUMMARY("DAILY_SUMMARY", "每日摘录"),
    STAGE_UP("STAGE_UP", "阶段跃迁"),
    GOAL_REACHED("GOAL_REACHED", "温柔提醒"),
    MILESTONE("MILESTONE", "植屿纪念");

    companion object {
        fun fromId(id: String?): DiaryEntryType {
            return entries.firstOrNull { it.id == id } ?: DAILY_SUMMARY
        }
    }
}

enum class ThemeMode(val id: String, val label: String) {
    SYSTEM("SYSTEM", "跟随系统"),
    LIGHT("LIGHT", "暖阳纸色"),
    DARK("DARK", "温室夜色");

    companion object {
        fun fromId(id: String?): ThemeMode {
            return entries.firstOrNull { it.id == id } ?: SYSTEM
        }
    }
}
