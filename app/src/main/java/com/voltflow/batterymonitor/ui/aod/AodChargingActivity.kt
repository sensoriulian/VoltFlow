package com.voltflow.batterymonitor.ui.aod

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voltflow.batterymonitor.VoltFlowApp
import com.voltflow.batterymonitor.ui.components.LivePowerArcGauge
import com.voltflow.batterymonitor.ui.theme.ElectricCyan
import com.voltflow.batterymonitor.ui.theme.ElectricEmerald
import com.voltflow.batterymonitor.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import com.voltflow.batterymonitor.data.model.AlertPreferences
import java.util.Locale
import kotlin.random.Random

class AodChargingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val app = application as VoltFlowApp
        setContent {
            val state by app.repository.liveState.collectAsState()
            val prefs by app.repository.alertPreferences.collectAsState(initial = AlertPreferences())

            AodScreenContent(
                watts = state.powerWatts,
                currentMa = state.currentMa,
                percentage = state.percentage,
                isCharging = state.isCharging,
                tempCelsius = state.temperatureCelsius,
                speedLabel = state.speedTier.label,
                eta80 = state.etaTo80Minutes,
                eta100 = state.etaTo100Minutes,
                targetAlertPercent = if (prefs.targetChargeAlertEnabled) prefs.targetChargePercent else null,
                onDoubleTapExit = { finish() }
            )
        }
    }
}

@Composable
private fun AodScreenContent(
    watts: Float,
    currentMa: Int,
    percentage: Int,
    isCharging: Boolean,
    tempCelsius: Float,
    speedLabel: String,
    eta80: Int?,
    eta100: Int?,
    targetAlertPercent: Int?,
    onDoubleTapExit: () -> Unit
) {
    // Anti-burn-in pixel shift every 45 seconds
    var shiftX by remember { mutableIntStateOf(0) }
    var shiftY by remember { mutableIntStateOf(0) }
    var timeString by remember {
        mutableIntStateOf(0)
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(45_000L)
            shiftX = Random.nextInt(-14, 15)
            shiftY = Random.nextInt(-22, 23)
            timeString++
        }
    }

    val clockText = remember(timeString) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black) // True #000000 AMOLED pixel-off black
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { onDoubleTapExit() })
            }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .offset(x = shiftX.dp, y = shiftY.dp)
                .padding(24.dp)
        ) {
            Text(
                text = clockText,
                color = Color(0xFFE0E6ED),
                fontSize = 54.sp,
                fontWeight = FontWeight.Light
            )

            Text(
                text = speedLabel,
                color = ElectricEmerald,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(24.dp))

            LivePowerArcGauge(
                watts = watts,
                currentMa = currentMa,
                percentage = percentage,
                isCharging = isCharging
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = String.format(Locale.US, "Battery Temp: %.1f °C", tempCelsius),
                color = ElectricCyan,
                fontSize = 14.sp
            )

            val etaDisplay = when {
                eta80 != null -> "$eta80 min to 80%  •  ${eta100 ?: "--"} min to 100%"
                eta100 != null -> "$eta100 min to 100%"
                else -> "Fully Charged"
            }
            Text(
                text = etaDisplay,
                color = TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 6.dp)
            )

            if (targetAlertPercent != null) {
                Text(
                    text = "Charge Alarm Active at $targetAlertPercent%",
                    color = ElectricEmerald.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }

            Spacer(modifier = Modifier.height(36.dp))

            Text(
                text = "Double-tap anywhere to exit AOD",
                color = Color(0xFF4A5568),
                fontSize = 11.sp
            )
        }
    }
}
