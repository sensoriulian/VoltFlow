package com.voltflow.batterymonitor.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voltflow.batterymonitor.data.model.LiveBatteryState
import com.voltflow.batterymonitor.data.model.PowerSourceType
import com.voltflow.batterymonitor.service.BatteryMonitorService
import com.voltflow.batterymonitor.ui.aod.estimateText
import com.voltflow.batterymonitor.ui.components.ArcGauge
import com.voltflow.batterymonitor.ui.components.BigValue
import com.voltflow.batterymonitor.ui.components.Caption
import com.voltflow.batterymonitor.ui.components.CardTitle
import com.voltflow.batterymonitor.ui.components.Chevron
import com.voltflow.batterymonitor.ui.components.DualCurveChart
import com.voltflow.batterymonitor.ui.components.LegendDot
import com.voltflow.batterymonitor.ui.components.LevelBarRow
import com.voltflow.batterymonitor.ui.components.PillButton
import com.voltflow.batterymonitor.ui.components.ScrubLineChart
import com.voltflow.batterymonitor.ui.components.SmallLabel
import com.voltflow.batterymonitor.ui.components.Sparkline
import com.voltflow.batterymonitor.ui.components.SplitBox
import com.voltflow.batterymonitor.ui.components.VfCard
import com.voltflow.batterymonitor.ui.components.VfSheet
import com.voltflow.batterymonitor.ui.theme.Vf
import com.voltflow.batterymonitor.ui.theme.formatMs
import com.voltflow.batterymonitor.ui.theme.formatTemp
import com.voltflow.batterymonitor.ui.theme.formatThousands
import com.voltflow.batterymonitor.ui.theme.t
import com.voltflow.batterymonitor.ui.viewmodel.BatteryViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

const val PROJECT_URL = "https://github.com/sensoriulian/VoltFlow"

@Composable
fun powerSourceLabel(src: PowerSourceType): String = when (src) {
    PowerSourceType.BATTERY -> t("Not Plugged", "Neconectat")
    PowerSourceType.AC -> t("AC Charger", "Încărcător AC")
    PowerSourceType.USB -> "USB"
    PowerSourceType.WIRELESS -> t("Wireless", "Wireless")
    PowerSourceType.DOCK -> "Dock"
}

@Composable
fun chargeStatusLabel(s: LiveBatteryState): String = when {
    s.isFull -> t("Full", "Plin")
    s.isCharging -> t("Charging", "Se încarcă")
    else -> t("Discharging", "Se descarcă")
}

fun signedWatts(s: LiveBatteryState): Float = if (s.currentMa < 0) -s.powerWatts else s.powerWatts

