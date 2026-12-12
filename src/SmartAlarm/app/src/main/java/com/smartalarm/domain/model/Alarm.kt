package com.smartalarm.domain.model

import java.time.ZoneId
import java.util.Locale
import java.util.UUID

data class Alarm(
    val id: String = UUID.randomUUID().toString(),
    val hour: Int,
    val minute: Int,
    val label: String = "Smart Alarm",
    val isEnabled: Boolean = true,
    val daysOfWeek: Set<Int> = emptySet(), // 1 = Mon ... 7 = Sun (Empty = One-time)
    val isSpontaneousRandom: Boolean = true,
    val zoneId: String = ZoneId.systemDefault().id,
    val audioHaptic: AudioHapticProfile = AudioHapticProfile(),
    val snoozePolicy: SnoozePolicy = SnoozePolicy(),
    val challengeBinding: ChallengeBinding = ChallengeBinding.SpontaneousPool,
    val state: AlarmState = if (isEnabled) AlarmState.SCHEDULED else AlarmState.DISABLED,
    val extraOptions: Map<String, String> = emptyMap()
) {
    init {
        require(hour in 0..23) { "Hour must be in 0..23, was $hour" }
        require(minute in 0..59) { "Minute must be in 0..59, was $minute" }
    }

    val isRecurring: Boolean get() = daysOfWeek.isNotEmpty()

    val isArmed: Boolean
        get() = isEnabled && state != AlarmState.DISABLED && state != AlarmState.DISMISSED

    fun formattedTime(): String = String.format(Locale.US, "%02d:%02d", hour, minute)
}
