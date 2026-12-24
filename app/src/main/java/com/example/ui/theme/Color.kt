package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.model.AppCategory

// 浅色主题：暖阳纸色 & 柔和自然绿
val CreamBackground = Color(0xFFF6F1E7)
val IvorySurface = Color(0xFFFCF9F2)
val WarmSandContainer = Color(0xFFEBE4D5)
val WarmLine = Color(0xFFDAD0BC)

val SagePrimary = Color(0xFF4F7958)
val SagePrimaryContainer = Color(0xFFD6E6D4)
val SageOnPrimaryContainer = Color(0xFF1F3824)

val TerracottaSecondary = Color(0xFFB97D5B)
val TerracottaContainer = Color(0xFFF4DFD2)
val TerracottaOnContainer = Color(0xFF4B2816)

val MossTertiary = Color(0xFF6A8A82)
val MossContainer = Color(0xFFDCE8E4)

val InkPrimary = Color(0xFF2C352D)
val InkSecondary = Color(0xFF666E63)
val SoftError = Color(0xFFB46057)

// 深色主题：温室夜色（柔和护眼）
val NightBackground = Color(0xFF181F1A)
val NightSurface = Color(0xFF222B24)
val NightContainer = Color(0xFF2C372E)
val NightLine = Color(0xFF3E4B40)

val NightSagePrimary = Color(0xFF8CC295)
val NightSageContainer = Color(0xFF2F4A34)
val NightSageOnContainer = Color(0xFFD4EED8)

val NightTerracotta = Color(0xFFDDA584)
val NightTerracottaContainer = Color(0xFF4F3426)

val NightMossTertiary = Color(0xFF9AC0B7)
val NightInkPrimary = Color(0xFFECE8DF)
val NightInkSecondary = Color(0xFFA8B0A6)

// 五维非惩罚生长途径语义色
@Immutable
data class BotanicalColors(
    val studyLeaf: Color,
    val studyLeafSoft: Color,
    val socialBlossom: Color,
    val socialBlossomSoft: Color,
    val mediaDew: Color,
    val mediaDewSoft: Color,
    val gameVine: Color,
    val gameVineSoft: Color,
    val readingRoot: Color,
    val readingRootSoft: Color,
    val potClay: Color,
    val potClayDark: Color,
    val potRimHighlight: Color,
    val soilColor: Color,
    val stemColor: Color,
    val paperBorder: Color,
    val sunGlow: Color
) {
    fun colorFor(category: AppCategory): Color = when (category) {
        AppCategory.STUDY_PRODUCTIVITY -> studyLeaf
        AppCategory.SOCIAL_COMMUNICATION -> socialBlossom
        AppCategory.MEDIA_ENTERTAINMENT -> mediaDew
        AppCategory.GAMES -> gameVine
        AppCategory.NEWS_READING_TOOLS -> readingRoot
    }

    fun softColorFor(category: AppCategory): Color = when (category) {
        AppCategory.STUDY_PRODUCTIVITY -> studyLeafSoft
        AppCategory.SOCIAL_COMMUNICATION -> socialBlossomSoft
        AppCategory.MEDIA_ENTERTAINMENT -> mediaDewSoft
        AppCategory.GAMES -> gameVineSoft
        AppCategory.NEWS_READING_TOOLS -> readingRootSoft
    }
}

val LightBotanicalColors = BotanicalColors(
    studyLeaf = Color(0xFF5C8D64),
    studyLeafSoft = Color(0xFFE0EDE0),
    socialBlossom = Color(0xFFDF8E7E),
    socialBlossomSoft = Color(0xFFF9E4DF),
    mediaDew = Color(0xFF6F9AB2),
    mediaDewSoft = Color(0xFFE0ECF3),
    gameVine = Color(0xFFC79B4B),
    gameVineSoft = Color(0xFFF6EBD4),
    readingRoot = Color(0xFF8A7E66),
    readingRootSoft = Color(0xFFECE7DB),
    potClay = Color(0xFFC98B6A),
    potClayDark = Color(0xFFA76A4B),
    potRimHighlight = Color(0xFFDEB096),
    soilColor = Color(0xFF6C5746),
    stemColor = Color(0xFF4C724E),
    paperBorder = WarmLine,
    sunGlow = Color(0xFFFFF4D6)
)

val DarkBotanicalColors = BotanicalColors(
    studyLeaf = Color(0xFF86BD8D),
    studyLeafSoft = Color(0xFF283C2B),
    socialBlossom = Color(0xFFE7A294),
    socialBlossomSoft = Color(0xFF442E2A),
    mediaDew = Color(0xFF8BB7CE),
    mediaDewSoft = Color(0xFF263842),
    gameVine = Color(0xFFDDB76D),
    gameVineSoft = Color(0xFF423723),
    readingRoot = Color(0xFFB3A68D),
    readingRootSoft = Color(0xFF353128),
    potClay = Color(0xFFC48868),
    potClayDark = Color(0xFF915D42),
    potRimHighlight = Color(0xFFDBAA8E),
    soilColor = Color(0xFF4F3E31),
    stemColor = Color(0xFF79AC7C),
    paperBorder = NightLine,
    sunGlow = Color(0xFF3B3829)
)

val LocalBotanicalColors = staticCompositionLocalOf { LightBotanicalColors }
