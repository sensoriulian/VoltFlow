package com.voltflow.batterymonitor.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voltflow.batterymonitor.data.model.AppSettings
import com.voltflow.batterymonitor.service.BatteryMonitorService
import com.voltflow.batterymonitor.ui.components.VfCard
import com.voltflow.batterymonitor.ui.components.VfSwitch
import com.voltflow.batterymonitor.ui.theme.Vf
import com.voltflow.batterymonitor.ui.theme.t
import com.voltflow.batterymonitor.ui.viewmodel.BatteryViewModel

@Composable
fun alarmToneLabel(idx: Int): String = when (idx) {
    1 -> t("Alarm tone", "Ton de alarmă")
    2 -> t("Ringtone", "Ton de apel")
    else -> t("Notification sound", "Sunet de notificare")
}

@Composable
fun SettingsScreen(vm: BatteryViewModel) {
    val s by vm.settings.collectAsState()
    val context = LocalContext.current
    var confirmClear by remember { mutableStateOf(false) }
    fun update(f: (AppSettings) -> AppSettings) = vm.updateSettings(f)

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        GroupLabel(t("General", "General"))
        SettingItem("◐", t("Theme", "Temă"), if (s.themeIdx == 1) "AMOLED Black" else "Dark Olive") {
            update { it.copy(themeIdx = (it.themeIdx + 1) % 2) }
        }
        SettingItem(
            "🌐", t("App Language", "Limba aplicației"),
            when (s.language) { "ro" -> "Română"; "en" -> "English"; else -> t("System default", "Implicit sistem") }
        ) {
            update { it.copy(language = when (it.language) { "" -> "ro"; "ro" -> "en"; else -> "" }) }
        }

        GroupLabel(t("Units & measurement", "Unități și măsurare"))
        SettingItem("🌡", t("Temperature Unit", "Unitate temperatură"), if (s.tempFahrenheit) "Fahrenheit" else "Celsius") {
            update { it.copy(tempFahrenheit = !it.tempFahrenheit) }
        }
        SettingItem(
            "▯", t("Dual Cell Battery Mode", "Mod baterie cu două celule"),
            t(
                "Some dual-cell phones (many OnePlus, iQOO and Realme models) report half the real voltage, so charging power shows about half. Turn this on if your wattage looks like half of your charger.",
                "Unele telefoane cu două celule (multe OnePlus, iQOO, Realme) raportează jumătate din tensiunea reală, deci puterea apare la jumătate. Activează dacă puterea pare jumătate din cea a încărcătorului."
            ),
            checked = s.dualCellMode
        ) { update { it.copy(dualCellMode = !it.dualCellMode) } }
        SettingItem(
            "±", t("Invert current sign", "Inversează semnul curentului"),
            t(
                "Turn on if the current shows negative while charging (some phones report the sign reversed).",
                "Activează dacă la încărcare curentul apare negativ (unele telefoane raportează semnul invers)."
            ),
            checked = s.invertCurrentSign
        ) { update { it.copy(invertCurrentSign = !it.invertCurrentSign) } }

        GroupLabel(t("Alerts", "Alerte"))
        VfCard(radius = 20.dp) {
            AlertRow(
                t("Charging Limit Alert", "Alertă limită încărcare"),
                if (s.chargeLimitAlertEnabled) t("Notify when battery reaches ${s.chargeLimitPercent}%", "Anunță când bateria ajunge la ${s.chargeLimitPercent}%")
                else t("No alert set.", "Nicio alertă setată."),
                s.chargeLimitAlertEnabled, s.chargeLimitPercent, 50f..100f,
                onToggle = { on -> update { it.copy(chargeLimitAlertEnabled = on) } },
                onValue = { v -> update { it.copy(chargeLimitPercent = v, chargeLimitAlertEnabled = true) } }
            )
            AlertRow(
                t("Low Battery Alert", "Alertă baterie descărcată"),
                if (s.lowBatteryAlertEnabled) t("Notify when battery drops below ${s.lowBatteryPercent}%", "Anunță când bateria scade sub ${s.lowBatteryPercent}%")
                else t("No alert set.", "Nicio alertă setată."),
                s.lowBatteryAlertEnabled, s.lowBatteryPercent, 5f..40f,
                onToggle = { on -> update { it.copy(lowBatteryAlertEnabled = on) } },
                onValue = { v -> update { it.copy(lowBatteryPercent = v, lowBatteryAlertEnabled = true) } }
            )
            AlertRow(
                t("Battery Temperature Limit", "Limită temperatură baterie"),
                if (s.highTempAlertEnabled) t("Notify above ${s.highTempThresholdCelsius}°C", "Anunță peste ${s.highTempThresholdCelsius}°C")
                else t("No alert set.", "Nicio alertă setată."),
                s.highTempAlertEnabled, s.highTempThresholdCelsius, 35f..50f,
                onToggle = { on -> update { it.copy(highTempAlertEnabled = on) } },
                onValue = { v -> update { it.copy(highTempThresholdCelsius = v, highTempAlertEnabled = true) } }
            )
        }
        Spacer(Modifier.padding(top = 4.dp))
        SettingItem(
            "⏰", t("Alarm Sound", "Sunet de alarmă"),
            if (s.alarmSound) t("On. Plays a sound when a battery limit is reached.", "Pornit. Redă un sunet când se atinge o limită.")
            else t("Off. Battery limits still show a notification.", "Oprit. Limitele afișează totuși o notificare."),
            switch = s.alarmSound
        ) { update { it.copy(alarmSound = !it.alarmSound) } }
        SettingItem("🔔", t("Alarm Tone", "Ton alarmă"), alarmToneLabel(s.alarmToneIdx)) {
            update { it.copy(alarmToneIdx = (it.alarmToneIdx + 1) % 3) }
        }
        SettingItem("▶", t("Preview Alarm", "Testează alarma"), t("Test the alert notification and sound", "Testează notificarea și sunetul de alertă")) {
            BatteryMonitorService.previewAlarm(context, s)
        }
        SettingItem(
            "🔒", t("Show on Lock Screen", "Afișează pe ecranul de blocare"),
            t(
                "Battery notification is shown on the lock screen. Android must also allow silent notifications there.",
                "Notificarea bateriei apare pe ecranul de blocare. Android trebuie să permită și notificările silențioase acolo."
            ),
            checked = s.lockScreenNotification
        ) { update { it.copy(lockScreenNotification = !it.lockScreenNotification) } }

        GroupLabel(t("System & permissions", "Sistem și permisiuni"))
        SettingItem("🔔", t("Notification settings", "Setări notificări"), t("Channels, sounds and permission for VoltFlow", "Canale, sunete și permisiune pentru VoltFlow")) {
            val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            safeStart(context, i)
        }
        SettingItem("ⓘ", t("Usage access", "Acces la utilizare"), t("Needed for the Usage tab (screen time per app)", "Necesar pentru tab-ul Utilizare (timp pe aplicație)")) {
            safeStart(context, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
        if (Build.VERSION.SDK_INT >= 34) {
            SettingItem("▯", t("Full-screen notifications", "Notificări pe tot ecranul"), t("Lets the Always-On Display open over the lock screen", "Permite AOD să se deschidă peste ecranul de blocare")) {
                safeStart(
                    context,
                    Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}"))
                )
            }
        }
        SettingItem(
            "🔋", t("Disable Battery Optimization", "Dezactivează optimizarea bateriei"),
            if (isIgnoringOptimizations(context)) t("Already disabled — VoltFlow won't be killed by the system", "Deja dezactivată — sistemul nu va opri VoltFlow")
            else t("Prevents the system from stopping VoltFlow in the background", "Împiedică sistemul să oprească VoltFlow în fundal")
        ) { requestIgnoreOptimizations(context) }
        SettingItem("🗑", t("Clear Charge History", "Șterge istoricul"), t("Permanently delete all recorded charging sessions", "Șterge definitiv toate sesiunile de încărcare înregistrate")) {
            confirmClear = true
        }

        GroupLabel(t("About", "Despre"))
        SettingItem("ⓥ", "VoltFlow ${appVersion(context)}", t("Open-source · no ads · no tracking", "Open-source · fără reclame · fără urmărire")) {
            safeStart(context, Intent(Intent.ACTION_VIEW, Uri.parse(PROJECT_URL)))
        }
        Spacer(Modifier.padding(bottom = 8.dp))
    }

    if (confirmClear) {
        val ro = s.isRomanian
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = Vf.c.bgCard,
            title = { Text(t("Clear charge history?", "Ștergi istoricul?")) },
            text = { Text(t("All sessions, replays and level statistics will be deleted.", "Se vor șterge toate sesiunile, reluările și statisticile pe nivel.")) },
            confirmButton = {
                TextButton(onClick = {
                    vm.clearChargeHistory()
                    confirmClear = false
                    Toast.makeText(context, if (ro) "Istoric șters" else "History cleared", Toast.LENGTH_SHORT).show()
                }) { Text(t("Delete", "Șterge"), color = Vf.c.coral) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(t("Cancel", "Anulează")) }
            }
        )
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Vf.c.green,
        modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 2.dp))
}

