package com.smartalarm.domain.service

import com.smartalarm.domain.model.BypassAttemptResult
import com.smartalarm.domain.model.BypassLockoutState
import com.smartalarm.domain.model.PasswordValidationResult
import com.smartalarm.domain.repository.SecurityPreferencesRepository
import com.smartalarm.domain.repository.StoredPasswordRecord
import java.security.MessageDigest
import java.security.SecureRandom

interface EmergencyBypassService {
    fun hasPasswordConfigured(): Boolean
    fun isUsingDefaultPassword(): Boolean
    fun validatePasswordComplexity(password: String): PasswordValidationResult
    fun setMasterPassword(newPassword: String, isDefault: Boolean = false): PasswordValidationResult
    fun getLockoutState(): BypassLockoutState
    fun verifyAttempt(password: String): BypassAttemptResult
    fun resetLockout()
}

/**
 * Implements Spec 5.1 & 5.2:
 * - Password complexity: >= 8 chars, uppercase, lowercase, digit, special character.
 * - Salted SHA-256 verification.
 * - Progressive lockout after 3 consecutive failures: 15s -> 30s -> 60s.
 */
class DefaultEmergencyBypassService(
    private val repository: SecurityPreferencesRepository,
    private val clockMillis: () -> Long = System::currentTimeMillis
) : EmergencyBypassService {

    override fun hasPasswordConfigured(): Boolean = repository.getPasswordRecord() != null

    override fun isUsingDefaultPassword(): Boolean =
        repository.getPasswordRecord()?.isDefaultPassword == true

    override fun validatePasswordComplexity(password: String): PasswordValidationResult {
        val errors = mutableListOf<String>()
        if (password.length < MIN_PASSWORD_LENGTH) {
            errors.add("Must be at least $MIN_PASSWORD_LENGTH characters long.")
        }
        if (!password.any { it.isUpperCase() }) {
            errors.add("Must include at least one uppercase letter.")
        }
        if (!password.any { it.isLowerCase() }) {
            errors.add("Must include at least one lowercase letter.")
        }
        if (!password.any { it.isDigit() }) {
            errors.add("Must include at least one digit.")
        }
        if (!password.any { !it.isLetterOrDigit() }) {
            errors.add("Must include at least one special character.")
        }
        return PasswordValidationResult(isValid = errors.isEmpty(), errors = errors)
    }

    override fun setMasterPassword(newPassword: String, isDefault: Boolean): PasswordValidationResult {
        val validation = validatePasswordComplexity(newPassword)
        if (!validation.isValid) return validation

        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltHex = saltBytes.toHex()
        val hashHex = sha256Hex(saltHex, newPassword)
        repository.savePasswordRecord(
            StoredPasswordRecord(
                saltHex = saltHex,
                hashHex = hashHex,
                isDefaultPassword = isDefault
            )
        )
        resetLockout()
        return validation
    }

    override fun getLockoutState(): BypassLockoutState = repository.getLockoutState()

    override fun verifyAttempt(password: String): BypassAttemptResult {
        val now = clockMillis()
        val currentLockout = repository.getLockoutState()

        if (currentLockout.isLocked(now)) {
            return BypassAttemptResult.LockedOut(currentLockout.remainingSeconds(now))
        }

        val record = repository.getPasswordRecord()
            ?: return BypassAttemptResult.InvalidPassword(attemptsRemaining = 0)

        val candidateHash = sha256Hex(record.saltHex, password)
        if (MessageDigest.isEqual(candidateHash.toByteArray(), record.hashHex.toByteArray())) {
            resetLockout()
            return BypassAttemptResult.Authenticated
        }

        val nextFailed = currentLockout.failedAttempts + 1
        return if (nextFailed >= MAX_ATTEMPTS_BEFORE_LOCKOUT) {
            val nextTier = (currentLockout.lockoutTier + 1).coerceAtMost(LOCKOUT_DURATIONS_SEC.size)
            val durationSec = LOCKOUT_DURATIONS_SEC[nextTier - 1]
            val lockedUntil = now + durationSec * 1000L
            repository.saveLockoutState(
                BypassLockoutState(
                    failedAttempts = 0,
                    lockedUntilEpochMillis = lockedUntil,
                    lockoutTier = nextTier
                )
            )
            BypassAttemptResult.LockedOut(remainingSeconds = durationSec)
        } else {
            repository.saveLockoutState(
                currentLockout.copy(
                    failedAttempts = nextFailed,
                    lockedUntilEpochMillis = 0L
                )
            )
            BypassAttemptResult.InvalidPassword(
                attemptsRemaining = MAX_ATTEMPTS_BEFORE_LOCKOUT - nextFailed
            )
        }
    }

    override fun resetLockout() {
        repository.saveLockoutState(BypassLockoutState())
    }

    private fun sha256Hex(saltHex: String, password: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(saltHex.toByteArray(Charsets.UTF_8))
        digest.update(":".toByteArray(Charsets.UTF_8))
        digest.update(password.toByteArray(Charsets.UTF_8))
        return digest.digest().toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    companion object {
        const val MIN_PASSWORD_LENGTH = 8
        const val MAX_ATTEMPTS_BEFORE_LOCKOUT = 3
        const val DEFAULT_PROTOTYPE_PASSWORD = "WakeUp!2026"
        val LOCKOUT_DURATIONS_SEC = listOf(15L, 30L, 60L)
    }
}
