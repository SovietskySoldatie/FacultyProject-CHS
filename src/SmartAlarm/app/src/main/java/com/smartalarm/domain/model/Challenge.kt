package com.smartalarm.domain.model

import java.util.UUID

enum class ChallengeType(val displayName: String) {
    ARITHMETIC("Math"),
    TEXT_TRANSCRIPTION("Phrase"),
    VLM_OBJECT_SCAN("Scan"),
    OPTICAL_CODE("Code"),
    PHYSICAL_MOTION("Motion"),
    COGNITIVE_PUZZLE("Brain")
}

enum class CompositeMode {
    ALL_IN_ORDER,
    ANY_ONE
}

data class Challenge(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val type: ChallengeType,
    val isActiveInPool: Boolean = true,
    val catalogItemId: String? = null,
    val parameters: Map<String, String> = emptyMap()
) {
    fun toConfig(): ChallengeConfig = ChallengeConfig(
        type = type,
        catalogItemId = catalogItemId ?: id,
        parameters = parameters
    )
}

data class ChallengeConfig(
    val type: ChallengeType,
    val catalogItemId: String? = null,
    val parameters: Map<String, String> = emptyMap()
)

sealed interface ChallengeBinding {
    /** Picks a random active challenge from the user's Profile Challenge Pool. */
    data object SpontaneousPool : ChallengeBinding

    /** Binds a specific configured disabling variant to the alarm. */
    data class Single(val config: ChallengeConfig) : ChallengeBinding

    /** Future extensibility (Spec 3.4.1): chained sequential or alternative challenges. */
    data class Composite(
        val mode: CompositeMode,
        val steps: List<ChallengeConfig>
    ) : ChallengeBinding

    fun explicitConfigs(): List<ChallengeConfig> = when (this) {
        SpontaneousPool -> emptyList()
        is Single -> listOf(config)
        is Composite -> steps
    }
}

data class ChallengeCatalogItem(
    val id: String,
    val type: ChallengeType,
    val title: String,
    val prompt: String,
    val expectedAnswer: String? = null,
    val difficulty: String? = null,
    val metadata: Map<String, String> = emptyMap()
)

sealed interface ChallengeSessionState {
    data object Idle : ChallengeSessionState

    data class Active(
        val title: String,
        val prompt: String,
        val progressText: String,
        val feedbackMessage: String? = null,
        val isError: Boolean = false,
        val metadata: Map<String, String> = emptyMap()
    ) : ChallengeSessionState

    data object Succeeded : ChallengeSessionState

    data class Failed(val reason: String) : ChallengeSessionState
}

sealed interface ValidationResult {
    data object Valid : ValidationResult
    data class Invalid(val reasons: List<String>) : ValidationResult

    val isValid: Boolean get() = this is Valid
}
