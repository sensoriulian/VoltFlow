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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voltflow.batterymonitor.ui.components.InteractiveLineChart
import com.voltflow.batterymonitor.ui.theme.AmoledSurface
import com.voltflow.batterymonitor.ui.theme.ElectricCyan
import com.voltflow.batterymonitor.ui.theme.ElectricEmerald
import com.voltflow.batterymonitor.ui.theme.SubtleBorder
import com.voltflow.batterymonitor.ui.theme.TextPrimary
import com.voltflow.batterymonitor.ui.theme.TextSecondary
import com.voltflow.batterymonitor.ui.theme.ThermalAmber
import com.voltflow.batterymonitor.ui.viewmodel.BatteryViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GraphsScreen(
    viewModel: BatteryViewModel,
    modifier: Modifier = Modifier
) {
    val buffer by viewModel.liveRingBuffer.collectAsState()
    val powerByLevel by viewModel.powerByLevel.collectAsState()
    var selectedMetric by rememberSaveable { mutableIntStateOf(0) }

    val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    val labels = buffer.map { timeFormat.format(Date(it.timestampMs)) }

    val (values, unit, color) = when (selectedMetric) {
        0 -> Triple(buffer.map { it.powerWatts }, "W", ElectricEmerald)
        1 -> Triple(buffer.map { it.currentMa.toFloat() }, "mA", ElectricCyan)
        2 -> Triple(buffer.map { it.voltageVolts }, "V", ElectricCyan)
        else -> Triple(buffer.map { it.temperatureCelsius }, "°C", ThermalAmber)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "Live Telemetry Curves",
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
        Text(
            text = "Drag across any chart to inspect exact point-in-time readings.",
            color = TextSecondary,
            fontSize = 12.sp,
            modifier = Modifier.padding(bottom = 10.dp)
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            listOf("Power (W)", "Current (mA)", "Voltage (V)", "Temp (°C)").forEachIndexed { idx, title ->
                FilterChip(
                    selected = selectedMetric == idx,
                    onClick = { selectedMetric = idx },
                    label = { Text(title, fontSize = 11.sp) }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = AmoledSurface),
            border = BorderStroke(1.dp, SubtleBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                InteractiveLineChart(
                    values = values,
                    labels = labels,
                    unit = unit,
                    lineColor = color
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Charging Power by Battery Level",
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
        Text(
            text = "Shows how charging wattage tapers as your battery approaches 80%–100%.",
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
                    values = powerByLevel.map { it.avgWatts },
                    labels = powerByLevel.map { "${it.batteryPercent}% level" },
                    unit = "W",
                    lineColor = ElectricEmerald
                )
            }
        }
    }
}
