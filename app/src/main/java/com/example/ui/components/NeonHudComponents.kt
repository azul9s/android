package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.TemperatureUnit
import com.example.ui.theme.OrbitronFontFamily
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin

val NeonWhite = Color(0xFFFFFFFF)
val NeonBlueRead = Color(0xFF3B82F6)
val NeonBlueCore = Color(0xFF93C5FD)

fun neonWhiteTextStyle(
    fontSize: TextUnit,
    fontWeight: FontWeight = FontWeight.Bold,
    letterSpacing: TextUnit = 1.5.sp,
): TextStyle = TextStyle(
    fontFamily = OrbitronFontFamily,
    fontWeight = fontWeight,
    fontSize = fontSize,
    letterSpacing = letterSpacing,
    fontFeatureSettings = "tnum",
    color = NeonWhite,
    shadow = Shadow(
        color = NeonWhite.copy(alpha = 0.78f),
        offset = Offset.Zero,
        blurRadius = 18f,
    ),
)

@Composable
fun NeonDigitalClock(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 15.sp,
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val formatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    Text(
        text = formatter.format(Date(nowMillis)),
        style = neonWhiteTextStyle(fontSize = fontSize, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp),
        modifier = modifier,
    )
}

@Composable
fun NeonCrescentArc(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
) {
    Canvas(modifier = modifier.height(size).width(size * 0.55f)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.85f, h * 0.08f)
            cubicTo(
                w * 0.05f, h * 0.25f,
                w * 0.05f, h * 0.75f,
                w * 0.85f, h * 0.92f,
            )
            cubicTo(
                w * 0.34f, h * 0.72f,
                w * 0.34f, h * 0.28f,
                w * 0.85f, h * 0.08f,
            )
            close()
        }
        drawPath(path = path, color = NeonWhite.copy(alpha = 0.14f), style = Stroke(width = 10.dp.toPx()))
        drawPath(path = path, color = NeonWhite.copy(alpha = 0.30f), style = Stroke(width = 4.dp.toPx()))
        drawPath(path = path, color = NeonWhite)
    }
}

@Composable
fun SevenSegmentNeonTemperature(
    tempCelsius: Float?,
    unit: TemperatureUnit,
    modifier: Modifier = Modifier,
) {
    val displayChars: List<Char> = remember(tempCelsius, unit) {
        if (tempCelsius == null) {
            listOf('-', '-', '°', unit.symbol.first())
        } else {
            val rounded = unit.format(tempCelsius).roundToInt().coerceIn(-99, 199)
            val numStr = rounded.toString()
            numStr.toList() + listOf('°', unit.symbol.first())
        }
    }

    Canvas(modifier = modifier) {
        val totalChars = displayChars.size
        val degreeIndex = displayChars.indexOf('°')
        val unitIndex = totalChars - 1

        // Allocate relative horizontal weights: normal digits = 1.0, degree = 0.42, unit letter = 0.96
        val weights = displayChars.mapIndexed { idx, _ ->
            when (idx) {
                degreeIndex -> 0.42f
                unitIndex -> 0.94f
                else -> 1.0f
            }
        }
        val gapWeight = 0.16f
        val totalWeight = weights.sum() + gapWeight * (totalChars - 1)

        val unitPx = (size.width / totalWeight).coerceAtMost(size.height * 0.56f)
        val totalContentW = totalWeight * unitPx
        var cursorX = (size.width - totalContentW) / 2f
        val digitH = (unitPx * 1.78f).coerceAtMost(size.height * 0.92f)
        val topY = (size.height - digitH) / 2f
        val segThickness = (digitH * 0.125f).coerceAtLeast(3.dp.toPx())

        displayChars.forEachIndexed { idx, ch ->
            val charW = weights[idx] * unitPx
            when (ch) {
                '°' -> {
                    val radius = charW * 0.36f
                    val center = Offset(cursorX + charW * 0.5f, topY + radius + segThickness * 0.25f)
                    drawNeonRing(center = center, radius = radius, strokeWidth = segThickness * 0.65f)
                }
                else -> {
                    val mask = segmentMaskFor(ch)
                    drawSevenSegmentGlyph(
                        x = cursorX,
                        y = topY,
                        w = charW,
                        h = digitH,
                        thickness = segThickness,
                        mask = mask,
                    )
                }
            }
            cursorX += charW + gapWeight * unitPx
        }
    }
}

private fun segmentMaskFor(ch: Char): Int = when (ch) {
    // Bit order: 0=A(top), 1=B(topRight), 2=C(botRight), 3=D(bot), 4=E(botLeft), 5=F(topLeft), 6=G(mid)
    '0' -> 0b0111111
    '1' -> 0b0000110
    '2' -> 0b1011011
    '3' -> 0b1001111
    '4' -> 0b1100110
    '5' -> 0b1101101
    '6' -> 0b1111101
    '7' -> 0b0000111
    '8' -> 0b1111111
    '9' -> 0b1101111
    '-' -> 0b1000000
    'C' -> 0b0111001
    'F' -> 0b1110001
    else -> 0
}

