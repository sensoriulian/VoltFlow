package com.voltflow.batterymonitor.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.voltflow.batterymonitor.MainActivity
import com.voltflow.batterymonitor.VoltFlowApp
import com.voltflow.batterymonitor.data.model.LiveBatteryState
import com.voltflow.batterymonitor.widget.VoltFlowWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

class BatteryMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var targetAlertTriggeredForSession = false
    private var tempAlertCooldownMs = 0L

    companion object {
        const val CHANNEL_LIVE = "voltflow_live_telemetry"
        const val CHANNEL_ALERTS = "voltflow_battery_alerts"
        const val NOTIF_ID_LIVE = 1001
        const val NOTIF_ID_ALERT = 1002
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        startForeground(NOTIF_ID_LIVE, buildLiveNotification(LiveBatteryState()))

        val app = application as VoltFlowApp
        val repo = app.repository
        val notifManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        serviceScope.launch {
            repo.liveState.collect { state ->
                notifManager.notify(NOTIF_ID_LIVE, buildLiveNotification(state))
                VoltFlowWidgetProvider.updateAllWidgets(this@BatteryMonitorService, state)

                if (!state.isCharging) {
                    targetAlertTriggeredForSession = false
                }

                val prefs = repo.alertPreferences.first()
                if (prefs.targetChargeAlertEnabled &&
                    state.isCharging &&
                    state.percentage >= prefs.targetChargePercent &&
                    !targetAlertTriggeredForSession
                ) {
                    targetAlertTriggeredForSession = true
                    triggerAlert(
                        notifManager,
                        "Charge Target Reached (${state.percentage}%)",
                        "Unplug charger to preserve long-term lithium battery health."
                    )
                }

                val now = System.currentTimeMillis()
                if (prefs.highTempAlertEnabled &&
                    state.temperatureCelsius >= prefs.highTempThresholdCelsius &&
                    now - tempAlertCooldownMs > 5 * 60_000L
                ) {
                    tempAlertCooldownMs = now
                    triggerAlert(
                        notifManager,
                        String.format(Locale.US, "High Battery Temperature (%.1f°C)", state.temperatureCelsius),
                        "Battery temperature exceeded your safety threshold."
                    )
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val liveChannel = NotificationChannel(
                CHANNEL_LIVE,
                "Live Charging Monitor",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows live Watts, mA, temperature, and ETA while charging"
                setShowBadge(false)
            }
            val alertChannel = NotificationChannel(
                CHANNEL_ALERTS,
                "Battery Health & Thermal Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when target charge % or high temperature is reached"
            }
            manager.createNotificationChannel(liveChannel)
            manager.createNotificationChannel(alertChannel)
        }
    }

    private fun buildLiveNotification(state: LiveBatteryState): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val sign = if (state.currentMa > 0) "+" else ""
        val title = if (state.isCharging) {
            String.format(
                Locale.US,
                "%s • %.1f W (%s%d mA)",
                state.speedTier.label,
                state.powerWatts,
                sign,
                state.currentMa
            )
        } else {
            String.format(
                Locale.US,
                "Discharging • -%d mA (%.1f W)",
                abs(state.currentMa),
                state.powerWatts
            )
        }

        val etaText = when {
            state.etaTo80Minutes != null -> " • ${state.etaTo80Minutes}m to 80%"
            state.etaTo100Minutes != null -> " • ${state.etaTo100Minutes}m to 100%"
            else -> ""
        }

        val body = String.format(
            Locale.US,
            "%d%% • %.1f°C • %.2fV%s",
            state.percentage,
            state.temperatureCelsius,
            state.voltageVolts,
            etaText
        )

        return NotificationCompat.Builder(this, CHANNEL_LIVE)
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun triggerAlert(
        notifManager: NotificationManager,
        title: String,
        message: String
    ) {
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val notification = NotificationCompat.Builder(this, CHANNEL_ALERTS)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(message)
            .setSound(soundUri)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        notifManager.notify(NOTIF_ID_ALERT, notification)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(
                    VibrationEffect.createOneShot(400, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createOneShot(400, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    v.vibrate(400)
                }
            }
        } catch (_: Exception) {
        }
    }
}
