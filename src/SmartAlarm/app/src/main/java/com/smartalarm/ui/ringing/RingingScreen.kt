package com.smartalarm.ui.ringing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartalarm.lifecycle.ActiveRingingSession
import com.smartalarm.ui.screens.CardBg
import com.smartalarm.ui.screens.DarkBg
import com.smartalarm.ui.screens.ElectricViolet
import com.smartalarm.ui.screens.NeonLime
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun RingingScreen(
    session: ActiveRingingSession,
    onStartChallenge: () -> Unit,
    onSnooze: () -> Unit,
    onOpenBypass: () -> Unit
) {
    val formatter = remember { DateTimeFormatter.ofPattern("HH:mm:ss") }
    var currentTime by remember { mutableStateOf(LocalTime.now().format(formatter)) }

    LaunchedEffect(Unit) {
        while (true) {
            currentTime = LocalTime.now().format(formatter)
            delay(1000L)
        }
    }

    val policy = session.alarm.snoozePolicy
    val snoozesLeft = (policy.maxCount - session.snoozeCountUsed).coerceAtLeast(0)
    val canSnooze = policy.enabled && snoozesLeft > 0

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = DarkBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(top = 40.dp)
            ) {
                Surface(
                    color = Color(0xFF2B1520),
                    border = BorderStroke(1.dp, Color(0xFFFF6B6B)),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "ALARM RINGING",
                        color = Color(0xFFFF6B6B),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }

                Text(
                    text = currentTime,
                    color = NeonLime,
                    fontSize = 54.sp,
                    fontWeight = FontWeight.ExtraBold
                )

                Text(
                    text = session.alarm.label.ifBlank { "Smart Alarm" },
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Surface(
                    color = ElectricViolet,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "Challenge: ${session.activeChallengeLabel}",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Standard dismiss is disabled. Complete your assigned wake-up challenge to silence the alarm.",
                    color = Color.LightGray,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(18.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onStartChallenge,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = Color.Black),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Text(
                        text = "Start Challenge to Dismiss",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                if (canSnooze) {
                    OutlinedButton(
                        onClick = onSnooze,
                        border = BorderStroke(1.dp, ElectricViolet),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(
                            text = "Snooze (${policy.durationMinutes} min · $snoozesLeft left)",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                TextButton(onClick = onOpenBypass) {
                    Text(
                        text = "Emergency Bypass (Master Password)",
                        color = Color.Gray,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}
