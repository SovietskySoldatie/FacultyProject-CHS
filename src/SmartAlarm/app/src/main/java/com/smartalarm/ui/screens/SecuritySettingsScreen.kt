package com.smartalarm.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartalarm.domain.service.DefaultEmergencyBypassService
import com.smartalarm.domain.service.EmergencyBypassService

@Composable
fun SecuritySettingsScreen(
    bypassService: EmergencyBypassService,
    onBack: () -> Unit
) {
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var isDefault by remember { mutableStateOf(bypassService.isUsingDefaultPassword()) }

    val complexity = remember(newPassword) {
        bypassService.validatePasswordComplexity(newPassword)
    }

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
            TextButton(onClick = onBack) {
                Text("Back", color = NeonLime, fontWeight = FontWeight.Bold)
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
            colors = CardDefaults.cardColors(containerColor = CardBg),
            border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Master Password Status", color = Color.White, fontWeight = FontWeight.Bold)
                Text(
                    text = if (isDefault) {
                        "Prototype default password active: ${DefaultEmergencyBypassService.DEFAULT_PROTOTYPE_PASSWORD}"
                    } else {
                        "Custom master bypass password is active (salted SHA-256)."
                    },
                    color = NeonLime,
                    fontSize = 13.sp
                )
                Text(
                    text = "3 consecutive wrong attempts trigger progressive lockouts (15s -> 30s -> 60s).",
                    color = Color.Gray,
                    fontSize = 12.sp
                )
            }
        }

        OutlinedTextField(
            value = newPassword,
            onValueChange = {
                newPassword = it
                statusMessage = null
            },
            label = { Text("New Master Password", color = Color.Gray) },
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = NeonLime,
                unfocusedBorderColor = Color.DarkGray,
                cursorColor = NeonLime
            ),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = confirmPassword,
            onValueChange = {
                confirmPassword = it
                statusMessage = null
            },
            label = { Text("Confirm Password", color = Color.Gray) },
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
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

        Card(
            colors = CardDefaults.cardColors(containerColor = CardBg),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Password Complexity Rules", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                ComplexityRow("At least 8 characters", newPassword.length >= 8)
                ComplexityRow("Uppercase letter (A-Z)", newPassword.any { it.isUpperCase() })
                ComplexityRow("Lowercase letter (a-z)", newPassword.any { it.isLowerCase() })
                ComplexityRow("Digit (0-9)", newPassword.any { it.isDigit() })
                ComplexityRow("Special character (!@#\$...)", newPassword.any { !it.isLetterOrDigit() })
            }
        }

        statusMessage?.let { msg ->
            Text(
                text = msg,
                color = if (isError) Color(0xFFFF6B6B) else NeonLime,
                fontSize = 13.sp
            )
        }

        Button(
            onClick = {
                if (newPassword != confirmPassword) {
                    statusMessage = "Passwords do not match."
                    isError = true
                    return@Button
                }
                val result = bypassService.setMasterPassword(newPassword, isDefault = false)
                if (result.isValid) {
                    statusMessage = "Master bypass password updated."
                    isError = false
                    isDefault = false
                    newPassword = ""
                    confirmPassword = ""
                } else {
                    statusMessage = result.errors.joinToString("\n")
                    isError = true
                }
            },
            enabled = complexity.isValid && confirmPassword.isNotEmpty(),
            colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = Color.Black),
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Text("Update Master Password", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ComplexityRow(label: String, met: Boolean) {
    Text(
        text = "${if (met) "✓" else "•"} $label",
        color = if (met) NeonLime else Color.Gray,
        fontSize = 12.sp
    )
}
