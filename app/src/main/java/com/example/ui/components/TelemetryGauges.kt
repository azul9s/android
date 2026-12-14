package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.TemperatureUnit
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.OrbitronFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun thermalColorFor(tempCelsius: Float?, thresholdCelsius: Int): Color {
    val semantic = LocalTelemetryColors.current
    if (tempCelsius == null) return MaterialTheme.colorScheme.onSurfaceVariant
    return when {
        tempCelsius >= thresholdCelsius -> semantic.critical
        tempCelsius >= (thresholdCelsius - 15).coerceAtLeast(55) -> semantic.warm
        else -> semantic.cool
    }
}

@Composable
fun CpuThermalArcGauge(
    tempCelsius: Float?,
    thresholdCelsius: Int,
    unit: TemperatureUnit,
    modifier: Modifier = Modifier,
    gaugeSize: Dp = 232.dp,
    digitFontSize: TextUnit = 40.sp,
) {
    val semantic = LocalTelemetryColors.current
    val targetColor = thermalColorFor(tempCelsius, thresholdCelsius)
    val animatedColor by animateColorAsState(
        targetValue = targetColor,
        label = "thermal_color",
    )

    val normalizedProgress = ((tempCelsius ?: 0f) / 105f).coerceIn(0f, 1f)
    val animatedSweep by animateFloatAsState(
        targetValue = normalizedProgress * 240f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "thermal_sweep",
    )

    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)

    Box(
        modifier = modifier.size(gaugeSize),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 18.dp.toPx()
            val inset = strokePx / 2f + 12.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)
            val startAngle = 150f

            drawArc(
                color = trackColor,
                startAngle = startAngle,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            val center = Offset(size.width / 2f, size.height / 2f)
            val outerTickRadius = size.minDimension / 2f - 2.dp.toPx()
            val innerTickRadius = size.minDimension / 2f - 8.dp.toPx()
            for (i in 0..12) {
                val deg = startAngle + (240f / 12f) * i
                val rad = deg * (PI / 180.0)
                val p1 = Offset(
                    x = center.x + (innerTickRadius * cos(rad)).toFloat(),
                    y = center.y + (innerTickRadius * sin(rad)).toFloat(),
                )
                val p2 = Offset(
                    x = center.x + (outerTickRadius * cos(rad)).toFloat(),
                    y = center.y + (outerTickRadius * sin(rad)).toFloat(),
                )
                drawLine(
                    color = tickColor,
                    start = p1,
                    end = p2,
                    strokeWidth = if (i % 3 == 0) 2.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            if (animatedSweep > 0.5f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to semantic.cool,
                        0.55f to semantic.warm,
                        0.85f to animatedColor,
                        1.0f to animatedColor,
                        center = center,
                    ),
                    startAngle = startAngle,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )

                val endRad = (startAngle + animatedSweep) * (PI / 180.0)
                val arcRadius = arcSize.width / 2f
                val knobOffset = Offset(
                    x = center.x + (arcRadius * cos(endRad)).toFloat(),
                    y = center.y + (arcRadius * sin(endRad)).toFloat(),
                )
                drawCircle(
                    color = animatedColor.copy(alpha = 0.3f),
                    radius = 14.dp.toPx(),
                    center = knobOffset,
                )
                drawCircle(
                    color = Color.White,
                    radius = 5.dp.toPx(),
                    center = knobOffset,
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val formattedTemp = tempCelsius?.let { String.format("%.1f", unit.format(it)) } ?: "--.-"
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = formattedTemp,
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = digitFontSize,
                    letterSpacing = 1.sp,
                    color = semantic.digitPrimary,
                )
                Text(
                    text = "°${unit.symbol}",
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (digitFontSize.value * 0.45f).sp,
                    color = semantic.digitPrimary.copy(alpha = 0.85f),
                    modifier = Modifier.padding(top = 4.dp, start = 2.dp),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            val statusLabel = when {
                tempCelsius == null -> "Beklemede"
                tempCelsius >= thresholdCelsius -> "Kritik Isı"
                tempCelsius >= (thresholdCelsius - 15).coerceAtLeast(55) -> "Yüksek"
                else -> "Normal"
            }
            Surface(
                color = animatedColor.copy(alpha = 0.16f),
                shape = MaterialTheme.shapes.small,
            ) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (tempCelsius == null) MaterialTheme.colorScheme.onSurfaceVariant else animatedColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
fun RamSegmentedBar(
    usagePercent: Float,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalTelemetryColors.current
    val clamped = (usagePercent / 100f).coerceIn(0f, 1f)
    val animatedFill by animateFloatAsState(
        targetValue = clamped,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "ram_fill",
    )

    val barColor by animateColorAsState(
        targetValue = when {
            usagePercent >= 90f -> semantic.critical
            usagePercent >= 75f -> semantic.warm
            else -> semantic.ramAccent
        },
        label = "ram_color",
    )

    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(20.dp),
    ) {
        val corner = CornerRadius(10.dp.toPx(), 10.dp.toPx())
        drawRoundRect(
            color = trackColor,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = corner,
        )
        if (animatedFill > 0.01f) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(barColor.copy(alpha = 0.78f), barColor),
                ),
                topLeft = Offset.Zero,
                size = Size(width = size.width * animatedFill, height = size.height),
                cornerRadius = corner,
            )
        }
        for (i in 1..3) {
            val x = size.width * (i * 0.25f)
            drawLine(
                color = Color.Black.copy(alpha = 0.45f),
                start = Offset(x, 2.dp.toPx()),
                end = Offset(x, size.height - 2.dp.toPx()),
                strokeWidth = 2.dp.toPx(),
            )
        }
    }
}

