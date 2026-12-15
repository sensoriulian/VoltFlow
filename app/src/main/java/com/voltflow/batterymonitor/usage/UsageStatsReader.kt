package com.voltflow.batterymonitor.usage

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Process
import androidx.core.graphics.drawable.toBitmap
import java.time.LocalDate
import java.time.ZoneId

data class AppUsage(
    val packageName: String,
    val label: String,
    val foregroundMs: Long,
    val icon: Bitmap?
)

data class DayUsage(
    val date: LocalDate,
    val totalMs: Long
)

data class UsageSummary(
    val todayMs: Long,
    val yesterdayMs: Long,
    val dailyAvgMs: Long,
    val appsToday: Int,
    val last7Days: List<DayUsage>,
    val topApps: List<AppUsage>
)

class UsageStatsReader(private val context: Context) {

    fun hasPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Foreground time per package between [startMs] and [endMs], computed from resume/pause events. */
    private fun foregroundTimes(startMs: Long, endMs: Long): Map<String, Long> {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val events = usm.queryEvents(startMs, endMs)
        val event = UsageEvents.Event()
        val openSince = HashMap<String, Long>()
        val totals = HashMap<String, Long>()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (!openSince.containsKey(pkg)) openSince[pkg] = event.timeStamp
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val since = openSince.remove(pkg)
                    if (since != null && event.timeStamp > since) {
                        totals[pkg] = (totals[pkg] ?: 0L) + (event.timeStamp - since)
                    }
                }
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                    // Screen turned off: close everything that was open
                    for ((p, since) in openSince) {
                        if (event.timeStamp > since) {
                            totals[p] = (totals[p] ?: 0L) + (event.timeStamp - since)
                        }
                    }
                    openSince.clear()
                }
            }
        }
        // Apps still in the foreground at the end of the window
        val now = System.currentTimeMillis()
        val closeAt = minOf(endMs, now)
        for ((p, since) in openSince) {
            if (closeAt > since && closeAt - since < 6 * 3600_000L) {
                totals[p] = (totals[p] ?: 0L) + (closeAt - since)
            }
        }
        return totals.filterValues { it >= 1000L }
    }

    fun readSummary(maxApps: Int = 12): UsageSummary {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        fun startOf(d: LocalDate) = d.atStartOfDay(zone).toInstant().toEpochMilli()

        val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
        val perDay = days.map { d ->
            val map = foregroundTimes(startOf(d), startOf(d.plusDays(1)))
            d to map
        }
        val last7 = perDay.map { (d, m) -> DayUsage(d, m.values.sum()) }
        val todayMap = perDay.last().second
        val todayMs = last7.last().totalMs
        val yesterdayMs = last7[last7.size - 2].totalMs
        val activeDays = last7.filter { it.totalMs > 0 }
        val avg = if (activeDays.isNotEmpty()) activeDays.sumOf { it.totalMs } / activeDays.size else 0L

        val pm = context.packageManager
        val top = todayMap.entries
            .sortedByDescending { it.value }
            .take(maxApps)
            .map { (pkg, ms) ->
                var label = pkg
                var icon: Bitmap? = null
                try {
                    val info = pm.getApplicationInfo(pkg, 0)
                    label = pm.getApplicationLabel(info).toString()
                    icon = pm.getApplicationIcon(info).toBitmap(96, 96)
                } catch (_: PackageManager.NameNotFoundException) {
                } catch (_: Exception) {
                }
                AppUsage(pkg, label, ms, icon)
            }

        return UsageSummary(
            todayMs = todayMs,
            yesterdayMs = yesterdayMs,
            dailyAvgMs = avg,
            appsToday = todayMap.size,
            last7Days = last7,
            topApps = top
        )
    }
}