@Composable
private fun SettingItem(
    icon: String,
    title: String,
    desc: String,
    checked: Boolean? = null,
    switch: Boolean? = null,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(icon, color = Vf.c.textSecondary, fontSize = 15.sp, modifier = Modifier.width(30.dp).padding(top = 1.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Vf.c.textPrimary)
            Spacer(Modifier.padding(top = 3.dp))
            Text(desc, fontSize = 12.5.sp, lineHeight = 17.sp, color = Vf.c.textSecondary)
        }
        if (checked != null) {
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier
                    .padding(top = 3.dp)
                    .size(20.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (checked) Vf.c.greenBright else Color.Transparent)
                    .border(2.dp, if (checked) Vf.c.greenBright else Color(0xFF8E968E), RoundedCornerShape(4.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (checked) Text("✓", color = Color(0xFF111411), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (switch != null) {
            Spacer(Modifier.width(8.dp))
            VfSwitch(switch) { onClick() }
        }
    }
}

@Composable
private fun AlertRow(
    title: String,
    desc: String,
    enabled: Boolean,
    value: Int,
    range: ClosedFloatingPointRange<Float>,
    onToggle: (Boolean) -> Unit,
    onValue: (Int) -> Unit
) {
    var local by remember(value) { mutableStateOf(value.toFloat()) }
    Column(Modifier.padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Vf.c.textPrimary)
                Text(desc, fontSize = 12.5.sp, color = Vf.c.textSecondary)
            }
            VfSwitch(enabled, onToggle)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Slider(
                value = local,
                onValueChange = { local = it },
                onValueChangeFinished = { onValue(local.toInt()) },
                valueRange = range,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = Vf.c.greenBright, activeTrackColor = Vf.c.greenBright,
                    inactiveTrackColor = Color(0xFF2C332C)
                )
            )
            Text(local.toInt().toString(), color = Vf.c.textSecondary, fontSize = 12.sp,
                modifier = Modifier.width(32.dp).padding(start = 8.dp))
        }
    }
}

private fun safeStart(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        try {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
            )
        } catch (_: Exception) {
        }
    }
}

private fun isIgnoringOptimizations(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}

@SuppressLint("BatteryLife")
private fun requestIgnoreOptimizations(context: Context) {
    val intent = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Uri.parse("package:${context.packageName}")
    )
    safeStart(context, intent)
}

private fun appVersion(context: Context): String = try {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
} catch (_: Exception) {
    ""
}
