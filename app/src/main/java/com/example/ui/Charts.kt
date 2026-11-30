package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.AnalyticsTimeframe
import com.example.data.UnitSystem
import com.example.ui.theme.LocalScienceLiftColors
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.MonoMetricSmall
import kotlin.math.abs

@Composable
fun AnalyticsTimeframeSelector(
    selected: AnalyticsTimeframe,
    onSelect: (AnalyticsTimeframe) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalScienceLiftColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cardBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AnalyticsTimeframe.entries.forEach { timeframe ->
                val isSelected = timeframe == selected
                Surface(
                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(timeframe) }
                        .testTag("timeframe_chip_${timeframe.name}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = timeframe.shortLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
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
fun AdherenceRingChart(
    completed: Int,
    target: Int,
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    label: String = "WEEK"
) {
    val ext = LocalScienceLiftColors.current
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    val activeColor = if (completed >= target && target > 0) ext.emerald else MaterialTheme.colorScheme.primary
    val fraction = if (target > 0) (completed.toFloat() / target.toFloat()).coerceIn(0f, 1f) else 0f

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 9.dp.toPx()
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            val topLeft = Offset(stroke / 2f, stroke / 2f)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = activeColor,
                startAngle = -90f,
                sweepAngle = 360f * fraction,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$completed/$target",
                style = MonoMetricLarge.copy(fontSize = if (target >= 100) 14.spCompat() else 18.spCompat()),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f),
                maxLines = 1
            )
        }
    }
}

private fun Int.spCompat() = androidx.compose.ui.unit.TextUnit(this.toFloat(), androidx.compose.ui.unit.TextUnitType.Sp)

