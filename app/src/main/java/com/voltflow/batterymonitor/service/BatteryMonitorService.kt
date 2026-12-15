package com.voltflow.batterymonitor.service

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.voltflow.batterymonitor.MainActivity
import com.voltflow.batterymonitor.R
import com.voltflow.batterymonitor.VoltFlowApp
import com.voltflow.batterymonitor.data.model.AppSettings
import com.voltflow.batterymonitor.data.model.LiveBatteryState
import com.voltflow.batterymonitor.ui.aod.AodChargingActivity
import com.voltflow.batterymonitor.ui.theme.formatTemp
import com.voltflow.batterymonitor.ui.theme.tr
import com.voltflow.batterymonitor.widget.VoltFlowWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

class BatteryMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var chargeAlertFired = false
    private var lowAlertFired = false
    private var tempAlertLastMs = 0L
    private var lastCharging: Boolean? = null

    companion object {
        const val CHANNEL_LIVE = "voltflow_live_telemetry"
        const val CHANNEL_ALERTS = "voltflow_battery_alerts"
        const val CHANNEL_AOD = "voltflow_aod"
        const val NOTIF_ID_LIVE = 1001
        const val NOTIF_ID_ALERT = 1002
        const val NOTIF_ID_AOD = 1003

        private var ringtone: Ringtone? = null
        private val mainHandler = Handler(Looper.getMainLooper())

        fun start(context: Context) {
            val intent = Intent(context, BatteryMonitorService::class.java)
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BatteryMonitorService::class.java))
        }

        fun createChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_LIVE, "Live battery monitor", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Live %, watts, temperature and ETA"
                    setShowBadge(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
            )
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ALERTS, "Battery alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Charge limit, low battery and temperature alerts"
                }
            )
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_AOD, "Always-On Display", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Opens the charging Always-On Display"
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(false)
                }
            )
        }

        /** Posts an alert notification, vibrates and (optionally) plays the alarm tone. */
        fun fireAlert(context: Context, settings: AppSettings, title: String, message: String) {
            createChannels(context)
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val open = PendingIntent.getActivity(
                context, 1, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val n = NotificationCompat.Builder(context, CHANNEL_ALERTS)
                .setSmallIcon(R.drawable.ic_stat_bolt)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            try {
                nm.notify(NOTIF_ID_ALERT, n)
            } catch (_: SecurityException) {
            }
            vibrate(context)
            if (settings.alarmSound) playTone(context, settings.alarmToneIdx)
        }

        fun previewAlarm(context: Context, settings: AppSettings) {
            fireAlert(
                context,
                settings.copy(alarmSound = true),
                tr(settings, "Battery Alert Preview (${settings.chargeLimitPercent}%)", "Test alertă baterie (${settings.chargeLimitPercent}%)"),
                tr(
                    settings,
                    "Target charge reached · Unplug the charger to preserve battery health",
                    "Nivelul țintă atins · Deconectează încărcătorul pentru a proteja bateria"
                )
            )
        }

        private fun playTone(context: Context, toneIdx: Int) {
            try {
                ringtone?.stop()
                val type = when (toneIdx) {
                    1 -> RingtoneManager.TYPE_ALARM
                    2 -> RingtoneManager.TYPE_RINGTONE
                    else -> RingtoneManager.TYPE_NOTIFICATION
                }
                val uri = RingtoneManager.getDefaultUri(type)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val r = RingtoneManager.getRingtone(context.applicationContext, uri) ?: return
                r.audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                r.play()
                ringtone = r
                mainHandler.postDelayed({ try { r.stop() } catch (_: Exception) {} }, 6000L)
            } catch (_: Exception) {
            }
        }

        private fun vibrate(context: Context) {
            try {
                val effect = VibrationEffect.createWaveform(longArrayOf(0, 350, 150, 350), -1)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                    vm.defaultVibrator.vibrate(effect)
                } else {
                    @Suppress("DEPRECATION")
                    (context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator).vibrate(effect)
                }
            } catch (_: Exception) {
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannels(this)
        val app = application as VoltFlowApp
        val repo = app.repository
        ServiceCompat.startForeground(
            this,
            NOTIF_ID_LIVE,
            buildLiveNotification(repo.liveState.value, repo.settings.value),
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        )

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        serviceScope.launch {
            repo.liveState.collect { state ->
                val settings = repo.settings.value
                try {
                    nm.notify(NOTIF_ID_LIVE, buildLiveNotification(state, settings))
                } catch (_: SecurityException) {
                }
                VoltFlowWidgetProvider.updateAllWidgets(this@BatteryMonitorService, state, settings)
                checkAlerts(state, settings)
                handleAod(state, settings, nm)
            }
        }
    }

    private fun checkAlerts(state: LiveBatteryState, s: AppSettings) {
        // Charging limit
        if (!state.isCharging) chargeAlertFired = false
        if (s.chargeLimitAlertEnabled && state.isCharging && !chargeAlertFired &&
            state.percentage >= s.chargeLimitPercent
        ) {
            chargeAlertFired = true
            fireAlert(
                this, s,
                tr(s, "Charge limit reached (${state.percentage}%)", "Limita de încărcare atinsă (${state.percentage}%)"),
                tr(s, "Unplug the charger to preserve long-term battery health.", "Deconectează încărcătorul pentru a proteja bateria pe termen lung.")
            )
        }

        // Low battery
        if (state.isCharging || state.percentage > s.lowBatteryPercent + 2) lowAlertFired = false
        if (s.lowBatteryAlertEnabled && !state.isCharging && !lowAlertFired &&
            state.percentage <= s.lowBatteryPercent && state.percentage > 0
        ) {
            lowAlertFired = true
            fireAlert(
                this, s,
                tr(s, "Low battery (${state.percentage}%)", "Baterie descărcată (${state.percentage}%)"),
                tr(s, "Plug in your charger soon.", "Conectează încărcătorul în curând.")
            )
        }

        // Temperature
        val now = System.currentTimeMillis()
        if (s.highTempAlertEnabled && state.temperatureCelsius >= s.highTempThresholdCelsius &&
            now - tempAlertLastMs > 5 * 60_000L
        ) {
            tempAlertLastMs = now
            fireAlert(
                this, s,
                tr(s, "High battery temperature (", "Temperatură ridicată a bateriei (") +
                    formatTemp(state.temperatureCelsius, s.tempFahrenheit) + ")",
                tr(s, "Battery temperature exceeded your limit. Let the phone cool down.", "Temperatura bateriei a depășit limita setată. Lasă telefonul să se răcească.")
            )
        }
    }

    private fun handleAod(state: LiveBatteryState, s: AppSettings, nm: NotificationManager) {
        val prev = lastCharging
        lastCharging = state.isCharging
        if (prev == null) return

        if (prev && !state.isCharging) {
            nm.cancel(NOTIF_ID_AOD)
            return
        }
        if (!prev && state.isCharging && s.aodMode != 2) {
            val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            val lockedOrOff = km.isKeyguardLocked || !pm.isInteractive
            if (s.aodMode == 0 && !lockedOrOff) return

            val aodIntent = Intent(this, AodChargingActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val pi = PendingIntent.getActivity(
                this, 7, aodIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val n = NotificationCompat.Builder(this, CHANNEL_AOD)
                .setSmallIcon(R.drawable.ic_stat_bolt)
                .setContentTitle(tr(s, "Charging · ${state.percentage}%", "Se încarcă · ${state.percentage}%"))
                .setContentText(tr(s, "Tap to open the Always-On Display", "Atinge pentru Always-On Display"))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setContentIntent(pi)
                .setFullScreenIntent(pi, true)
                .setAutoCancel(true)
                .setTimeoutAfter(60_000L)
                .build()
            try {
                nm.notify(NOTIF_ID_AOD, n)
            } catch (_: SecurityException) {
            }
            if (!lockedOrOff) {
                // Unlocked: try to open directly (allowed when the app is visible)
                try { startActivity(aodIntent) } catch (_: Exception) {}
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun buildLiveNotification(state: LiveBatteryState, s: AppSettings): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val status = when {
            state.isFull -> tr(s, "Full", "Plin")
            state.isCharging -> tr(s, "Charging", "Se încarcă")
            else -> tr(s, "Discharging", "Se descarcă")
        }
        val sign = if (state.currentMa > 0) "+" else if (state.currentMa < 0) "-" else ""
        val title = String.format(
            Locale.US, "%d%% · %s (%s%.1f W)", state.percentage, status, sign, state.powerWatts
        )
        val eta = when {
            state.etaTo80Minutes != null -> " · 80%: ${state.etaTo80Minutes} min"
            state.etaTo100Minutes != null -> " · 100%: ${state.etaTo100Minutes} min"
            else -> ""
        }
        val body = String.format(
            Locale.US, "%s%d mA · %d mV · %s · %s %d%%%s",
            sign, abs(state.currentMa), state.voltageMv,
            formatTemp(state.temperatureCelsius, s.tempFahrenheit),
            tr(s, "Health", "Sănătate"), state.estimatedHealthPercent, eta
        )
        return NotificationCompat.Builder(this, CHANNEL_LIVE)
            .setSmallIcon(R.drawable.ic_stat_bolt)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(
                if (s.lockScreenNotification) NotificationCompat.VISIBILITY_PUBLIC
                else NotificationCompat.VISIBILITY_SECRET
            )
            .build()
    }
}
