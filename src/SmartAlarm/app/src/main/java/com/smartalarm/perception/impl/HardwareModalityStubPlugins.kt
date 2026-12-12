package com.smartalarm.perception.impl

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartalarm.domain.model.ChallengeCatalogItem
import com.smartalarm.domain.model.ChallengeConfig
import com.smartalarm.domain.model.ChallengeSessionState
import com.smartalarm.domain.model.ChallengeType
import com.smartalarm.domain.model.ValidationResult
import com.smartalarm.domain.repository.ChallengeCatalogRepository
import com.smartalarm.perception.ChallengeEvaluator
import com.smartalarm.perception.ChallengeInput
import com.smartalarm.perception.ChallengePlugin
import com.smartalarm.ui.screens.CardBg
import com.smartalarm.ui.screens.ElectricViolet
import com.smartalarm.ui.screens.NeonLime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Reusable evaluator for hardware-backed challenge modalities (Local VLM, Optical QR/Barcode,
 * IMU Physical Motion) during the MVP prototype phase. Accepts both real future sensor/vision
 * inputs and a clearly marked demo simulation event for milestone walkthroughs.
 */
class HardwareStubChallengeEvaluator(
    private val targetItem: ChallengeCatalogItem,
    private val statusBanner: String
) : ChallengeEvaluator {

    private val _state = MutableStateFlow<ChallengeSessionState>(ChallengeSessionState.Idle)
    override val state: StateFlow<ChallengeSessionState> = _state.asStateFlow()

    override fun start() {
        _state.value = ChallengeSessionState.Active(
            title = targetItem.title,
            prompt = targetItem.prompt,
            progressText = statusBanner,
            metadata = targetItem.metadata + mapOf("targetTitle" to targetItem.title)
        )
    }

    override fun processInput(input: ChallengeInput) {
        if (_state.value !is ChallengeSessionState.Active) return
        when (input) {
            is ChallengeInput.SimulatedMatch -> if (input.confirmed) {
                _state.value = ChallengeSessionState.Succeeded
            }
            is ChallengeInput.VisualFrameConfidence -> if (input.confidence >= 0.80f) {
                _state.value = ChallengeSessionState.Succeeded
            }
            is ChallengeInput.OpticalCodeScanned -> {
                val expected = targetItem.expectedAnswer
                if (expected == null || input.payload == expected) {
                    _state.value = ChallengeSessionState.Succeeded
                }
            }
            is ChallengeInput.SensorTick -> Unit // Future IMU DSP hook
            is ChallengeInput.TextAnswer -> Unit
        }
    }

    override fun reset() {
        _state.value = ChallengeSessionState.Idle
    }

    override fun release() = Unit
}

abstract class BaseHardwareStubPlugin(
    override val type: ChallengeType,
    override val displayName: String,
    override val description: String,
    private val statusBanner: String,
    private val stubExplanation: String,
    private val demoButtonLabel: String
) : ChallengePlugin {

    override val isStub: Boolean = true

    override fun defaultConfig(catalog: ChallengeCatalogRepository): ChallengeConfig {
        val first = catalog.getItemsByType(type).firstOrNull()
        return ChallengeConfig(type = type, catalogItemId = first?.id)
    }

    override fun summarizeConfig(config: ChallengeConfig, catalog: ChallengeCatalogRepository): String {
        val itemName = config.catalogItemId?.let { catalog.getItemById(it)?.title }
            ?: catalog.getItemsByType(type).firstOrNull()?.title
            ?: displayName
        return "$displayName (Stub) · $itemName"
    }

    override fun validateConfig(
        config: ChallengeConfig,
        catalog: ChallengeCatalogRepository
    ): ValidationResult {
        val item = config.catalogItemId?.let { catalog.getItemById(it) }
            ?: catalog.getItemsByType(type).firstOrNull()
        return if (item != null && item.type == type) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid(listOf("Select a valid target for $displayName."))
        }
    }

    override fun createEvaluator(
        config: ChallengeConfig,
        catalog: ChallengeCatalogRepository
    ): ChallengeEvaluator {
        val item = config.catalogItemId?.let { catalog.getItemById(it) }
            ?: catalog.getItemsByType(type).first()
        return HardwareStubChallengeEvaluator(item, statusBanner)
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    override fun RenderConfigEditor(
        config: ChallengeConfig,
        catalog: ChallengeCatalogRepository,
        onConfigChange: (ChallengeConfig) -> Unit
    ) {
        val items = catalog.getItemsByType(type)
        val selectedId = config.catalogItemId ?: items.firstOrNull()?.id
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Select Target from Fixed DB",
                color = Color.LightGray,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items.forEach { item ->
                    FilterChip(
                        selected = selectedId == item.id,
                        onClick = { onConfigChange(config.copy(catalogItemId = item.id)) },
                        label = { Text(item.title) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricViolet,
                            selectedLabelColor = Color.White,
                            containerColor = Color(0xFF252A36),
                            labelColor = Color.LightGray
                        )
                    )
                }
            }
            Text(
                text = stubExplanation,
                color = Color.Gray,
                fontSize = 12.sp
            )
        }
    }

    @Composable
    override fun RenderChallengeUi(
        state: ChallengeSessionState,
        onSubmitInput: (ChallengeInput) -> Unit
    ) {
        val active = state as? ChallengeSessionState.Active ?: return
        val hintDetail = active.metadata["semanticPrompt"]
            ?: active.metadata["codeSignature"]
            ?: active.metadata["targetReps"]?.let { "$it reps" }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(active.progressText, color = NeonLime, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Card(
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(active.prompt, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    if (!hintDetail.isNullOrBlank()) {
                        Text(
                            text = "Target signature: $hintDetail",
                            color = Color.LightGray,
                            fontSize = 13.sp
                        )
                    }
                }
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1F2430)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stubExplanation,
                    color = Color.LightGray,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(14.dp)
                )
            }
            Button(
                onClick = { onSubmitInput(ChallengeInput.SimulatedMatch(confirmed = true)) },
                colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = Color.Black),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Text(demoButtonLabel, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

class VlmObjectScanStubPlugin : BaseHardwareStubPlugin(
    type = ChallengeType.VLM_OBJECT_SCAN,
    displayName = "VLM Scan",
    description = "Scan a household item from the fixed catalog using the planned local VLM.",
    statusBanner = "Local VLM Pipeline (Prototype Stub)",
    stubExplanation = "On-device VLM camera inference plugs into CameraFrameProvider in the next milestone. Use the demo trigger below or Emergency Bypass.",
    demoButtonLabel = "[Demo] Simulate VLM Object Match"
)

class OpticalCodeStubPlugin : BaseHardwareStubPlugin(
    type = ChallengeType.OPTICAL_CODE,
    displayName = "QR / Code",
    description = "Scan a registered barcode or QR sticker.",
    statusBanner = "Optical Code Scanner (Prototype Stub)",
    stubExplanation = "CameraX + QR/barcode decoding plugs into ChallengeInput.OpticalCodeScanned in the next milestone.",
    demoButtonLabel = "[Demo] Simulate QR Code Scan"
)

class PhysicalMotionStubPlugin : BaseHardwareStubPlugin(
    type = ChallengeType.PHYSICAL_MOTION,
    displayName = "Motion",
    description = "Perform physical exercise verified by accelerometer/gyroscope.",
    statusBanner = "IMU Motion Tracker (Prototype Stub)",
    stubExplanation = "50Hz InertialSensorProvider + repetition filtering plugs into ChallengeInput.SensorTick in the next milestone.",
    demoButtonLabel = "[Demo] Simulate Exercise Complete"
)
