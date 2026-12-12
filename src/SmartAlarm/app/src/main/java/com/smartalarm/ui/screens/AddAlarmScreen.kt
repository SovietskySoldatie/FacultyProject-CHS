package com.smartalarm.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartalarm.domain.model.Alarm
import com.smartalarm.domain.model.AlarmState
import com.smartalarm.domain.model.AudioHapticProfile
import com.smartalarm.domain.model.Challenge
import com.smartalarm.domain.model.ChallengeBinding
import com.smartalarm.domain.model.ChallengeConfig
import com.smartalarm.domain.model.ChallengeType
import com.smartalarm.domain.model.SnoozePolicy
import com.smartalarm.domain.repository.ChallengeCatalogRepository
import com.smartalarm.perception.ChallengeRegistry
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddAlarmScreen(
    existingAlarm: Alarm? = null,
    activeChallenges: List<Challenge>,
    challengeRegistry: ChallengeRegistry,
    challengeCatalog: ChallengeCatalogRepository,
    validationError: String? = null,
    onSaveAlarm: (Alarm) -> Unit,
    onCancel: () -> Unit
) {
    val plugins = remember { challengeRegistry.getAllPlugins() }
    val timeState = rememberTimePickerState(
        initialHour = existingAlarm?.hour ?: 7,
        initialMinute = existingAlarm?.minute ?: 45,
        is24Hour = true
    )

    var selectedDays by remember(existingAlarm?.id) {
        mutableStateOf(existingAlarm?.daysOfWeek ?: setOf(1, 3, 5))
    }
    var label by remember(existingAlarm?.id) {
        mutableStateOf(existingAlarm?.label ?: "Smart Alarm")
    }
    var useSpontaneousPool by remember(existingAlarm?.id) {
        mutableStateOf(
            existingAlarm == null || existingAlarm.challengeBinding is ChallengeBinding.SpontaneousPool
        )
    }

    val initialExplicit = (existingAlarm?.challengeBinding as? ChallengeBinding.Single)?.config
    var selectedType by remember(existingAlarm?.id) {
        mutableStateOf(initialExplicit?.type ?: plugins.first().type)
    }
    val configsByType = remember(existingAlarm?.id) {
        mutableStateMapOf<ChallengeType, ChallengeConfig>().apply {
            plugins.forEach { put(it.type, it.defaultConfig(challengeCatalog)) }
            if (initialExplicit != null) put(initialExplicit.type, initialExplicit)
        }
    }

    var volumePercent by remember(existingAlarm?.id) {
        mutableIntStateOf(existingAlarm?.audioHaptic?.volumePercent ?: 85)
    }
    var vibrate by remember(existingAlarm?.id) {
        mutableStateOf(existingAlarm?.audioHaptic?.vibrate ?: true)
    }
    var crescendo by remember(existingAlarm?.id) {
        mutableStateOf(existingAlarm?.audioHaptic?.crescendoEnabled ?: false)
    }
    var snoozeEnabled by remember(existingAlarm?.id) {
        mutableStateOf(existingAlarm?.snoozePolicy?.enabled ?: true)
    }
    var snoozeDuration by remember(existingAlarm?.id) {
        mutableIntStateOf(existingAlarm?.snoozePolicy?.durationMinutes ?: 5)
    }
    var snoozeMaxCount by remember(existingAlarm?.id) {
        mutableIntStateOf(existingAlarm?.snoozePolicy?.maxCount ?: 3)
    }

    val activePlugin = challengeRegistry.getPlugin(selectedType)
    val activeConfig = configsByType[selectedType] ?: activePlugin.defaultConfig(challengeCatalog)

    fun buildAlarm(): Alarm {
        val binding = if (useSpontaneousPool) {
            ChallengeBinding.SpontaneousPool
        } else {
            ChallengeBinding.Single(activeConfig)
        }
        val enabled = existingAlarm?.isEnabled ?: true
        val state = if (enabled) AlarmState.SCHEDULED else AlarmState.DISABLED
        return Alarm(
            id = existingAlarm?.id ?: UUID.randomUUID().toString(),
            hour = timeState.hour,
            minute = timeState.minute,
            label = label.trim().ifBlank { "Smart Alarm" },
            isEnabled = enabled,
            daysOfWeek = selectedDays,
            isSpontaneousRandom = useSpontaneousPool,
            audioHaptic = AudioHapticProfile(
                volumePercent = volumePercent,
                crescendoEnabled = crescendo,
                vibrate = vibrate
            ),
            snoozePolicy = SnoozePolicy(
                enabled = snoozeEnabled,
                durationMinutes = snoozeDuration,
                maxCount = snoozeMaxCount
            ),
            challengeBinding = binding,
            state = state
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onCancel) {
                Text("Cancel", color = Color.Gray)
            }
            Text(
                text = if (existingAlarm == null) "Add Alarm" else "Edit Alarm",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = { onSaveAlarm(buildAlarm()) }) {
                Text("Save", color = NeonLime, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        TimeInput(
            state = timeState,
            colors = TimePickerDefaults.colors(
                timeSelectorSelectedContainerColor = ElectricViolet,
                timeSelectorSelectedContentColor = Color.White,
                timeSelectorUnselectedContainerColor = CardBg,
                timeSelectorUnselectedContentColor = Color.LightGray
            )
        )

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = label,
            onValueChange = { label = it },
            label = { Text("Label", color = Color.Gray) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = NeonLime,
                unfocusedBorderColor = Color.DarkGray,
                cursorColor = NeonLime
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(18.dp))

        // Days Selector
        Text(
            text = "Days Selector",
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.Start)
        )
        Spacer(modifier = Modifier.height(10.dp))

        val dayLabels = listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 7 to "S")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            dayLabels.forEach { (dayInt, dayLetter) ->
                val isSelected = selectedDays.contains(dayInt)
                FilledIconToggleButton(
                    checked = isSelected,
                    onCheckedChange = {
                        selectedDays = if (isSelected) selectedDays - dayInt else selectedDays + dayInt
                    },
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconToggleButtonColors(
                        containerColor = CardBg,
                        contentColor = Color.Gray,
                        checkedContainerColor = ElectricViolet,
                        checkedContentColor = Color.White
                    )
                ) {
                    Text(dayLetter, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Disabling Mode: Spontaneous Pool vs Specific Challenge Plugin
        Text(
            text = "Dismissal Challenge Mode",
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.Start)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilterChip(
                selected = useSpontaneousPool,
                onClick = { useSpontaneousPool = true },
                label = { Text("🎲 Spontaneous Pool") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ElectricViolet,
                    selectedLabelColor = Color.White,
                    containerColor = CardBg,
                    labelColor = Color.LightGray
                ),
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = !useSpontaneousPool,
                onClick = { useSpontaneousPool = false },
                label = { Text("Specific Variant") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = NeonLime,
                    selectedLabelColor = Color.Black,
                    containerColor = CardBg,
                    labelColor = Color.LightGray
                ),
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (useSpontaneousPool) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Challenge Pool Preview", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Active in Pool: ${activeChallenges.size} challenges",
                        color = NeonLime,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        activeChallenges.take(4).forEach { challenge ->
                            Surface(color = Color(0xFF252A36), shape = RoundedCornerShape(50)) {
                                Text(
                                    text = challenge.title,
                                    color = Color.LightGray,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "A random challenge from your Profile pool will wake you up!",
                        color = Color.Gray,
                        fontSize = 11.sp
                    )
                }
            }
        } else {
            Card(
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        plugins.forEach { plugin ->
                            val chipTitle = if (plugin.isStub) "${plugin.displayName} (Stub)" else plugin.displayName
                            FilterChip(
                                selected = selectedType == plugin.type,
                                onClick = { selectedType = plugin.type },
                                label = { Text(chipTitle, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricViolet,
                                    selectedLabelColor = Color.White,
                                    containerColor = Color(0xFF252A36),
                                    labelColor = Color.LightGray
                                )
                            )
                        }
                    }
                    Text(activePlugin.description, color = Color.Gray, fontSize = 12.sp)
                    HorizontalDivider(color = Color(0xFF252A36))
                    // Extensible plugin-owned configuration UI
                    activePlugin.RenderConfigEditor(
                        config = activeConfig,
                        catalog = challengeCatalog,
                        onConfigChange = { updated -> configsByType[selectedType] = updated }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Audio, Haptics & Snooze Options Card
        Card(
            colors = CardDefaults.cardColors(containerColor = CardBg),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Alarm Options", color = Color.White, fontWeight = FontWeight.Bold)
                Text("Volume: $volumePercent%", color = Color.LightGray, fontSize = 13.sp)
                Slider(
                    value = volumePercent.toFloat(),
                    onValueChange = { volumePercent = it.toInt() },
                    valueRange = 10f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = NeonLime,
                        activeTrackColor = NeonLime
                    )
                )
                OptionSwitchRow("Vibrate", vibrate) { vibrate = it }
                OptionSwitchRow("Gradual Crescendo (15s)", crescendo) { crescendo = it }
                HorizontalDivider(color = Color(0xFF252A36))
                OptionSwitchRow("Allow Snooze", snoozeEnabled) { snoozeEnabled = it }
                if (snoozeEnabled) {
                    Text("Snooze Duration & Limit", color = Color.LightGray, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 5, 10).forEach { mins ->
                            FilterChip(
                                selected = snoozeDuration == mins,
                                onClick = { snoozeDuration = mins },
                                label = { Text("${mins}m") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonLime,
                                    selectedLabelColor = Color.Black,
                                    containerColor = Color(0xFF252A36),
                                    labelColor = Color.LightGray
                                )
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        listOf(1, 2, 3).forEach { max ->
                            FilterChip(
                                selected = snoozeMaxCount == max,
                                onClick = { snoozeMaxCount = max },
                                label = { Text("${max}x") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricViolet,
                                    selectedLabelColor = Color.White,
                                    containerColor = Color(0xFF252A36),
                                    labelColor = Color.LightGray
                                )
                            )
                        }
                    }
                }
            }
        }

        if (!validationError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = validationError,
                color = Color(0xFFFF6B6B),
                fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = { onSaveAlarm(buildAlarm()) },
            colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = Color.Black),
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Text(
                text = if (existingAlarm == null) "Set Alarm 🔔" else "Update Alarm 🔔",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun OptionSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.LightGray, fontSize = 14.sp)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = ElectricViolet
            )
        )
    }
}
