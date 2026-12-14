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
import com.voltflow.batterymonitor.data.model.LiveBatteryState
import java.util.Locale

class VoltFlowWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val app = context.applicationContext as? VoltFlowApp
        val state = app?.repository?.liveState?.value ?: LiveBatteryState()
        for (id in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, id, state)
        }
    }

    companion object {
        fun updateAllWidgets(context: Context, state: LiveBatteryState) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, VoltFlowWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            for (id in ids) {
                updateSingleWidget(context, manager, id, state)
            }
        }

        private fun updateSingleWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            state: LiveBatteryState
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_voltflow)
            val clickIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, clickIntent)

            views.setTextViewText(R.id.widget_status, state.speedTier.label)
            views.setTextColor(
                R.id.widget_status,
                if (state.isCharging) Color.parseColor("#00E676") else Color.parseColor("#FF5252")
            )
            val sign = if (state.currentMa > 0) "+" else ""
            views.setTextViewText(
                R.id.widget_power,
                String.format(Locale.US, "%.1f W  •  %s%d mA", state.powerWatts, sign, state.currentMa)
            )
            views.setTextViewText(
                R.id.widget_details,
                String.format(Locale.US, "%.1f°C  •  %.2fV", state.temperatureCelsius, state.voltageVolts)
            )
            views.setTextViewText(R.id.widget_level, "${state.percentage}%")

            manager.updateAppWidget(widgetId, views)
        }
    }
}
