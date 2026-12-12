package com.smartalarm.domain.model

data class AudioHapticProfile(
    val ringtoneUri: String? = null,
    val volumePercent: Int = 85,
    val crescendoEnabled: Boolean = false,
    val vibrate: Boolean = true
) {
    init {
        require(volumePercent in 0..100) { "volumePercent must be 0..100" }
    }
}

data class SnoozePolicy(
    val enabled: Boolean = true,
    val durationMinutes: Int = 5,
    val maxCount: Int = 3
) {
    init {
        require(durationMinutes in 1..60) { "durationMinutes must be 1..60" }
        require(maxCount in 0..10) { "maxCount must be 0..10" }
    }
}
