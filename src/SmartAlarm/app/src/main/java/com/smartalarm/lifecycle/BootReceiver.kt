package com.smartalarm.lifecycle

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.smartalarm.SmartAlarmApplication
import com.smartalarm.domain.model.AlarmState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val validActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED
        )
        if (intent.action !in validActions) return

        val pendingResult = goAsync()
        val app = context.applicationContext as? SmartAlarmApplication
        if (app == null) {
            pendingResult.finish()
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val container = app.container
                val alarms = container.alarmRepository.getAllAlarmsSnapshot()
                alarms.filter { it.isEnabled && it.state == AlarmState.SCHEDULED }.forEach { alarm ->
                    container.alarmScheduler.schedule(alarm)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
