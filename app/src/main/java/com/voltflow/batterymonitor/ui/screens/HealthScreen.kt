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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voltflow.batterymonitor.ui.components.InteractiveLineChart
import com.voltflow.batterymonitor.ui.theme.AmoledSurface
import com.voltflow.batterymonitor.ui.theme.DischargeCoral
import com.voltflow.batterymonitor.ui.theme.ElectricCyan
import com.voltflow.batterymonitor.ui.theme.ElectricEmerald
import com.voltflow.batterymonitor.ui.theme.SubtleBorder
import com.voltflow.batterymonitor.ui.theme.TextPrimary
import com.voltflow.batterymonitor.ui.theme.TextSecondary
import com.voltflow.batterymonitor.ui.viewmodel.BatteryViewModel
import java.time.LocalDate

@Composable
fun HealthScreen(
    viewModel: BatteryViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.liveState.collectAsState()
    val healthHistory by viewModel.healthHistory.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "Battery Health & Capacity",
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
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Estimated Battery Health", color = TextSecondary, fontSize = 13.sp)
                    Text(
                        text = "${state.estimatedHealthPercent}%",
                        color = ElectricEmerald,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 24.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { state.estimatedHealthPercent / 100f },
                    color = ElectricEmerald,
                    trackColor = SubtleBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                HealthStatRow("Estimated Full Capacity", "${state.estimatedFullCapacityMah} mAh", ElectricCyan)
                HealthStatRow("Factory Design Capacity", "${state.designCapacityMah} mAh", TextPrimary)
                HealthStatRow("Estimated Capacity Loss", "-${state.capacityLossMah} mAh", DischargeCoral)
                HealthStatRow("Chemistry / System Status", "${state.technology} • ${state.systemHealthLabel}", TextPrimary)
                if (state.cycleCount > 0) {
                    HealthStatRow("Charge Cycles", "${state.cycleCount} cycles", ElectricCyan)
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Battery Health Over Time",
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
        Text(
            text = "Tracks estimated capacity retention across days and charging cycles.",
            color = TextSecondary,
            fontSize = 12.sp,
            modifier = Modifier.padding(bottom = 10.dp)
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = AmoledSurface),
            border = BorderStroke(1.dp, SubtleBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                InteractiveLineChart(
                    values = healthHistory.map { it.healthPercent.toFloat() },
                    labels = healthHistory.map { LocalDate.ofEpochDay(it.dateEpochDay).toString() },
                    unit = "%",
                    lineColor = ElectricEmerald
                )
            }
        }
    }
}

@Composable
private fun HealthStatRow(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Text(label, color = TextSecondary, fontSize = 13.sp)
        Text(value, color = valueColor, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}
