package com.smartalarm.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartalarm.domain.model.Alarm
import com.smartalarm.domain.model.ChallengeBinding
import com.smartalarm.domain.state.NextTriggerCalculator
import com.smartalarm.perception.ChallengeRegistry
import java.util.Locale

val DarkBg = Color(0xFF0D0F14)
val CardBg = Color(0xFF161922)
val NeonLime = Color(0xFFA3E635)
val ElectricViolet = Color(0xFF8B5CF6)

data class PermissionBannerState(
    val hasNotificationPermission: Boolean,
    val canScheduleExactAlarms: Boolean,
    val canUseFullScreenIntent: Boolean
) {
    val hasAnyMissing: Boolean
        get() = !hasNotificationPermission || !canScheduleExactAlarms || !canUseFullScreenIntent
}

@Composable
fun AlarmListScreen(
    alarms: List<Alarm>,
    challengeRegistry: ChallengeRegistry,
    permissionState: PermissionBannerState,
    snackbarHostState: SnackbarHostState,
    onToggleAlarm: (Alarm, Boolean) -> Unit,
    onEditAlarm: (Alarm) -> Unit,
    onDeleteAlarm: (String) -> Unit,
    onTestAlarmInTenSeconds: (Alarm) -> Unit,
    onNavigateToAdd: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenFullScreenIntentSettings: () -> Unit
) {
    var pendingDelete by remember { mutableStateOf<Alarm?>(null) }
    val countdownText = remember(alarms) {
        NextTriggerCalculator.formatCountdownToNextAlarm(alarms)
    }

    Scaffold(
        containerColor = DarkBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNavigateToAdd,
                containerColor = NeonLime,
                contentColor = Color.Black,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Alarm")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hey there!",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onOpenSecuritySettings) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Emergency Bypass Security",
                        tint = Color.LightGray
                    )
                }
            }
            Text(
                text = countdownText,
                color = NeonLime,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 2.dp, bottom = 14.dp)
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 84.dp)
            ) {
                if (permissionState.hasAnyMissing) {
                    item(key = "permissions_card") {
                        PermissionsCard(
                            state = permissionState,
                            onRequestNotificationPermission = onRequestNotificationPermission,
                            onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                            onOpenFullScreenIntentSettings = onOpenFullScreenIntentSettings
                        )
                    }
                }

                if (alarms.isEmpty()) {
                    item(key = "empty_alarms") {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CardBg),
                            border = BorderStroke(1.dp, Color.DarkGray),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("No Alarms Scheduled", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "Tap + to add an alarm with a spontaneous or custom wake-up challenge.",
                                    color = Color.Gray,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                } else {
                    items(alarms, key = { it.id }) { alarm ->
                        val challengeBadge = when (val binding = alarm.challengeBinding) {
                            ChallengeBinding.SpontaneousPool -> "🎲 Spontaneous"
                            is ChallengeBinding.Single -> challengeRegistry.summarizeConfig(binding.config)
                            is ChallengeBinding.Composite -> "Chain (${binding.steps.size})"
                        }
                        AlarmCard(
                            alarm = alarm,
                            challengeBadge = challengeBadge,
                            onEdit = { onEditAlarm(alarm) },
                            onToggle = { enabled -> onToggleAlarm(alarm, enabled) },
                            onTestTenSeconds = { onTestAlarmInTenSeconds(alarm) },
                            onDelete = { pendingDelete = alarm }
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { alarm ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = CardBg,
            titleContentColor = Color.White,
            textContentColor = Color.LightGray,
            title = { Text("Delete Alarm?") },
            text = { Text("Delete alarm at ${alarm.formattedTime()} (${alarm.label})?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        onDeleteAlarm(alarm.id)
                    }
                ) {
                    Text("Delete", color = Color(0xFFFF6B6B), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = Color.LightGray)
                }
            }
        )
    }
}

@Composable
private fun PermissionsCard(
    state: PermissionBannerState,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenFullScreenIntentSettings: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF231829)),
        border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.7f)),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Grant alarm permissions for reliable wake-up",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!state.hasNotificationPermission) {
                    OutlinedButton(
                        onClick = onRequestNotificationPermission,
                        border = BorderStroke(1.dp, NeonLime),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Notifications", color = NeonLime, fontSize = 12.sp)
                    }
                }
                if (!state.canScheduleExactAlarms) {
                    OutlinedButton(
                        onClick = onOpenExactAlarmSettings,
                        border = BorderStroke(1.dp, NeonLime),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Exact Alarm", color = NeonLime, fontSize = 12.sp)
                    }
                }
                if (!state.canUseFullScreenIntent) {
                    OutlinedButton(
                        onClick = onOpenFullScreenIntentSettings,
                        border = BorderStroke(1.dp, NeonLime),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Full-Screen", color = NeonLime, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun AlarmCard(
    alarm: Alarm,
    challengeBadge: String,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onTestTenSeconds: () -> Unit,
    onDelete: () -> Unit
) {
    val borderColor = if (alarm.isEnabled) NeonLime.copy(alpha = 0.55f) else Color.DarkGray
    val timeColor = if (alarm.isEnabled) NeonLime else Color.Gray

    Card(
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, borderColor),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = String.format(Locale.US, "%02d:%02d", alarm.hour, alarm.minute),
                    color = timeColor,
                    fontSize = 38.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = alarm.isEnabled,
                        onCheckedChange = onToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = NeonLime
                        )
                    )
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete Alarm",
                            tint = Color.Gray
                        )
                    }
                }
            }

            Text(
                text = formatDays(alarm.daysOfWeek),
                color = Color.LightGray,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = if (alarm.isEnabled) ElectricViolet else Color(0xFF252A36),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = challengeBadge,
                            color = if (alarm.isEnabled) Color.White else Color.Gray,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    if (alarm.label.isNotBlank()) {
                        Text(
                            text = alarm.label,
                            color = Color.LightGray,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    color = Color(0xFF252A36),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.clickable(onClick = onTestTenSeconds)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Test in 10s",
                            tint = NeonLime,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "10s",
                            color = NeonLime,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

private fun formatDays(days: Set<Int>): String {
    if (days.isEmpty()) return "One-time alarm"
    if (days == setOf(1, 2, 3, 4, 5, 6, 7)) return "Every day"
    if (days == setOf(6, 7)) return "Weekends"
    val names = mapOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
    return days.sorted().mapNotNull { names[it] }.joinToString(", ")
}
