package com.smartalarm.ui.ringing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartalarm.domain.model.BypassAttemptResult
import com.smartalarm.domain.model.BypassLockoutState
import com.smartalarm.ui.screens.CardBg
import com.smartalarm.ui.screens.DarkBg
import com.smartalarm.ui.screens.ElectricViolet
import com.smartalarm.ui.screens.NeonLime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun EmergencyBypassDialog(
    lockoutState: BypassLockoutState,
    onSubmitPassword: suspend (String) -> BypassAttemptResult,
    onCancelBypass: () -> Unit,
    onTickRefresh: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val isLocked = lockoutState.isLocked(nowMillis)
    val remainingSec = lockoutState.remainingSeconds(nowMillis)

    LaunchedEffect(lockoutState.lockedUntilEpochMillis) {
        while (lockoutState.isLocked(System.currentTimeMillis())) {
            nowMillis = System.currentTimeMillis()
            delay(500L)
        }
        nowMillis = System.currentTimeMillis()
        onTickRefresh()
    }

    fun submit() {
        if (isLocked || password.isBlank()) return
        scope.launch {
            when (val result = onSubmitPassword(password)) {
                BypassAttemptResult.Authenticated -> feedback = null
                is BypassAttemptResult.InvalidPassword -> {
                    password = ""
                    feedback = "Incorrect password. ${result.attemptsRemaining} attempt(s) remaining before lockout."
                }
                is BypassAttemptResult.LockedOut -> {
                    password = ""
                    nowMillis = System.currentTimeMillis()
                    feedback = "Too many failed attempts. Locked out for ${result.remainingSeconds}s."
                }
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = DarkBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onCancelBypass) {
                    Text("Back", color = Color.Gray)
                }
                Text(
                    text = "Emergency Bypass",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(48.dp))
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF2B1520)),
                border = BorderStroke(1.dp, Color(0xFFFF6B6B).copy(alpha = 0.7f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Fail-safe dismissal: enter your master bypass password to immediately silence and dismiss this alarm.",
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(14.dp)
                )
            }

            if (isLocked) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardBg),
                    border = BorderStroke(1.dp, Color(0xFFFF6B6B)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Bypass temporarily locked. Try again in ${remainingSec}s.",
                        color = Color(0xFFFF6B6B),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                enabled = !isLocked,
                label = { Text("Master Bypass Password", color = Color.Gray) },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = NeonLime,
                    unfocusedBorderColor = Color.DarkGray,
                    cursorColor = NeonLime
                ),
                modifier = Modifier.fillMaxWidth()
            )

            TextButton(onClick = { showPassword = !showPassword }) {
                Text(
                    text = if (showPassword) "Hide password" else "Show password",
                    color = Color.LightGray
                )
            }

            feedback?.let { msg ->
                Text(text = msg, color = Color(0xFFFF6B6B), fontSize = 13.sp)
            }

            Button(
                onClick = { submit() },
                enabled = !isLocked && password.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = Color.Black),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Text("Authenticate & Dismiss", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onCancelBypass,
                border = BorderStroke(1.dp, ElectricViolet),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Return to Alarm", color = Color.White)
            }
        }
    }
}
