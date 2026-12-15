package com.voltflow.batterymonitor.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.voltflow.batterymonitor.MainActivity
import com.voltflow.batterymonitor.R
import com.voltflow.batterymonitor.VoltFlowApp
import com.voltflow.batterymonitor.data.model.AppSettings
import com.voltflow.batterymonitor.data.model.LiveBatteryState
import com.voltflow.batterymonitor.ui.theme.formatTemp
import com.voltflow.batterymonitor.ui.theme.tr
import java.util.Locale

class VoltFlowWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val app = context.applicationContext as? VoltFlowApp
        val state = app?.repository?.liveState?.value ?: LiveBatteryState()
        val settings = app?.repository?.settings?.value ?: AppSettings()
        for (id in appWidgetIds) updateSingleWidget(context, appWidgetManager, id, state, settings)
    }

    companion object {
        private var lastUpdateMs = 0L

        fun updateAllWidgets(context: Context, state: LiveBatteryState, settings: AppSettings) {
            val now = System.currentTimeMillis()
            if (now - lastUpdateMs < 5000L) return // widgets don't need 1 Hz updates
            lastUpdateMs = now
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, VoltFlowWidgetProvider::class.java))
            for (id in ids) updateSingleWidget(context, manager, id, state, settings)
        }

        private fun updateSingleWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            state: LiveBatteryState,
            s: AppSettings
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_voltflow)
            val clickIntent = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, clickIntent)

            val status = when {
                state.isFull -> tr(s, "FULL", "PLIN")
                state.isCharging -> state.speedTier.label
                else -> tr(s, "DISCHARGING", "SE DESCARCĂ")
            }
            views.setTextViewText(R.id.widget_status, status)
            views.setTextColor(
                R.id.widget_status,
                if (state.isCharging) Color.parseColor("#8CE094") else Color.parseColor("#F4A29E")
            )
            val sign = if (state.currentMa > 0) "+" else if (state.currentMa < 0) "-" else ""
            views.setTextViewText(
                R.id.widget_power,
                String.format(Locale.US, "%s%.1f W  •  %s%d mA", sign, state.powerWatts, sign, kotlin.math.abs(state.currentMa))
            )
            views.setTextViewText(
                R.id.widget_details,
                formatTemp(state.temperatureCelsius, s.tempFahrenheit) +
                    String.format(Locale.US, "  •  %.2f V", state.voltageVolts)
            )
            views.setTextViewText(R.id.widget_level, "${state.percentage}%")
            views.setTextColor(R.id.widget_level, s.aodColor.toInt())
            manager.updateAppWidget(widgetId, views)
        }
    }
}
