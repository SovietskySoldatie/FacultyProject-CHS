package com.smartalarm.lifecycle

import com.smartalarm.data.repository.PrefsSecurityRepository
import com.smartalarm.domain.model.Alarm
import com.smartalarm.domain.model.ChallengeConfig
import com.smartalarm.hal.AudioAlertDriver
import com.smartalarm.hal.HapticDriver
import com.smartalarm.hal.WakeLockDriver

/**
 * Extensibility hook for side effects executed during an active alarm session.
 * Future hooks (flashlight strobe, screen brightness ramp, telemetry) can
 * implement this interface and register in AppContainer.
 */
interface RingingLifecycleHook {
    fun onRingingStarted(alarm: Alarm) {}
    fun onChallengeStarted(alarm: Alarm, config: ChallengeConfig) {}
    fun onSnoozed(alarm: Alarm, snoozeUntilMillis: Long) {}
    fun onDismissed(
        alarm: Alarm,
        viaEmergencyBypass: Boolean,
        challengeDurationSec: Int? = null,
        challengeLabel: String? = null
    ) {}
}

class AudioHapticRingingHook(
    private val audioDriver: AudioAlertDriver,
    private val hapticDriver: HapticDriver,
    private val wakeLockDriver: WakeLockDriver
) : RingingLifecycleHook {

    override fun onRingingStarted(alarm: Alarm) {
        wakeLockDriver.acquire()
        audioDriver.startAlert(alarm.audioHaptic)
        if (alarm.audioHaptic.vibrate) {
            hapticDriver.startRepeatingVibration()
        }
    }

    override fun onSnoozed(alarm: Alarm, snoozeUntilMillis: Long) {
        stopOutputs()
    }

    override fun onDismissed(
        alarm: Alarm,
        viaEmergencyBypass: Boolean,
        challengeDurationSec: Int?,
        challengeLabel: String?
    ) {
        stopOutputs()
    }

    private fun stopOutputs() {
        audioDriver.stopAlert()
        hapticDriver.stopVibration()
        wakeLockDriver.release()
    }
}

class WakeStatsRingingHook(
    private val securityRepo: PrefsSecurityRepository
) : RingingLifecycleHook {
    override fun onDismissed(
        alarm: Alarm,
        viaEmergencyBypass: Boolean,
        challengeDurationSec: Int?,
        challengeLabel: String?
    ) {
        if (!viaEmergencyBypass) {
            securityRepo.recordSuccessfulWake(challengeDurationSec, challengeLabel)
        }
    }
}