private fun DrawScope.drawNeonRing(
    center: Offset,
    radius: Float,
    strokeWidth: Float,
) {
    drawCircle(
        color = NeonWhite.copy(alpha = 0.14f),
        radius = radius,
        center = center,
        style = Stroke(width = strokeWidth * 2.8f),
    )
    drawCircle(
        color = NeonWhite.copy(alpha = 0.32f),
        radius = radius,
        center = center,
        style = Stroke(width = strokeWidth * 1.7f),
    )
    drawCircle(
        color = NeonWhite,
        radius = radius,
        center = center,
        style = Stroke(width = strokeWidth),
    )
}

private fun DrawScope.drawSevenSegmentGlyph(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    thickness: Float,
    mask: Int,
) {
    val gap = thickness * 0.22f
    val halfH = h / 2f
    val bevel = thickness * 0.48f

    fun hBar(left: Float, right: Float, centerY: Float): Path {
        val halfT = thickness / 2f
        return Path().apply {
            moveTo(left + bevel, centerY - halfT)
            lineTo(right - bevel, centerY - halfT)
            lineTo(right, centerY)
            lineTo(right - bevel, centerY + halfT)
            lineTo(left + bevel, centerY + halfT)
            lineTo(left, centerY)
            close()
        }
    }

    fun vBar(centerX: Float, top: Float, bottom: Float): Path {
        val halfT = thickness / 2f
        return Path().apply {
            moveTo(centerX, top)
            lineTo(centerX + halfT, top + bevel)
            lineTo(centerX + halfT, bottom - bevel)
            lineTo(centerX, bottom)
            lineTo(centerX - halfT, bottom - bevel)
            lineTo(centerX - halfT, top + bevel)
            close()
        }
    }

    val halfT = thickness / 2f
    val segments = listOf(
        // A - top
        hBar(x + halfT + gap, x + w - halfT - gap, y + halfT),
        // B - top right
        vBar(x + w - halfT, y + halfT + gap, y + halfH - gap),
        // C - bottom right
        vBar(x + w - halfT, y + halfH + gap, y + h - halfT - gap),
        // D - bottom
        hBar(x + halfT + gap, x + w - halfT - gap, y + h - halfT),
        // E - bottom left
        vBar(x + halfT, y + halfH + gap, y + h - halfT - gap),
        // F - top left
        vBar(x + halfT, y + halfT + gap, y + halfH - gap),
        // G - middle
        hBar(x + halfT + gap, x + w - halfT - gap, y + halfH),
    )

    segments.forEachIndexed { idx, path ->
        val isOn = (mask and (1 shl idx)) != 0
        if (isOn) {
            // Outer white neon bloom passes + solid bright core
            drawPath(
                path = path,
                color = NeonWhite.copy(alpha = 0.12f),
                style = Stroke(width = thickness * 1.4f, cap = StrokeCap.Round),
            )
            drawPath(
                path = path,
                color = NeonWhite.copy(alpha = 0.28f),
                style = Stroke(width = thickness * 0.65f, cap = StrokeCap.Round),
            )
            drawPath(path = path, color = NeonWhite)
        }
    }
}

@Composable
fun NeonCapsuleProgressBar(
    usagePercent: Float,
    modifier: Modifier = Modifier,
) {
    val clamped = (usagePercent / 100f).coerceIn(0f, 1f)
    val animatedFill by animateFloatAsState(
        targetValue = clamped,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "neon_ram_fill",
    )

    Canvas(
        modifier = modifier
            .height(14.dp),
    ) {
        val corner = CornerRadius(size.height / 2f, size.height / 2f)
        val strokeW = 1.5.dp.toPx()

        // Outer neon capsule glow + crisp white border
        drawRoundRect(
            color = NeonWhite.copy(alpha = 0.20f),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = corner,
            style = Stroke(width = strokeW * 3f),
        )
        drawRoundRect(
            color = NeonWhite.copy(alpha = 0.9f),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = corner,
            style = Stroke(width = strokeW),
        )

        if (animatedFill > 0.01f) {
            val pad = 2.5.dp.toPx()
            val innerW = ((size.width - pad * 2f) * animatedFill).coerceAtLeast(size.height - pad * 2f)
            val innerH = (size.height - pad * 2f).coerceAtLeast(2f)
            val innerCorner = CornerRadius(innerH / 2f, innerH / 2f)

            drawRoundRect(
                color = NeonWhite.copy(alpha = 0.35f),
                topLeft = Offset(pad, pad),
                size = Size(innerW, innerH),
                cornerRadius = innerCorner,
                style = Stroke(width = 5.dp.toPx()),
            )
            drawRoundRect(
                color = NeonWhite,
                topLeft = Offset(pad, pad),
                size = Size(innerW, innerH),
                cornerRadius = innerCorner,
            )
        }
    }
}

