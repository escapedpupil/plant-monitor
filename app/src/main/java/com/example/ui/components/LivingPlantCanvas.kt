package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.data.local.PlantProfileEntity
import com.example.data.model.AppCategory
import com.example.data.model.PlantStage
import com.example.ui.theme.LocalBotanicalColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 动态手绘水彩风参数化植物画布。
 * 植物完全根据单株总成长阶段 + 五条软件分类生长途径实时演化形态：
 * - 学习与效率（青叶枝）：更高挺的枝干与丰盈翠绿叶片
 * - 社交通讯（暖花簇）：枝梢绽放的柔杏五瓣花与花蕾
 * - 影音娱乐（霞露果）：枝叶悬挂半透明露珠与微光浆果
 * - 游戏（奇藤芽）：花盆边缘螺旋卷须藤蔓与苔土星点小菌
 * - 新闻阅读与工具（磐根脉）：宽厚底叶、清晰叶脉与盆土石子根纹
 */
@Composable
fun LivingPlantCanvas(
    profile: PlantProfileEntity,
    modifier: Modifier = Modifier,
    showBurst: Boolean = false
) {
    val palette = LocalBotanicalColors.current
    val stage = PlantStage.fromXp(profile.totalXp)

    val studyShare = profile.shareForCategory(AppCategory.STUDY_PRODUCTIVITY)
    val socialShare = profile.shareForCategory(AppCategory.SOCIAL_COMMUNICATION)
    val mediaShare = profile.shareForCategory(AppCategory.MEDIA_ENTERTAINMENT)
    val gameShare = profile.shareForCategory(AppCategory.GAMES)
    val readingShare = profile.shareForCategory(AppCategory.NEWS_READING_TOOLS)

    val infiniteTransition = rememberInfiniteTransition(label = "plant_breeze")
    val sway by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sway"
    )
    val motePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "mote_phase"
    )

    val hasAnyUsage = profile.totalDurationMs > 0L

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val unit = min(w, h)
        val centerX = w * 0.5f

        // 柔和晨光晕
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.sunGlow.copy(alpha = 0.65f), Color.Transparent),
                center = Offset(centerX, h * 0.36f),
                radius = unit * 0.46f
            ),
            radius = unit * 0.46f,
            center = Offset(centerX, h * 0.36f)
        )

        // 盆底坐标
        val potWidth = unit * 0.38f
        val potHeight = unit * 0.25f
        val potTopY = h * 0.68f
        val soilCenter = Offset(centerX, potTopY + potHeight * 0.14f)

        // 地面柔和投影
        drawOval(
            color = Color.Black.copy(alpha = 0.08f),
            topLeft = Offset(centerX - potWidth * 0.54f, potTopY + potHeight * 0.90f),
            size = Size(potWidth * 1.08f, potHeight * 0.22f)
        )

        // --- 盆土后方的磐根厚叶（新闻阅读与工具）---
        val basalCount = if (!hasAnyUsage) 2 else (2 + (readingShare * 4f).toInt()).coerceIn(2, 5)
        drawBasalLeaves(
            origin = soilCenter,
            unit = unit,
            count = basalCount,
            sway = sway,
            leafColor = palette.readingRoot,
            veinColor = palette.sunGlow.copy(alpha = 0.55f),
            stageLevel = stage.level
        )

        // --- 植物主体随微风摇曳 ---
        rotate(degrees = sway * (1.2f + stage.level * 0.2f), pivot = soilCenter) {
            val leafColor = palette.studyLeaf
            val blossomColor = palette.socialBlossom
            val dewColor = palette.mediaDew
            val vineColor = palette.gameVine
            val stemColor = palette.stemColor

            when (stage) {
                PlantStage.SEED -> {
                    drawSeedStage(
                        origin = soilCenter,
                        unit = unit,
                        leafColor = leafColor,
                        potClay = palette.potClayDark,
                        accentDew = if (mediaShare > 0.15f) dewColor else null,
                        accentFlower = if (socialShare > 0.15f) blossomColor else null
                    )
                }
                else -> {
                    val levelFactor = when (stage) {
                        PlantStage.SPROUT -> 0.42f
                        PlantStage.SAPLING -> 0.64f
                        PlantStage.POTTED -> 0.84f
                        else -> 1.0f
                    }
                    // 学习途径额外让茎干更挺拔
                    val heightBoost = 1f + studyShare * 0.18f
                    val stemHeight = unit * 0.44f * levelFactor * heightBoost

                    // 构建主干贝塞尔路径
                    val swayShift = sway * unit * 0.018f
                    val tip = Offset(centerX + swayShift, soilCenter.y - stemHeight)
                    val ctrl1 = Offset(centerX - unit * 0.05f * levelFactor, soilCenter.y - stemHeight * 0.38f)
                    val ctrl2 = Offset(centerX + unit * 0.06f * levelFactor, soilCenter.y - stemHeight * 0.72f)

                    val stemPath = Path().apply {
                        moveTo(soilCenter.x, soilCenter.y + 4f)
                        cubicTo(ctrl1.x, ctrl1.y, ctrl2.x, ctrl2.y, tip.x, tip.y)
                    }
                    drawPath(
                        path = stemPath,
                        color = stemColor,
                        style = Stroke(
                            width = unit * (0.022f + levelFactor * 0.012f),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    // 分枝（第 3 阶及以上逐渐繁茂）
                    val branchTips = mutableListOf<Offset>()
                    branchTips.add(tip)

                    val branchCount = when (stage) {
                        PlantStage.SPROUT -> 2
                        PlantStage.SAPLING -> 4
                        PlantStage.POTTED -> 6
                        else -> 8
                    }
                    val extraLeafFromStudy = (studyShare * 4f).toInt()
                    val totalBranches = (branchCount + extraLeafFromStudy).coerceAtMost(11)

                    for (i in 0 until totalBranches) {
                        val t = 0.28f + (i.toFloat() / totalBranches.coerceAtLeast(1)) * 0.68f
                        val anchor = cubicPoint(soilCenter, ctrl1, ctrl2, tip, t)
                        val side = if (i % 2 == 0) -1f else 1f
                        val branchLen = unit * (0.09f + (1f - t * 0.45f) * 0.14f) * levelFactor
                        val endX = anchor.x + side * branchLen
                        val endY = anchor.y - branchLen * (0.35f + (i % 3) * 0.12f)
                        val endPt = Offset(endX, endY)
                        val bCtrl = Offset(anchor.x + side * branchLen * 0.42f, anchor.y - branchLen * 0.06f)

                        if (stage.level >= 3 || i >= totalBranches - 2) {
                            val bPath = Path().apply {
                                moveTo(anchor.x, anchor.y)
                                quadraticTo(bCtrl.x, bCtrl.y, endPt.x, endPt.y)
                            }
                            drawPath(
                                path = bPath,
                                color = stemColor.copy(alpha = 0.9f),
                                style = Stroke(width = unit * 0.012f, cap = StrokeCap.Round)
                            )
                        }

                        // 绘制青叶枝叶片（学习途径强化叶片舒展度）
                        val leafSize = unit * (0.075f + studyShare * 0.028f) * (0.72f + levelFactor * 0.35f)
                        val angleDeg = if (side < 0) -140f + (i % 3) * 14f else -40f - (i % 3) * 14f
                        val tintedLeaf = if (i % 3 == 0) leafColor else leafColor.copy(alpha = 0.88f)
                        drawBotanicalLeaf(
                            anchor = if (stage.level >= 3) endPt else anchor,
                            length = leafSize,
                            angleDeg = angleDeg,
                            fillColor = tintedLeaf,
                            veinColor = palette.sunGlow.copy(alpha = 0.55f),
                            outlineColor = stemColor.copy(alpha = 0.35f)
                        )
                        branchTips.add(endPt)
                    }

                    // 顶芽双叶
                    drawBotanicalLeaf(
                        anchor = tip,
                        length = unit * 0.088f * (0.65f + levelFactor * 0.4f),
                        angleDeg = -118f,
                        fillColor = leafColor,
                        veinColor = palette.sunGlow.copy(alpha = 0.6f),
                        outlineColor = stemColor.copy(alpha = 0.35f)
                    )
                    drawBotanicalLeaf(
                        anchor = tip,
                        length = unit * 0.084f * (0.65f + levelFactor * 0.4f),
                        angleDeg = -62f,
                        fillColor = leafColor.copy(alpha = 0.92f),
                        veinColor = palette.sunGlow.copy(alpha = 0.6f),
                        outlineColor = stemColor.copy(alpha = 0.35f)
                    )

                    // --- 社交通讯途径：暖花簇 ---
                    val flowerCount = when {
                        !hasAnyUsage -> 1
                        socialShare > 0.05f -> (1 + (socialShare * 7f).toInt()).coerceIn(1, 6)
                        else -> if (stage.level >= 4) 1 else 0
                    }
                    for (f in 0 until flowerCount) {
                        val pos = branchTips[f % branchTips.size]
                        val flowerR = unit * (0.028f + socialShare * 0.014f) * (0.75f + levelFactor * 0.25f)
                        val offsetX = if (f % 2 == 0) unit * 0.01f else -unit * 0.012f
                        drawBlossomCluster(
                            center = Offset(pos.x + offsetX, pos.y - flowerR * 0.4f),
                            radius = flowerR,
                            petalColor = blossomColor,
                            coreColor = palette.sunGlow
                        )
                    }

                    // --- 影音娱乐途径：霞露果（露珠与柔和浆果）---
                    val dewCount = when {
                        !hasAnyUsage -> 1
                        mediaShare > 0.05f -> (1 + (mediaShare * 8f).toInt()).coerceIn(1, 7)
                        else -> 0
                    }
                    for (d in 0 until dewCount) {
                        val pos = branchTips[(d * 2 + 1) % branchTips.size]
                        val r = unit * (0.015f + (d % 2) * 0.006f + mediaShare * 0.006f)
                        val dropPos = Offset(pos.x + ((d % 3) - 1) * unit * 0.026f, pos.y + unit * 0.028f)
                        drawDewBerry(dropPos, r, dewColor)
                    }
                }
            }
        }

        // --- 陶土手绘花盆 ---
        drawTerracottaPot(
            centerX = centerX,
            topY = potTopY,
            potWidth = potWidth,
            potHeight = potHeight,
            potClay = palette.potClay,
            potClayDark = palette.potClayDark,
            rimHighlight = palette.potRimHighlight,
            soilColor = palette.soilColor,
            readingShare = readingShare,
            stoneColor = palette.readingRoot
        )

        // --- 游戏途径：奇藤卷须与苔土星点小菌 ---
        val showVine = !hasAnyUsage || gameShare > 0.04f || stage.level >= 4
        if (showVine) {
            drawGameVinesAndMushrooms(
                centerX = centerX,
                potTopY = potTopY,
                potWidth = potWidth,
                potHeight = potHeight,
                unit = unit,
                gameShare = if (!hasAnyUsage) 0.12f else gameShare,
                vineColor = palette.gameVine,
                leafColor = palette.studyLeaf,
                capColor = palette.socialBlossom
            )
        }

        // --- 飘浮光点（晨光微尘 / 实时结算光粒）---
        val moteCount = if (showBurst) 14 else 6
        for (m in 0 until moteCount) {
            val phase = (motePhase + m * 0.17f) % 1f
            val xDrift = sin((phase * 2.0 * PI + m).toDouble()).toFloat() * unit * 0.04f
            val mx = centerX + ((m % 5) - 2) * unit * 0.11f + xDrift
            val my = h * (0.62f - phase * 0.48f)
            val alpha = sin(phase * PI).toFloat() * if (showBurst) 0.85f else 0.45f
            val color = when (m % 3) {
                0 -> palette.sunGlow
                1 -> palette.socialBlossom
                else -> palette.mediaDew
            }
            drawCircle(
                color = color.copy(alpha = alpha.coerceIn(0f, 1f)),
                radius = unit * if (showBurst) 0.012f else 0.008f,
                center = Offset(mx, my)
            )
        }
    }
}

