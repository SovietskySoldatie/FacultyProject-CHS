package com.smartalarm.domain.service

import com.smartalarm.domain.model.Alarm

interface AlarmScheduler {
    fun schedule(alarm: Alarm): Long
    fun scheduleSnooze(alarmId: String, triggerAtMillis: Long)
    fun scheduleTestInSeconds(alarmId: String, seconds: Int = 10): Long
    fun cancel(alarmId: String)
    fun canScheduleExactAlarms(): Boolean
}
