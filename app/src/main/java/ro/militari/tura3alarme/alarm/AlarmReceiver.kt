package ro.militari.tura3alarme.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import ro.militari.tura3alarme.data.ScheduleRepository

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val timeText = intent.getStringExtra(EXTRA_TIME_TEXT) ?: "00:00"
        val dateText = intent.getStringExtra(EXTRA_DATE_TEXT) ?: ""
        val shiftBadge = intent.getStringExtra(EXTRA_SHIFT_BADGE) ?: "TURĂ"
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Alarmă Tură"
        val message = intent.getStringExtra(EXTRA_MESSAGE) ?: ""
        val snoozeMinutes = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, 5)

        val serviceIntent = Intent(context, AlarmService::class.java).apply {
            action = AlarmService.ACTION_START
            putExtra(EXTRA_TIME_TEXT, timeText)
            putExtra(EXTRA_DATE_TEXT, dateText)
            putExtra(EXTRA_SHIFT_BADGE, shiftBadge)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_MESSAGE, message)
            putExtra(EXTRA_SNOOZE_MINUTES, snoozeMinutes)
        }
        ContextCompat.startForegroundService(context, serviceIntent)

        try {
            val repo = ScheduleRepository(context)
            AlarmScheduler(context).rescheduleAllUpcoming(repo)
        } catch (_: Exception) {
        }
    }

    companion object {
        const val EXTRA_TIME_TEXT = "extra_time_text"
        const val EXTRA_DATE_TEXT = "extra_date_text"
        const val EXTRA_SHIFT_BADGE = "extra_shift_badge"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_MESSAGE = "extra_message"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    }
}
