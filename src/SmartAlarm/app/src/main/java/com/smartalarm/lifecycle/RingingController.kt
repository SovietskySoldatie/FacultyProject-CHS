package com.smartalarm.lifecycle

import com.smartalarm.domain.model.Alarm
import com.smartalarm.domain.model.AlarmState
import com.smartalarm.domain.model.BypassAttemptResult
import com.smartalarm.domain.model.BypassLockoutState
import com.smartalarm.domain.model.ChallengeConfig
import com.smartalarm.domain.model.ChallengeSessionState
import com.smartalarm.perception.ChallengeInput
import kotlinx.coroutines.flow.StateFlow

data class ActiveRingingSession(
    val alarm: Alarm,
    val alarmState: AlarmState,
    val snoozeCountUsed: Int,
    val activeChallengeConfig: ChallengeConfig,
    val activeChallengeLabel: String,
    val challengeState: ChallengeSessionState,
    val lockoutState: BypassLockoutState
)

/**
 * Primary extensibility contract for all operations allowed while an alarm is going off.
 */
interface RingingController {
    val activeSession: StateFlow<ActiveRingingSession?>
    suspend fun onAlarmTriggered(alarmId: String, isSnoozeReturn: Boolean = false)
    fun startChallenge()
    fun cancelChallenge()
    fun submitChallengeInput(input: ChallengeInput)
    suspend fun requestSnooze(): Boolean
    fun openEmergencyBypass()
    fun cancelEmergencyBypass()
    suspend fun submitEmergencyPassword(password: String): BypassAttemptResult
    fun refreshLockoutState()
}
