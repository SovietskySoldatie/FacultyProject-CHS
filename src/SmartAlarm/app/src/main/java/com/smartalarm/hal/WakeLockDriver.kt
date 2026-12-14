package com.smartalarm.hal

interface WakeLockDriver {
    fun acquire(timeoutMillis: Long = 10 * 60 * 1000L)
    fun release()
}
