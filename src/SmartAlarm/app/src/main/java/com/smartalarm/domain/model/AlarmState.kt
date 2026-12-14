package com.smartalarm.domain.model

enum class AlarmState {
    DISABLED,
    SCHEDULED,
    RINGING,
    SNOOZED,
    VERIFYING,
    EMERGENCY_BYPASS,
    DISMISSED
}
