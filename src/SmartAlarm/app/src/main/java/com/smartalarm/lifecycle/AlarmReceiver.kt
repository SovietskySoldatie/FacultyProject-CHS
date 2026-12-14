package com.smartalarm.lifecycle

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.content.ContextCompat

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getStringExtra(EXTRA_ALARM_ID) ?: return
        val isSnooze = intent.getBooleanExtra(EXTRA_IS_SNOOZE, false)

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val transitionLock = pm?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "SmartAlarm:ReceiverTransition"
        )?.apply {
            setReferenceCounted(false)
            acquire(15_000L)
        }

        try {
            val serviceIntent = AlarmRingingService.createStartIntent(context, alarmId, isSnooze)
            ContextCompat.startForegroundService(context, serviceIntent)
        } finally {
            if (transitionLock?.isHeld == true) {
                runCatching { transitionLock.release() }
            }
        }
    }

    companion object {
        const val ACTION_ALARM_TRIGGERED = "com.smartalarm.ACTION_ALARM_TRIGGERED"
        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    }
}
