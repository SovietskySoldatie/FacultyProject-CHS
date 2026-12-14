package com.smartalarm.data.repository

import android.content.Context
import com.smartalarm.domain.model.BypassLockoutState
import com.smartalarm.domain.repository.SecurityPreferencesRepository
import com.smartalarm.domain.repository.StoredPasswordRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class WakeStats(
    val successfulWakes: Int = 0,
    val fastestChallengeSeconds: Int? = null,
    val fastestChallengeLabel: String? = null
)

class PrefsSecurityRepository(context: Context) : SecurityPreferencesRepository {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _wakeStats = MutableStateFlow(readWakeStats())
    val wakeStats: StateFlow<WakeStats> = _wakeStats.asStateFlow()

    override fun getPasswordRecord(): StoredPasswordRecord? {
        val salt = prefs.getString(KEY_SALT, null) ?: return null
        val hash = prefs.getString(KEY_HASH, null) ?: return null
        val isDefault = prefs.getBoolean(KEY_IS_DEFAULT, false)
        return StoredPasswordRecord(saltHex = salt, hashHex = hash, isDefaultPassword = isDefault)
    }

    override fun savePasswordRecord(record: StoredPasswordRecord) {
        prefs.edit()
            .putString(KEY_SALT, record.saltHex)
            .putString(KEY_HASH, record.hashHex)
            .putBoolean(KEY_IS_DEFAULT, record.isDefaultPassword)
            .apply()
    }

    override fun getLockoutState(): BypassLockoutState =
        BypassLockoutState(
            failedAttempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0),
            lockedUntilEpochMillis = prefs.getLong(KEY_LOCKED_UNTIL, 0L),
            lockoutTier = prefs.getInt(KEY_LOCKOUT_TIER, 0)
        )

    override fun saveLockoutState(state: BypassLockoutState) {
        prefs.edit()
            .putInt(KEY_FAILED_ATTEMPTS, state.failedAttempts)
            .putLong(KEY_LOCKED_UNTIL, state.lockedUntilEpochMillis)
            .putInt(KEY_LOCKOUT_TIER, state.lockoutTier)
            .apply()
    }

    fun recordSuccessfulWake(durationSeconds: Int?, challengeLabel: String?) {
        val current = readWakeStats()
        val nextCount = current.successfulWakes + 1
        val isFaster = durationSeconds != null &&
            (current.fastestChallengeSeconds == null || durationSeconds < current.fastestChallengeSeconds)
        val editor = prefs.edit().putInt(KEY_SUCCESSFUL_WAKES, nextCount)
        if (isFaster && durationSeconds != null) {
            editor.putInt(KEY_FASTEST_SEC, durationSeconds)
            editor.putString(KEY_FASTEST_LABEL, challengeLabel ?: "Challenge")
        }
        editor.apply()
        _wakeStats.value = readWakeStats()
    }

    private fun readWakeStats(): WakeStats {
        val count = prefs.getInt(KEY_SUCCESSFUL_WAKES, 0)
        val fastestSec = prefs.getInt(KEY_FASTEST_SEC, -1).takeIf { it >= 0 }
        val fastestLabel = prefs.getString(KEY_FASTEST_LABEL, null)
        return WakeStats(count, fastestSec, fastestLabel)
    }

    companion object {
        private const val PREFS_NAME = "smart_alarm_security_prefs"
        private const val KEY_SALT = "bypass_salt"
        private const val KEY_HASH = "bypass_hash"
        private const val KEY_IS_DEFAULT = "bypass_is_default"
        private const val KEY_FAILED_ATTEMPTS = "lockout_failed_attempts"
        private const val KEY_LOCKED_UNTIL = "lockout_until_millis"
        private const val KEY_LOCKOUT_TIER = "lockout_tier"
        private const val KEY_SUCCESSFUL_WAKES = "stats_successful_wakes"
        private const val KEY_FASTEST_SEC = "stats_fastest_sec"
        private const val KEY_FASTEST_LABEL = "stats_fastest_label"
    }
}
