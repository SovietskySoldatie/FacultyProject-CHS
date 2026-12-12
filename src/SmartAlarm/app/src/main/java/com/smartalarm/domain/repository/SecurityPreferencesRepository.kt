package com.smartalarm.domain.repository

import com.smartalarm.domain.model.BypassLockoutState

data class StoredPasswordRecord(
    val saltHex: String,
    val hashHex: String,
    val isDefaultPassword: Boolean
)

interface SecurityPreferencesRepository {
    fun getPasswordRecord(): StoredPasswordRecord?
    fun savePasswordRecord(record: StoredPasswordRecord)
    fun getLockoutState(): BypassLockoutState
    fun saveLockoutState(state: BypassLockoutState)
}
