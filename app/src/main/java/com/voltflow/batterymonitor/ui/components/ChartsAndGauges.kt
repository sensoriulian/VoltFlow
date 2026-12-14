package com.voltflow.batterymonitor.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.unit.sp
import com.voltflow.batterymonitor.ui.theme.DischargeCoral
import com.voltflow.batterymonitor.ui.theme.ElectricCyan
import com.voltflow.batterymonitor.ui.theme.ElectricEmerald
import com.voltflow.batterymonitor.ui.theme.SubtleBorder
import com.voltflow.batterymonitor.ui.theme.TextPrimary
import com.voltflow.batterymonitor.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.abs

@Composable
fun LivePowerArcGauge(
    watts: Float,
    currentMa: Int,
    percentage: Int,
    isCharging: Boolean,
    maxScaleWatts: Float = 45f,
    modifier: Modifier = Modifier
) {
    val targetSweep = if (isCharging) {
        ((watts / maxScaleWatts).coerceIn(0.04f, 1f)) * 240f
    } else {
        ((abs(currentMa) / 2500f).coerceIn(0.05f, 1f)) * 240f
    }
    val animatedSweep by animateFloatAsState(
        targetValue = targetSweep,
        animationSpec = tween(durationMillis = 500),
        label = "gaugeSweep"
    )

    val primaryColor = if (isCharging) ElectricEmerald else DischargeCoral
    val secondaryColor = if (isCharging) ElectricCyan else Color(0xFFFF8A65)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(230.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 18.dp.toPx()
            val diameter = size.minDimension - strokeWidth
            val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
            val arcSize = Size(diameter, diameter)

            // Background track
            drawArc(
                color = SubtleBorder,
                startAngle = 150f,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Active gradient power arc
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(primaryColor, secondaryColor, primaryColor)
                ),
                startAngle = 150f,
                sweepAngle = animatedSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = String.format(Locale.US, "%.1f W", watts),
                color = TextPrimary,
                fontSize = 36.sp,
                fontWeight = FontWeight.ExtraBold
            )
            val sign = if (currentMa > 0) "+" else ""
            Text(
                text = "$sign$currentMa mA",
                color = primaryColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "$percentage% Charged",
                color = TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
fun InteractiveLineChart(
    values: List<Float>,
    labels: List<String>,
    unit: String,
    lineColor: Color = ElectricCyan,
    modifier: Modifier = Modifier
) {
    if (values.isEmpty()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxWidth()
                .height(180.dp)
        ) {
            Text("Collecting live telemetry data...", color = TextSecondary, fontSize = 13.sp)
        }
        return
    }

    var selectedIndex by remember(values.size) { mutableIntStateOf(values.lastIndex) }
    val safeIndex = selectedIndex.coerceIn(0, values.lastIndex)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp)
        ) {
            Text(
                text = String.format(Locale.US, "Selected: %.2f %s", values[safeIndex], unit),
                color = lineColor,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
            Text(
                text = labels.getOrElse(safeIndex) { "" },
                color = TextSecondary,
                fontSize = 12.sp
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .pointerInput(values) {
                    detectHorizontalDragGestures { change, _ ->
                        val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        selectedIndex = (ratio * values.lastIndex).toInt()
                    }
                }
        ) {
            val minVal = values.minOrNull() ?: 0f
            val maxVal = values.maxOrNull() ?: 1f
            val span = if (maxVal - minVal < 0.01f) 1f else (maxVal - minVal)

            // Horizontal grid lines
            for (i in 0..3) {
                val y = size.height * (i / 3f)
                drawLine(
                    color = SubtleBorder.copy(alpha = 0.55f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            if (values.size == 1) {
                drawCircle(
                    color = lineColor,
                    radius = 5.dp.toPx(),
                    center = Offset(size.width / 2f, size.height / 2f)
                )
                return@Canvas
            }

            val stepX = size.width / (values.size - 1).toFloat()
            val linePath = Path()
            val fillPath = Path()

            values.forEachIndexed { idx, value ->
                val x = idx * stepX
                val normalizedY = (value - minVal) / span
                val y = size.height - (normalizedY * (size.height * 0.85f) + size.height * 0.08f)

                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }

                if (idx == values.lastIndex) {
                    fillPath.lineTo(x, size.height)
                    fillPath.close()
                }
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.32f), Color.Transparent)
                )
            )

            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(
                    width = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Scrubber cursor
            val selX = safeIndex * stepX
            val selNormY = (values[safeIndex] - minVal) / span
            val selY = size.height - (selNormY * (size.height * 0.85f) + size.height * 0.08f)
            drawLine(
                color = TextPrimary.copy(alpha = 0.45f),
                start = Offset(selX, 0f),
                end = Offset(selX, size.height),
                strokeWidth = 1.dp.toPx()
            )
            drawCircle(
                color = lineColor,
                radius = 5.dp.toPx(),
                center = Offset(selX, selY)
            )
        }
    }
}
