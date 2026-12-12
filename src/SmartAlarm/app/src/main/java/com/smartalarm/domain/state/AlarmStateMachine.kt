package com.smartalarm.domain.state

import com.smartalarm.domain.model.AlarmState

sealed interface AlarmEvent {
    data object Arm : AlarmEvent
    data object Disarm : AlarmEvent
    data object TriggerReached : AlarmEvent
    data class SnoozeRequested(val allowed: Boolean) : AlarmEvent
    data object SnoozeExpired : AlarmEvent
    data object StartChallenge : AlarmEvent
    data object ChallengeFailedOrCanceled : AlarmEvent
    data object OpenBypass : AlarmEvent
    data object CancelBypass : AlarmEvent
    data object ChallengeCompleted : AlarmEvent
    data object BypassAuthenticated : AlarmEvent
    data class Finalize(val isRecurring: Boolean) : AlarmEvent
}

/**
 * Pure state machine implementing the 7-state lifecycle defined in reqs/reqs.md.
 * Direct RINGING -> DISMISSED transitions are strictly prohibited (Spec 1.2.2 & 1.2.3).
 */
class AlarmStateMachine {
    fun transition(current: AlarmState, event: AlarmEvent): Result<AlarmState> {
        val next: AlarmState? = when (current) {
            AlarmState.DISABLED -> when (event) {
                AlarmEvent.Arm -> AlarmState.SCHEDULED
                else -> null
            }

            AlarmState.SCHEDULED -> when (event) {
                AlarmEvent.Disarm -> AlarmState.DISABLED
                AlarmEvent.TriggerReached -> AlarmState.RINGING
                else -> null
            }

            AlarmState.RINGING -> when (event) {
                is AlarmEvent.SnoozeRequested -> if (event.allowed) AlarmState.SNOOZED else null
                AlarmEvent.StartChallenge -> AlarmState.VERIFYING
                AlarmEvent.OpenBypass -> AlarmState.EMERGENCY_BYPASS
                else -> null
            }

            AlarmState.SNOOZED -> when (event) {
                AlarmEvent.SnoozeExpired -> AlarmState.RINGING
                AlarmEvent.Disarm -> AlarmState.DISABLED
                else -> null
            }

            AlarmState.VERIFYING -> when (event) {
                AlarmEvent.ChallengeFailedOrCanceled -> AlarmState.RINGING
                AlarmEvent.OpenBypass -> AlarmState.EMERGENCY_BYPASS
                AlarmEvent.ChallengeCompleted -> AlarmState.DISMISSED
                else -> null
            }

            AlarmState.EMERGENCY_BYPASS -> when (event) {
                AlarmEvent.CancelBypass -> AlarmState.RINGING
                AlarmEvent.BypassAuthenticated -> AlarmState.DISMISSED
                else -> null
            }

            AlarmState.DISMISSED -> when (event) {
                is AlarmEvent.Finalize -> if (event.isRecurring) AlarmState.SCHEDULED else AlarmState.DISABLED
                else -> null
            }
        }

        return if (next != null) {
            Result.success(next)
        } else {
            Result.failure(IllegalStateException("Illegal transition from $current on $event"))
        }
    }
}