private fun DrawScope.drawSeedStage(
    origin: Offset,
    unit: Float,
    leafColor: Color,
    potClay: Color,
    accentDew: Color?,
    accentFlower: Color?
) {
    // 破土小种子
    drawOval(
        color = potClay,
        topLeft = Offset(origin.x - unit * 0.045f, origin.y - unit * 0.042f),
        size = Size(unit * 0.09f, unit * 0.068f)
    )
    // 顶出嫩绿小芽
    drawBotanicalLeaf(
        anchor = Offset(origin.x, origin.y - unit * 0.036f),
        length = unit * 0.062f,
        angleDeg = -112f,
        fillColor = leafColor,
        veinColor = Color.White.copy(alpha = 0.45f),
        outlineColor = leafColor.copy(alpha = 0.6f)
    )
    drawBotanicalLeaf(
        anchor = Offset(origin.x, origin.y - unit * 0.036f),
        length = unit * 0.056f,
        angleDeg = -64f,
        fillColor = leafColor.copy(alpha = 0.9f),
        veinColor = Color.White.copy(alpha = 0.45f),
        outlineColor = leafColor.copy(alpha = 0.6f)
    )
    if (accentDew != null) {
        drawDewBerry(Offset(origin.x - unit * 0.04f, origin.y - unit * 0.08f), unit * 0.014f, accentDew)
    }
    if (accentFlower != null) {
        drawBlossomCluster(Offset(origin.x + unit * 0.045f, origin.y - unit * 0.075f), unit * 0.02f, accentFlower, Color(0xFFFFF4D6))
    }
}

