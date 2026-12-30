package com.mehmetdelek.mp3alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            AlarmScheduler.rescheduleAll(context)
            return
        }

        val alarmId = intent.getIntExtra("alarm_id", -1)
        if (alarmId == -1) return

        val alarms = AlarmStorage.loadAlarms(context)
        val matched = alarms.find { it.id == alarmId } ?: return

        // Sonraki haftanın aynı günü için yeniden kur
        if (matched.enabled) {
            AlarmScheduler.scheduleAlarm(context, matched)
        }

        val serviceIntent = Intent(context, AlarmService::class.java).apply {
            putExtra("alarm_id", matched.id)
            putExtra("mp3_uri", matched.mp3UriString)
            putExtra("mp3_label", matched.mp3Label)
            putExtra("time_text", matched.formattedTime())
        }
        ContextCompat.startForegroundService(context, serviceIntent)
    }
}
