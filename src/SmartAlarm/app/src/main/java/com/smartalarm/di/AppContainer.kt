package com.smartalarm.di

import android.content.Context
import com.smartalarm.data.local.AlarmDatabaseHelper
import com.smartalarm.data.repository.PrefsSecurityRepository
import com.smartalarm.data.repository.SqliteAlarmRepository
import com.smartalarm.data.repository.SqliteChallengeRepository
import com.smartalarm.domain.repository.AlarmRepository
import com.smartalarm.domain.repository.ChallengeCatalogRepository
import com.smartalarm.domain.repository.ChallengeRepository
import com.smartalarm.domain.service.AlarmScheduler
import com.smartalarm.domain.service.AlarmValidator
import com.smartalarm.domain.service.DefaultEmergencyBypassService
import com.smartalarm.domain.service.EmergencyBypassService
import com.smartalarm.domain.state.AlarmStateMachine
import com.smartalarm.hal.AudioAlertDriver
import com.smartalarm.hal.HapticDriver
import com.smartalarm.hal.WakeLockDriver
import com.smartalarm.hal.android.AndroidAudioAlertDriver
import com.smartalarm.hal.android.AndroidHapticDriver
import com.smartalarm.hal.android.AndroidWakeLockDriver
import com.smartalarm.lifecycle.AlarmRingingService
import com.smartalarm.lifecycle.AndroidAlarmScheduler
import com.smartalarm.lifecycle.AudioHapticRingingHook
import com.smartalarm.lifecycle.DefaultRingingController
import com.smartalarm.lifecycle.RingingController
import com.smartalarm.lifecycle.RingingLifecycleHook
import com.smartalarm.lifecycle.WakeStatsRingingHook
import com.smartalarm.perception.ChallengeRegistry
import com.smartalarm.perception.catalog.FixedChallengeCatalog
import com.smartalarm.perception.impl.ArithmeticChallengePlugin
import com.smartalarm.perception.impl.CognitivePuzzleChallengePlugin
import com.smartalarm.perception.impl.OpticalCodeStubPlugin
import com.smartalarm.perception.impl.PhysicalMotionStubPlugin
import com.smartalarm.perception.impl.TextTranscriptionChallengePlugin
import com.smartalarm.perception.impl.VlmObjectScanStubPlugin

/**
 * Manual DI container wiring all interfaces to their MVP implementations.
 * Register new ChallengePlugins or RingingLifecycleHooks here.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val dbHelper = AlarmDatabaseHelper(appContext)
    val alarmRepository: AlarmRepository = SqliteAlarmRepository(dbHelper)
    val challengeRepository: ChallengeRepository = SqliteChallengeRepository(dbHelper)
    val challengeCatalog: ChallengeCatalogRepository = FixedChallengeCatalog()
    val securityRepository: PrefsSecurityRepository = PrefsSecurityRepository(appContext)

    val emergencyBypassService: EmergencyBypassService =
        DefaultEmergencyBypassService(securityRepository).also { service ->
            if (!service.hasPasswordConfigured()) {
                service.setMasterPassword(
                    DefaultEmergencyBypassService.DEFAULT_PROTOTYPE_PASSWORD,
                    isDefault = true
                )
            }
        }

    val challengeRegistry: ChallengeRegistry = ChallengeRegistry(
        plugins = listOf(
            ArithmeticChallengePlugin(),
            TextTranscriptionChallengePlugin(),
            CognitivePuzzleChallengePlugin(),
            VlmObjectScanStubPlugin(),
            OpticalCodeStubPlugin(),
            PhysicalMotionStubPlugin()
        ),
        catalog = challengeCatalog
    )

    val stateMachine: AlarmStateMachine = AlarmStateMachine()

    val alarmValidator: AlarmValidator = AlarmValidator(
        challengeConfigValidator = { config -> challengeRegistry.validateConfig(config) },
        activePoolChecker = { challengeRepository.getRandomActiveChallenge() != null },
        bypassService = emergencyBypassService
    )

    val alarmScheduler: AlarmScheduler = AndroidAlarmScheduler(appContext)

    val audioAlertDriver: AudioAlertDriver = AndroidAudioAlertDriver(appContext)
    val hapticDriver: HapticDriver = AndroidHapticDriver(appContext)
    val wakeLockDriver: WakeLockDriver = AndroidWakeLockDriver(appContext)

    private val ringingHooks: List<RingingLifecycleHook> = listOf(
        AudioHapticRingingHook(audioAlertDriver, hapticDriver, wakeLockDriver),
        WakeStatsRingingHook(securityRepository)
    )

    val ringingController: RingingController = DefaultRingingController(
        alarmRepository = alarmRepository,
        challengeRepository = challengeRepository,
        alarmScheduler = alarmScheduler,
        stateMachine = stateMachine,
        challengeRegistry = challengeRegistry,
        challengeCatalog = challengeCatalog,
        emergencyBypassService = emergencyBypassService,
        hooks = ringingHooks,
        onStopServiceRequested = { AlarmRingingService.stop(appContext) }
    )
}
