package com.smartalarm.domain.service

import com.smartalarm.domain.model.Alarm
import com.smartalarm.domain.model.ChallengeBinding
import com.smartalarm.domain.model.ChallengeConfig
import com.smartalarm.domain.model.ValidationResult

fun interface ChallengeConfigValidator {
    fun validate(config: ChallengeConfig): ValidationResult
}

fun interface ActivePoolChecker {
    suspend fun hasActivePoolChallenge(): Boolean
}

/**
 * Implements Spec 4.2.2 pre-arming validation: ensures every scheduled alarm has
 * reachable dismissal criteria (either active pool or valid explicit challenge)
 * and an active emergency bypass mechanism.
 */
class AlarmValidator(
    private val challengeConfigValidator: ChallengeConfigValidator,
    private val activePoolChecker: ActivePoolChecker,
    private val bypassService: EmergencyBypassService
) {
    suspend fun validateForSave(alarm: Alarm): ValidationResult {
        val reasons = mutableListOf<String>()
        when (val binding = alarm.challengeBinding) {
            ChallengeBinding.SpontaneousPool -> {
                if (!activePoolChecker.hasActivePoolChallenge()) {
                    reasons.add("Enable at least one challenge in Profile -> Challenge Pool, or pick a specific challenge.")
                }
            }
            is ChallengeBinding.Single -> {
                val res = challengeConfigValidator.validate(binding.config)
                if (res is ValidationResult.Invalid) reasons.addAll(res.reasons)
            }
            is ChallengeBinding.Composite -> {
                if (binding.steps.isEmpty()) {
                    reasons.add("Composite challenge binding requires at least one step.")
                } else {
                    binding.steps.forEach { cfg ->
                        val res = challengeConfigValidator.validate(cfg)
                        if (res is ValidationResult.Invalid) reasons.addAll(res.reasons)
                    }
                }
            }
        }
        return if (reasons.isEmpty()) ValidationResult.Valid else ValidationResult.Invalid(reasons)
    }

    suspend fun validateForArming(alarm: Alarm): ValidationResult {
        val reasons = mutableListOf<String>()
        val saveValidation = validateForSave(alarm)
        if (saveValidation is ValidationResult.Invalid) {
            reasons.addAll(saveValidation.reasons)
        }
        if (!bypassService.hasPasswordConfigured()) {
            reasons.add("Emergency bypass password must be configured before arming an alarm.")
        }
        return if (reasons.isEmpty()) ValidationResult.Valid else ValidationResult.Invalid(reasons)
    }
}
