package ro.militari.tura3alarme.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import ro.militari.tura3alarme.MainActivity
import ro.militari.tura3alarme.data.ScheduleRepository
import ro.militari.tura3alarme.model.DayStatusOverride
import ro.militari.tura3alarme.model.ShiftType
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class AlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val prefs = context.getSharedPreferences("tura3_scheduled_ids", Context.MODE_PRIVATE)

    fun rescheduleAllUpcoming(repository: ScheduleRepository) {
        cancelAllPreviouslyScheduled()

        val now = LocalDateTime.now()
        val today = LocalDate.now()
        val newRequestCodes = mutableSetOf<String>()
        val dateFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale("ro", "RO"))
        val depotName = repository.getDepotName().uppercase(Locale("ro", "RO"))

        for (offset in -1L..45L) {
            val shiftDate = today.plusDays(offset)
            val info = repository.getDayScheduleInfo(shiftDate)
            if (!info.isWorkShiftActive && info.activeAlarms.isEmpty()) continue

            val activeShift = info.effectiveAlarmShift

            for (rule in info.activeAlarms) {
                val triggerDate = if (activeShift == ShiftType.NOAPTE && rule.hour < 6) {
                    shiftDate.plusDays(1)
                } else {
                    shiftDate
                }

                val triggerDateTime = triggerDate.atTime(rule.hour, rule.minute, 0)
                if (triggerDateTime.isBefore(now.plusSeconds(5))) continue

                val triggerMillis = triggerDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val requestCode = "${triggerDate}_${rule.id}".hashCode()
                newRequestCodes.add(requestCode.toString())

                val suplTag = if (info.override == DayStatusOverride.SUPL) " • SUPL." else ""
                val shiftBadge = "$depotName$suplTag • ${activeShift.fullName.uppercase(Locale("ro", "RO"))} (${activeShift.hoursLabel})"
                val dateLabel = triggerDate.format(dateFormatter).replaceFirstChar { it.uppercase() }

                scheduleSingleAlarm(
                    requestCode = requestCode,
                    triggerMillis = triggerMillis,
                    timeText = rule.formattedTime(),
                    dateText = dateLabel,
                    shiftBadge = shiftBadge,
                    title = rule.title,
                    message = rule.message,
                    snoozeMinutes = rule.snoozeMinutes
                )
            }
        }

        prefs.edit().putStringSet("codes", newRequestCodes).apply()
    }

    fun scheduleSnooze(
        title: String,
        message: String,
        shiftBadge: String,
        snoozeMinutes: Int
    ) {
        val triggerDateTime = LocalDateTime.now().plusMinutes(snoozeMinutes.toLong())
        val triggerMillis = triggerDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val timeText = String.format("%02d:%02d", triggerDateTime.hour, triggerDateTime.minute)
        val dateFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale("ro", "RO"))
        val dateLabel = triggerDateTime.toLocalDate().format(dateFormatter).replaceFirstChar { it.uppercase() }
        val requestCode = ("snooze_" + System.currentTimeMillis()).hashCode()

        scheduleSingleAlarm(
            requestCode = requestCode,
            triggerMillis = triggerMillis,
            timeText = timeText,
            dateText = dateLabel,
            shiftBadge = shiftBadge,
            title = "$title (Amânată)",
            message = message,
            snoozeMinutes = snoozeMinutes
        )
    }

    fun scheduleTestAlarmInSeconds(seconds: Int = 5, depotName: String = "Depoul Militari") {
        val triggerDateTime = LocalDateTime.now().plusSeconds(seconds.toLong())
        val triggerMillis = triggerDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val timeText = String.format("%02d:%02d", triggerDateTime.hour, triggerDateTime.minute)
        val dateFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale("ro", "RO"))
        val dateLabel = triggerDateTime.toLocalDate().format(dateFormatter).replaceFirstChar { it.uppercase() }

        scheduleSingleAlarm(
            requestCode = 999111,
            triggerMillis = triggerMillis,
            timeText = timeText,
            dateText = dateLabel,
            shiftBadge = "${depotName.uppercase(Locale("ro", "RO"))} • DIMINEAȚĂ • TASK TABLETĂ",
            title = "Pornire task-uri tabletă",
            message = "Intră în aplicația de pe tabletă și pornește task-urile",
            snoozeMinutes = 5
        )
    }

    private fun scheduleSingleAlarm(
        requestCode: Int,
        triggerMillis: Long,
        timeText: String,
        dateText: String,
        shiftBadge: String,
        title: String,
        message: String,
        snoozeMinutes: Int
    ) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(AlarmReceiver.EXTRA_TIME_TEXT, timeText)
            putExtra(AlarmReceiver.EXTRA_DATE_TEXT, dateText)
            putExtra(AlarmReceiver.EXTRA_SHIFT_BADGE, shiftBadge)
            putExtra(AlarmReceiver.EXTRA_TITLE, title)
            putExtra(AlarmReceiver.EXTRA_MESSAGE, message)
            putExtra(AlarmReceiver.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val showIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
        } else {
            val info = AlarmManager.AlarmClockInfo(triggerMillis, showIntent)
            alarmManager.setAlarmClock(info, pendingIntent)
        }
    }

    private fun cancelAllPreviouslyScheduled() {
        val savedCodes = prefs.getStringSet("codes", emptySet()) ?: emptySet()
        for (codeStr in savedCodes) {
            val code = codeStr.toIntOrNull() ?: continue
            val intent = Intent(context, AlarmReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                code,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
    }
}
