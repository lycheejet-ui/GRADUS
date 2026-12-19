package com.gradus.app.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gradus.app.ui.theme.GradusTokens
import kotlin.math.floor

private val weekDayLabels = listOf("一", "二", "三", "四", "五", "六", "日")

/** Compact 3-step brand mark for the v2 top bar. */
@Composable
fun GradusStairMark(modifier: Modifier = Modifier) {
    val baseColor = GradusTokens.iconLightPart
    val accentColor = MaterialTheme.colorScheme.primary
    Canvas(
        modifier = modifier
            .size(24.dp)
            .semantics { contentDescription = "GRADUS 标志" },
    ) {
        val stroke = size.minDimension * 0.14f
        val unit = size.minDimension / 4f
        val basePath = Path().apply {
            moveTo(unit * 0.5f, unit * 3.2f)
            lineTo(unit * 1.5f, unit * 3.2f)
            lineTo(unit * 1.5f, unit * 2.1f)
            lineTo(unit * 2.5f, unit * 2.1f)
            lineTo(unit * 2.5f, unit * 1.0f)
            lineTo(unit * 3.5f, unit * 1.0f)
        }
        val topPath = Path().apply {
            moveTo(unit * 2.5f, unit * 2.1f)
            lineTo(unit * 2.5f, unit * 1.0f)
            lineTo(unit * 3.5f, unit * 1.0f)
        }
        drawPath(basePath, color = baseColor, style = Stroke(width = stroke, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
        drawPath(topPath, color = accentColor, style = Stroke(width = stroke, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
    }
}

/**
 * GRADUS v2 motif: linearly ascending rounded bars representing progress toward a target.
 * Completed bars use accent; the active bar fills horizontally by fraction; remaining bars use barIdle.
 */
@Composable
fun StepBars(
    progress: Float,
    count: Int,
    modifier: Modifier = Modifier,
    height: Dp = 36.dp,
    description: String = "进度",
) {
    val safeCount = count.coerceAtLeast(1)
    val clamped = progress.coerceIn(0f, 1f)
    val filledExact = clamped * safeCount
    val fullBars = floor(filledExact).toInt()
    val partialFraction = (filledExact - fullBars).coerceIn(0f, 1f)
    val accent = MaterialTheme.colorScheme.primary
    val idle = GradusTokens.barIdle

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = "$description ${(clamped * 100).toInt()}%" },
    ) {
        val gap = 6.dp.toPx()
        val barWidth = ((size.width - gap * (safeCount - 1)) / safeCount).coerceAtLeast(2.dp.toPx())
        val minHeight = size.height * 0.28f
        val maxHeight = size.height
        val radius = (barWidth * 0.34f).coerceAtMost(7.dp.toPx())

        for (index in 0 until safeCount) {
            val ratio = if (safeCount == 1) 1f else index.toFloat() / (safeCount - 1).toFloat()
            val barHeight = minHeight + (maxHeight - minHeight) * ratio
            val left = index * (barWidth + gap)
            val top = size.height - barHeight
            val corner = CornerRadius(radius, radius)

            when {
                index < fullBars -> {
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = corner,
                    )
                }
                index == fullBars && partialFraction > 0.01f -> {
                    drawRoundRect(
                        color = idle,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = corner,
                    )
                    clipRect(left = left, top = top, right = left + barWidth * partialFraction, bottom = size.height) {
                        drawRoundRect(
                            color = accent,
                            topLeft = Offset(left, top),
                            size = Size(barWidth, barHeight),
                            cornerRadius = corner,
                        )
                    }
                }
                else -> {
                    drawRoundRect(
                        color = idle,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = corner,
                    )
                }
            }
        }
    }
}

/** 7-bar ascending rank ladder for the Ranks screen. */
@Composable
fun StepLadderBars(
    currentLevel: Int,
    modifier: Modifier = Modifier,
    totalLevels: Int = 7,
    height: Dp = 44.dp,
) {
    val accent = MaterialTheme.colorScheme.primary
    val accentDim = GradusTokens.accentDim
    val idle = GradusTokens.barIdle
    val safeTotal = totalLevels.coerceAtLeast(1)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = "经验等级阶梯，当前第 $currentLevel 级" },
    ) {
        val gap = 8.dp.toPx()
        val barWidth = ((size.width - gap * (safeTotal - 1)) / safeTotal).coerceAtLeast(4.dp.toPx())
        val minHeight = size.height * 0.25f
        val maxHeight = size.height
        val radius = (barWidth * 0.24f).coerceAtMost(8.dp.toPx())

        for (index in 0 until safeTotal) {
            val levelNumber = index + 1
            val ratio = if (safeTotal == 1) 1f else index.toFloat() / (safeTotal - 1).toFloat()
            val barHeight = minHeight + (maxHeight - minHeight) * ratio
            val left = index * (barWidth + gap)
            val top = size.height - barHeight
            val color = when {
                levelNumber == currentLevel.coerceIn(1, safeTotal) -> accent
                levelNumber < currentLevel -> accentDim
                else -> idle
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(radius, radius),
            )
        }
    }
}

