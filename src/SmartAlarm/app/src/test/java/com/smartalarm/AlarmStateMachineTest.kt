package com.smartalarm

import com.smartalarm.domain.model.AlarmState
import com.smartalarm.domain.state.AlarmEvent
import com.smartalarm.domain.state.AlarmStateMachine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmStateMachineTest {

    private val sm = AlarmStateMachine()

    @Test
    fun `standard challenge dismissal lifecycle succeeds`() {
        var state = AlarmState.DISABLED
        state = sm.transition(state, AlarmEvent.Arm).getOrThrow()
        assertEquals(AlarmState.SCHEDULED, state)

        state = sm.transition(state, AlarmEvent.TriggerReached).getOrThrow()
        assertEquals(AlarmState.RINGING, state)

        state = sm.transition(state, AlarmEvent.StartChallenge).getOrThrow()
        assertEquals(AlarmState.VERIFYING, state)

        state = sm.transition(state, AlarmEvent.ChallengeCompleted).getOrThrow()
        assertEquals(AlarmState.DISMISSED, state)

        assertEquals(
            AlarmState.SCHEDULED,
            sm.transition(state, AlarmEvent.Finalize(isRecurring = true)).getOrThrow()
        )
        assertEquals(
            AlarmState.DISABLED,
            sm.transition(state, AlarmEvent.Finalize(isRecurring = false)).getOrThrow()
        )
    }

    @Test
    fun `direct dismissal from RINGING is strictly rejected`() {
        assertTrue(sm.transition(AlarmState.RINGING, AlarmEvent.ChallengeCompleted).isFailure)
        assertTrue(sm.transition(AlarmState.RINGING, AlarmEvent.BypassAuthenticated).isFailure)
        assertTrue(sm.transition(AlarmState.RINGING, AlarmEvent.Disarm).isFailure)
    }

    @Test
    fun `snooze respects allowed flag and re-enters RINGING`() {
        assertTrue(sm.transition(AlarmState.RINGING, AlarmEvent.SnoozeRequested(allowed = false)).isFailure)
        val snoozed = sm.transition(AlarmState.RINGING, AlarmEvent.SnoozeRequested(allowed = true)).getOrThrow()
        assertEquals(AlarmState.SNOOZED, snoozed)
        assertEquals(AlarmState.RINGING, sm.transition(snoozed, AlarmEvent.SnoozeExpired).getOrThrow())
    }

    @Test
    fun `emergency bypass reachable from RINGING and VERIFYING`() {
        val fromRinging = sm.transition(AlarmState.RINGING, AlarmEvent.OpenBypass).getOrThrow()
        assertEquals(AlarmState.EMERGENCY_BYPASS, fromRinging)
        assertEquals(AlarmState.RINGING, sm.transition(fromRinging, AlarmEvent.CancelBypass).getOrThrow())

        val fromVerifying = sm.transition(AlarmState.VERIFYING, AlarmEvent.OpenBypass).getOrThrow()
        assertEquals(AlarmState.EMERGENCY_BYPASS, fromVerifying)
        assertEquals(AlarmState.DISMISSED, sm.transition(fromVerifying, AlarmEvent.BypassAuthenticated).getOrThrow())
    }
}