private fun DrawScope.drawBasalLeaves(
    origin: Offset,
    unit: Float,
    count: Int,
    sway: Float,
    leafColor: Color,
    veinColor: Color,
    stageLevel: Int
) {
    val scale = 0.65f + stageLevel * 0.1f
    for (i in 0 until count) {
        val t = if (count == 1) 0f else (i.toFloat() / (count - 1)) * 2f - 1f
        val angle = -90f + t * 58f + sway * 1.6f
        val len = unit * (0.11f + (1f - kotlin.math.abs(t)) * 0.03f) * scale
        drawBotanicalLeaf(
            anchor = Offset(origin.x + t * unit * 0.045f, origin.y + unit * 0.008f),
            length = len,
            angleDeg = angle,
            fillColor = leafColor.copy(alpha = 0.72f),
            veinColor = veinColor,
            outlineColor = leafColor.copy(alpha = 0.45f)
        )
    }
}

private fun DrawScope.drawBotanicalLeaf(
    anchor: Offset,
    length: Float,
    angleDeg: Float,
    fillColor: Color,
    veinColor: Color,
    outlineColor: Color
) {
    rotate(degrees = angleDeg, pivot = anchor) {
        val width = length * 0.46f
        val path = Path().apply {
            moveTo(anchor.x, anchor.y)
            cubicTo(
                anchor.x + length * 0.25f, anchor.y - width,
                anchor.x + length * 0.78f, anchor.y - width * 0.72f,
                anchor.x + length, anchor.y
            )
            cubicTo(
                anchor.x + length * 0.78f, anchor.y + width * 0.72f,
                anchor.x + length * 0.25f, anchor.y + width,
                anchor.x, anchor.y
            )
            close()
        }
        drawPath(path = path, color = fillColor)
        drawPath(
            path = path,
            color = outlineColor,
            style = Stroke(width = length * 0.032f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // 柔和叶脉
        drawLine(
            color = veinColor,
            start = Offset(anchor.x + length * 0.08f, anchor.y),
            end = Offset(anchor.x + length * 0.84f, anchor.y),
            strokeWidth = length * 0.028f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawBlossomCluster(
    center: Offset,
    radius: Float,
    petalColor: Color,
    coreColor: Color
) {
    for (i in 0 until 5) {
        val angle = (i * 72.0 - 90.0) * PI / 180.0
        val petalCenter = Offset(
            center.x + cos(angle).toFloat() * radius * 0.72f,
            center.y + sin(angle).toFloat() * radius * 0.72f
        )
        drawCircle(color = petalColor, radius = radius * 0.56f, center = petalCenter)
    }
    drawCircle(color = coreColor, radius = radius * 0.36f, center = center)
}

private fun DrawScope.drawDewBerry(
    center: Offset,
    radius: Float,
    color: Color
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.85f), color, color.copy(alpha = 0.85f)),
            center = Offset(center.x - radius * 0.28f, center.y - radius * 0.28f),
            radius = radius * 1.4f
        ),
        radius = radius,
        center = center
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.78f),
        radius = radius * 0.28f,
        center = Offset(center.x - radius * 0.30f, center.y - radius * 0.30f)
    )
}

