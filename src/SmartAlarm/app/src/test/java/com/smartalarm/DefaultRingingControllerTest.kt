package com.smartalarm

import com.smartalarm.domain.model.Alarm
import com.smartalarm.domain.model.AlarmState
import com.smartalarm.domain.model.BypassAttemptResult
import com.smartalarm.domain.model.BypassLockoutState
import com.smartalarm.domain.model.Challenge
import com.smartalarm.domain.model.ChallengeBinding
import com.smartalarm.domain.model.ChallengeConfig
import com.smartalarm.domain.model.ChallengeType
import com.smartalarm.domain.model.SnoozePolicy
import com.smartalarm.domain.repository.AlarmRepository
import com.smartalarm.domain.repository.ChallengeRepository
import com.smartalarm.domain.repository.SecurityPreferencesRepository
import com.smartalarm.domain.repository.StoredPasswordRecord
import com.smartalarm.domain.service.AlarmScheduler
import com.smartalarm.domain.service.DefaultEmergencyBypassService
import com.smartalarm.domain.state.AlarmStateMachine
import com.smartalarm.lifecycle.DefaultRingingController
import com.smartalarm.lifecycle.RingingLifecycleHook
import com.smartalarm.perception.ChallengeInput
import com.smartalarm.perception.ChallengeRegistry
import com.smartalarm.perception.catalog.FixedChallengeCatalog
import com.smartalarm.perception.impl.ArithmeticChallengePlugin
import com.smartalarm.perception.impl.CognitivePuzzleChallengePlugin
import com.smartalarm.perception.impl.OpticalCodeStubPlugin
import com.smartalarm.perception.impl.PhysicalMotionStubPlugin
import com.smartalarm.perception.impl.TextTranscriptionChallengePlugin
import com.smartalarm.perception.impl.VlmObjectScanStubPlugin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultRingingControllerTest {

    private class FakeAlarmRepo(initial: List<Alarm>) : AlarmRepository {
        private val map = initial.associateBy { it.id }.toMutableMap()
        private val flow = MutableStateFlow(map.values.toList())
        override suspend fun createAlarm(alarm: Alarm) { map[alarm.id] = alarm; flow.value = map.values.toList() }
        override fun getAllAlarms(): Flow<List<Alarm>> = flow
        override suspend fun getAllAlarmsSnapshot(): List<Alarm> = map.values.toList()
        override suspend fun getAlarmById(id: String): Alarm? = map[id]
        override suspend fun updateAlarm(alarm: Alarm) { map[alarm.id] = alarm; flow.value = map.values.toList() }
        override suspend fun toggleAlarmState(id: String, isEnabled: Boolean) {
            val st = if (isEnabled) AlarmState.SCHEDULED else AlarmState.DISABLED
            map[id]?.let { map[id] = it.copy(isEnabled = isEnabled, state = st) }
            flow.value = map.values.toList()
        }
        override suspend fun updateAlarmState(id: String, state: AlarmState) {
            val en = state != AlarmState.DISABLED && state != AlarmState.DISMISSED
            map[id]?.let { map[id] = it.copy(isEnabled = en, state = state) }
            flow.value = map.values.toList()
        }
        override suspend fun deleteAlarm(id: String) { map.remove(id); flow.value = map.values.toList() }
    }

    private class FakeChallengeRepo(private val pool: List<Challenge>) : ChallengeRepository {
        override fun getAllChallenges(): Flow<List<Challenge>> = MutableStateFlow(pool)
        override suspend fun toggleChallengeActive(id: String, isActive: Boolean) = Unit
        override suspend fun getRandomActiveChallenge(): Challenge? = pool.firstOrNull { it.isActiveInPool }
    }

    private class FakeScheduler : AlarmScheduler {
        var scheduledCount = 0
        var snoozeScheduledCount = 0
        var canceledCount = 0
        override fun schedule(alarm: Alarm): Long { scheduledCount++; return 0L }
        override fun scheduleSnooze(alarmId: String, triggerAtMillis: Long) { snoozeScheduledCount++ }
        override fun scheduleTestInSeconds(alarmId: String, seconds: Int): Long = 0L
        override fun cancel(alarmId: String) { canceledCount++ }
        override fun canScheduleExactAlarms(): Boolean = true
    }

    private class FakeSecurityRepo : SecurityPreferencesRepository {
        private var record: StoredPasswordRecord? = null
        private var lockout = BypassLockoutState()
        override fun getPasswordRecord(): StoredPasswordRecord? = record
        override fun savePasswordRecord(record: StoredPasswordRecord) { this.record = record }
        override fun getLockoutState(): BypassLockoutState = lockout
        override fun saveLockoutState(state: BypassLockoutState) { lockout = state }
    }

    private fun buildController(
        alarms: List<Alarm>,
        pool: List<Challenge>,
        events: MutableList<String>
    ): Triple<DefaultRingingController, FakeAlarmRepo, FakeScheduler> {
        val repo = FakeAlarmRepo(alarms)
        val challengeRepo = FakeChallengeRepo(pool)
        val scheduler = FakeScheduler()
        val catalog = FixedChallengeCatalog()
        val registry = ChallengeRegistry(
            listOf(
                ArithmeticChallengePlugin(),
                TextTranscriptionChallengePlugin(),
                CognitivePuzzleChallengePlugin(),
                VlmObjectScanStubPlugin(),
                OpticalCodeStubPlugin(),
                PhysicalMotionStubPlugin()
            ),
            catalog
        )
        val bypass = DefaultEmergencyBypassService(FakeSecurityRepo()).apply {
            setMasterPassword("WakeUp!2026", isDefault = true)
        }
        val hook = object : RingingLifecycleHook {
            override fun onRingingStarted(alarm: Alarm) { events.add("ringing_started") }
            override fun onChallengeStarted(alarm: Alarm, config: ChallengeConfig) { events.add("challenge_started") }
            override fun onSnoozed(alarm: Alarm, snoozeUntilMillis: Long) { events.add("snoozed") }
            override fun onDismissed(
                alarm: Alarm,
                viaEmergencyBypass: Boolean,
                challengeDurationSec: Int?,
                challengeLabel: String?
            ) {
                events.add("dismissed_bypass_$viaEmergencyBypass")
            }
        }
        val controller = DefaultRingingController(
            alarmRepository = repo,
            challengeRepository = challengeRepo,
            alarmScheduler = scheduler,
            stateMachine = AlarmStateMachine(),
            challengeRegistry = registry,
            challengeCatalog = catalog,
            emergencyBypassService = bypass,
            hooks = listOf(hook),
            onStopServiceRequested = { events.add("service_stopped") },
            dispatcher = Dispatchers.Unconfined
        )
        return Triple(controller, repo, scheduler)
    }

    @Test
    fun `spontaneous alarm picks active pool challenge and dismisses one-time alarm`() = runBlocking {
        val alarm = Alarm(
            id = "a1",
            hour = 7,
            minute = 30,
            daysOfWeek = emptySet(),
            challengeBinding = ChallengeBinding.SpontaneousPool,
            state = AlarmState.SCHEDULED
        )
        val pool = listOf(
            Challenge(
                id = "pool_coffee",
                title = "Coffee Mug",
                type = ChallengeType.VLM_OBJECT_SCAN,
                isActiveInPool = true,
                catalogItemId = "vlm_coffee_mug"
            )
        )
        val events = mutableListOf<String>()
        val (controller, repo, _) = buildController(listOf(alarm), pool, events)

        controller.onAlarmTriggered("a1")
        assertEquals(AlarmState.RINGING, controller.activeSession.value?.alarmState)
        assertEquals("Spontaneous · Coffee Mug", controller.activeSession.value?.activeChallengeLabel)

        controller.startChallenge()
        assertEquals(AlarmState.VERIFYING, controller.activeSession.value?.alarmState)

        controller.submitChallengeInput(ChallengeInput.SimulatedMatch(true))

        assertNull(controller.activeSession.value)
        assertEquals(AlarmState.DISABLED, repo.getAlarmById("a1")?.state)
        assertTrue(events.containsAll(listOf("ringing_started", "challenge_started", "dismissed_bypass_false", "service_stopped")))
    }

    @Test
    fun `snooze enforces maxCount and emergency bypass reschedules recurring alarm`() = runBlocking {
        val recurring = Alarm(
            id = "a2",
            hour = 8,
            minute = 0,
            daysOfWeek = setOf(1, 2, 3, 4, 5),
            snoozePolicy = SnoozePolicy(enabled = true, durationMinutes = 5, maxCount = 1),
            challengeBinding = ChallengeBinding.Single(
                ChallengeConfig(type = ChallengeType.ARITHMETIC, parameters = mapOf("difficulty" to "EASY", "count" to "1"))
            ),
            state = AlarmState.SCHEDULED
        )
        val events = mutableListOf<String>()
        val (controller, repo, scheduler) = buildController(listOf(recurring), emptyList(), events)

        controller.onAlarmTriggered("a2")
        assertTrue(controller.requestSnooze())
        assertEquals(1, scheduler.snoozeScheduledCount)
        assertEquals(AlarmState.SNOOZED, repo.getAlarmById("a2")?.state)

        // Second snooze rejected after returning from first snooze
        controller.onAlarmTriggered("a2", isSnoozeReturn = true)
        assertFalse(controller.requestSnooze())
        assertNotNull(controller.activeSession.value)

        // Emergency bypass dismisses and reschedules recurring alarm
        controller.openEmergencyBypass()
        assertEquals(BypassAttemptResult.Authenticated, controller.submitEmergencyPassword("WakeUp!2026"))
        assertNull(controller.activeSession.value)
        assertEquals(AlarmState.SCHEDULED, repo.getAlarmById("a2")?.state)
        assertEquals(1, scheduler.scheduledCount)
        assertTrue(events.contains("dismissed_bypass_true"))
    }
}
