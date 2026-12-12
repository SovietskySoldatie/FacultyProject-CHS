package com.smartalarm.data.repository

import com.smartalarm.data.local.AlarmDatabaseHelper
import com.smartalarm.domain.model.Alarm
import com.smartalarm.domain.model.AlarmState
import com.smartalarm.domain.repository.AlarmRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class SqliteAlarmRepository(
    private val dbHelper: AlarmDatabaseHelper
) : AlarmRepository {

    private val alarmsFlow = MutableStateFlow(dbHelper.getAllAlarms())

    override suspend fun createAlarm(alarm: Alarm) = withContext(Dispatchers.IO) {
        dbHelper.upsertAlarm(alarm)
        alarmsFlow.value = dbHelper.getAllAlarms()
    }

    override fun getAllAlarms(): Flow<List<Alarm>> = alarmsFlow.asStateFlow()

    override suspend fun getAllAlarmsSnapshot(): List<Alarm> = withContext(Dispatchers.IO) {
        val list = dbHelper.getAllAlarms()
        alarmsFlow.value = list
        list
    }

    override suspend fun getAlarmById(id: String): Alarm? = withContext(Dispatchers.IO) {
        dbHelper.getAlarmById(id)
    }

    override suspend fun updateAlarm(alarm: Alarm) = withContext(Dispatchers.IO) {
        dbHelper.upsertAlarm(alarm)
        alarmsFlow.value = dbHelper.getAllAlarms()
    }

    override suspend fun toggleAlarmState(id: String, isEnabled: Boolean) = withContext(Dispatchers.IO) {
        val state = if (isEnabled) AlarmState.SCHEDULED else AlarmState.DISABLED
        dbHelper.updateAlarmEnabledAndState(id, isEnabled, state)
        alarmsFlow.value = dbHelper.getAllAlarms()
    }

    override suspend fun updateAlarmState(id: String, state: AlarmState) = withContext(Dispatchers.IO) {
        val isEnabled = state != AlarmState.DISABLED && state != AlarmState.DISMISSED
        dbHelper.updateAlarmEnabledAndState(id, isEnabled, state)
        alarmsFlow.value = dbHelper.getAllAlarms()
    }

    override suspend fun deleteAlarm(id: String) = withContext(Dispatchers.IO) {
        dbHelper.deleteAlarm(id)
        alarmsFlow.value = dbHelper.getAllAlarms()
    }
}