@Composable
fun DetailsScreen(vm: BatteryViewModel) {
    val state by vm.liveState.collectAsState()
    val buffer by vm.liveRingBuffer.collectAsState()
    val settings by vm.settings.collectAsState()
    val levelStats by vm.levelStats.collectAsState()
    val sessions by vm.recentSessions.collectAsState()
    val period by vm.activePeriod.collectAsState()
    val context = LocalContext.current
    val ro = settings.isRomanian
    var sheet by remember { mutableStateOf<String?>(null) }

    val charging = state.isCharging
    val stateColor = if (charging) Vf.c.greenBright else Vf.c.coral

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // ---------- Hero gauge ----------
        Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
            ArcGauge(
                fraction = state.percentage / 100f,
                color = stateColor,
                trackColor = Vf.c.track,
                strokeWidth = 14.dp,
                modifier = Modifier.size(236.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        buildAnnotatedString {
                            append(state.percentage.toString())
                            withStyle(SpanStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold)) { append("%") }
                        },
                        fontSize = 46.sp, fontWeight = FontWeight.Bold, color = Vf.c.textPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        chargeStatusLabel(state).uppercase(Locale.getDefault()),
                        fontSize = 11.sp, letterSpacing = 2.2.sp, fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFC2C8C2)
                    )
                    Spacer(Modifier.height(10.dp))
                    val mw = (signedWatts(state) * 1000).roundToInt()
                    Text(
                        (if (mw > 0) "+" else "") + "$mw mW",
                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = stateColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(stateColor.copy(alpha = 0.15f))
                            .padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // ---------- Monitoring banner ----------
        VfCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(10.dp).clip(CircleShape)
                        .background(if (settings.monitoringEnabled) Vf.c.green else Vf.c.textMuted)
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (settings.monitoringEnabled) t("Monitoring Active", "Monitorizare activă")
                        else t("Monitoring Paused", "Monitorizare oprită"),
                        fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Vf.c.textPrimary
                    )
                    Caption(t(
                        "Powers charging stats, battery health, alerts and Always On Display",
                        "Alimentează statisticile de încărcare, sănătatea bateriei, alertele și AOD"
                    ))
                }
                Text(
                    if (settings.monitoringEnabled) t("Turn off", "Oprește") else t("Turn on", "Pornește"),
                    color = Vf.c.green, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            val on = !settings.monitoringEnabled
                            vm.updateSettings { it.copy(monitoringEnabled = on) }
                            if (on) BatteryMonitorService.start(context) else BatteryMonitorService.stop(context)
                        }
                        .padding(8.dp)
                )
            }
        }

        // ---------- 2x4 metrics grid ----------
        val volts = buffer.map { it.voltageVolts }
        val amps = buffer.map { it.currentMa.toFloat() }
        val watts = buffer.map { if (it.currentMa < 0) -it.powerWatts else it.powerWatts }
        val temps = buffer.map { it.temperatureCelsius }
        val sign = if (state.currentMa > 0) "+" else ""
        MetricRow(
            { MetricCard("⚡", t("Voltage", "Tensiune"), "${state.voltageMv} mV", Vf.c.textPrimary, volts, Vf.c.green) { sheet = "voltage" } },
            { MetricCard("∿", t("Current", "Curent"), "$sign${state.currentMa} mA", stateColor, amps, stateColor) { sheet = "current" } }
        )
        MetricRow(
            { MetricCard("▮", t("Wattage", "Putere"), String.format(Locale.US, "%s%.1f W", if (signedWatts(state) > 0) "+" else "", signedWatts(state)), stateColor, watts, stateColor) { sheet = "wattage" } },
            { MetricCard("🌡", t("Temperature", "Temperatură"), formatTemp(state.temperatureCelsius, settings.tempFahrenheit), Vf.c.textPrimary, temps, Vf.c.coral) { sheet = "temp" } }
        )
        MetricRow(
            { MetricCard("♥", t("Health", "Sănătate"), "${state.estimatedHealthPercent}%", Vf.c.greenBright) { sheet = "health" } },
            { MetricCard("⏻", t("Plugged", "Conectat"), powerSourceLabel(state.powerSource), Vf.c.textPrimary, small = true) { sheet = "speed" } }
        )
        MetricRow(
            { MetricCard("▭", t("Max capacity", "Capacitate max."), "${state.estimatedFullCapacityMah} mAh", Vf.c.textPrimary) { sheet = "health" } },
            { MetricCard("〰", t("Charge status", "Stare"), chargeStatusLabel(state), stateColor, small = true) { sheet = "life" } }
        )

        // ---------- Estimated battery life ----------
        VfCard(onClick = { sheet = "life" }) {
            CardTitle(t("Estimated Battery Life", "Autonomie estimată"), icon = "◷", chevron = true)
            val est = estimateText(state, settings)
            if (charging) {
                BigValue(
                    if (state.isFull) t("Fully charged", "Încărcată complet") else "$est " + t("until full", "până la plin"),
                    Vf.c.greenBright
                )
                val e80 = state.etaTo80Minutes
                Caption(
                    (if (e80 != null) t("80% in ", "80% în ") + formatMs(e80 * 60_000L, ro) + " · " else "") +
                        state.speedTier.label
                )
            } else {
                BigValue("$est " + t("left", "rămase"), Vf.c.coral)
                val since = period?.let { formatMs(System.currentTimeMillis() - it.startMs, ro) } ?: "<1m"
                Caption(t("On battery for $since · At the current usage", "Pe baterie de $since · La consumul actual"))
            }
        }

        // ---------- Battery health ----------
        VfCard(onClick = { sheet = "health" }) {
            CardTitle(t("Battery Health", "Sănătatea bateriei"), icon = "♥", chevron = true)
            val hp = state.estimatedHealthPercent
            Row(verticalAlignment = Alignment.Bottom) {
                Text("~$hp%", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Vf.c.greenBright)
                Spacer(Modifier.width(10.dp))
                Text(
                    when {
                        hp >= 90 -> t("Excellent", "Excelentă")
                        hp >= 80 -> t("Good", "Bună")
                        hp >= 70 -> t("Fair", "Acceptabilă")
                        else -> t("Worn", "Uzată")
                    },
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    color = if (hp >= 80) Vf.c.greenBright else Vf.c.coral,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
            Caption(t("Measured at ${state.percentage}%", "Măsurat la ${state.percentage}%"))
            SplitBox(
                Triple(t("Estimated", "Estimată"), formatThousands(state.estimatedFullCapacityMah) + " mAh", Vf.c.textPrimary),
                Triple(t("Design", "Proiectată"), formatThousands(state.designCapacityMah) + " mAh", Vf.c.textPrimary)
            )
            Spacer(Modifier.height(10.dp))
            Caption(
                (if (state.cycleCount > 0) t("${state.cycleCount} cycles · ", "${state.cycleCount} cicluri · ") else "") +
                    t("Charge to 100% for more accurate results", "Încarcă la 100% pentru rezultate mai precise")
            )
        }

        // ---------- Charging speed ----------
        val inRange = levelStats.filter { it.batteryPercent in 10..80 }
        val yourAvg = if (inRange.isNotEmpty()) inRange.map { it.avgWatts }.average().toFloat() else 0f
        val peak = levelStats.maxOfOrNull { it.maxWatts } ?: 0f
        VfCard(onClick = { sheet = "speed" }) {
            CardTitle(t("Charging Speed", "Viteza de încărcare"), icon = "◔", chevron = true)
            Caption(t("Your recorded sessions · 10%–80% battery level", "Sesiunile tale · nivel baterie 10%–80%"))
            SplitBox(
                Triple(t("Your avg", "Media ta"), if (yourAvg > 0) String.format(Locale.US, "%.1f W", yourAvg) else "—", Vf.c.greenBright),
                Triple(t("Peak", "Vârf"), if (peak > 0) String.format(Locale.US, "%.1f W", peak) else "—", Vf.c.textPrimary),
                Triple(t("Sessions", "Sesiuni"), sessions.size.toString(), Vf.c.textSecondary)
            )
            Spacer(Modifier.height(10.dp))
            Caption(t("Tap to run a 20-second charger & cable test.", "Atinge pentru un test de 20 s al încărcătorului și cablului."))
        }

        // ---------- Charging power by level ----------
        VfCard {
            CardTitle(t("Charging Power by Level", "Putere de încărcare pe nivel"), icon = "▮", trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LegendDot(Vf.c.greenBright, t("Avg", "Medie"))
                    LegendDot(Vf.c.peakBar, t("Peak", "Vârf"))
                }
            })
            if (levelStats.isEmpty()) {
                Caption(t("Charge your phone to collect data.", "Încarcă telefonul pentru a aduna date."))
            } else {
                val maxPeak = levelStats.maxOf { it.maxWatts }.coerceAtLeast(0.1f)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                    for (b in 0 until 10) {
                        val lo = b * 10
                        val hi = if (b == 9) 100 else lo + 9
                        val bucket = levelStats.filter { it.batteryPercent in lo..hi }
                        val avg = if (bucket.isNotEmpty()) bucket.map { it.avgWatts }.average().toFloat() else 0f
                        val pk = bucket.maxOfOrNull { it.maxWatts } ?: 0f
                        LevelBarRow(
                            "$lo–${lo + 10}%",
                            avg / maxPeak,
                            pk / maxPeak,
                            if (avg > 0) String.format(Locale.US, "%.1f W", avg) else "—"
                        )
                    }
                }
            }
        }

        // ---------- Charging profile ----------
        VfCard {
            CardTitle(t("Charging Profile", "Profil de încărcare"), icon = "〰")
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendDot(Vf.c.greenBright, t("Charging speed", "Viteză de încărcare"))
                LegendDot(Vf.c.amber, t("Temperature", "Temperatură"))
            }
            Spacer(Modifier.height(8.dp))
            val pts = levelStats.sortedBy { it.batteryPercent }
            if (pts.size >= 2) {
                DualCurveChart(
                    xs = pts.map { it.batteryPercent.toFloat() },
                    speed = pts.map { it.avgWatts },
                    temp = pts.map { it.avgTempCelsius },
                    modifier = Modifier.fillMaxWidth().height(136.dp)
                )
                val hot = pts.maxBy { it.avgTempCelsius }
                Spacer(Modifier.height(6.dp))
                Caption(
                    t("🌡 Peaks around ", "🌡 Atinge vârful în jur de ") + formatTemp(hot.avgTempCelsius, settings.tempFahrenheit) +
                        t(" at ${hot.batteryPercent}% charge", " la ${hot.batteryPercent}% încărcare")
                )
            } else {
                Caption(t("Not enough charging data yet.", "Încă nu sunt destule date de încărcare."))
            }
        }

        // ---------- Battery care ----------
        VfCard(onClick = { sheet = "care" }) {
            CardTitle(t("Battery Care", "Îngrijirea bateriei"), chevron = true)
            Caption(t(
                "What actually wears a lithium battery down, and what does not.",
                "Ce uzează cu adevărat o baterie cu litiu și ce nu."
            ))
        }

        // ---------- Device profile ----------
        VfCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SmallLabel(t("Device profile", "Profil dispozitiv"), modifier = Modifier.weight(1f))
                Text("▯", color = Vf.c.textSecondary)
            }
            Text(Build.MODEL, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Vf.c.textPrimary,
                modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
            Row {
                MetaCell(t("Manufacturer", "Producător"), Build.MANUFACTURER.replaceFirstChar { it.titlecase() }, Modifier.weight(1f))
                MetaCell(t("Board", "Placă"), Build.BOARD, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Row {
                MetaCell("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", Modifier.weight(1f))
                MetaCell(t("Chemistry", "Chimie"), state.technology, Modifier.weight(1f))
            }
        }

        // ---------- Share ----------
        VfCard {
            Text(t("Enjoying VoltFlow?", "Îți place VoltFlow?"), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Vf.c.textPrimary)
            Spacer(Modifier.height(6.dp))
            Caption(t(
                "Help a friend see how fast their phone really charges and how healthy its battery is.",
                "Arată-i unui prieten cât de repede se încarcă telefonul lui și cât de sănătoasă e bateria."
            ))
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp)).background(Vf.c.bgCardInner)
                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(PROJECT_URL.removePrefix("https://"), fontSize = 12.5.sp, color = Vf.c.textSecondary,
                    maxLines = 1, modifier = Modifier.weight(1f))
                PillButton(t("Copy", "Copiază")) { copyText(context, PROJECT_URL, ro) }
                Spacer(Modifier.width(6.dp))
                PillButton(t("Share", "Trimite"), filled = true) {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "VoltFlow — battery & charging monitor: $PROJECT_URL")
                    }
                    context.startActivity(Intent.createChooser(send, null))
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }

    // ---------- Sheets ----------
    when (sheet) {
        "voltage" -> MetricSheet(t("Live Voltage", "Tensiune live"), buffer.map { it.voltageVolts }, Vf.c.green, { String.format(Locale.US, "%.3f V", it) }) { sheet = null }
        "current" -> MetricSheet(t("Battery Current", "Curentul bateriei"), buffer.map { it.currentMa.toFloat() }, stateColor, { "${it.roundToInt()} mA" }) { sheet = null }
        "wattage" -> MetricSheet(t("Real-Time Wattage", "Putere în timp real"), buffer.map { if (it.currentMa < 0) -it.powerWatts else it.powerWatts }, stateColor, { String.format(Locale.US, "%.2f W", it) }) { sheet = null }
        "temp" -> MetricSheet(t("Battery Temperature", "Temperatura bateriei"), buffer.map { it.temperatureCelsius }, Vf.c.amber, { formatTemp(it, settings.tempFahrenheit) }) { sheet = null }
        "health" -> HealthSheet(vm, state) { sheet = null }
        "speed" -> SpeedTestSheet(vm) { sheet = null }
        "care" -> CareSheet { sheet = null }
        "life" -> VfSheet(t("Battery Details", "Detalii baterie"), { sheet = null }) {
            DetailLine(t("Status", "Stare"), chargeStatusLabel(state))
            DetailLine(t("Charging tier", "Tip încărcare"), state.speedTier.label)
            DetailLine(t("Power source", "Sursă"), powerSourceLabel(state.powerSource))
            DetailLine(t("Average current", "Curent mediu"), "${state.averageCurrentMa} mA")
            DetailLine(t("Remaining charge", "Sarcină rămasă"), if (state.chargeCounterMah > 0) "${state.chargeCounterMah} mAh" else "—")
            DetailLine(t("Time to 80%", "Timp până la 80%"), state.etaTo80Minutes?.let { formatMs(it * 60_000L, ro) } ?: "—")
            DetailLine(t("Time to 100%", "Timp până la 100%"), state.etaTo100Minutes?.let { formatMs(it * 60_000L, ro) } ?: "—")
            DetailLine(t("Estimate", "Estimare"), estimateText(state, settings))
            DetailLine(t("Android health", "Stare Android"), state.systemHealthLabel)
            DetailLine(t("Session peak", "Vârf sesiune"), String.format(Locale.US, "%.1f W", state.peakPowerWatts))
        }
    }
}

