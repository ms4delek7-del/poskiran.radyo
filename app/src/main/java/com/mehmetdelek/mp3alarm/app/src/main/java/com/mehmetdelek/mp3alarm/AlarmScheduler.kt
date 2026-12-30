package com.mehmetdelek.mp3alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object AlarmScheduler {

    fun nextTriggerMillis(alarm: AlarmItem, nowMillis: Long = System.currentTimeMillis()): Long? {
        if (!alarm.enabled || alarm.daysOfWeek.isEmpty()) return null

        var bestMillis: Long? = null
        for (day in alarm.daysOfWeek) {
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.DAY_OF_WEEK, day)
                set(Calendar.HOUR_OF_DAY, alarm.hour)
                set(Calendar.MINUTE, alarm.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= nowMillis) {
                    add(Calendar.WEEK_OF_YEAR, 1)
                }
            }
            val candidate = cal.timeInMillis
            if (bestMillis == null || candidate < bestMillis) {
                bestMillis = candidate
            }
        }
        return bestMillis
    }

    fun scheduleAlarm(context: Context, alarm: AlarmItem) {
        val triggerAt = nextTriggerMillis(alarm) ?: run {
            cancelAlarm(context, alarm.id)
            return
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = buildPendingIntent(context, alarm.id)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            return
        }

        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
    }

    fun cancelAlarm(context: Context, alarmId: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildPendingIntent(context, alarmId))
    }

    fun rescheduleAll(context: Context) {
        val alarms = AlarmStorage.loadAlarms(context)
        alarms.forEach { scheduleAlarm(context, it) }
    }

    private fun buildPendingIntent(context: Context, alarmId: Int): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra("alarm_id", alarmId)
        }
        return PendingIntent.getBroadcast(
            context,
            alarmId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
