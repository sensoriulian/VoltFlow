package com.voltflow.batterymonitor.ui.aod

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voltflow.batterymonitor.data.model.AppSettings
import com.voltflow.batterymonitor.data.model.LiveBatteryState
import com.voltflow.batterymonitor.ui.components.ArcGauge
import com.voltflow.batterymonitor.ui.theme.formatDuration
import com.voltflow.batterymonitor.ui.theme.formatTemp
import com.voltflow.batterymonitor.ui.theme.tr
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** Text for the "Estimate" box: time to full while charging, time left on battery otherwise. */
fun estimateText(state: LiveBatteryState, s: AppSettings): String {
    val ro = s.isRomanian
    if (state.isCharging) {
        val m = state.etaTo100Minutes ?: return if (state.isFull) "100%" else "—"
        return formatDuration(m.toLong(), ro)
    }
    val drain = abs(state.averageCurrentMa.takeIf { it != 0 } ?: state.currentMa)
    if (drain < 20) return "—"
    val remainingMah = state.estimatedFullCapacityMah * state.percentage / 100f
    val minutes = (remainingMah / drain * 60f).toLong()
    return formatDuration(minutes, ro)
}

/**
 * The AMOLED Always-On Display face. [scale] = 1f for the real full-screen AOD,
 * ~0.52f for the phone mockup in the Design tab.
 */
@Composable
fun AodFace(
    state: LiveBatteryState,
    settings: AppSettings,
    now: LocalDateTime,
    modifier: Modifier = Modifier,
    scale: Float = 1f
) {
    val accent = Color(settings.aodColor)
    val ro = settings.isRomanian
    val locale = if (ro) Locale("ro") else Locale.US
    val time = now.format(DateTimeFormatter.ofPattern("HH:mm"))
    val date = now.format(DateTimeFormatter.ofPattern("EEE, d MMM", locale)).uppercase(locale)

    Column(
        modifier.graphicsLayer { alpha = settings.aodBrightness.coerceIn(25, 100) / 100f },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Clock
        if (settings.aodClockStyle != 0) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val base = TextStyle(
                    color = Color.White,
                    fontSize = (72 * scale).sp,
                    letterSpacing = (-2 * scale).sp,
                    textAlign = TextAlign.Center
                )
                val style = when (settings.aodClockStyle) {
                    2 -> base.copy(fontWeight = FontWeight.Black)
                    3 -> base.copy(fontWeight = FontWeight.ExtraBold, drawStyle = Stroke(width = 2.2f * scale + 0.6f))
                    4 -> base.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, letterSpacing = 0.sp)
                    5 -> base.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = (62 * scale).sp, letterSpacing = 0.sp)
                    else -> base.copy(fontWeight = FontWeight.Light)
                }
                Text(time, style = style)
                Text(
                    date,
                    color = Color(0xFF9BA39B),
                    fontSize = (13 * scale).sp,
                    letterSpacing = (2.5 * scale).sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else {
            Spacer(Modifier.height((40 * scale).dp))
        }

        // Speedometer
        val pctText = "${state.percentage}%"
        val statusText = when {
            state.isFull -> tr(settings, "FULL", "PLIN")
            state.isCharging -> tr(settings, "CHARGING", "SE ÎNCARCĂ")
            else -> tr(settings, "DISCHARGING", "SE DESCARCĂ")
        }
        if (settings.aodSpeedoStyle == 5) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    String.format(Locale.US, "%.1f%%", state.percentage.toFloat()),
                    color = accent, fontSize = (64 * scale).sp, fontWeight = FontWeight.Bold
                )
                Text(statusText, color = Color(0xFF8E968E), fontSize = (11 * scale).sp, letterSpacing = (2 * scale).sp)
            }
        } else {
            val stroke = when (settings.aodSpeedoStyle) {
                1 -> 18f
                2 -> 5f
                else -> 11f
            }
            ArcGauge(
                fraction = state.percentage / 100f,
                color = accent,
                trackColor = Color(0xFF1A1A1A),
                strokeWidth = (stroke * scale).dp,
                dashed = when (settings.aodSpeedoStyle) { 3 -> 1; 4 -> 2; else -> 0 },
                modifier = Modifier.size((240 * scale).dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(pctText, color = Color.White, fontSize = (44 * scale).sp, fontWeight = FontWeight.Bold)
                    Text(statusText, color = Color(0xFF8E968E), fontSize = (10 * scale).sp, letterSpacing = (2 * scale).sp)
                }
            }
        }

        // Details row
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = (8 * scale).dp),
                horizontalArrangement = Arrangement.spacedBy((10 * scale).dp)
            ) {
                DetailBox(formatTemp(state.temperatureCelsius, settings.tempFahrenheit), tr(settings, "Temp", "Temp."), settings, accent, scale, Modifier.weight(1f))
                DetailBox(String.format(Locale.US, "%.2f V", state.voltageVolts), tr(settings, "Voltage", "Tensiune"), settings, accent, scale, Modifier.weight(1f))
                DetailBox(estimateText(state, settings), tr(settings, "Estimate", "Estimare"), settings, accent, scale, Modifier.weight(1f))
            }
            Spacer(Modifier.height((14 * scale).dp))
            val sign = if (state.currentMa > 0) "+" else if (state.currentMa < 0) "-" else ""
            Text(
                String.format(Locale.US, "%s%.2f W  ·  %s%d mA", sign, state.powerWatts, sign, abs(state.currentMa)),
                color = Color(0xFFE0E4E0),
                fontSize = (15 * scale).sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun DetailBox(
    value: String,
    label: String,
    settings: AppSettings,
    accent: Color,
    scale: Float,
    modifier: Modifier
) {
    val borderColor = accent.copy(alpha = 0.4f)
    val shapeMod = when (settings.aodDetailsStyle) {
        1 -> Modifier // flat
        2 -> Modifier.drawBehind {
            drawRoundRect(
                color = borderColor,
                cornerRadius = CornerRadius(3f),
                style = Stroke(
                    width = 1.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f * scale + 4f, 6f * scale + 3f))
                )
            )
        }
        3 -> Modifier.aspectRatio(1f).border(1.dp, borderColor, CircleShape)
        else -> Modifier.border(1.dp, borderColor, RoundedCornerShape((14 * scale).dp))
    }
    Box(modifier.then(shapeMod).padding(vertical = (12 * scale).dp, horizontal = (4 * scale).dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, color = Color.White, fontSize = (16 * scale).sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(label, color = Color(0xFF8E968E), fontSize = (11 * scale).sp, maxLines = 1)
        }
    }
}
