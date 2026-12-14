package com.smartalarm.perception

import com.smartalarm.domain.model.ChallengeSessionState
import kotlinx.coroutines.flow.StateFlow

sealed interface ChallengeInput {
    data class TextAnswer(val value: String) : ChallengeInput
    data class SimulatedMatch(val confirmed: Boolean) : ChallengeInput

    // Reserved for Phase 2+ hardware modalities (Spec Sections 2 & 3):
    data class OpticalCodeScanned(val payload: String) : ChallengeInput
    data class SensorTick(
        val ax: Float,
        val ay: Float,
        val az: Float,
        val timestampNanos: Long
    ) : ChallengeInput
    data class VisualFrameConfidence(
        val targetLabel: String,
        val confidence: Float
    ) : ChallengeInput
}

interface ChallengeEvaluator {
    val state: StateFlow<ChallengeSessionState>
    fun start()
    fun processInput(input: ChallengeInput)
    fun reset()
    fun release()
}
