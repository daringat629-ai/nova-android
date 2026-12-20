package com.finwise.app.presentation.screens

import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.finwise.app.R
import com.finwise.app.utils.Security

@Composable
fun LockScreen(pinHash: String, biometric: Boolean, activity: AppCompatActivity, onUnlock: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    val title = stringResource(R.string.biometric)

    fun showBiometric() {
        val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { onUnlock() }
        })
        prompt.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle("FinWise").setSubtitle(title).setNegativeButtonText("PIN-код").build())
    }
    LaunchedEffect(Unit) { if (biometric) showBiometric() }

    fun press(d: String) {
        if (pin.length >= 8) return
        pin += d; error = false
        if (pin.length >= 4 && Security.check(pin, pinHash)) onUnlock()
        else if (pin.length == 8) { error = true; pin = "" }
    }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(Icons.Filled.Lock, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(12.dp))
            Text(stringResource(if (error) R.string.pin_wrong else R.string.pin_enter), style = MaterialTheme.typography.titleMedium,
                color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(maxOf(4, pin.length)) { i ->
                    Box(Modifier.size(14.dp).clip(CircleShape).background(if (i < pin.length) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant))
                }
            }
            Spacer(Modifier.height(32.dp))
            val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("bio", "0", "del"))
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    row.forEach { k ->
                        FilledTonalButton(onClick = {
                            if (k == "del") { pin = pin.dropLast(1) } else if (k == "bio") { if (biometric) showBiometric() } else { press(k) }
                        }, modifier = Modifier.size(72.dp), shape = CircleShape, contentPadding = PaddingValues(0.dp), enabled = k != "bio" || biometric) {
                            when (k) {
                                "del" -> Icon(Icons.AutoMirrored.Filled.Backspace, null)
                                "bio" -> Icon(Icons.Filled.Fingerprint, null)
                                else -> Text(k, style = MaterialTheme.typography.headlineSmall)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            if (pin.length >= 4) TextButton(onClick = { error = true; pin = "" }) { Text("Неверно? Очистить") }
        }
    }
}
