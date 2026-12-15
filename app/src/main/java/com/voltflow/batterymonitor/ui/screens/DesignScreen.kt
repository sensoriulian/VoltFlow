package com.voltflow.batterymonitor.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voltflow.batterymonitor.data.model.AppSettings
import com.voltflow.batterymonitor.ui.aod.AodChargingActivity
import com.voltflow.batterymonitor.ui.aod.AodFace
import com.voltflow.batterymonitor.ui.components.ArcGauge
import com.voltflow.batterymonitor.ui.components.Caption
import com.voltflow.batterymonitor.ui.components.Chevron
import com.voltflow.batterymonitor.ui.components.PillButton
import com.voltflow.batterymonitor.ui.components.SmallLabel
import com.voltflow.batterymonitor.ui.components.VfSheet
import com.voltflow.batterymonitor.ui.theme.Vf
import com.voltflow.batterymonitor.ui.theme.formatTemp
import com.voltflow.batterymonitor.ui.theme.t
import com.voltflow.batterymonitor.ui.viewmodel.BatteryViewModel
import com.voltflow.batterymonitor.widget.VoltFlowWidgetProvider
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.util.Locale

val AOD_COLORS = listOf(
    0xFF95D59B, 0xFF00E676, 0xFFFF1744, 0xFFD500F9, 0xFF651FFF,
    0xFF2979FF, 0xFF00E5FF, 0xFFFFC400, 0xFFFF6D00, 0xFFFFFFFF
)

@Composable
fun aodModeLabel(mode: Int): String = when (mode) {
    0 -> t("Show when locked and charging", "Afișează când e blocat și se încarcă")
    1 -> t("Show whenever charging starts", "Afișează la fiecare conectare a încărcătorului")
    else -> t("Disabled", "Dezactivat")
}

