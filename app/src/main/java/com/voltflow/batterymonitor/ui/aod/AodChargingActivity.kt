package com.voltflow.batterymonitor.ui.aod

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.voltflow.batterymonitor.VoltFlowApp
import com.voltflow.batterymonitor.ui.theme.tr
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import kotlin.random.Random

class AodChargingActivity : ComponentActivity() {

    companion object {
        const val EXTRA_PREVIEW = "preview"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        val isPreview = intent.getBooleanExtra(EXTRA_PREVIEW, false)
        val app = application as VoltFlowApp

        setContent {
            val state by app.repository.liveState.collectAsState()
            val settings by app.repository.settings.collectAsState()
            var shiftX by remember { mutableIntStateOf(0) }
            var shiftY by remember { mutableIntStateOf(0) }
            var now by remember { mutableStateOf(LocalDateTime.now()) }
            var wasCharging by remember { mutableStateOf(state.isCharging) }

            LaunchedEffect(Unit) {
                var tick = 0
                while (true) {
                    delay(1000L)
                    now = LocalDateTime.now()
                    tick++
                    if (tick % 45 == 0) { // anti burn-in pixel shift
                        shiftX = Random.nextInt(-14, 15)
                        shiftY = Random.nextInt(-22, 23)
                    }
                }
            }

            // Close automatically when the charger is unplugged (not in preview mode)
            LaunchedEffect(state.isCharging) {
                if (!isPreview && wasCharging && !state.isCharging) finish()
                wasCharging = state.isCharging
            }

            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = { finish() },
                            onTap = { if (isPreview) finish() }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                AodFace(
                    state = state,
                    settings = settings,
                    now = now,
                    scale = 1f,
                    modifier = Modifier
                        .fillMaxSize()
                        .offset(shiftX.dp, shiftY.dp)
                        .padding(horizontal = 24.dp, vertical = 64.dp)
                )
                Text(
                    if (isPreview) tr(settings, "Tap anywhere to exit preview", "Atinge oriunde pentru a ieși")
                    else tr(settings, "Double-tap to exit", "Atinge de două ori pentru a ieși"),
                    color = Color(0xFF4A524A),
                    fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp)
                )
            }
        }
    }
}
