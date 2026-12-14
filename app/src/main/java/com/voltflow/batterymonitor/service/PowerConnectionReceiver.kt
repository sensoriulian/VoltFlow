package com.voltflow.batterymonitor.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.voltflow.batterymonitor.VoltFlowApp
import com.voltflow.batterymonitor.ui.aod.AodChargingActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PowerConnectionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return

        // Ensure foreground monitoring service is running
        val serviceIntent = Intent(context, BatteryMonitorService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }

        if (action == Intent.ACTION_POWER_CONNECTED) {
            val app = context.applicationContext as? VoltFlowApp ?: return
            CoroutineScope(Dispatchers.Main).launch {
                val prefs = app.repository.alertPreferences.first()
                if (prefs.autoLaunchAodOnCharge) {
                    val aodIntent = Intent(context, AodChargingActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                    context.startActivity(aodIntent)
                }
            }
        }
    }
}
