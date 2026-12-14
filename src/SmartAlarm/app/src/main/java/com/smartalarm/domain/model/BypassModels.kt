package com.smartalarm.domain.model

data class BypassLockoutState(
    val failedAttempts: Int = 0,
    val lockedUntilEpochMillis: Long = 0L,
    val lockoutTier: Int = 0
) {
    fun isLocked(nowMillis: Long): Boolean = lockedUntilEpochMillis > nowMillis

    fun remainingSeconds(nowMillis: Long): Long {
        val diff = lockedUntilEpochMillis - nowMillis
        return if (diff <= 0L) 0L else (diff + 999L) / 1000L
    }
}

sealed interface BypassAttemptResult {
    data object Authenticated : BypassAttemptResult
    data class InvalidPassword(val attemptsRemaining: Int) : BypassAttemptResult
    data class LockedOut(val remainingSeconds: Long) : BypassAttemptResult
}

data class PasswordValidationResult(
    val isValid: Boolean,
    val errors: List<String>
)
