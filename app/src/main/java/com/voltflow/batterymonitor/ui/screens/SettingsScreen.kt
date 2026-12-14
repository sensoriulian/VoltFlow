package com.voltflow.batterymonitor.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voltflow.batterymonitor.ui.theme.AmoledSurface
import com.voltflow.batterymonitor.ui.theme.ElectricEmerald
import com.voltflow.batterymonitor.ui.theme.SubtleBorder
import com.voltflow.batterymonitor.ui.theme.TextPrimary
import com.voltflow.batterymonitor.ui.theme.TextSecondary
import com.voltflow.batterymonitor.ui.viewmodel.BatteryViewModel
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    viewModel: BatteryViewModel,
    modifier: Modifier = Modifier
) {
    val prefs by viewModel.alertPreferences.collectAsState()
    var designCapInput by remember(prefs.customDesignCapacityMah) {
        mutableStateOf(if (prefs.customDesignCapacityMah > 0) prefs.customDesignCapacityMah.toString() else "")
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "Alerts, AOD & Hardware Calibration",
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
        Spacer(modifier = Modifier.height(12.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = AmoledSurface),
            border = BorderStroke(1.dp, SubtleBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                SettingToggleRow(
                    title = "Target Charge Alarm (${prefs.targetChargePercent}%)",
                    subtitle = "Notify when battery reaches target percentage",
                    checked = prefs.targetChargeAlertEnabled,
                    onCheckedChange = { enabled ->
                        viewModel.updatePreferences { it.copy(targetChargeAlertEnabled = enabled) }
                    }
                )
                Slider(
                    value = prefs.targetChargePercent.toFloat(),
                    onValueChange = { value ->
                        viewModel.updatePreferences { it.copy(targetChargePercent = value.roundToInt()) }
                    },
                    valueRange = 50f..100f
                )

                Spacer(modifier = Modifier.height(8.dp))

                SettingToggleRow(
                    title = "High Temperature Warning (${prefs.highTempThresholdCelsius.roundToInt()}°C)",
                    subtitle = "Alert when battery exceeds thermal safety limit",
                    checked = prefs.highTempAlertEnabled,
                    onCheckedChange = { enabled ->
                        viewModel.updatePreferences { it.copy(highTempAlertEnabled = enabled) }
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                SettingToggleRow(
                    title = "Auto-Launch AMOLED Always-On Display",
                    subtitle = "Show pitch-black charging screen when plugged in",
                    checked = prefs.autoLaunchAodOnCharge,
                    onCheckedChange = { enabled ->
                        viewModel.updatePreferences { it.copy(autoLaunchAodOnCharge = enabled) }
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                SettingToggleRow(
                    title = "Invert Current Sign (+/-)",
                    subtitle = "Enable if your device kernel reports inverted mA polarity",
                    checked = prefs.invertCurrentSign,
                    onCheckedChange = { enabled ->
                        viewModel.updatePreferences { it.copy(invertCurrentSign = enabled) }
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Manual Design Capacity Override (mAh)",
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
                Text(
                    text = "Leave blank for automatic detection, or enter phone spec (e.g. 5000).",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                OutlinedTextField(
                    value = designCapInput,
                    onValueChange = { raw ->
                        designCapInput = raw.filter { it.isDigit() }
                        val parsed = designCapInput.toIntOrNull() ?: 0
                        viewModel.updatePreferences { it.copy(customDesignCapacityMah = parsed) }
                    },
                    placeholder = { Text("Auto-detected") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, color = TextSecondary, fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
