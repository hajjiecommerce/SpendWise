package com.example.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.CurrencyCatalog
import com.example.domain.usecase.CategorySpend
import com.example.domain.usecase.DailySpend
import kotlin.math.max

/**
 * Animated Material 3 Donut Chart displaying spending breakdown by category.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DonutExpenseChart(
    slices: List<CategorySpend>,
    totalLabel: String,
    totalFormatted: String,
    isArabic: Boolean,
    modifier: Modifier = Modifier
) {
    val sweepFraction = remember { Animatable(0f) }
    LaunchedEffect(slices) {
        sweepFraction.snapTo(0f)
        sweepFraction.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing)
        )
    }

    var selectedIndex by remember { mutableIntStateOf(-1) }
    val activeSlice = slices.getOrNull(selectedIndex)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(200.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(184.dp)) {
                val strokePx = 26.dp.toPx()
                val arcSize = Size(size.width - strokePx, size.height - strokePx)
                val topLeft = Offset(strokePx / 2f, strokePx / 2f)

                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx)
                )

                var startAngle = -90f
                val gapDegrees = if (slices.size > 1) 3f else 0f
                val totalSweep = 360f * sweepFraction.value

                slices.forEachIndexed { idx, slice ->
                    val rawSweep = slice.percentage * 360f
                    val drawSweep = ((rawSweep - gapDegrees).coerceAtLeast(1f)) * sweepFraction.value
                    val isSelected = idx == selectedIndex
                    val strokeWidth = if (isSelected) strokePx + 6.dp.toPx() else strokePx
                    drawArc(
                        color = slice.category.color,
                        startAngle = startAngle,
                        sweepAngle = drawSweep.coerceAtMost(totalSweep),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    startAngle += rawSweep
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = activeSlice?.category?.localizedName(isArabic) ?: totalLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (activeSlice != null) {
                        "${(activeSlice.percentage * 100).toInt()}%"
                    } else {
                        totalFormatted
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            slices.take(6).forEachIndexed { idx, slice ->
                val isSelected = idx == selectedIndex
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) {
                        slice.category.color.copy(alpha = 0.22f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            selectedIndex = if (selectedIndex == idx) -1 else idx
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(slice.category.color)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${slice.category.localizedName(isArabic)} ${(slice.percentage * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

/**
 * Animated 7-day vertical Bar Chart for weekly spending trends.
 */
@Composable
fun WeeklyBarChart(
    days: List<DailySpend>,
    currencyCode: String,
    modifier: Modifier = Modifier
) {
    val barScale = remember { Animatable(0f) }
    LaunchedEffect(days) {
        barScale.snapTo(0f)
        barScale.animateTo(1f, tween(durationMillis = 650, easing = FastOutSlowInEasing))
    }

    var selectedIdx by remember { mutableIntStateOf(days.lastIndex.coerceAtLeast(0)) }
    val maxAmount = max(days.maxOfOrNull { it.amount } ?: 0.0, 1.0)
    val primaryColor = MaterialTheme.colorScheme.primary
    val accentColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = modifier.fillMaxWidth()) {
        val selectedDay = days.getOrNull(selectedIdx)
        if (selectedDay != null) {
            Text(
                text = "${selectedDay.dayLabel}: ${CurrencyCatalog.format(selectedDay.amount, currencyCode)}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
        ) {
            val count = days.size.coerceAtLeast(1)
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.46f).coerceAtMost(32.dp.toPx())
            val chartHeight = size.height - 8.dp.toPx()

            // Subtle horizontal gridlines
            listOf(0.25f, 0.5f, 0.75f, 1f).forEach { fraction ->
                val y = chartHeight * (1f - fraction) + 4.dp.toPx()
                drawLine(
                    color = gridColor.copy(alpha = 0.5f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            days.forEachIndexed { idx, day ->
                val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                val ratio = (day.amount / maxAmount).toFloat().coerceIn(0f, 1f)
                val barHeight = (chartHeight * ratio * barScale.value).coerceAtLeast(
                    if (day.amount > 0) 6.dp.toPx() else 2.dp.toPx()
                )
                val topY = chartHeight - barHeight + 4.dp.toPx()

                // Background rail
                drawRoundRect(
                    color = trackColor.copy(alpha = 0.5f),
                    topLeft = Offset(x, 4.dp.toPx()),
                    size = Size(barWidth, chartHeight),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                )

                drawRoundRect(
                    color = if (idx == selectedIdx) accentColor else primaryColor,
                    topLeft = Offset(x, topY),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            days.forEachIndexed { idx, day ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { selectedIdx = idx }
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = day.dayLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (idx == selectedIdx) FontWeight.Bold else FontWeight.Normal,
                        color = if (idx == selectedIdx) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }
}

/**
 * Animated filled Pie Chart for Statistics category distribution.
 */
@Composable
fun CategoryPieChart(
    slices: List<CategorySpend>,
    currencyCode: String,
    isArabic: Boolean,
    modifier: Modifier = Modifier
) {
    val sweepFraction = remember { Animatable(0f) }
    LaunchedEffect(slices) {
        sweepFraction.snapTo(0f)
        sweepFraction.animateTo(1f, tween(durationMillis = 700, easing = FastOutSlowInEasing))
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Canvas(modifier = Modifier.size(140.dp)) {
            var startAngle = -90f
            slices.forEach { slice ->
                val sweep = slice.percentage * 360f * sweepFraction.value
                drawArc(
                    color = slice.category.color,
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = true,
                    size = size
                )
                startAngle += slice.percentage * 360f
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            slices.take(5).forEach { slice ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(slice.category.color)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = slice.category.localizedName(isArabic),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = CurrencyCatalog.format(slice.amount, currencyCode, decimals = 0),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