@Composable
fun TelemetryTrendChart(
    title: String,
    values: List<Float>,
    minBound: Float,
    maxBound: Float,
    unitSuffix: String,
    lineColor: Color,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalTelemetryColors.current
    val gridColor = semantic.chartGrid
    val latest = values.lastOrNull()
    val minVal = values.minOrNull()
    val maxVal = values.maxOrNull()

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (latest != null) String.format("%.1f%s", latest, unitSuffix) else "--.-$unitSuffix",
                fontFamily = OrbitronFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = semantic.digitPrimary,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(108.dp),
        ) {
            val w = size.width
            val h = size.height
            val padTop = 8.dp.toPx()
            val padBottom = 8.dp.toPx()
            val usableH = (h - padTop - padBottom).coerceAtLeast(1f)

            for (i in 0..2) {
                val y = padTop + usableH * (i / 2f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            if (values.isEmpty()) return@Canvas

            val range = (maxBound - minBound).coerceAtLeast(1f)
            fun pointFor(index: Int, value: Float): Offset {
                val x = if (values.size == 1) w else w * (index.toFloat() / (values.size - 1).toFloat())
                val norm = ((value - minBound) / range).coerceIn(0f, 1f)
                val y = padTop + usableH * (1f - norm)
                return Offset(x, y)
            }

            if (values.size == 1) {
                val pt = pointFor(0, values.first())
                drawCircle(color = lineColor, radius = 4.5.dp.toPx(), center = pt)
                return@Canvas
            }

            val linePath = Path()
            val fillPath = Path()
            values.forEachIndexed { idx, v ->
                val pt = pointFor(idx, v)
                if (idx == 0) {
                    linePath.moveTo(pt.x, pt.y)
                    fillPath.moveTo(pt.x, h - padBottom)
                    fillPath.lineTo(pt.x, pt.y)
                } else {
                    linePath.lineTo(pt.x, pt.y)
                    fillPath.lineTo(pt.x, pt.y)
                }
            }
            fillPath.lineTo(w, h - padBottom)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        lineColor.copy(alpha = 0.28f),
                        lineColor.copy(alpha = 0.02f),
                    ),
                ),
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
            )
            val lastPt = pointFor(values.lastIndex, values.last())
            drawCircle(color = lineColor.copy(alpha = 0.28f), radius = 7.dp.toPx(), center = lastPt)
            drawCircle(color = Color.White, radius = 3.5.dp.toPx(), center = lastPt)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (minVal != null) "Min: ${String.format("%.1f%s", minVal, unitSuffix)}" else "Min: --",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "${values.size} örnek",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (maxVal != null) "Maks: ${String.format("%.1f%s", maxVal, unitSuffix)}" else "Maks: --",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
