package com.voltflow.batterymonitor.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.voltflow.batterymonitor.ui.components.Caption
import com.voltflow.batterymonitor.ui.components.PillBarChart
import com.voltflow.batterymonitor.ui.components.PillButton
import com.voltflow.batterymonitor.ui.components.SmallLabel
import com.voltflow.batterymonitor.ui.components.VfCard
import com.voltflow.batterymonitor.ui.theme.Vf
import com.voltflow.batterymonitor.ui.theme.formatMs
import com.voltflow.batterymonitor.ui.theme.t
import com.voltflow.batterymonitor.ui.viewmodel.BatteryViewModel
import java.time.format.TextStyle
import java.util.Locale

private val APP_COLORS = listOf(
    Color(0xFFE1306C), Color(0xFF4ADE80), Color(0xFF94A3B8), Color(0xFF38BDF8),
    Color(0xFFFACC15), Color(0xFF60A5FA), Color(0xFF818CF8), Color(0xFFF97316),
    Color(0xFF2DD4BF), Color(0xFFF472B6), Color(0xFFA3E635), Color(0xFFC084FC)
)

@Composable
fun UsageScreen(vm: BatteryViewModel) {
    val usage by vm.usage.collectAsState()
    val granted by vm.usagePermission.collectAsState()
    val loading by vm.usageLoading.collectAsState()
    val settings by vm.settings.collectAsState()
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val ro = settings.isRomanian
    val locale = if (ro) Locale("ro") else Locale.US

    // Refresh when the tab opens and when the user returns from the permission screen
    LaunchedEffect(Unit) { vm.refreshUsage() }
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) vm.refreshUsage() }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (!granted) {
            VfCard {
                Text(t("Usage access needed", "Este necesar accesul la utilizare"), fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold, color = Vf.c.textPrimary)
                Spacer(Modifier.height(6.dp))
                Caption(t(
                    "To show screen time and which apps you use most, allow VoltFlow in \"Usage access\". The data stays on your phone.",
                    "Pentru timpul petrecut pe ecran și aplicațiile folosite, permite VoltFlow în „Acces la utilizare”. Datele rămân pe telefon."
                ))
                Spacer(Modifier.height(12.dp))
                PillButton(t("Open settings", "Deschide setările"), filled = true) {
                    val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    try {
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    }
                }
            }
            return@Column
        }

        val u = usage
        if (u == null) {
            Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                if (loading) CircularProgressIndicator(color = Vf.c.green) else Caption(t("No data", "Fără date"))
            }
            return@Column
        }

        VfCard {
            Row {
                SmallLabel(t("Today", "Azi"), modifier = Modifier.weight(1f))
                SmallLabel(if (ro) "${u.appsToday} aplicații" else "${u.appsToday} apps")
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(formatMs(u.todayMs, ro), fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Vf.c.greenBright)
                Spacer(Modifier.width(10.dp))
                SmallLabel(t("Total screen time", "Timp total pe ecran"), modifier = Modifier.padding(bottom = 7.dp))
            }
            Spacer(Modifier.height(16.dp))
            Row {
                UsageStat(t("Most used", "Cea mai folosită"), u.topApps.firstOrNull()?.label ?: "—", Modifier.weight(1f))
                UsageStat(t("Yesterday", "Ieri"), formatMs(u.yesterdayMs, ro), Modifier.weight(1f))
                UsageStat(t("Daily avg", "Medie zilnică"), formatMs(u.dailyAvgMs, ro), Modifier.weight(1f))
            }
        }

        VfCard {
            Text(t("Screen Time", "Timp pe ecran"), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Vf.c.textPrimary)
            Caption(t("Time on screen per day, last 7 days", "Timp pe ecran pe zi, ultimele 7 zile"))
            PillBarChart(
                values = u.last7Days.map { it.totalMs / 60_000f },
                labels = u.last7Days.map { it.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).take(3) },
                barColor = Color(0xFF68A86E),
                valueLabels = u.last7Days.map { formatMs(it.totalMs, ro) },
                height = 150.dp
            )
        }

        Text(t("App Breakdown", "Detalii pe aplicații"), fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
            color = Vf.c.textPrimary, modifier = Modifier.padding(start = 2.dp, top = 4.dp))

        val total = u.todayMs.coerceAtLeast(1L)
        val top = u.topApps.firstOrNull()?.foregroundMs?.coerceAtLeast(1L) ?: 1L
        u.topApps.forEachIndexed { i, app ->
            val color = APP_COLORS[i % APP_COLORS.size]
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Vf.c.bgCard)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center) {
                    val bmp = app.icon
                    if (bmp != null) {
                        Image(bmp.asImageBitmap(), contentDescription = null, modifier = Modifier.size(42.dp))
                    } else {
                        Text(app.label.take(2), color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(app.label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Vf.c.textPrimary, maxLines = 1)
                    Caption(t("Active for ", "Activă ") + formatMs(app.foregroundMs, ro))
                }
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.width(66.dp)) {
                    Text(
                        String.format(Locale.US, "%.1f%%", app.foregroundMs * 100f / total),
                        fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = color
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.width(64.dp).height(4.dp).clip(RoundedCornerShape(999.dp)).background(Color(0xFF2A302A))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth((app.foregroundMs.toFloat() / top).coerceIn(0f, 1f))
                            .clip(RoundedCornerShape(999.dp)).background(color))
                    }
                }
            }
        }
        Caption(t(
            "Percentages are each app's share of today's screen time.",
            "Procentele reprezintă partea fiecărei aplicații din timpul de azi pe ecran."
        ), Modifier.padding(start = 4.dp))
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun UsageStat(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        SmallLabel(label)
        Spacer(Modifier.height(4.dp))
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Vf.c.textPrimary, maxLines = 1)
    }
}
