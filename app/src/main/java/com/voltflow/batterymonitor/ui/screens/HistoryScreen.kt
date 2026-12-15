package com.voltflow.batterymonitor.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voltflow.batterymonitor.data.local.ChargingSessionEntity
import com.voltflow.batterymonitor.ui.components.Caption
import com.voltflow.batterymonitor.ui.components.PillBarChart
import com.voltflow.batterymonitor.ui.components.ScrubLineChart
import com.voltflow.batterymonitor.ui.components.SmallLabel
import com.voltflow.batterymonitor.ui.components.VfCard
import com.voltflow.batterymonitor.ui.components.VfSheet
import com.voltflow.batterymonitor.ui.theme.Vf
import com.voltflow.batterymonitor.ui.theme.formatMs
import com.voltflow.batterymonitor.ui.theme.formatTemp
import com.voltflow.batterymonitor.ui.theme.t
import com.voltflow.batterymonitor.ui.viewmodel.BatteryViewModel
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Date
import java.util.Locale
import kotlin.math.max

private fun ChargingSessionEntity.day(): LocalDate =
    Instant.ofEpochMilli(startTimeMs).atZone(ZoneId.systemDefault()).toLocalDate()

private val ChargingSessionEntity.gained: Int get() = max(0, endPercent - startPercent)