private fun DrawScope.drawTerracottaPot(
    centerX: Float,
    topY: Float,
    potWidth: Float,
    potHeight: Float,
    potClay: Color,
    potClayDark: Color,
    rimHighlight: Color,
    soilColor: Color,
    readingShare: Float,
    stoneColor: Color
) {
    val bodyTopW = potWidth * 0.88f
    val bodyBottomW = potWidth * 0.62f
    val rimHeight = potHeight * 0.22f

    // 盆体梯形圆润路径
    val bodyPath = Path().apply {
        moveTo(centerX - bodyTopW * 0.5f, topY + rimHeight * 0.75f)
        lineTo(centerX + bodyTopW * 0.5f, topY + rimHeight * 0.75f)
        lineTo(centerX + bodyBottomW * 0.5f, topY + potHeight * 0.90f)
        quadraticTo(centerX, topY + potHeight * 1.03f, centerX - bodyBottomW * 0.5f, topY + potHeight * 0.90f)
        close()
    }
    drawPath(
        path = bodyPath,
        brush = Brush.horizontalGradient(
            colors = listOf(rimHighlight, potClay, potClayDark),
            startX = centerX - bodyTopW * 0.5f,
            endX = centerX + bodyTopW * 0.5f
        )
    )
    drawPath(
        path = bodyPath,
        color = potClayDark.copy(alpha = 0.5f),
        style = Stroke(width = 2.5f, join = StrokeJoin.Round)
    )

    // 盆口边缘
    drawRoundRect(
        brush = Brush.horizontalGradient(
            colors = listOf(rimHighlight, potClay, potClayDark),
            startX = centerX - potWidth * 0.5f,
            endX = centerX + potWidth * 0.5f
        ),
        topLeft = Offset(centerX - potWidth * 0.5f, topY),
        size = Size(potWidth, rimHeight),
        cornerRadius = CornerRadius(rimHeight * 0.48f, rimHeight * 0.48f)
    )

    // 土壤椭圆
    drawOval(
        color = soilColor,
        topLeft = Offset(centerX - bodyTopW * 0.47f, topY + rimHeight * 0.14f),
        size = Size(bodyTopW * 0.94f, rimHeight * 0.72f)
    )

    // 新闻阅读与工具带来的温润根石纹
    val pebbleCount = (2 + (readingShare * 4f).toInt()).coerceIn(2, 5)
    for (p in 0 until pebbleCount) {
        val px = centerX + ((p - pebbleCount / 2f) + 0.5f) * (bodyTopW * 0.15f)
        val py = topY + rimHeight * (0.48f + (p % 2) * 0.12f)
        drawOval(
            color = stoneColor.copy(alpha = 0.65f),
            topLeft = Offset(px - 6f, py - 3.5f),
            size = Size(12f, 7f)
        )
    }

    // 盆身手绘弧线质感装饰
    val decoY = topY + potHeight * 0.56f
    drawArc(
        color = rimHighlight.copy(alpha = 0.42f),
        startAngle = 20f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(centerX - bodyTopW * 0.34f, decoY - 12f),
        size = Size(bodyTopW * 0.68f, 20f),
        style = Stroke(width = 3f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawGameVinesAndMushrooms(
    centerX: Float,
    potTopY: Float,
    potWidth: Float,
    potHeight: Float,
    unit: Float,
    gameShare: Float,
    vineColor: Color,
    leafColor: Color,
    capColor: Color
) {
    // 左侧垂坠卷须奇藤
    val startX = centerX - potWidth * 0.42f
    val startY = potTopY + potHeight * 0.16f
    val dropLen = potHeight * (0.46f + gameShare * 0.36f)
    val vinePath = Path().apply {
        moveTo(startX, startY)
        cubicTo(
            startX - unit * 0.08f, startY + dropLen * 0.28f,
            startX + unit * 0.03f, startY + dropLen * 0.68f,
            startX - unit * 0.05f, startY + dropLen
        )
    }
    drawPath(
        path = vinePath,
        color = vineColor,
        style = Stroke(width = unit * 0.012f, cap = StrokeCap.Round)
    )
    drawBotanicalLeaf(
        anchor = Offset(startX - unit * 0.035f, startY + dropLen * 0.45f),
        length = unit * 0.048f,
        angleDeg = 155f,
        fillColor = leafColor.copy(alpha = 0.85f),
        veinColor = Color.White.copy(alpha = 0.4f),
        outlineColor = vineColor.copy(alpha = 0.5f)
    )
    drawBotanicalLeaf(
        anchor = Offset(startX - unit * 0.02f, startY + dropLen * 0.78f),
        length = unit * 0.04f,
        angleDeg = 128f,
        fillColor = vineColor.copy(alpha = 0.9f),
        veinColor = Color.White.copy(alpha = 0.4f),
        outlineColor = vineColor.copy(alpha = 0.5f)
    )

    // 右侧星点小菌（童话感点缀）
    val mushX = centerX + potWidth * 0.24f
    val mushBaseY = potTopY + potHeight * 0.14f
    val mushH = unit * (0.038f + gameShare * 0.016f)
    drawLine(
        color = Color(0xFFF3EBDC),
        start = Offset(mushX, mushBaseY),
        end = Offset(mushX, mushBaseY - mushH),
        strokeWidth = unit * 0.015f,
        cap = StrokeCap.Round
    )
    drawArc(
        color = capColor.copy(alpha = 0.92f),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(mushX - mushH * 0.62f, mushBaseY - mushH * 1.48f),
        size = Size(mushH * 1.24f, mushH * 0.95f)
    )
    drawCircle(
        color = Color(0xFFFFF8E8),
        radius = mushH * 0.11f,
        center = Offset(mushX - mushH * 0.2f, mushBaseY - mushH * 1.15f)
    )
    drawCircle(
        color = Color(0xFFFFF8E8),
        radius = mushH * 0.08f,
        center = Offset(mushX + mushH * 0.22f, mushBaseY - mushH * 1.10f)
    )
}

private fun cubicPoint(p0: Offset, p1: Offset, p2: Offset, p3: Offset, t: Float): Offset {
    val u = 1f - t
    val tt = t * t
    val uu = u * u
    val uuu = uu * u
    val ttt = tt * t
    return Offset(
        x = uuu * p0.x + 3f * uu * t * p1.x + 3f * u * tt * p2.x + ttt * p3.x,
        y = uuu * p0.y + 3f * uu * t * p1.y + 3f * u * tt * p2.y + ttt * p3.y
    )
}
