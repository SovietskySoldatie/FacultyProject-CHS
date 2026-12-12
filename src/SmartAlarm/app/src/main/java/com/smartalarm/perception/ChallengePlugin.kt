package com.smartalarm.perception

import androidx.compose.runtime.Composable
import com.smartalarm.domain.model.ChallengeConfig
import com.smartalarm.domain.model.ChallengeSessionState
import com.smartalarm.domain.model.ChallengeType
import com.smartalarm.domain.model.ValidationResult
import com.smartalarm.domain.repository.ChallengeCatalogRepository

/**
 * Primary extensibility contract for alarm disabling variants.
 * Adding a new disabling modality (VLM, QR/Barcode, Motion, Cognitive) only requires
 * implementing this interface and registering it in ChallengeRegistry.
 */
interface ChallengePlugin {
    val type: ChallengeType
    val displayName: String
    val description: String
    val isStub: Boolean get() = false

    fun defaultConfig(catalog: ChallengeCatalogRepository): ChallengeConfig
    fun summarizeConfig(config: ChallengeConfig, catalog: ChallengeCatalogRepository): String
    fun validateConfig(config: ChallengeConfig, catalog: ChallengeCatalogRepository): ValidationResult
    fun createEvaluator(config: ChallengeConfig, catalog: ChallengeCatalogRepository): ChallengeEvaluator

    @Composable
    fun RenderConfigEditor(
        config: ChallengeConfig,
        catalog: ChallengeCatalogRepository,
        onConfigChange: (ChallengeConfig) -> Unit
    )

    @Composable
    fun RenderChallengeUi(
        state: ChallengeSessionState,
        onSubmitInput: (ChallengeInput) -> Unit
    )
}
