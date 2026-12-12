package com.smartalarm.perception.impl

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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

class TextTranscriptionChallengeEvaluator(
    private val items: List<ChallengeCatalogItem>,
    private val caseSensitive: Boolean = true
) : ChallengeEvaluator {

    private val _state = MutableStateFlow<ChallengeSessionState>(ChallengeSessionState.Idle)
    override val state: StateFlow<ChallengeSessionState> = _state.asStateFlow()

    private var currentIndex = 0

    override fun start() {
        if (items.isEmpty()) {
            _state.value = ChallengeSessionState.Failed("No wake-up phrases available.")
            return
        }
        currentIndex = 0
        emitCurrent(feedback = null, isError = false)
    }

    override fun processInput(input: ChallengeInput) {
        if (_state.value !is ChallengeSessionState.Active) return
        if (input !is ChallengeInput.TextAnswer) return

        val expected = (items[currentIndex].expectedAnswer ?: items[currentIndex].prompt).trim()
        val provided = input.value.trim()
        val matched = if (caseSensitive) {
            provided == expected
        } else {
            provided.equals(expected, ignoreCase = true)
        }

        if (matched) {
            currentIndex++
            if (currentIndex >= items.size) {
                _state.value = ChallengeSessionState.Succeeded
            } else {
                emitCurrent(feedback = "Matched! Next phrase.", isError = false)
            }
        } else {
            emitCurrent(
                feedback = if (caseSensitive) {
                    "Does not match exactly (case-sensitive). Try again."
                } else {
                    "Does not match. Check spelling and try again."
                },
                isError = true
            )
        }
    }

    override fun reset() {
        currentIndex = 0
        _state.value = ChallengeSessionState.Idle
    }

    override fun release() = Unit

    private fun emitCurrent(feedback: String?, isError: Boolean) {
        val item = items[currentIndex]
        _state.value = ChallengeSessionState.Active(
            title = "Wake-Up Phrase",
            prompt = item.prompt,
            progressText = "Phrase ${currentIndex + 1} of ${items.size}",
            feedbackMessage = feedback,
            isError = isError,
            metadata = mapOf("caseSensitive" to caseSensitive.toString())
        )
    }
}

class TextTranscriptionChallengePlugin : ChallengePlugin {
    override val type: ChallengeType = ChallengeType.TEXT_TRANSCRIPTION
    override val displayName: String = "Phrase"
    override val description: String = "Type a wake-up phrase accurately with autocorrect off."

    override fun defaultConfig(catalog: ChallengeCatalogRepository): ChallengeConfig =
        ChallengeConfig(
            type = ChallengeType.TEXT_TRANSCRIPTION,
            parameters = mapOf(PARAM_COUNT to "1", PARAM_CASE_SENSITIVE to "true")
        )

    override fun summarizeConfig(config: ChallengeConfig, catalog: ChallengeCatalogRepository): String {
        val count = config.parameters[PARAM_COUNT]?.toIntOrNull() ?: 1
        return "Phrase Typing (${count}x)"
    }

    override fun validateConfig(
        config: ChallengeConfig,
        catalog: ChallengeCatalogRepository
    ): ValidationResult {
        val reasons = mutableListOf<String>()
        val count = config.parameters[PARAM_COUNT]?.toIntOrNull()
        if (count == null || count !in 1..3) reasons.add("Phrase count must be between 1 and 3.")
        if (catalog.getItemsByType(ChallengeType.TEXT_TRANSCRIPTION).isEmpty()) {
            reasons.add("No wake-up phrases found in fixed catalog.")
        }
        return if (reasons.isEmpty()) ValidationResult.Valid else ValidationResult.Invalid(reasons)
    }

    override fun createEvaluator(
        config: ChallengeConfig,
        catalog: ChallengeCatalogRepository
    ): ChallengeEvaluator {
        val count = (config.parameters[PARAM_COUNT]?.toIntOrNull() ?: 1).coerceIn(1, 3)
        val caseSensitive = config.parameters[PARAM_CASE_SENSITIVE]?.toBooleanStrictOrNull() ?: true
        val selected = catalog.getItemsByType(ChallengeType.TEXT_TRANSCRIPTION).shuffled().take(count)
        return TextTranscriptionChallengeEvaluator(selected, caseSensitive)
    }

    @Composable
    override fun RenderConfigEditor(
        config: ChallengeConfig,
        catalog: ChallengeCatalogRepository,
        onConfigChange: (ChallengeConfig) -> Unit
    ) {
        val count = config.parameters[PARAM_COUNT]?.toIntOrNull() ?: 1
        val caseSensitive = config.parameters[PARAM_CASE_SENSITIVE]?.toBooleanStrictOrNull() ?: true

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Number of Phrases", color = Color.LightGray, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..3).forEach { n ->
                    FilterChip(
                        selected = count == n,
                        onClick = {
                            onConfigChange(config.copy(parameters = config.parameters + (PARAM_COUNT to n.toString())))
                        },
                        label = { Text("$n") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonLime,
                            selectedLabelColor = Color.Black,
                            containerColor = Color(0xFF252A36),
                            labelColor = Color.LightGray
                        )
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Case-sensitive match", color = Color.LightGray, fontSize = 14.sp)
                Switch(
                    checked = caseSensitive,
                    onCheckedChange = { checked ->
                        onConfigChange(
                            config.copy(parameters = config.parameters + (PARAM_CASE_SENSITIVE to checked.toString()))
                        )
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = ElectricViolet
                    )
                )
            }
        }
    }

    @Composable
    override fun RenderChallengeUi(
        state: ChallengeSessionState,
        onSubmitInput: (ChallengeInput) -> Unit
    ) {
        val active = state as? ChallengeSessionState.Active ?: return
        var typed by remember(active.prompt) { mutableStateOf("") }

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
                Text(
                    text = active.prompt,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(20.dp)
                )
            }
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it },
                label = { Text("Type the exact phrase above", color = Color.Gray) },
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { onSubmitInput(ChallengeInput.TextAnswer(typed)) }
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = NeonLime,
                    unfocusedBorderColor = Color.DarkGray,
                    cursorColor = NeonLime
                ),
                modifier = Modifier.fillMaxWidth()
            )
            active.feedbackMessage?.let { msg ->
                Text(
                    text = msg,
                    color = if (active.isError) Color(0xFFFF6B6B) else NeonLime,
                    fontSize = 14.sp
                )
            }
            Button(
                onClick = { onSubmitInput(ChallengeInput.TextAnswer(typed)) },
                enabled = typed.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = Color.Black),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Text("Verify Phrase", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    companion object {
        const val PARAM_COUNT = "count"
        const val PARAM_CASE_SENSITIVE = "caseSensitive"
    }
}
