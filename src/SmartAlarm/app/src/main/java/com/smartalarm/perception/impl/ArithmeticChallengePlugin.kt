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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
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

class ArithmeticChallengeEvaluator(
    private val items: List<ChallengeCatalogItem>
) : ChallengeEvaluator {

    private val _state = MutableStateFlow<ChallengeSessionState>(ChallengeSessionState.Idle)
    override val state: StateFlow<ChallengeSessionState> = _state.asStateFlow()

    private var currentIndex = 0

    override fun start() {
        if (items.isEmpty()) {
            _state.value = ChallengeSessionState.Failed("No arithmetic questions available.")
            return
        }
        currentIndex = 0
        emitCurrent(feedback = null, isError = false)
    }

    override fun processInput(input: ChallengeInput) {
        if (_state.value !is ChallengeSessionState.Active) return
        if (input !is ChallengeInput.TextAnswer) return

        val expected = items[currentIndex].expectedAnswer?.trim()
        val provided = input.value.trim()
        if (provided == expected) {
            currentIndex++
            if (currentIndex >= items.size) {
                _state.value = ChallengeSessionState.Succeeded
            } else {
                emitCurrent(feedback = "Correct! Next question.", isError = false)
            }
        } else {
            emitCurrent(feedback = "Incorrect answer. Try again.", isError = true)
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
            title = "Arithmetic Challenge",
            prompt = item.prompt,
            progressText = "Question ${currentIndex + 1} of ${items.size}",
            feedbackMessage = feedback,
            isError = isError,
            metadata = mapOf("difficulty" to (item.difficulty ?: "EASY"))
        )
    }
}

class ArithmeticChallengePlugin : ChallengePlugin {
    override val type: ChallengeType = ChallengeType.ARITHMETIC
    override val displayName: String = "Arithmetic"
    override val description: String = "Solve math problems from the fixed catalog."

    override fun defaultConfig(catalog: ChallengeCatalogRepository): ChallengeConfig =
        ChallengeConfig(
            type = ChallengeType.ARITHMETIC,
            parameters = mapOf(PARAM_DIFFICULTY to "EASY", PARAM_COUNT to "2")
        )

    override fun summarizeConfig(config: ChallengeConfig, catalog: ChallengeCatalogRepository): String {
        val diff = (config.parameters[PARAM_DIFFICULTY] ?: "EASY").lowercase()
            .replaceFirstChar { it.uppercase() }
        val count = config.parameters[PARAM_COUNT]?.toIntOrNull() ?: 2
        return "Math · $diff (${count}x)"
    }

    override fun validateConfig(
        config: ChallengeConfig,
        catalog: ChallengeCatalogRepository
    ): ValidationResult {
        val reasons = mutableListOf<String>()
        val diff = config.parameters[PARAM_DIFFICULTY] ?: "EASY"
        if (diff !in DIFFICULTIES) reasons.add("Invalid arithmetic difficulty: $diff")
        val count = config.parameters[PARAM_COUNT]?.toIntOrNull()
        if (count == null || count !in 1..5) {
            reasons.add("Arithmetic question count must be between 1 and 5.")
        }
        if (catalog.getItemsByType(ChallengeType.ARITHMETIC).none { it.difficulty == diff }) {
            reasons.add("No arithmetic questions exist in catalog for difficulty $diff.")
        }
        return if (reasons.isEmpty()) ValidationResult.Valid else ValidationResult.Invalid(reasons)
    }

    override fun createEvaluator(
        config: ChallengeConfig,
        catalog: ChallengeCatalogRepository
    ): ChallengeEvaluator {
        val diff = config.parameters[PARAM_DIFFICULTY] ?: "EASY"
        val count = (config.parameters[PARAM_COUNT]?.toIntOrNull() ?: 2).coerceIn(1, 5)
        val pool = catalog.getItemsByType(ChallengeType.ARITHMETIC)
            .filter { it.difficulty == diff }
            .ifEmpty { catalog.getItemsByType(ChallengeType.ARITHMETIC) }
        return ArithmeticChallengeEvaluator(pool.shuffled().take(count))
    }

    @Composable
    override fun RenderConfigEditor(
        config: ChallengeConfig,
        catalog: ChallengeCatalogRepository,
        onConfigChange: (ChallengeConfig) -> Unit
    ) {
        val difficulty = config.parameters[PARAM_DIFFICULTY] ?: "EASY"
        val count = config.parameters[PARAM_COUNT]?.toIntOrNull() ?: 2

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Difficulty", color = Color.LightGray, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DIFFICULTIES.forEach { level ->
                    FilterChip(
                        selected = difficulty == level,
                        onClick = {
                            onConfigChange(config.copy(parameters = config.parameters + (PARAM_DIFFICULTY to level)))
                        },
                        label = { Text(level.lowercase().replaceFirstChar { it.uppercase() }) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricViolet,
                            selectedLabelColor = Color.White,
                            containerColor = Color(0xFF252A36),
                            labelColor = Color.LightGray
                        )
                    )
                }
            }
            Text("Questions", color = Color.LightGray, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..5).forEach { n ->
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
        }
    }

    @Composable
    override fun RenderChallengeUi(
        state: ChallengeSessionState,
        onSubmitInput: (ChallengeInput) -> Unit
    ) {
        val active = state as? ChallengeSessionState.Active ?: return
        var answer by remember(active.prompt) { mutableStateOf("") }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = active.progressText,
                color = NeonLime,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Card(
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = active.prompt,
                    color = Color.White,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(24.dp)
                )
            }
            OutlinedTextField(
                value = answer,
                onValueChange = { answer = it },
                label = { Text("Enter numeric answer", color = Color.Gray) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        onSubmitInput(ChallengeInput.TextAnswer(answer))
                        answer = ""
                    }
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
                onClick = {
                    onSubmitInput(ChallengeInput.TextAnswer(answer))
                    answer = ""
                },
                enabled = answer.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = Color.Black),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Text("Submit Answer", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    companion object {
        const val PARAM_DIFFICULTY = "difficulty"
        const val PARAM_COUNT = "count"
        val DIFFICULTIES = listOf("EASY", "MEDIUM", "HARD")
    }
}