@Composable
fun DiskSpectrumWave(
    readMbps: Float,
    writeMbps: Float,
    readHistory: List<Float>,
    writeHistory: List<Float>,
    modifier: Modifier = Modifier,
    showMicroLabels: Boolean = true,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "disk_wave")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_phase",
    )

    // Smooth logarithmic scaling so both light (1 MB/s) and heavy (500 MB/s) disk traffic look vivid
    val targetReadAmp = remember(readMbps) {
        (0.28f + (ln(1f + readMbps.coerceAtLeast(0f)) / ln(220f)) * 0.68f).coerceIn(0.28f, 0.96f)
    }
    val targetWriteAmp = remember(writeMbps) {
        (0.22f + (ln(1f + writeMbps.coerceAtLeast(0f)) / ln(220f)) * 0.68f).coerceIn(0.22f, 0.92f)
    }

    val readAmp by animateFloatAsState(
        targetValue = targetReadAmp,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "read_amp",
    )
    val writeAmp by animateFloatAsState(
        targetValue = targetWriteAmp,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "write_amp",
    )

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val baseLineY = h * 0.84f

            fun buildSmoothWave(
                amplitudeNorm: Float,
                phaseShift: Float,
                history: List<Float>,
                freqA: Float,
                freqB: Float,
            ): Pair<Path, Path> {
                val steps = 40
                val pts = ArrayList<Offset>(steps + 1)
                for (i in 0..steps) {
                    val t = i.toFloat() / steps.toFloat()
                    val x = w * t
                    // Compact rising envelope sweeping cleanly upward toward the right edge
                    val envelope = (0.24f + 0.76f * t) * sin((t * PI * 0.90 + 0.10).toFloat()).coerceAtLeast(0.15f)
                    val histBoost = if (history.isNotEmpty()) {
                        val hIdx = ((t * (history.size - 1)).toInt()).coerceIn(0, history.lastIndex)
                        (ln(1f + history[hIdx].coerceAtLeast(0f)) / ln(180f)).coerceIn(0f, 0.45f)
                    } else 0f

                    val wave = 0.58f * sin(t * freqA + phase + phaseShift) +
                        0.42f * cos(t * freqB - phase * 1.25f + phaseShift)
                    val normalizedH = ((amplitudeNorm + histBoost * 0.4f) * envelope * (0.60f + 0.40f * wave))
                        .coerceIn(0.06f, 0.94f)
                    val y = (baseLineY - normalizedH * h * 0.74f).coerceIn(h * 0.08f, baseLineY)
                    pts.add(Offset(x, y))
                }

                val strokePath = Path()
                val fillPath = Path()
                pts.forEachIndexed { index, pt ->
                    if (index == 0) {
                        strokePath.moveTo(pt.x, pt.y)
                        fillPath.moveTo(pt.x, h)
                        fillPath.lineTo(pt.x, pt.y)
                    } else {
                        val prev = pts[index - 1]
                        val midX = (prev.x + pt.x) / 2f
                        strokePath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
                        fillPath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
                    }
                }
                fillPath.lineTo(w, h)
                fillPath.close()
                return strokePath to fillPath
            }

            // 1. Thick Blue Neon Wave — Disk Read (Okuma)
            val (readStroke, readFill) = buildSmoothWave(
                amplitudeNorm = readAmp,
                phaseShift = 0.0f,
                history = readHistory,
                freqA = 5.2f,
                freqB = 8.6f,
            )
            drawPath(
                path = readFill,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        NeonBlueRead.copy(alpha = 0.55f),
                        NeonBlueRead.copy(alpha = 0.18f),
                        Color.Transparent,
                    ),
                ),
            )
            drawPath(
                path = readStroke,
                color = NeonBlueRead.copy(alpha = 0.36f),
                style = Stroke(width = 20.dp.toPx(), cap = StrokeCap.Round),
            )
            drawPath(
                path = readStroke,
                color = NeonBlueRead.copy(alpha = 0.85f),
                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round),
            )
            drawPath(
                path = readStroke,
                color = NeonBlueCore,
                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
            )

            // 2. Thick White Neon Wave — Disk Write (Yazma)
            val (writeStroke, writeFill) = buildSmoothWave(
                amplitudeNorm = writeAmp,
                phaseShift = 1.6f,
                history = writeHistory,
                freqA = 4.6f,
                freqB = 7.8f,
            )
            drawPath(
                path = writeFill,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        NeonWhite.copy(alpha = 0.34f),
                        NeonWhite.copy(alpha = 0.10f),
                        Color.Transparent,
                    ),
                ),
            )
            drawPath(
                path = writeStroke,
                color = NeonWhite.copy(alpha = 0.28f),
                style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round),
            )
            drawPath(
                path = writeStroke,
                color = NeonWhite.copy(alpha = 0.78f),
                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round),
            )
            drawPath(
                path = writeStroke,
                color = NeonWhite,
                style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round),
            )
        }

        if (showMicroLabels) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 8.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "R ${String.format("%.1f", readMbps)}",
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = NeonBlueCore,
                )
                Text(
                    text = "W ${String.format("%.1f", writeMbps)} MB/s",
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = NeonWhite,
                )
            }
        }
    }
}
