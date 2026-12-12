package com.smartalarm

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import com.smartalarm.domain.model.Alarm
import com.smartalarm.domain.model.AlarmState
import com.smartalarm.domain.model.ValidationResult
import com.smartalarm.ui.screens.*
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var permissionState by mutableStateOf(
        PermissionBannerState(
            hasNotificationPermission = true,
            canScheduleExactAlarms = true,
            canUseFullScreenIntent = true
        )
    )

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            refreshPermissions()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as SmartAlarmApplication).container
        refreshPermissions()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !permissionState.hasNotificationPermission
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            val alarms by container.alarmRepository.getAllAlarms().collectAsState(initial = emptyList())
            val challenges by container.challengeRepository.getAllChallenges().collectAsState(initial = emptyList())
            val wakeStats by container.securityRepository.wakeStats.collectAsState()
            val scope = rememberCoroutineScope()
            val snackbarHostState = remember { SnackbarHostState() }

            var selectedTab by remember { mutableIntStateOf(0) }
            var editingAlarm by remember { mutableStateOf<Alarm?>(null) }
            var editorValidationError by remember { mutableStateOf<String?>(null) }
            var showSecuritySettings by remember { mutableStateOf(false) }

            BackHandler(enabled = showSecuritySettings || editingAlarm != null) {
                if (showSecuritySettings) {
                    showSecuritySettings = false
                } else {
                    editingAlarm = null
                    editorValidationError = null
                    selectedTab = 0
                }
            }

            Scaffold(
                containerColor = DarkBg,
                bottomBar = {
                    if (!showSecuritySettings) {
                        NavigationBar(containerColor = CardBg) {
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = {
                                    editingAlarm = null
                                    editorValidationError = null
                                    selectedTab = 0
                                },
                                icon = { Icon(Icons.Default.Notifications, contentDescription = "Alarms") },
                                label = { Text("Alarms") },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = NeonLime,
                                    selectedTextColor = NeonLime,
                                    indicatorColor = Color.Transparent,
                                    unselectedIconColor = Color.Gray,
                                    unselectedTextColor = Color.Gray
                                )
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = {
                                    editingAlarm = null
                                    editorValidationError = null
                                    selectedTab = 1
                                },
                                icon = { Icon(Icons.Default.AddCircle, contentDescription = "New Alarm") },
                                label = { Text(if (editingAlarm != null) "Edit Alarm" else "New Alarm") },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = NeonLime,
                                    selectedTextColor = NeonLime,
                                    indicatorColor = Color.Transparent,
                                    unselectedIconColor = Color.Gray,
                                    unselectedTextColor = Color.Gray
                                )
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = {
                                    editingAlarm = null
                                    editorValidationError = null
                                    selectedTab = 2
                                },
                                icon = { Icon(Icons.Default.Person, contentDescription = "Profile") },
                                label = { Text("Profile") },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = NeonLime,
                                    selectedTextColor = NeonLime,
                                    indicatorColor = Color.Transparent,
                                    unselectedIconColor = Color.Gray,
                                    unselectedTextColor = Color.Gray
                                )
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(modifier = Modifier.padding(innerPadding)) {
                    if (showSecuritySettings) {
                        SecuritySettingsScreen(
                            bypassService = container.emergencyBypassService,
                            onBack = { showSecuritySettings = false }
                        )
                    } else {
                        when (selectedTab) {
                            0 -> AlarmListScreen(
                                alarms = alarms,
                                challengeRegistry = container.challengeRegistry,
                                permissionState = permissionState,
                                snackbarHostState = snackbarHostState,
                                onToggleAlarm = { alarm, enabled ->
                                    scope.launch {
                                        if (enabled) {
                                            when (val res = container.alarmValidator.validateForArming(alarm)) {
                                                is ValidationResult.Invalid -> {
                                                    snackbarHostState.showSnackbar(res.reasons.first())
                                                }
                                                ValidationResult.Valid -> {
                                                    val armed = alarm.copy(isEnabled = true, state = AlarmState.SCHEDULED)
                                                    container.alarmRepository.updateAlarm(armed)
                                                    container.alarmScheduler.schedule(armed)
                                                    snackbarHostState.showSnackbar("Armed for ${armed.formattedTime()}")
                                                }
                                            }
                                        } else {
                                            container.alarmScheduler.cancel(alarm.id)
                                            container.alarmRepository.toggleAlarmState(alarm.id, false)
                                            snackbarHostState.showSnackbar("Alarm disarmed")
                                        }
                                    }
                                },
                                onEditAlarm = { alarm ->
                                    editingAlarm = alarm
                                    editorValidationError = null
                                    selectedTab = 1
                                },
                                onDeleteAlarm = { id ->
                                    scope.launch {
                                        container.alarmScheduler.cancel(id)
                                        container.alarmRepository.deleteAlarm(id)
                                        snackbarHostState.showSnackbar("Alarm deleted")
                                    }
                                },
                                onTestAlarmInTenSeconds = { alarm ->
                                    scope.launch {
                                        container.alarmRepository.updateAlarmState(alarm.id, AlarmState.SCHEDULED)
                                        container.alarmScheduler.scheduleTestInSeconds(alarm.id, seconds = 10)
                                        snackbarHostState.showSnackbar(
                                            "Demo: '${alarm.label}' will ring in 10 seconds"
                                        )
                                    }
                                },
                                onNavigateToAdd = {
                                    editingAlarm = null
                                    editorValidationError = null
                                    selectedTab = 1
                                },
                                onOpenSecuritySettings = { showSecuritySettings = true },
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onOpenExactAlarmSettings = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                            data = Uri.parse("package:$packageName")
                                        }
                                        runCatching { startActivity(intent) }
                                    }
                                },
                                onOpenFullScreenIntentSettings = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                                        val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                                            data = Uri.parse("package:$packageName")
                                        }
                                        runCatching { startActivity(intent) }
                                    }
                                }
                            )

                            1 -> AddAlarmScreen(
                                existingAlarm = editingAlarm,
                                activeChallenges = challenges.filter { it.isActiveInPool },
                                challengeRegistry = container.challengeRegistry,
                                challengeCatalog = container.challengeCatalog,
                                validationError = editorValidationError,
                                onSaveAlarm = { savedAlarm ->
                                    scope.launch {
                                        val validation = if (savedAlarm.isEnabled) {
                                            container.alarmValidator.validateForArming(savedAlarm)
                                        } else {
                                            container.alarmValidator.validateForSave(savedAlarm)
                                        }
                                        when (validation) {
                                            is ValidationResult.Invalid -> {
                                                editorValidationError = validation.reasons.joinToString("\n")
                                            }
                                            ValidationResult.Valid -> {
                                                editorValidationError = null
                                                if (editingAlarm == null) {
                                                    container.alarmRepository.createAlarm(savedAlarm)
                                                } else {
                                                    container.alarmRepository.updateAlarm(savedAlarm)
                                                }
                                                if (savedAlarm.isEnabled) {
                                                    container.alarmScheduler.schedule(savedAlarm)
                                                } else {
                                                    container.alarmScheduler.cancel(savedAlarm.id)
                                                }
                                                editingAlarm = null
                                                selectedTab = 0
                                            }
                                        }
                                    }
                                },
                                onCancel = {
                                    editingAlarm = null
                                    editorValidationError = null
                                    selectedTab = 0
                                }
                            )

                            2 -> ProfileScreen(
                                challenges = challenges,
                                wakeStats = wakeStats,
                                isUsingDefaultBypassPassword = container.emergencyBypassService.isUsingDefaultPassword(),
                                onToggleChallenge = { id, active ->
                                    scope.launch { container.challengeRepository.toggleChallengeActive(id, active) }
                                },
                                onOpenSecuritySettings = { showSecuritySettings = true }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
    }

    private fun refreshPermissions() {
        val container = (application as SmartAlarmApplication).container
        val hasNotifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val canExact = container.alarmScheduler.canScheduleExactAlarms()
        val canFullScreen = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.canUseFullScreenIntent()
        } else {
            true
        }

        permissionState = PermissionBannerState(
            hasNotificationPermission = hasNotifications,
            canScheduleExactAlarms = canExact,
            canUseFullScreenIntent = canFullScreen
        )
    }
}
