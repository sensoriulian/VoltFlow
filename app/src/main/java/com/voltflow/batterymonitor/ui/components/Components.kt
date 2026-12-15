package com.voltflow.batterymonitor.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voltflow.batterymonitor.ui.theme.Vf
import java.util.Locale
import kotlin.math.max

@Composable
fun VfCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = Vf.c.bgCard,
    radius: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    var m = modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(radius))
        .background(color)
    if (onClick != null) m = m.clickable { onClick() }
    Column(m.padding(horizontal = 18.dp, vertical = 16.dp), content = content)
}

@Composable
fun SmallLabel(text: String, color: Color = Vf.c.textSecondary, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(Locale.getDefault()),
        color = color,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.9.sp,
        modifier = modifier
    )
}

@Composable
fun Caption(text: String, modifier: Modifier = Modifier, color: Color = Vf.c.textSecondary) {
    Text(text, color = color, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = modifier)
}

@Composable
fun CardTitle(
    text: String,
    icon: String? = null,
    iconColor: Color = Vf.c.green,
    chevron: Boolean = false,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Text(icon, color = iconColor, fontSize = 15.sp)
            Spacer(Modifier.width(9.dp))
        }
        Text(
            text,
            color = Vf.c.textPrimary,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        trailing?.invoke()
        if (chevron) Chevron()
    }
}

@Composable
fun Chevron() {
    Text("›", color = Vf.c.textMuted, fontSize = 18.sp)
}

@Composable
fun SplitStat(label: String, value: String, valueColor: Color = Vf.c.textPrimary, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        SmallLabel(label)
        Spacer(Modifier.height(4.dp))
        Text(value, color = valueColor, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
fun SplitBox(vararg items: Triple<String, String, Color>) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Vf.c.bgCardInner)
            .padding(vertical = 13.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { idx, (label, value, color) ->
            if (idx > 0) {
                Box(Modifier.width(1.dp).height(34.dp).background(Color(0x1AFFFFFF)))
            }
            SplitStat(label, value, color, Modifier.weight(1f))
        }
    }
}

@Composable
fun VfSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color(0xFF111411),
            checkedTrackColor = Vf.c.green,
            checkedBorderColor = Vf.c.green,
            uncheckedThumbColor = Vf.c.textSecondary,
            uncheckedTrackColor = Color(0xFF363C36),
            uncheckedBorderColor = Vf.c.textMuted
        )
    )
}

/** 270° arc gauge (opening at the bottom), like the main AmpereFlow-style dial. */
@Composable
fun ArcGauge(
    fraction: Float,
    color: Color,
    trackColor: Color,
    strokeWidth: Dp,
    modifier: Modifier = Modifier,
    dashed: Int = 0, // 0 solid, 1 dotted, 2 dashed
    content: @Composable () -> Unit = {}
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = strokeWidth.toPx()
            val diameter = minOf(size.width, size.height) - sw
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f + sw * 0.2f)
            val arcSize = Size(diameter, diameter)
            val effect = when (dashed) {
                1 -> PathEffect.dashPathEffect(floatArrayOf(sw * 0.1f, sw * 1.6f))
                2 -> PathEffect.dashPathEffect(floatArrayOf(sw * 2.2f, sw * 1.2f))
                else -> null
            }
            val cap = if (dashed == 2) StrokeCap.Butt else StrokeCap.Round
            drawArc(
                color = trackColor, startAngle = 135f, sweepAngle = 270f, useCenter = false,
                topLeft = topLeft, size = arcSize,
                style = Stroke(width = sw, cap = cap, pathEffect = effect)
            )
            val sweep = 270f * fraction.coerceIn(0f, 1f)
            if (sweep > 0.5f) {
                drawArc(
                    color = color, startAngle = 135f, sweepAngle = sweep, useCenter = false,
                    topLeft = topLeft, size = arcSize,
                    style = Stroke(width = sw, cap = cap, pathEffect = effect)
                )
            }
        }
        content()
    }
}

/** Faint background sparkline drawn behind a metric card. */
@Composable
fun Sparkline(values: List<Float>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val minV = values.min()
        val maxV = values.max()
        val range = (maxV - minV).takeIf { it > 0.0001f } ?: 1f
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = size.width * i / (values.size - 1)
            val y = size.height - ((v - minV) / range) * size.height * 0.8f - size.height * 0.1f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color.copy(alpha = 0.45f), style = Stroke(width = 1.8.dp.toPx()))
    }
}

/** Rounded vertical bars with day labels (Daily Charging / Screen Time). */
@Composable
fun PillBarChart(
    values: List<Float>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    highlightLast: Boolean = true,
    barColor: Color = Vf.c.barIdle,
    activeColor: Color = Vf.c.greenBright,
    valueLabels: List<String>? = null,
    height: Dp = 145.dp
) {
    val maxV = max(values.maxOrNull() ?: 0f, 0.0001f)
    val barMax = height - 18.dp - 32.dp - (if (valueLabels != null) 16.dp else 0.dp)
    Row(
        modifier.fillMaxWidth().height(height).padding(top = 18.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom
    ) {
        values.forEachIndexed { i, v ->
            val isLast = highlightLast && i == values.lastIndex
            Column(
                Modifier.weight(1f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                if (valueLabels != null && v > 0f) {
                    Text(valueLabels[i], fontSize = 8.5.sp, color = Vf.c.textSecondary, maxLines = 1)
                    Spacer(Modifier.height(3.dp))
                }
                val frac = (v / maxV).coerceIn(0f, 1f)
                Box(
                    Modifier
                        .width(if (values.size > 10) 7.dp else 18.dp)
                        .height(barMax * max(frac, 0.03f))
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isLast) activeColor else if (v > 0f) barColor.copy(alpha = 1f) else barColor)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    labels.getOrElse(i) { "" },
                    fontSize = 11.sp,
                    color = if (isLast) activeColor else Vf.c.textSecondary,
                    fontWeight = if (isLast) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1
                )
            }
        }
    }
}