@Composable
fun HistoryScreen(vm: BatteryViewModel) {
    val sessions by vm.recentSessions.collectAsState()
    val period by vm.activePeriod.collectAsState()
    val state by vm.liveState.collectAsState()
    val settings by vm.settings.collectAsState()
    val replay by vm.replaySession.collectAsState()
    val ro = settings.isRomanian
    val locale = if (ro) Locale("ro") else Locale.US
    var range by remember { mutableStateOf(7) }

    val meaningful = sessions.filter { it.gained >= 1 || it.endTimeMs - it.startTimeMs >= 120_000L }
    val today = LocalDate.now()
    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val thisWeek = meaningful.filter { !it.day().isBefore(weekStart) }
    val weekGained = thisWeek.sumOf { it.gained }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        VfCard {
            Row {
                SmallLabel(t("This week", "Săptămâna aceasta"), modifier = Modifier.weight(1f))
                SmallLabel(
                    if (ro) "${thisWeek.size} " + (if (thisWeek.size == 1) "sesiune" else "sesiuni")
                    else "${thisWeek.size} " + (if (thisWeek.size == 1) "session" else "sessions")
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (thisWeek.isEmpty()) t("No charging recorded this week", "Nicio încărcare săptămâna aceasta")
                else t("+$weekGained% charged this week", "+$weekGained% încărcat săptămâna aceasta"),
                fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Vf.c.textPrimary
            )
            Spacer(Modifier.height(4.dp))
            Caption(t(
                "Plug in to start tracking. Your past sessions are listed below.",
                "Conectează încărcătorul pentru înregistrare. Sesiunile anterioare sunt mai jos."
            ))
        }

        VfCard {
            Row {
                Column(Modifier.weight(1f)) {
                    Text(t("Daily Charging", "Încărcare zilnică"), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Vf.c.textPrimary)
                    Caption(t("Battery percent charged per day", "Procent încărcat pe zi"))
                }
                Row(Modifier.clip(RoundedCornerShape(999.dp)).background(Vf.c.bgCardInner).padding(3.dp)) {
                    SegButton("7D", range == 7) { range = 7 }
                    SegButton(t("1M", "1L"), range == 30) { range = 30 }
                }
            }
            val days = (range - 1 downTo 0).map { today.minusDays(it.toLong()) }
            val byDay = meaningful.groupBy { it.day() }
            val values = days.map { d -> (byDay[d]?.sumOf { it.gained } ?: 0).toFloat() }
            val labels = days.mapIndexed { i, d ->
                if (range == 7) d.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).take(3)
                else if (i % 5 == 0 || i == days.lastIndex) d.dayOfMonth.toString() else ""
            }
            PillBarChart(
                values, labels,
                valueLabels = if (range == 7) values.map { "${it.toInt()}%" } else null
            )
        }

        Text(t("Sessions", "Sesiuni"), fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
            color = Vf.c.textPrimary, modifier = Modifier.padding(start = 2.dp, top = 4.dp))

        period?.let { p ->
            val col = if (p.charging) Vf.c.greenBright else Vf.c.coral
            val delta = state.percentage - p.startPercent
            VfCard {
                Row {
                    SmallLabel(if (p.charging) t("Charging now", "Se încarcă acum") else t("Discharging now", "Se descarcă acum"),
                        modifier = Modifier.weight(1f))
                    SmallLabel(t("Since ", "Din ") + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(p.startMs)))
                }
                Spacer(Modifier.height(6.dp))
                Text("~" + formatMs(System.currentTimeMillis() - p.startMs, ro), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = col)
                Caption(t("Measured since the app started, not since unplug", "Măsurat de la pornirea aplicației, nu de la deconectare"))
                Spacer(Modifier.height(14.dp))
                Row {
                    StatCell(
                        (if (delta > 0) "+" else "") + "$delta%",
                        if (p.charging) t("Gained", "Câștigat") else t("Lost", "Pierdut"),
                        col, Modifier.weight(1f)
                    )
                    StatCell("${p.startPercent}% → ${state.percentage}%", t("Battery level", "Nivel baterie"), Vf.c.textPrimary, Modifier.weight(1f))
                    StatCell(String.format(Locale.US, "%.1f W", p.avgWatts), t("Avg wattage", "Putere medie"), Vf.c.textPrimary, Modifier.weight(1f))
                }
            }
        }

        if (meaningful.isEmpty()) {
            Caption(t("No completed charging sessions yet.", "Încă nu există sesiuni de încărcare."), Modifier.padding(start = 4.dp))
        }

        val df = SimpleDateFormat("EEE d MMM · HH:mm", locale)
        val hf = SimpleDateFormat("HH:mm", locale)
        meaningful.take(60).forEach { s ->
            val durMs = s.endTimeMs - s.startTimeMs
            VfCard(onClick = { vm.openSessionReplay(s) }) {
                Row {
                    SmallLabel(
                        if (state.isCharging && s == sessions.firstOrNull()) t("In progress", "În desfășurare")
                        else t("Completed charge", "Încărcare finalizată"),
                        Vf.c.green, Modifier.weight(1f)
                    )
                    SmallLabel(df.format(Date(s.startTimeMs)) + "–" + hf.format(Date(s.endTimeMs)))
                }
                Spacer(Modifier.height(10.dp))
                Row {
                    StatCell("+${s.gained}%", t("Gained", "Câștigat"), Vf.c.greenBright, Modifier.weight(1f))
                    StatCell("${s.startPercent}% → ${s.endPercent}%", t("Level", "Nivel"), Vf.c.textPrimary, Modifier.weight(1f))
                    StatCell(String.format(Locale.US, "%.1f W", s.peakWatts), t("Peak", "Vârf"), Vf.c.textPrimary, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Caption(
                    formatMs(durMs, ro) + " · ${s.avgCurrentMa} mA " + t("avg", "medie") + " · " +
                        t("max ", "max. ") + formatTemp(s.maxTempCelsius, settings.tempFahrenheit) + " · " + s.powerSource
                )
            }
        }
        Spacer(Modifier.height(4.dp))
    }

    replay?.let { (session, points) ->
        VfSheet(t("Session Replay", "Reluare sesiune"), { vm.closeSessionReplay() }) {
            Caption(
                SimpleDateFormat("EEE d MMM yyyy, HH:mm", locale).format(Date(session.startTimeMs)) +
                    " · ${session.startPercent}% → ${session.endPercent}%"
            )
            Spacer(Modifier.height(12.dp))
            if (points.size < 2) {
                Caption(t("Too few points recorded for this session.", "Prea puține puncte înregistrate pentru această sesiune."))
            } else {
                val tf = SimpleDateFormat("HH:mm", Locale.getDefault())
                val xl = tf.format(Date(points.first().timestampMs)) to tf.format(Date(points.last().timestampMs))
                ReplayBlock(t("Power", "Putere")) {
                    ScrubLineChart(points.map { it.powerWatts }, Vf.c.greenBright, { String.format(Locale.US, "%.1f W", it) }, Modifier.fillMaxWidth(), xl)
                }
                ReplayBlock(t("Battery level", "Nivel baterie")) {
                    ScrubLineChart(points.map { it.batteryPercent.toFloat() }, Vf.c.green, { "${it.toInt()}%" }, Modifier.fillMaxWidth(), xl)
                }
                ReplayBlock(t("Temperature", "Temperatură")) {
                    ScrubLineChart(points.map { it.temperatureCelsius }, Vf.c.amber, { formatTemp(it, settings.tempFahrenheit) }, Modifier.fillMaxWidth(), xl)
                }
                ReplayBlock(t("Current", "Curent")) {
                    ScrubLineChart(points.map { it.currentMa.toFloat() }, Vf.c.coral, { "${it.toInt()} mA" }, Modifier.fillMaxWidth(), xl)
                }
            }
        }
    }
}

@Composable
private fun ReplayBlock(title: String, content: @Composable () -> Unit) {
    Text(title, fontWeight = FontWeight.SemiBold, color = Vf.c.textPrimary, fontSize = 14.sp)
    Spacer(Modifier.height(6.dp))
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Vf.c.bgCardInner).padding(12.dp)) { content() }
    Spacer(Modifier.height(12.dp))
}

@Composable
fun SegButton(text: String, active: Boolean, onClick: () -> Unit) {
    Text(
        text,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (active) Color(0xFF111411) else Vf.c.textSecondary,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (active) Color(0xFFECEFEC) else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 6.dp)
    )
}

@Composable
fun StatCell(value: String, label: String, color: Color, modifier: Modifier) {
    Column(modifier) {
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        SmallLabel(label)
    }
}
