package com.voltflow.batterymonitor

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.voltflow.batterymonitor.service.BatteryMonitorService
import com.voltflow.batterymonitor.ui.VoltFlowMainScaffold
import com.voltflow.batterymonitor.ui.theme.VoltFlowTheme
import com.voltflow.batterymonitor.ui.viewmodel.BatteryViewModel
import com.voltflow.batterymonitor.ui.viewmodel.BatteryViewModelFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Granted or denied; the service handles both */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        requestNotificationPermissionIfNeeded()

        val app = application as VoltFlowApp
        lifecycleScope.launch {
            if (app.repository.settingsFlow.first().monitoringEnabled) {
                BatteryMonitorService.start(this@MainActivity)
            }
        }

        val factory = BatteryViewModelFactory(app.repository, app.usageReader)

        setContent {
            val settings by app.repository.settings.collectAsState()
            VoltFlowTheme(settings) {
                val viewModel: BatteryViewModel = viewModel(factory = factory)
                VoltFlowMainScaffold(viewModel = viewModel)
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