/** Horizontal avg/peak bar for "Charging Power by Level". */
@Composable
fun LevelBarRow(label: String, avgFraction: Float, peakFraction: Float, valueText: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 11.5.sp, color = Vf.c.textSecondary, modifier = Modifier.width(60.dp))
        Box(
            Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xFF252B25))
        ) {
            Box(
                Modifier.fillMaxHeight().fillMaxWidth(peakFraction.coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(999.dp)).background(Vf.c.peakBar)
            )
            Box(
                Modifier.fillMaxHeight().fillMaxWidth(avgFraction.coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(999.dp)).background(Vf.c.greenBright)
            )
        }
        Text(
            valueText,
            fontSize = 11.5.sp,
            color = Vf.c.textPrimary,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            modifier = Modifier.width(52.dp)
        )
    }
}

@Composable
fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(5.dp))
        Text(text, fontSize = 11.sp, color = Vf.c.textSecondary)
    }
}

/** Two normalised curves over battery % (charging speed + temperature). */
@Composable
fun DualCurveChart(
    xs: List<Float>,          // battery % 0..100
    speed: List<Float>,
    temp: List<Float>,
    modifier: Modifier = Modifier
) {
    val green = Vf.c.greenBright
    val amber = Vf.c.amber
    Canvas(modifier) {
        if (xs.size < 2) return@Canvas
        fun curve(vals: List<Float>, top: Float, bottom: Float): Path {
            val mn = vals.min()
            val mx = vals.max()
            val r = (mx - mn).takeIf { it > 0.0001f } ?: 1f
            val p = Path()
            vals.forEachIndexed { i, v ->
                val x = size.width * (xs[i] / 100f)
                val y = bottom - ((v - mn) / r) * (bottom - top)
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            return p
        }
        val tempPath = curve(temp, size.height * 0.15f, size.height * 0.92f)
        val fill = Path().apply {
            addPath(tempPath)
            lineTo(size.width * (xs.last() / 100f), size.height)
            lineTo(size.width * (xs.first() / 100f), size.height)
            close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(amber.copy(alpha = 0.28f), Color.Transparent)))
        drawPath(tempPath, amber, style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round))
        drawPath(
            curve(speed, size.height * 0.08f, size.height * 0.92f),
            green,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

/** Line chart with touch scrubbing; shows min/max and the value under the finger. */
@Composable
fun ScrubLineChart(
    values: List<Float>,
    color: Color,
    format: (Float) -> String,
    modifier: Modifier = Modifier,
    xLabels: Pair<String, String>? = null
) {
    var touchX by remember { mutableStateOf<Float?>(null) }
    val textSecondary = Vf.c.textSecondary
    Column(modifier) {
        if (values.size < 2) {
            Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                Text("—", color = textSecondary)
            }
            return@Column
        }
        val mn = values.min()
        val mx = values.max()
        val idx = touchX?.let { tx -> scrubIndex(tx, values.size) }
        Row(Modifier.fillMaxWidth()) {
            Text("max ${format(mx)}", fontSize = 11.sp, color = textSecondary, modifier = Modifier.weight(1f))
            Text(
                if (idx != null) format(values[idx]) else format(values.last()),
                fontSize = 13.sp, color = color, fontWeight = FontWeight.Bold
            )
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(150.dp)
                .padding(vertical = 6.dp)
                .pointerInput(values.size) {
                    detectDragGestures(
                        onDragStart = { touchX = it.x / size.width },
                        onDragEnd = { touchX = null },
                        onDragCancel = { touchX = null }
                    ) { change, _ -> touchX = (change.position.x / size.width).coerceIn(0f, 1f) }
                }
                .pointerInput(values.size) {
                    detectTapGestures(onPress = {
                        touchX = it.x / size.width
                        tryAwaitRelease()
                        touchX = null
                    })
                }
        ) {
            val r = (mx - mn).takeIf { it > 0.0001f } ?: 1f
            val path = Path()
            val fillPath = Path()
            values.forEachIndexed { i, v ->
                val x = size.width * i / (values.size - 1)
                val y = size.height - ((v - mn) / r) * size.height
                if (i == 0) {
                    path.moveTo(x, y); fillPath.moveTo(x, size.height); fillPath.lineTo(x, y)
                } else {
                    path.lineTo(x, y); fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(size.width, size.height)
            fillPath.close()
            drawPath(fillPath, Brush.verticalGradient(listOf(color.copy(alpha = 0.25f), Color.Transparent)))
            drawPath(path, color, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
            idx?.let { i ->
                val x = size.width * i / (values.size - 1)
                val y = size.height - ((values[i] - mn) / r) * size.height
                drawLine(textSecondary.copy(alpha = 0.5f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
                drawCircle(color, radius = 5.dp.toPx(), center = Offset(x, y))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text("min ${format(mn)}", fontSize = 11.sp, color = textSecondary, modifier = Modifier.weight(1f))
            if (xLabels != null) {
                Text("${xLabels.first} → ${xLabels.second}", fontSize = 11.sp, color = textSecondary)
            }
        }
    }
}

private fun scrubIndex(fraction: Float, count: Int): Int =
    (fraction.coerceIn(0f, 1f) * (count - 1)).toInt().coerceIn(0, count - 1)

@Composable
fun BigValue(text: String, color: Color = Vf.c.textPrimary, size: TextUnit = 22.sp) {
    Text(text, color = color, fontSize = size, fontWeight = FontWeight.Bold)
}
