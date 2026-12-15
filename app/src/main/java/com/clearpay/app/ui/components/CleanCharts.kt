package com.clearpay.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clearpay.app.ui.theme.LocalClearPayColors
import com.clearpay.app.ui.theme.LocalReducedMotion
import kotlin.math.max
import kotlin.math.roundToInt

enum class ChartRange(val label: String, val days: Int?) {
    D7("7D", 7),
    D30("30D", 30),
    M3("3M", 90),
    M6("6M", 180),
    Y1("1Y", 365),
    ALL("All", null)
}

data class ChartPoint(
    val label: String,
    val primaryValue: Double,
    val secondaryValue: Double = 0.0
)

@Composable
fun ChartRangeSelector(
    selected: ChartRange,
    onSelect: (ChartRange) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalClearPayColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.bgSubtle)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        ChartRange.entries.forEach { range ->
            val active = range == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (active) colors.card else Color.Transparent)
                    .clickable { onSelect(range) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = range.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (active) colors.textPrimary else colors.textSecondary
                )
            }
        }
    }
}

@Composable
fun DualLineAreaChart(
    points: List<ChartPoint>,
    primaryLabel: String,
    secondaryLabel: String? = null,
    primaryColor: Color = LocalClearPayColors.current.chartIncome,
    secondaryColor: Color = LocalClearPayColors.current.chartExpense,
    valuePrefix: String = "$",
    modifier: Modifier = Modifier
) {
    val colors = LocalClearPayColors.current
    val reducedMotion = LocalReducedMotion.current
    var animTarget by remember(points) { mutableStateOf(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(points) { animTarget = 1f }
    val progress by animateFloatAsState(
        targetValue = animTarget,
        animationSpec = tween(if (reducedMotion) 0 else 750, easing = FastOutSlowInEasing),
        label = "lineDraw"
    )
    var selectedIdx by remember(points) { mutableIntStateOf(-1) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot(primaryLabel, primaryColor)
                if (secondaryLabel != null) {
                    LegendDot(secondaryLabel, secondaryColor)
                }
            }
            if (selectedIdx in points.indices) {
                val pt = points[selectedIdx]
                Text(
                    text = if (secondaryLabel != null) {
                        "${pt.label}: $valuePrefix${String.format("%.0f", pt.primaryValue)} / $valuePrefix${String.format("%.0f", pt.secondaryValue)}"
                    } else {
                        "${pt.label}: $valuePrefix${String.format("%.2f", pt.primaryValue)}"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        if (points.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("No chart data in this range yet", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
            }
            return
        }

        val maxVal = max(10.0, points.maxOf { max(it.primaryValue, it.secondaryValue) } * 1.15)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.size > 1) {
                            val idx = ((offset.x / size.width) * (points.size - 1)).roundToInt()
                                .coerceIn(0, points.lastIndex)
                            selectedIdx = idx
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val padTop = 8.dp.toPx()
            val padBottom = 8.dp.toPx()
            val usableH = h - padTop - padBottom

            // Subtle horizontal grid lines
            for (i in 0..3) {
                val y = padTop + usableH * (i / 3f)
                drawLine(
                    color = colors.chartGrid,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            fun xAt(index: Int): Float = if (points.size == 1) w / 2f else (index.toFloat() / (points.size - 1)) * w
            fun yAt(v: Double): Float = padTop + usableH * (1f - (v / maxVal).toFloat().coerceIn(0f, 1f))

            val drawCount = max(1, (points.size * progress).roundToInt()).coerceAtMost(points.size)

            // Primary area & line
            val primaryPath = Path()
            val areaPath = Path()
            for (i in 0 until drawCount) {
                val x = xAt(i)
                val y = yAt(points[i].primaryValue)
                if (i == 0) {
                    primaryPath.moveTo(x, y)
                    areaPath.moveTo(x, h - padBottom)
                    areaPath.lineTo(x, y)
                } else {
                    val prevX = xAt(i - 1)
                    val prevY = yAt(points[i - 1].primaryValue)
                    val cx = (prevX + x) / 2f
                    primaryPath.cubicTo(cx, prevY, cx, y, x, y)
                    areaPath.cubicTo(cx, prevY, cx, y, x, y)
                }
            }
            areaPath.lineTo(xAt(drawCount - 1), h - padBottom)
            areaPath.close()

            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(primaryColor.copy(alpha = 0.18f), Color.Transparent)
                )
            )
            drawPath(
                path = primaryPath,
                color = primaryColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Secondary line if present
            if (secondaryLabel != null) {
                val secPath = Path()
                for (i in 0 until drawCount) {
                    val x = xAt(i)
                    val y = yAt(points[i].secondaryValue)
                    if (i == 0) secPath.moveTo(x, y) else {
                        val prevX = xAt(i - 1)
                        val prevY = yAt(points[i - 1].secondaryValue)
                        val cx = (prevX + x) / 2f
                        secPath.cubicTo(cx, prevY, cx, y, x, y)
                    }
                }
                drawPath(
                    path = secPath,
                    color = secondaryColor,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // Data dots & selection guide
            for (i in 0 until drawCount) {
                val x = xAt(i)
                val y = yAt(points[i].primaryValue)
                if (i == selectedIdx) {
                    drawLine(
                        color = colors.border,
                        start = Offset(x, padTop),
                        end = Offset(x, h - padBottom),
                        strokeWidth = 1.5.dp.toPx()
                    )
                    drawCircle(color = colors.card, radius = 6.dp.toPx(), center = Offset(x, y))
                    drawCircle(color = primaryColor, radius = 4.dp.toPx(), center = Offset(x, y))
                } else if (points.size <= 12) {
                    drawCircle(color = primaryColor, radius = 2.5.dp.toPx(), center = Offset(x, y))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(points.first().label, style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
            if (points.size > 2) {
                Text(points[points.size / 2].label, style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
            }
            Text(points.last().label, style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
        }
    }
}

@Composable
fun BarChart(
    bars: List<Pair<String, Double>>,
    barColor: Color = LocalClearPayColors.current.chartHours,
    unitSuffix: String = "h",
    modifier: Modifier = Modifier
) {
    val colors = LocalClearPayColors.current
    val reducedMotion = LocalReducedMotion.current
    var target by remember(bars) { mutableStateOf(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(bars) { target = 1f }
    val progress by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(if (reducedMotion) 0 else 650, easing = FastOutSlowInEasing),
        label = "barAnim"
    )
    if (bars.isEmpty()) return
    val maxVal = max(1.0, bars.maxOf { it.second } * 1.15)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
        ) {
            val count = bars.size
            val slotW = size.width / count
            val barW = (slotW * 0.52f).coerceAtMost(32.dp.toPx())
            for ((index, item) in bars.withIndex()) {
                val frac = ((item.second / maxVal).toFloat().coerceIn(0f, 1f)) * progress
                val barH = max(4.dp.toPx(), size.height * frac)
                val x = index * slotW + (slotW - barW) / 2f
                val y = size.height - barH
                drawRoundRect(
                    color = if (item.second > 0) barColor else colors.border,
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            bars.forEach { (label, value) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${String.format("%.1f", value)}$unitSuffix",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }
            }
        }
    }
}

@Composable
fun CategoryDonutChart(
    slices: List<Pair<String, Double>>,
    modifier: Modifier = Modifier
) {
    val colors = LocalClearPayColors.current
    val reducedMotion = LocalReducedMotion.current
    val palette = listOf(
        colors.accent,
        colors.chartIncome,
        colors.chartHours,
        colors.chartExpense,
        colors.warning,
        colors.textSecondary
    )
    val total = slices.sumOf { it.second }.coerceAtLeast(0.01)
    var target by remember(slices) { mutableStateOf(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(slices) { target = 1f }
    val anim by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(if (reducedMotion) 0 else 700, easing = FastOutSlowInEasing),
        label = "donutAnim"
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(116.dp)) {
            Canvas(modifier = Modifier.size(116.dp)) {
                val stroke = 16.dp.toPx()
                if (slices.isEmpty() || slices.sumOf { it.second } <= 0.0) {
                    drawArc(
                        color = colors.border,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(stroke)
                    )
                } else {
                    var startAngle = -90f
                    slices.forEachIndexed { idx, (_, amount) ->
                        val sweep = ((amount / total) * 360.0).toFloat() * anim
                        drawArc(
                            color = palette[idx % palette.size],
                            startAngle = startAngle,
                            sweepAngle = max(1f, sweep - 2f),
                            useCenter = false,
                            style = Stroke(stroke, cap = StrokeCap.Butt)
                        )
                        startAngle += sweep
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Spent", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                Text(
                    "$${String.format("%.0f", slices.sumOf { it.second })}",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (slices.isEmpty()) {
                Text("No expenses recorded", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
            } else {
                slices.take(5).forEachIndexed { idx, (cat, amt) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(palette[idx % palette.size])
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(cat, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                        Text(
                            "$${String.format("%.2f", amt)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    val colors = LocalClearPayColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
    }
}
