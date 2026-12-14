package com.smartalarm.lifecycle

import com.smartalarm.domain.model.Alarm
import com.smartalarm.domain.model.AlarmState
import com.smartalarm.domain.model.BypassAttemptResult
import com.smartalarm.domain.model.ChallengeBinding
import com.smartalarm.domain.model.ChallengeConfig
import com.smartalarm.domain.model.ChallengeSessionState
import com.smartalarm.domain.repository.AlarmRepository
import com.smartalarm.domain.repository.ChallengeCatalogRepository
import com.smartalarm.domain.repository.ChallengeRepository
import com.smartalarm.domain.service.AlarmScheduler
import com.smartalarm.domain.service.EmergencyBypassService
import com.smartalarm.domain.state.AlarmEvent
import com.smartalarm.domain.state.AlarmStateMachine
import com.smartalarm.perception.ChallengeEvaluator
import com.smartalarm.perception.ChallengeInput
import com.smartalarm.perception.ChallengeRegistry
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DefaultRingingController(
    private val alarmRepository: AlarmRepository,
    private val challengeRepository: ChallengeRepository,
    private val alarmScheduler: AlarmScheduler,
    private val stateMachine: AlarmStateMachine,
    private val challengeRegistry: ChallengeRegistry,
    private val challengeCatalog: ChallengeCatalogRepository,
    private val emergencyBypassService: EmergencyBypassService,
    private val hooks: List<RingingLifecycleHook>,
    private val onStopServiceRequested: () -> Unit,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate
) : RingingController {

    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    private val _activeSession = MutableStateFlow<ActiveRingingSession?>(null)
    override val activeSession: StateFlow<ActiveRingingSession?> = _activeSession.asStateFlow()

    private val snoozeCountsByAlarmId = mutableMapOf<String, Int>()
    private var activeEvaluator: ChallengeEvaluator? = null
    private var evaluatorJob: Job? = null
    private var challengeStartedAtMillis: Long? = null

    override suspend fun onAlarmTriggered(alarmId: String, isSnoozeReturn: Boolean) {
        val alarm = alarmRepository.getAlarmById(alarmId) ?: return
        val currentState = when {
            isSnoozeReturn && alarm.state == AlarmState.SNOOZED -> AlarmState.SNOOZED
            alarm.state == AlarmState.DISABLED -> {
                stateMachine.transition(AlarmState.DISABLED, AlarmEvent.Arm)
                    .getOrDefault(AlarmState.SCHEDULED)
            }
            alarm.state == AlarmState.RINGING -> AlarmState.SCHEDULED
            else -> alarm.state
        }

        val triggerEvent = if (currentState == AlarmState.SNOOZED) {
            AlarmEvent.SnoozeExpired
        } else {
            AlarmEvent.TriggerReached
        }

        val ringingState = stateMachine.transition(currentState, triggerEvent)
            .getOrDefault(AlarmState.RINGING)

        if (!isSnoozeReturn) {
            snoozeCountsByAlarmId[alarmId] = 0
        }

        releaseEvaluator()
        challengeStartedAtMillis = null
        alarmRepository.updateAlarmState(alarmId, ringingState)

        val (resolvedConfig, resolvedLabel) = resolveChallengeForAlarm(alarm)
        val updatedAlarm = alarm.copy(state = ringingState, isEnabled = true)

        _activeSession.value = ActiveRingingSession(
            alarm = updatedAlarm,
            alarmState = ringingState,
            snoozeCountUsed = snoozeCountsByAlarmId[alarmId] ?: 0,
            activeChallengeConfig = resolvedConfig,
            activeChallengeLabel = resolvedLabel,
            challengeState = ChallengeSessionState.Idle,
            lockoutState = emergencyBypassService.getLockoutState()
        )
        hooks.forEach { it.onRingingStarted(updatedAlarm) }
    }

    override fun startChallenge() {
        val session = _activeSession.value ?: return
        val nextState = stateMachine.transition(session.alarmState, AlarmEvent.StartChallenge)
            .getOrNull() ?: return

        releaseEvaluator()
        val plugin = challengeRegistry.getPlugin(session.activeChallengeConfig.type)
        val evaluator = plugin.createEvaluator(session.activeChallengeConfig, challengeCatalog)
        activeEvaluator = evaluator
        challengeStartedAtMillis = System.currentTimeMillis()
        evaluator.start()

        _activeSession.value = session.copy(
            alarmState = nextState,
            challengeState = evaluator.state.value
        )
        scope.launch { alarmRepository.updateAlarmState(session.alarm.id, nextState) }
        hooks.forEach { it.onChallengeStarted(session.alarm, session.activeChallengeConfig) }

        evaluatorJob = scope.launch {
            evaluator.state.collect { evalState ->
                val cur = _activeSession.value ?: return@collect
                _activeSession.value = cur.copy(challengeState = evalState)
                if (evalState is ChallengeSessionState.Succeeded && cur.alarmState == AlarmState.VERIFYING) {
                    completeDismissal(viaEmergencyBypass = false)
                }
            }
        }
    }

    override fun cancelChallenge() {
        val session = _activeSession.value ?: return
        val nextState = stateMachine.transition(session.alarmState, AlarmEvent.ChallengeFailedOrCanceled)
            .getOrNull() ?: return

        releaseEvaluator()
        _activeSession.value = session.copy(
            alarmState = nextState,
            challengeState = ChallengeSessionState.Idle
        )
        scope.launch { alarmRepository.updateAlarmState(session.alarm.id, nextState) }
    }

    override fun submitChallengeInput(input: ChallengeInput) {
        activeEvaluator?.processInput(input)
    }

    override suspend fun requestSnooze(): Boolean {
        val session = _activeSession.value ?: return false
        val policy = session.alarm.snoozePolicy
        val used = snoozeCountsByAlarmId[session.alarm.id] ?: 0
        val allowed = policy.enabled && used < policy.maxCount

        val nextState = stateMachine.transition(
            session.alarmState,
            AlarmEvent.SnoozeRequested(allowed = allowed)
        ).getOrNull() ?: return false

        releaseEvaluator()
        snoozeCountsByAlarmId[session.alarm.id] = used + 1
        val snoozeUntilMillis = System.currentTimeMillis() + policy.durationMinutes * 60_000L

        alarmRepository.updateAlarmState(session.alarm.id, nextState)
        alarmScheduler.scheduleSnooze(session.alarm.id, snoozeUntilMillis)
        hooks.forEach { it.onSnoozed(session.alarm, snoozeUntilMillis) }

        _activeSession.value = null
        onStopServiceRequested()
        return true
    }

    override fun openEmergencyBypass() {
        val session = _activeSession.value ?: return
        val nextState = stateMachine.transition(session.alarmState, AlarmEvent.OpenBypass)
            .getOrNull() ?: return

        _activeSession.value = session.copy(
            alarmState = nextState,
            lockoutState = emergencyBypassService.getLockoutState()
        )
        scope.launch { alarmRepository.updateAlarmState(session.alarm.id, nextState) }
    }

    override fun cancelEmergencyBypass() {
        val session = _activeSession.value ?: return
        val nextState = stateMachine.transition(session.alarmState, AlarmEvent.CancelBypass)
            .getOrNull() ?: return

        releaseEvaluator()
        _activeSession.value = session.copy(
            alarmState = nextState,
            challengeState = ChallengeSessionState.Idle,
            lockoutState = emergencyBypassService.getLockoutState()
        )
        scope.launch { alarmRepository.updateAlarmState(session.alarm.id, nextState) }
    }

    override suspend fun submitEmergencyPassword(password: String): BypassAttemptResult {
        val session = _activeSession.value ?: return BypassAttemptResult.InvalidPassword(0)
        val result = emergencyBypassService.verifyAttempt(password)
        _activeSession.value = session.copy(lockoutState = emergencyBypassService.getLockoutState())

        if (result is BypassAttemptResult.Authenticated) {
            completeDismissal(viaEmergencyBypass = true)
        }
        return result
    }

    override fun refreshLockoutState() {
        val session = _activeSession.value ?: return
        _activeSession.value = session.copy(lockoutState = emergencyBypassService.getLockoutState())
    }

    private suspend fun resolveChallengeForAlarm(alarm: Alarm): Pair<ChallengeConfig, String> {
        return when (val binding = alarm.challengeBinding) {
            ChallengeBinding.SpontaneousPool -> {
                val picked = challengeRepository.getRandomActiveChallenge()
                if (picked != null) {
                    picked.toConfig() to "Spontaneous · ${picked.title}"
                } else {
                    val fallback = challengeRegistry.defaultConfig()
                    fallback to challengeRegistry.summarizeConfig(fallback)
                }
            }
            is ChallengeBinding.Single -> {
                binding.config to challengeRegistry.summarizeConfig(binding.config)
            }
            is ChallengeBinding.Composite -> {
                val first = binding.steps.firstOrNull() ?: challengeRegistry.defaultConfig()
                first to challengeRegistry.summarizeConfig(first)
            }
        }
    }

    private suspend fun completeDismissal(viaEmergencyBypass: Boolean) {
        val session = _activeSession.value ?: return
        val dismissEvent = if (viaEmergencyBypass) {
            AlarmEvent.BypassAuthenticated
        } else {
            AlarmEvent.ChallengeCompleted
        }
        val dismissedState = stateMachine.transition(session.alarmState, dismissEvent)
            .getOrNull() ?: return

        val elapsedSec = challengeStartedAtMillis?.let { started ->
            ((System.currentTimeMillis() - started) / 1000L).toInt().coerceAtLeast(1)
        }

        releaseEvaluator()
        snoozeCountsByAlarmId.remove(session.alarm.id)

        val finalState = stateMachine.transition(
            dismissedState,
            AlarmEvent.Finalize(isRecurring = session.alarm.isRecurring)
        ).getOrDefault(AlarmState.DISABLED)

        alarmRepository.updateAlarmState(session.alarm.id, finalState)
        if (finalState == AlarmState.SCHEDULED) {
            alarmScheduler.schedule(session.alarm.copy(state = finalState, isEnabled = true))
        } else {
            alarmScheduler.cancel(session.alarm.id)
        }

        hooks.forEach {
            it.onDismissed(
                alarm = session.alarm,
                viaEmergencyBypass = viaEmergencyBypass,
                challengeDurationSec = elapsedSec,
                challengeLabel = session.activeChallengeLabel
            )
        }
        _activeSession.value = null
        onStopServiceRequested()
    }

    private fun releaseEvaluator() {
        evaluatorJob?.cancel()
        evaluatorJob = null
        activeEvaluator?.release()
        activeEvaluator = null
    }
}