@Composable
fun DesignScreen(vm: BatteryViewModel) {
    val state by vm.liveState.collectAsState()
    val settings by vm.settings.collectAsState()
    val context = LocalContext.current
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    var widgetsSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L); now = LocalDateTime.now()
        }
    }

    fun update(f: (AppSettings) -> AppSettings) = vm.updateSettings(f)

    Column {
        // ---------- Phone mockup ----------
        Column(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .width(196.dp).height(368.dp)
                    .clip(RoundedCornerShape(34.dp))
                    .background(Color.Black)
                    .border(3.dp, Color(0xFF2A302A), RoundedCornerShape(34.dp))
                    .padding(horizontal = 10.dp, vertical = 22.dp)
            ) {
                AodFace(state, settings, now, Modifier.fillMaxSize(), scale = 0.45f)
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PillButton("▦  " + t("Widgets", "Widgeturi")) { widgetsSheet = true }
                PillButton("⤢  " + t("Preview", "Previzualizare")) {
                    context.startActivity(
                        Intent(context, AodChargingActivity::class.java)
                            .putExtra(AodChargingActivity.EXTRA_PREVIEW, true)
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // ---------- Style sheet ----------
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .background(Color(0xFF171B17))
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).width(34.dp).height(4.dp).clip(RoundedCornerShape(999.dp)).background(Color(0xFF495049)))

            Row(
                Modifier.fillMaxWidth().clickable { update { it.copy(aodMode = (it.aodMode + 1) % 3) } },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("▯", color = Vf.c.green, fontSize = 18.sp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(t("Always On Display Activation", "Activare Always On Display"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Vf.c.textPrimary)
                    Caption(aodModeLabel(settings.aodMode))
                }
                Chevron()
            }
            if (settings.aodMode == 0 && Build.VERSION.SDK_INT >= 34) {
                Caption(t(
                    "Android 14+: allow \"full-screen notifications\" for VoltFlow in Settings → Permissions so the AOD can appear over the lock screen.",
                    "Android 14+: permite „notificări pe tot ecranul” pentru VoltFlow din Setări → Permisiuni, ca AOD să apară peste ecranul de blocare."
                ))
            }

            SmallLabel(t("Style", "Stil"))

            // Clock style
            StyleGroup(t("Clock Style", "Stil ceas")) {
                val base = TextStyle(color = Color.White, fontSize = 21.sp)
                val styles = listOf(
                    base.copy(fontSize = 12.sp, color = Vf.c.textSecondary),
                    base.copy(fontWeight = FontWeight.Light),
                    base.copy(fontWeight = FontWeight.Black),
                    base.copy(fontWeight = FontWeight.ExtraBold, drawStyle = Stroke(width = 1.6f)),
                    base.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold),
                    base.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                )
                styles.forEachIndexed { i, st ->
                    StyleChip(selected = settings.aodClockStyle == i, onClick = { update { it.copy(aodClockStyle = i) } }) {
                        Text(if (i == 0) t("Off", "Oprit") else "14:59", style = st)
                    }
                }
            }

            // Speedometer style
            StyleGroup(t("Speedometer Style", "Stil vitezometru")) {
                for (i in 0..5) {
                    StyleChip(settings.aodSpeedoStyle == i, { update { it.copy(aodSpeedoStyle = i) } }, square = true) {
                        if (i == 5) {
                            Text("81.0%", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        } else {
                            ArcGauge(
                                fraction = 0.81f, color = Color.White, trackColor = Color(0xFF2A2A2A),
                                strokeWidth = when (i) { 1 -> 7.dp; 2 -> 2.dp; else -> 4.dp },
                                dashed = when (i) { 3 -> 1; 4 -> 2; else -> 0 },
                                modifier = Modifier.size(50.dp)
                            ) { Text("81%", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }

            // Battery details style
            StyleGroup(t("Battery Details Style", "Stil detalii baterie")) {
                for (i in 0..3) {
                    StyleChip(settings.aodDetailsStyle == i, { update { it.copy(aodDetailsStyle = i) } }, wide = true) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf(formatTemp(state.temperatureCelsius, settings.tempFahrenheit).dropLast(1), "4.10V", "1h12m").forEach { v ->
                                val m = when (i) {
                                    1 -> Modifier
                                    2 -> Modifier.border(BorderStroke(1.dp, Color(0xFF666666)), RoundedCornerShape(1.dp))
                                    3 -> Modifier.border(1.dp, Color(0xFF555555), CircleShape)
                                    else -> Modifier.border(1.dp, Color(0xFF555555), RoundedCornerShape(6.dp))
                                }
                                Text(v, color = Color.White, fontSize = 8.5.sp, maxLines = 1,
                                    modifier = m.padding(horizontal = 5.dp, vertical = if (i == 3) 7.dp else 5.dp))
                            }
                        }
                    }
                }
            }

            // Color
            StyleGroup(t("Speedometer Color", "Culoare vitezometru")) {
                AOD_COLORS.forEach { c ->
                    val sel = settings.aodColor == c
                    Box(
                        Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF222722))
                            .border(2.dp, if (sel) Vf.c.green else Color.Transparent, RoundedCornerShape(16.dp))
                            .clickable { update { it.copy(aodColor = c) } }
                            .padding(8.dp)
                    ) {
                        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(Color(c)))
                    }
                }
            }

            // Brightness
            Column {
                var bright by remember(settings.aodBrightness) { mutableStateOf(settings.aodBrightness.toFloat()) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t("Speedometer brightness", "Luminozitate"), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        color = Vf.c.textPrimary, modifier = Modifier.weight(1f))
                    Text("${bright.toInt()}%", color = Vf.c.green, fontSize = 12.5.sp)
                }
                Slider(
                    value = bright,
                    onValueChange = { bright = it },
                    onValueChangeFinished = { update { it.copy(aodBrightness = bright.toInt()) } },
                    valueRange = 25f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = Vf.c.greenBright, activeTrackColor = Vf.c.greenBright,
                        inactiveTrackColor = Color(0xFF2C332C)
                    )
                )
            }
        }
    }

    if (widgetsSheet) {
        VfSheet(t("Home Screen Widget", "Widget pentru ecranul principal"), { widgetsSheet = false }) {
            Caption(t(
                "Live %, power and temperature on your home screen, updated by the monitoring service.",
                "Procent, putere și temperatură live pe ecranul principal, actualizate de serviciul de monitorizare."
            ))
            Spacer(Modifier.height(12.dp))
            val accent = Color(settings.aodColor)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Vf.c.bgApp)
                    .border(1.dp, Color(0xFF2A302A), RoundedCornerShape(20.dp)).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("${state.percentage}%", color = accent, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Caption(chargeStatusLabel(state))
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(formatTemp(state.temperatureCelsius, settings.tempFahrenheit), color = Vf.c.textPrimary, fontSize = 12.sp)
                    Text(String.format(Locale.US, "%.1f W", signedWatts(state)), color = Vf.c.textSecondary, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
            val ro = settings.isRomanian
            PillButton(t("Add to home screen", "Adaugă pe ecranul principal"), Modifier.fillMaxWidth(), filled = true) {
                val mgr = AppWidgetManager.getInstance(context)
                val ok = mgr.isRequestPinAppWidgetSupported &&
                    mgr.requestPinAppWidget(ComponentName(context, VoltFlowWidgetProvider::class.java), null, null)
                if (!ok) {
                    Toast.makeText(
                        context,
                        if (ro) "Ține apăsat pe ecranul principal → Widgeturi → VoltFlow" else "Long-press home screen → Widgets → VoltFlow",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }
}

@Composable
private fun StyleGroup(title: String, content: @Composable () -> Unit) {
    Column {
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Vf.c.textPrimary)
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) { content() }
    }
}

@Composable
private fun StyleChip(
    selected: Boolean,
    onClick: () -> Unit,
    square: Boolean = false,
    wide: Boolean = false,
    content: @Composable () -> Unit
) {
    val w = when { wide -> 168.dp; square -> 84.dp; else -> 96.dp }
    val h = when { wide -> 68.dp; square -> 82.dp; else -> 64.dp }
    Box(
        Modifier
            .width(w).height(h)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) Color(0xFF121712) else Color(0xFF0D0F0D))
            .border(2.dp, if (selected) Vf.c.green else Color.Transparent, RoundedCornerShape(16.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) { content() }
}

@Suppress("unused")
private val previewGradient = Brush.linearGradient(listOf(Color(0xFF00E676), Color(0xFFFFEA00), Color(0xFFFF3D00)))
