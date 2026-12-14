package com.voltflow.batterymonitor

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.voltflow.batterymonitor.service.BatteryMonitorService
import com.voltflow.batterymonitor.ui.VoltFlowMainScaffold
import com.voltflow.batterymonitor.ui.theme.VoltFlowTheme
import com.voltflow.batterymonitor.ui.viewmodel.BatteryViewModel
import com.voltflow.batterymonitor.ui.viewmodel.BatteryViewModelFactory

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Granted or denied; service handles gracefully */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestNotificationPermissionIfNeeded()
        startMonitoringService()

        val app = application as VoltFlowApp
        val factory = BatteryViewModelFactory(app.repository)

        setContent {
            VoltFlowTheme {
                val viewModel: BatteryViewModel = viewModel(factory = factory)
                VoltFlowMainScaffold(viewModel = viewModel)
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun startMonitoringService() {
        val intent = Intent(this, BatteryMonitorService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }
}