/** Monday–Sunday ascending-order streak strip (height indicates day order only). */
@Composable
fun WeekStreakBars(
    trainedDays: List<Boolean>,
    todayIndex: Int,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    val idle = GradusTokens.barIdle
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val days = List(7) { index -> trainedDays.getOrElse(index) { false } }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .semantics { contentDescription = "本周训练分布，已完成 ${days.count { it }} 天" },
        ) {
            val gap = 8.dp.toPx()
            val barWidth = ((size.width - gap * 6) / 7f).coerceAtLeast(6.dp.toPx())
            val minHeight = size.height * 0.34f
            val maxHeight = size.height
            val strokePx = 1.5.dp.toPx()
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()), 0f)
            val radius = (barWidth * 0.28f).coerceAtMost(8.dp.toPx())

            for (index in 0 until 7) {
                val ratio = index / 6f
                val barHeight = minHeight + (maxHeight - minHeight) * ratio
                val left = index * (barWidth + gap)
                val top = size.height - barHeight
                val corner = CornerRadius(radius, radius)

                when {
                    days[index] -> {
                        drawRoundRect(
                            color = accent,
                            topLeft = Offset(left, top),
                            size = Size(barWidth, barHeight),
                            cornerRadius = corner,
                        )
                    }
                    index == todayIndex -> {
                        drawRoundRect(
                            color = accent,
                            topLeft = Offset(left + strokePx / 2f, top + strokePx / 2f),
                            size = Size(barWidth - strokePx, barHeight - strokePx),
                            cornerRadius = corner,
                            style = Stroke(width = strokePx, pathEffect = dashEffect),
                        )
                    }
                    else -> {
                        drawRoundRect(
                            color = idle,
                            topLeft = Offset(left + strokePx / 2f, top + strokePx / 2f),
                            size = Size(barWidth - strokePx, barHeight - strokePx),
                            cornerRadius = corner,
                            style = Stroke(width = strokePx),
                        )
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            weekDayLabels.forEachIndexed { index, label ->
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (index == todayIndex) FontWeight.Bold else FontWeight.Normal,
                    color = if (index == todayIndex) accent else muted,
                )
            }
        }
    }
}

/** Chamfered octagon rank / achievement badge following GRADUS v2 spec. */
@Composable
fun HexRankBadge(
    label: String,
    modifier: Modifier = Modifier,
    unlocked: Boolean = true,
    size: Dp = 48.dp,
) {
    val fill = if (unlocked) MaterialTheme.colorScheme.primaryContainer else GradusTokens.surface2
    val stroke = if (unlocked) MaterialTheme.colorScheme.primary else GradusTokens.barIdle
    val textColor = if (unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val inset = 1.5.dp.toPx()
            val w = this.size.width - inset * 2
            val h = this.size.height - inset * 2
            val cut = w * 0.24f
            val left = inset
            val top = inset
            val right = inset + w
            val bottom = inset + h
            val path = Path().apply {
                moveTo(left + cut, top)
                lineTo(right - cut, top)
                lineTo(right, top + cut)
                lineTo(right, bottom - cut)
                lineTo(right - cut, bottom)
                lineTo(left + cut, bottom)
                lineTo(left, bottom - cut)
                lineTo(left, top + cut)
                close()
            }
            drawPath(path = path, color = fill)
            drawPath(path = path, color = stroke, style = Stroke(width = 1.5.dp.toPx()))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = textColor,
        )
    }
}
