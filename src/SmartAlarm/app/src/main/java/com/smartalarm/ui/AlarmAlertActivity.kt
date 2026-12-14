package com.smartalarm.ui

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import com.smartalarm.SmartAlarmApplication
import com.smartalarm.domain.model.AlarmState
import com.smartalarm.ui.ringing.ChallengeHostScreen
import com.smartalarm.ui.ringing.EmergencyBypassDialog
import com.smartalarm.ui.ringing.RingingScreen
import kotlinx.coroutines.launch

class AlarmAlertActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenDisplay()

        val container = (application as SmartAlarmApplication).container
        val controller = container.ringingController

        setContent {
            val session by controller.activeSession.collectAsState()
            val scope = rememberCoroutineScope()

            // Close overlay cleanly once dismissed or snoozed
            LaunchedEffect(session) {
                val current = session
                if (current == null ||
                    current.alarmState == AlarmState.DISMISSED ||
                    current.alarmState == AlarmState.SNOOZED
                ) {
                    finish()
                }
            }

            // Strictly block escaping the ringing overlay via system Back (Spec 1.2.2)
            BackHandler(enabled = true) {
                when (session?.alarmState) {
                    AlarmState.VERIFYING -> controller.cancelChallenge()
                    AlarmState.EMERGENCY_BYPASS -> controller.cancelEmergencyBypass()
                    else -> Unit
                }
            }

            val active = session ?: return@setContent
            when (active.alarmState) {
                AlarmState.RINGING -> RingingScreen(
                    session = active,
                    onStartChallenge = { controller.startChallenge() },
                    onSnooze = { scope.launch { controller.requestSnooze() } },
                    onOpenBypass = { controller.openEmergencyBypass() }
                )

                AlarmState.VERIFYING -> ChallengeHostScreen(
                    session = active,
                    challengeRegistry = container.challengeRegistry,
                    onSubmitInput = { input -> controller.submitChallengeInput(input) },
                    onCancelChallenge = { controller.cancelChallenge() },
                    onOpenBypass = { controller.openEmergencyBypass() }
                )

                AlarmState.EMERGENCY_BYPASS -> EmergencyBypassDialog(
                    lockoutState = active.lockoutState,
                    onSubmitPassword = { pwd -> controller.submitEmergencyPassword(pwd) },
                    onCancelBypass = { controller.cancelEmergencyBypass() },
                    onTickRefresh = { controller.refreshLockoutState() }
                )

                else -> Unit
            }
        }
    }

    private fun configureLockScreenDisplay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
