package com.smartalarm.hal.android

import android.content.Context
import android.os.PowerManager
import com.smartalarm.hal.WakeLockDriver

class AndroidWakeLockDriver(
    private val context: Context
) : WakeLockDriver {

    private var wakeLock: PowerManager.WakeLock? = null

    @Synchronized
    override fun acquire(timeoutMillis: Long) {
        release()
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        val lock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "SmartAlarm:RingingWakeLock"
        ).apply {
            setReferenceCounted(false)
            acquire(timeoutMillis)
        }
        wakeLock = lock
    }

    @Synchronized
    override fun release() {
        wakeLock?.let { lock ->
            if (lock.isHeld) runCatching { lock.release() }
        }
        wakeLock = null
    }
}
