package com.smartalarm.lifecycle

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.smartalarm.MainActivity
import com.smartalarm.domain.model.Alarm
import com.smartalarm.domain.service.AlarmScheduler
import com.smartalarm.domain.state.NextTriggerCalculator

class AndroidAlarmScheduler(
    private val context: Context
) : AlarmScheduler {

    private val alarmManager: AlarmManager
        get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override fun schedule(alarm: Alarm): Long {
        val triggerAtMillis = NextTriggerCalculator.calculateNextTriggerMillis(alarm)
        scheduleInternal(alarm.id, triggerAtMillis, isSnooze = false)
        return triggerAtMillis
    }

    override fun scheduleSnooze(alarmId: String, triggerAtMillis: Long) {
        scheduleInternal(alarmId, triggerAtMillis, isSnooze = true)
    }

    override fun scheduleTestInSeconds(alarmId: String, seconds: Int): Long {
        val triggerAtMillis = System.currentTimeMillis() + seconds * 1000L
        scheduleInternal(alarmId, triggerAtMillis, isSnooze = false)
        return triggerAtMillis
    }

    override fun cancel(alarmId: String) {
        alarmManager.cancel(createReceiverPendingIntent(alarmId, isSnooze = false))
    }

    override fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    private fun scheduleInternal(alarmId: String, triggerAtMillis: Long, isSnooze: Boolean) {
        val pendingIntent = createReceiverPendingIntent(alarmId, isSnooze)
        val showIntent = PendingIntent.getActivity(
            context,
            alarmId.hashCode(),
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (canScheduleExactAlarms()) {
                val info = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
                alarmManager.setAlarmClock(info, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    private fun createReceiverPendingIntent(alarmId: String, isSnooze: Boolean): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_ALARM_TRIGGERED
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmReceiver.EXTRA_IS_SNOOZE, isSnooze)
        }
        return PendingIntent.getBroadcast(
            context,
            alarmId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