@Composable
fun StrengthLineChart(
    points: List<Pair<String, Double>>,
    unitSystem: UnitSystem,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) {
        EmptyChartState("Log sets for this lift to unlock your Estimated 1RM trend curve.", modifier)
        return
    }
    val primary = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val surfaceBg = MaterialTheme.colorScheme.surface
    var selectedIdx by remember(points) { mutableIntStateOf(points.lastIndex) }
    val safeIdx = selectedIdx.coerceIn(0, points.lastIndex)
    val selectedPoint = points[safeIdx]

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Selected: ${selectedPoint.first}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "Est 1RM: ${unitSystem.formatWeight(selectedPoint.second)} ${unitSystem.suffix}",
                    style = MonoMetricSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.size == 1) {
                            selectedIdx = 0
                        } else {
                            val padX = 16.dp.toPx()
                            val usableW = (size.width - padX * 2).coerceAtLeast(1f)
                            val step = usableW / (points.size - 1)
                            val closest = points.indices.minByOrNull { idx ->
                                abs(offset.x - (padX + idx * step))
                            } ?: points.lastIndex
                            selectedIdx = closest
                        }
                    }
                }
        ) {
            val padX = 16.dp.toPx()
            val padY = 18.dp.toPx()
            val usableW = (size.width - padX * 2).coerceAtLeast(1f)
            val usableH = (size.height - padY * 2).coerceAtLeast(1f)

            val minVal = (points.minOf { it.second } * 0.92).coerceAtLeast(0.0)
            val maxVal = (points.maxOf { it.second } * 1.08).coerceAtLeast(minVal + 10.0)
            val range = (maxVal - minVal).coerceAtLeast(1.0)

            // Horizontal reference grid lines
            for (g in 0..3) {
                val y = padY + usableH * (g / 3f)
                drawLine(
                    color = gridColor.copy(alpha = 0.5f),
                    start = Offset(padX, y),
                    end = Offset(size.width - padX, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val coords = points.mapIndexed { idx, (_, value) ->
                val x = if (points.size == 1) size.width / 2f else padX + (usableW * idx / (points.size - 1))
                val normY = ((value - minVal) / range).toFloat()
                val y = padY + usableH * (1f - normY)
                Offset(x, y)
            }

            if (coords.size >= 2) {
                val fillPath = Path().apply {
                    moveTo(coords.first().x, size.height - padY)
                    coords.forEach { lineTo(it.x, it.y) }
                    lineTo(coords.last().x, size.height - padY)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(primary.copy(alpha = 0.28f), Color.Transparent),
                        startY = padY,
                        endY = size.height - padY
                    )
                )

                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        lineTo(coords[i].x, coords[i].y)
                    }
                }
                drawPath(
                    path = linePath,
                    color = primary,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            coords.forEachIndexed { idx, pt ->
                val isSelected = idx == safeIdx
                if (isSelected) {
                    drawCircle(color = primary.copy(alpha = 0.25f), radius = 10.dp.toPx(), center = pt)
                }
                drawCircle(color = surfaceBg, radius = 5.5.dp.toPx(), center = pt)
                drawCircle(
                    color = primary,
                    radius = if (isSelected) 5.dp.toPx() else 3.5.dp.toPx(),
                    center = pt
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        if (points.size == 1) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = points.first().first,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = points.first().first,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (points.size > 2) {
                    Text(
                        text = points[points.size / 2].first,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = points.last().first,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun WeeklyVolumeBarChart(
    bars: List<Pair<String, Double>>,
    unitSystem: UnitSystem,
    modifier: Modifier = Modifier
) {
    if (bars.isEmpty()) {
        EmptyChartState("Complete workouts to visualize your weekly training tonnage.", modifier)
        return
    }
    val ext = LocalScienceLiftColors.current
    val primary = MaterialTheme.colorScheme.primary
    val maxVol = bars.maxOf { it.second }.coerceAtLeast(1.0)
    var selectedIdx by remember(bars) { mutableIntStateOf(bars.lastIndex) }
    val safeIdx = selectedIdx.coerceIn(0, bars.lastIndex)
    val selected = bars[safeIdx]

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Week ${selected.first}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${formatCompactVolume(unitSystem.fromLbs(selected.second))} ${unitSystem.suffix}",
                style = MonoMetricSmall,
                color = ext.emerald,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(12.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp)
                .pointerInput(bars) {
                    detectTapGestures { offset ->
                        val slot = size.width / bars.size.toFloat()
                        selectedIdx = (offset.x / slot).toInt().coerceIn(0, bars.lastIndex)
                    }
                }
        ) {
            val slotW = size.width / bars.size.toFloat()
            val barW = (slotW * 0.56f).coerceAtMost(38.dp.toPx())
            val maxBarH = size.height - 12.dp.toPx()

            bars.forEachIndexed { idx, (_, vol) ->
                val h = ((vol / maxVol).toFloat() * maxBarH).coerceAtLeast(8.dp.toPx())
                val left = idx * slotW + (slotW - barW) / 2f
                val top = size.height - h
                val barColor = if (idx == safeIdx) ext.emerald else primary.copy(alpha = 0.72f)
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, top),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            bars.forEachIndexed { idx, (wk, _) ->
                Text(
                    text = wk,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (idx == safeIdx) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun MuscleVolumeBreakdown(
    muscleSets: Map<String, Int>,
    modifier: Modifier = Modifier,
    setsSuffix: String = "sets",
    emptyMessage: String = "Weekly effective sets per muscle group (target: 10–20 sets/wk) will appear here."
) {
    if (muscleSets.isEmpty()) {
        EmptyChartState(emptyMessage, modifier)
        return
    }
    val ext = LocalScienceLiftColors.current
    val sorted = muscleSets.entries.sortedByDescending { it.value }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        sorted.forEach { (muscle, sets) ->
            val zoneLabel = when {
                sets < 10 -> "Building"
                sets <= 20 -> "Optimal"
                else -> "High Volume"
            }
            val barColor = when {
                sets < 10 -> MaterialTheme.colorScheme.primary
                sets <= 20 -> ext.emerald
                else -> ext.prGold
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = muscle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$sets $setsSuffix • $zoneLabel",
                        style = MonoMetricSmall,
                        color = barColor
                    )
                }
                LinearProgressIndicator(
                    progress = { (sets / 20f).coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = barColor,
                    trackColor = MaterialTheme.colorScheme.outlineVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyChartState(message: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp, horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
