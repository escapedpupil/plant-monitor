package com.example.data.model

/**
 * 单株长期陪伴植物的五阶成长体系（永不枯萎）。
 * 1 分钟解锁前台时长 = 1 XP。
 */
enum class PlantStage(
    val level: Int,
    val title: String,
    val subtitle: String,
    val minXp: Long,
    val nextXp: Long?
) {
    SEED(
        level = 1,
        title = "沉睡种子",
        subtitle = "破土萌发 · 正在收集第一缕晨光",
        minXp = 0L,
        nextXp = 60L
    ),
    SPROUT(
        level = 2,
        title = "初生嫩芽",
        subtitle = "双叶初展 · 轻盈呼吸每一刻陪伴",
        minXp = 60L,
        nextXp = 300L
    ),
    SAPLING(
        level = 3,
        title = "舒展小苗",
        subtitle = "枝干分叉 · 五条途径开始显现印记",
        minXp = 300L,
        nextXp = 900L
    ),
    POTTED(
        level = 4,
        title = "繁茂盆栽",
        subtitle = "五途显化 · 花叶露藤错落共生",
        minXp = 900L,
        nextXp = 2400L
    ),
    SYMBIOTIC_TREE(
        level = 5,
        title = "奇境共生树",
        subtitle = "永伴长青 · 随每日轨迹自由演化形态",
        minXp = 2400L,
        nextXp = null
    );

    companion object {
        fun fromXp(totalXp: Long): PlantStage {
            return entries.lastOrNull { totalXp >= it.minXp } ?: SEED
        }

        fun progressInStage(totalXp: Long): Float {
            val stage = fromXp(totalXp)
            val next = stage.nextXp ?: return 1f
            val span = (next - stage.minXp).coerceAtLeast(1L)
            return ((totalXp - stage.minXp).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        }
    }
}
