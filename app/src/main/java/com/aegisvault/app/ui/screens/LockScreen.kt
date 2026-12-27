package com.aegisvault.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aegisvault.app.R

@Composable
fun LockScreen(
    isSetupMode: Boolean,
    biometricAvailable: Boolean,
    onSetPin: (String) -> Unit,
    onVerifyPin: (String) -> Boolean,
    onUnlocked: () -> Unit,
    onRequestBiometric: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var firstPin by remember { mutableStateOf<String?>(null) }
    var errorRes by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(isSetupMode, biometricAvailable) {
        if (!isSetupMode && biometricAvailable) {
            onRequestBiometric()
        }
    }

    val titleRes = when {
        isSetupMode && firstPin == null -> R.string.lock_setup_title
        isSetupMode -> R.string.lock_confirm_title
        else -> R.string.lock_enter_title
    }
    val subtitleRes = if (isSetupMode) R.string.lock_setup_subtitle else R.string.lock_enter_subtitle

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(subtitleRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(28.dp))

            OutlinedTextField(
                value = pin,
                onValueChange = { input ->
                    if (input.length <= 8 && input.all { it.isDigit() }) {
                        pin = input
                        errorRes = null
                    }
                },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                placeholder = { Text("••••") },
                isError = errorRes != null,
                supportingText = {
                    errorRes?.let { Text(stringResource(it)) }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    if (pin.length < 4) {
                        errorRes = R.string.lock_pin_short
                        return@Button
                    }
                    if (isSetupMode) {
                        if (firstPin == null) {
                            firstPin = pin
                            pin = ""
                        } else if (firstPin == pin) {
                            onSetPin(pin)
                            onUnlocked()
                        } else {
                            firstPin = null
                            pin = ""
                            errorRes = R.string.lock_pin_mismatch
                        }
                    } else {
                        if (onVerifyPin(pin)) {
                            onUnlocked()
                        } else {
                            pin = ""
                            errorRes = R.string.lock_pin_wrong
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = stringResource(
                        if (isSetupMode && firstPin == null) R.string.lock_continue else R.string.lock_unlock
                    )
                )
            }

            if (!isSetupMode && biometricAvailable) {
                Spacer(Modifier.height(16.dp))
                TextButton(onClick = onRequestBiometric) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.lock_use_biometric))
                }
            }

            Spacer(Modifier.height(28.dp))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = stringResource(R.string.zero_network_badge),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }
    }
}
