package com.voltflow.batterymonitor.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voltflow.batterymonitor.ui.components.LivePowerArcGauge
import com.voltflow.batterymonitor.ui.theme.AmoledSurface
import com.voltflow.batterymonitor.ui.theme.DischargeCoral
import com.voltflow.batterymonitor.ui.theme.ElectricCyan
import com.voltflow.batterymonitor.ui.theme.ElectricEmerald
import com.voltflow.batterymonitor.ui.theme.SubtleBorder
import com.voltflow.batterymonitor.ui.theme.TextPrimary
import com.voltflow.batterymonitor.ui.theme.TextSecondary
import com.voltflow.batterymonitor.ui.theme.ThermalAmber
import com.voltflow.batterymonitor.ui.viewmodel.BatteryViewModel
import java.util.Locale

@Composable
fun LiveDashboardScreen(
    viewModel: BatteryViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.liveState.collectAsState()
    val testState by viewModel.speedTestState.collectAsState()
    val benchmarks by viewModel.chargerBenchmarks.collectAsState()
    var chargerLabel by remember { mutableStateOf("") }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // Fast Charging Status Pill
        val badgeColor = if (state.isCharging) ElectricEmerald else DischargeCoral
        Surface(
            shape = RoundedCornerShape(50),
            color = badgeColor.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f))
        ) {
            Text(
                text = "${state.speedTier.label}  •  ${state.powerSource.label}",
                color = badgeColor,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Main Live Watt & Milliamp Arc Gauge
        LivePowerArcGauge(
            watts = state.powerWatts,
            currentMa = state.currentMa,
            percentage = state.percentage,
            isCharging = state.isCharging
        )

        // Time to 80% and 100% ETA Row
        if (state.isCharging && !state.isFull) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                EtaPillCard(
                    title = "Time to 80%",
                    value = state.etaTo80Minutes?.let { formatMinutes(it) } ?: "Reached",
                    accent = ElectricCyan,
                    modifier = Modifier.weight(1f)
                )
                EtaPillCard(
                    title = "Time to 100%",
                    value = state.etaTo100Minutes?.let { formatMinutes(it) } ?: "--",
                    accent = ElectricEmerald,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 2x2 Telemetry Grid
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            MetricTile(
                label = "Voltage",
                value = String.format(Locale.US, "%.2f V", state.voltageVolts),
                sub = "${state.voltageMv} mV",
                accent = ElectricCyan,
                modifier = Modifier.weight(1f)
            )
            val tempColor = if (state.temperatureCelsius >= 40f) ThermalAmber else ElectricEmerald
            MetricTile(
                label = "Temperature",
                value = String.format(Locale.US, "%.1f °C", state.temperatureCelsius),
                sub = if (state.temperatureCelsius >= 40f) "Warm" else "Optimal",
                accent = tempColor,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            MetricTile(
                label = "Remaining / Full",
                value = "${state.chargeCounterMah} mAh",
                sub = "Est. ${state.estimatedFullCapacityMah} mAh",
                accent = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "Min / Max Current",
                value = "${state.maxCurrentMa} mA",
                sub = String.format(Locale.US, "Peak %.1f W", state.peakPowerWatts),
                accent = ElectricEmerald,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Charger & Cable Speed Test Card
        Card(
            colors = CardDefaults.cardColors(containerColor = AmoledSurface),
            border = BorderStroke(1.dp, SubtleBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = ElectricCyan
                        )
                        Text(
                            text = "  Charging Speed Test",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                    Button(
                        onClick = { viewModel.startChargerSpeedTest(20) },
                        enabled = !testState.isRunning,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald)
                    ) {
                        Text(
                            text = if (testState.isRunning) "${testState.elapsedSeconds}s / ${testState.targetSeconds}s" else "Run 20s Test",
                            color = Color.Black,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text(
                    text = "Compare chargers, cables, and power banks using real wattage & stability.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
                )

                if (testState.isRunning) {
                    LinearProgressIndicator(
                        progress = { testState.elapsedSeconds / testState.targetSeconds.toFloat() },
                        color = ElectricEmerald,
                        trackColor = SubtleBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (testState.samplesCount > 0) {
                    Text(
                        text = String.format(
                            Locale.US,
                            "Peak: %.1f W  •  Avg: %.1f W (%d mA)  •  Stability: %d%%",
                            testState.peakWatts,
                            testState.averageWatts,
                            testState.averageMa,
                            testState.stabilityPercent
                        ),
                        color = ElectricCyan,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )

                    if (!testState.isRunning) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                        ) {
                            OutlinedTextField(
                                value = chargerLabel,
                                onValueChange = { chargerLabel = it },
                                placeholder = { Text("e.g. Anker 45W + USB-C", fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    viewModel.saveSpeedTestResult(chargerLabel)
                                    chargerLabel = ""
                                }
                            ) {
                                Text("Save")
                            }
                        }
                    }
                }

                if (benchmarks.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Saved Charger Comparisons",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    benchmarks.forEach { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .background(SubtleBorder.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "Peak %.1f W  •  Avg %d mA  •  Stability %d%%",
                                        item.peakWatts,
                                        item.averageMa,
                                        item.stabilityPercent
                                    ),
                                    color = ElectricEmerald,
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(onClick = { viewModel.deleteBenchmark(item.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EtaPillCard(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = AmoledSurface),
        border = BorderStroke(1.dp, SubtleBorder),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = title, color = TextSecondary, fontSize = 11.sp)
            Text(text = value, color = accent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = AmoledSurface),
        border = BorderStroke(1.dp, SubtleBorder),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(text = label, color = TextSecondary, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = value, color = accent, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            Text(text = sub, color = TextSecondary, fontSize = 11.sp)
        }
    }
}

private fun formatMinutes(minutes: Int): String {
    val hrs = minutes / 60
    val mins = minutes % 60
    return if (hrs > 0) "${hrs}h ${mins}m" else "${mins} min"
}
