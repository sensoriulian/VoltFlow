package com.voltflow.batterymonitor.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.voltflow.batterymonitor.VoltFlowApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Restarts the monitoring service after a reboot or an app update (if monitoring is on). */
class PowerConnectionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? VoltFlowApp ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (app.repository.settingsFlow.first().monitoringEnabled) {
                    BatteryMonitorService.start(context)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
