package com.smartalarm.ui.ringing

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartalarm.domain.model.ChallengeSessionState
import com.smartalarm.lifecycle.ActiveRingingSession
import com.smartalarm.perception.ChallengeInput
import com.smartalarm.perception.ChallengeRegistry
import com.smartalarm.ui.screens.DarkBg
import com.smartalarm.ui.screens.NeonLime

@Composable
fun ChallengeHostScreen(
    session: ActiveRingingSession,
    challengeRegistry: ChallengeRegistry,
    onSubmitInput: (ChallengeInput) -> Unit,
    onCancelChallenge: () -> Unit,
    onOpenBypass: () -> Unit
) {
    val plugin = challengeRegistry.getPlugin(session.activeChallengeConfig.type)
    val title = (session.challengeState as? ChallengeSessionState.Active)?.title
        ?: plugin.displayName

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = DarkBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onCancelChallenge) {
                    Text("Back", color = Color.Gray)
                }
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onOpenBypass) {
                    Text("Bypass", color = Color(0xFFFF6B6B), fontWeight = FontWeight.Bold)
                }
            }

            Text(
                text = "Alarm '${session.alarm.label.ifBlank { session.alarm.formattedTime() }}' stays active until verified.",
                color = Color.Gray,
                fontSize = 12.sp
            )

            HorizontalDivider(color = Color(0xFF252A36))

            // Dynamic plugin-owned challenge UI
            plugin.RenderChallengeUi(
                state = session.challengeState,
                onSubmitInput = onSubmitInput
            )
        }
    }
}
