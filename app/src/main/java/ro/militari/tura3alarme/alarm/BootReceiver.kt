package ro.militari.tura3alarme.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import ro.militari.tura3alarme.data.ScheduleRepository

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val repo = ScheduleRepository(context)
        AlarmScheduler(context).rescheduleAllUpcoming(repo)
    }
}