@Composable
private fun MetricRow(left: @Composable () -> Unit, right: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.weight(1f)) { left() }
        Box(Modifier.weight(1f)) { right() }
    }
}

@Composable
private fun MetricCard(
    icon: String,
    label: String,
    value: String,
    valueColor: Color,
    spark: List<Float> = emptyList(),
    sparkColor: Color = Vf.c.green,
    small: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 86.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Vf.c.bgCard)
            .clickable { onClick() }
    ) {
        if (spark.size >= 2) {
            Sparkline(
                spark.takeLast(60), sparkColor,
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(36.dp).padding(bottom = 8.dp)
            )
        }
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(icon, fontSize = 12.sp, color = Vf.c.green)
                Spacer(Modifier.width(6.dp))
                SmallLabel(label)
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    value, color = valueColor, fontSize = if (small) 16.sp else 19.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f)
                )
                Chevron()
            }
        }
    }
}

@Composable
private fun MetaCell(key: String, value: String, modifier: Modifier) {
    Column(modifier) {
        SmallLabel(key)
        Spacer(Modifier.height(3.dp))
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Vf.c.textPrimary)
    }
}

@Composable
fun DetailLine(key: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        Text(key, color = Vf.c.textSecondary, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
        Text(value, color = Vf.c.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun MetricSheet(
    title: String,
    values: List<Float>,
    color: Color,
    format: (Float) -> String,
    onDismiss: () -> Unit
) {
    VfSheet(title, onDismiss) {
        Caption(t("Last 3 minutes · drag on the chart to inspect", "Ultimele 3 minute · trage pe grafic pentru detalii"))
        Spacer(Modifier.height(10.dp))
        Box(Modifier.clip(RoundedCornerShape(14.dp)).background(Vf.c.bgCardInner).padding(12.dp)) {
            ScrubLineChart(values, color, format, Modifier.fillMaxWidth())
        }
        if (values.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            DetailLine(t("Average", "Medie"), format(values.average().toFloat()))
        }
    }
}

@Composable
private fun HealthSheet(vm: BatteryViewModel, state: LiveBatteryState, onDismiss: () -> Unit) {
    val history by vm.healthHistory.collectAsState()
    val settings by vm.settings.collectAsState()
    var capText by remember { mutableStateOf(if (settings.customDesignCapacityMah > 0) settings.customDesignCapacityMah.toString() else "") }
    val context = LocalContext.current
    val ro = settings.isRomanian
    VfSheet(t("Battery Health & Capacity", "Sănătate și capacitate"), onDismiss) {
        DetailLine(t("Estimated health", "Sănătate estimată"), "${state.estimatedHealthPercent}%")
        DetailLine(t("Estimated full capacity", "Capacitate reală estimată"), "${state.estimatedFullCapacityMah} mAh")
        DetailLine(t("Design capacity", "Capacitate proiectată"), "${state.designCapacityMah} mAh")
        DetailLine(t("Capacity loss", "Pierdere capacitate"), "-${state.capacityLossMah} mAh")
        DetailLine(t("Charge cycles", "Cicluri de încărcare"), if (state.cycleCount > 0) state.cycleCount.toString() else t("not reported", "neraportat"))
        Spacer(Modifier.height(12.dp))
        Text(t("Health over time", "Sănătatea în timp"), fontWeight = FontWeight.SemiBold, color = Vf.c.textPrimary)
        Spacer(Modifier.height(6.dp))
        Box(Modifier.clip(RoundedCornerShape(14.dp)).background(Vf.c.bgCardInner).padding(12.dp)) {
            if (history.size >= 2) {
                val df = SimpleDateFormat("dd.MM", Locale.getDefault())
                ScrubLineChart(
                    history.map { it.healthPercent.toFloat() }, Vf.c.greenBright, { "${it.roundToInt()}%" },
                    Modifier.fillMaxWidth(),
                    xLabels = df.format(Date(history.first().timestampMs)) to df.format(Date(history.last().timestampMs))
                )
            } else {
                Caption(t("One reading is saved per day. Come back in a few days.", "Se salvează o valoare pe zi. Revino peste câteva zile."))
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(t("Design capacity calibration", "Calibrare capacitate proiectată"), fontWeight = FontWeight.SemiBold, color = Vf.c.textPrimary)
        Caption(t(
            "If your phone hides its real design capacity, type it here (e.g. 5000). Leave empty for auto-detect.",
            "Dacă telefonul ascunde capacitatea reală, scrie-o aici (ex. 5000). Lasă gol pentru detectare automată."
        ))
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = capText,
            onValueChange = { v -> capText = v.filter { it.isDigit() }.take(5) },
            label = { Text("mAh") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        PillButton(t("Save capacity", "Salvează capacitatea"), Modifier.fillMaxWidth(), filled = true) {
            val v = capText.toIntOrNull() ?: 0
            if (v == 0 || v in 1000..15000) {
                vm.updateSettings { it.copy(customDesignCapacityMah = v) }
                Toast.makeText(context, if (ro) "Salvat" else "Saved", Toast.LENGTH_SHORT).show()
                onDismiss()
            } else {
                Toast.makeText(context, if (ro) "Valoare între 1000 și 15000 mAh" else "Value must be 1000–15000 mAh", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

@Composable
private fun SpeedTestSheet(vm: BatteryViewModel, onDismiss: () -> Unit) {
    val test by vm.speedTestState.collectAsState()
    val state by vm.liveState.collectAsState()
    val benchmarks by vm.chargerBenchmarks.collectAsState()
    var name by remember { mutableStateOf("") }
    VfSheet(t("Charger & Cable Speed Test", "Test încărcător și cablu"), onDismiss) {
        Caption(t(
            "Plug in the charger and cable you want to test, keep the screen on, then start. Results are more accurate below 80%.",
            "Conectează încărcătorul și cablul pe care vrei să le testezi, ține ecranul pornit și apasă Start. Rezultatele sunt mai precise sub 80%."
        ))
        Spacer(Modifier.height(10.dp))
        if (!state.isCharging) {
            Text(t("⚠ Charger not connected", "⚠ Încărcătorul nu e conectat"), color = Vf.c.coral, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
        }
        if (test.isRunning || test.samplesCount > 0) {
            LinearProgressIndicator(
                progress = { test.elapsedSeconds / test.targetSeconds.toFloat().coerceAtLeast(1f) },
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp)),
                color = Vf.c.greenBright,
                trackColor = Vf.c.bgCardInner
            )
            Spacer(Modifier.height(6.dp))
            SplitBox(
                Triple(t("Average", "Medie"), String.format(Locale.US, "%.1f W", test.averageWatts), Vf.c.greenBright),
                Triple(t("Peak", "Vârf"), String.format(Locale.US, "%.1f W", test.peakWatts), Vf.c.textPrimary),
                Triple(t("Stability", "Stabilitate"), "${test.stabilityPercent}%", Vf.c.textPrimary)
            )
            DetailLine(t("Average current", "Curent mediu"), "${test.averageMa} mA")
            DetailLine(t("Voltage drop", "Cădere tensiune"), "${test.voltageDropMv} mV")
            DetailLine(t("Detected tier", "Tip detectat"), test.detectedTier)
            DetailLine(t("Elapsed", "Timp"), "${test.elapsedSeconds} / ${test.targetSeconds} s")
        }
        Spacer(Modifier.height(10.dp))
        if (!test.isRunning && test.samplesCount > 0) {
            OutlinedTextField(
                value = name, onValueChange = { name = it.take(40) },
                label = { Text(t("Charger name (e.g. 65W + white cable)", "Nume încărcător (ex. 65W + cablu alb)")) },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(t("Save result", "Salvează"), Modifier.weight(1f), filled = true) { vm.saveSpeedTestResult(name); name = "" }
                PillButton(t("Run again", "Din nou"), Modifier.weight(1f)) { vm.startChargerSpeedTest(20) }
            }
        } else {
            PillButton(
                if (test.isRunning) t("Testing…", "Se testează…") else t("Run 20s Test", "Pornește testul de 20 s"),
                Modifier.fillMaxWidth(), enabled = !test.isRunning, filled = true
            ) { vm.startChargerSpeedTest(20) }
        }
        if (benchmarks.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(t("Saved chargers", "Încărcătoare salvate"), fontWeight = FontWeight.SemiBold, color = Vf.c.textPrimary)
            Spacer(Modifier.height(6.dp))
            val best = benchmarks.maxOf { it.averageWatts }.coerceAtLeast(0.1f)
            benchmarks.forEach { b ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(14.dp))
                        .background(Vf.c.bgCardInner).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(b.name, fontWeight = FontWeight.SemiBold, color = Vf.c.textPrimary, fontSize = 14.sp)
                        Caption(String.format(Locale.US, "%.1f W avg · %.1f W peak · %d mA · %d%%", b.averageWatts, b.peakWatts, b.averageMa, b.stabilityPercent))
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)).background(Vf.c.track)) {
                            Box(Modifier.fillMaxWidth((b.averageWatts / best).coerceIn(0f, 1f)).height(5.dp)
                                .clip(RoundedCornerShape(999.dp)).background(Vf.c.greenBright))
                        }
                    }
                    Text("✕", color = Vf.c.textMuted, modifier = Modifier.padding(start = 10.dp).clickable { vm.deleteBenchmark(b.id) })
                }
            }
        }
    }
}

@Composable
private fun CareSheet(onDismiss: () -> Unit) {
    VfSheet(t("Battery Care Guide", "Ghid de îngrijire a bateriei"), onDismiss) {
        CareTip(Vf.c.coral, t("1. Sustained heat (>38°C)", "1. Căldura prelungită (>38°C)"), t(
            "High temperature during fast charging or gaming is the #1 driver of lithium-ion capacity loss. Avoid charging under a pillow or while playing heavy games.",
            "Temperatura ridicată în timpul încărcării rapide sau al jocurilor este principala cauză a pierderii de capacitate. Evită încărcarea sub pernă sau în timp ce te joci."
        ))
        CareTip(Vf.c.green, t("2. The 20%–80% sweet spot", "2. Zona ideală 20%–80%"), t(
            "Keeping daily cycles between 20% and 80% reduces electrode stress. Use the charging limit alert in Settings.",
            "Ciclurile zilnice între 20% și 80% reduc stresul pe electrozi. Folosește alerta de limită din Setări."
        ))
        CareTip(Vf.c.textPrimary, t("3. Fast charging is fine", "3. Încărcarea rapidă e în regulă"), t(
            "Modern phones taper the current automatically above ~75%. Fast charging mostly hurts when it makes the phone hot.",
            "Telefoanele moderne reduc automat curentul peste ~75%. Încărcarea rapidă dăunează mai ales când încălzește telefonul."
        ))
        CareTip(Vf.c.amber, t("4. What does NOT matter", "4. Ce NU contează"), t(
            "Leaving it plugged in overnight with optimized charging, closing apps from recents or 'calibrating' by draining to 0% do not help — deep discharges actually hurt.",
            "Lăsat la încărcat peste noapte cu încărcare optimizată, închiderea aplicațiilor sau 'calibrarea' prin descărcare la 0% nu ajută — descărcările complete chiar dăunează."
        ))
    }
}

@Composable
private fun CareTip(color: Color, title: String, body: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(16.dp))
            .background(Vf.c.bgCardInner).padding(14.dp)
    ) {
        Text(title, color = color, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
        Spacer(Modifier.height(4.dp))
        Text(body, color = Vf.c.textSecondary, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

fun copyText(context: Context, text: String, ro: Boolean) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("VoltFlow", text))
    Toast.makeText(context, if (ro) "Link copiat" else "Link copied", Toast.LENGTH_SHORT).show()
}
