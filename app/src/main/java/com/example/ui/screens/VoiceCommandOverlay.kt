package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.UserPreferences
import com.example.system.voice.SpeechInputState
import com.example.ui.components.GlassCard
import com.example.ui.components.SoundWaveVisualizer
import com.example.ui.theme.LocalR8Colors
import com.example.ui.viewmodel.VoiceCommandDialogState

@Composable
fun VoiceCommandOverlay(
    state: VoiceCommandDialogState,
    speechState: SpeechInputState,
    prefs: UserPreferences,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onToggleSpeechLocale: () -> Unit,
    onSubmitTextCommand: (String) -> Unit,
    onConfirmAction: () -> Unit,
    onDismiss: () -> Unit
) {
    if (!state.isOpen) return

    val context = LocalContext.current
    val ext = LocalR8Colors.current
    val isBn = prefs.appLanguage == AppLanguage.BENGALI
    var textInput by remember { mutableStateOf("") }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onStartListening()
    }

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            accentBorder = ext.neonGlow,
            cornerRadius = 26.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBn) "R8 ভয়েস কমান্ড" else "R8 Voice Command",
                    style = MaterialTheme.typography.titleLarge,
                    color = ext.neonGlow
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onToggleSpeechLocale) {
                        Text(if (speechState.localeTag == "bn-BD") "বাংলা" else "EN")
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close voice command dialog")
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            SoundWaveVisualizer(
                isActive = speechState.isListening,
                rmsDb = speechState.rmsDb
            )
            Spacer(Modifier.height(10.dp))

            // Large Mic Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Surface(
                    onClick = {
                        if (speechState.isListening) {
                            onStopListening()
                        } else {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                onStartListening()
                            } else {
                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    shape = CircleShape,
                    color = if (speechState.isListening) ext.purpleAccent else ext.neonGlow,
                    modifier = Modifier
                        .size(72.dp)
                        .testTag("voice_dialog_mic_button")
                ) {
                    Icon(
                        imageVector = if (speechState.isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = "Tap to speak command",
                        tint = Color(0xFF04070F),
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            if (speechState.partialText.isNotBlank()) {
                Text(
                    text = speechState.partialText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = ext.neonGlow
                )
            }
            speechState.error?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.warning
                )
            }

            // Text command fallback
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it },
                    placeholder = {
                        Text(if (isBn) "কমান্ড লিখুন (যেমন: Set an alarm for 6 AM)" else "Type command (e.g. Set an alarm for 6 AM)")
                    },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("voice_text_input")
                )
                IconButton(
                    onClick = {
                        if (textInput.isNotBlank()) {
                            onSubmitTextCommand(textInput)
                            textInput = ""
                        }
                    },
                    modifier = Modifier.testTag("voice_text_submit_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Execute text command", tint = ext.neonGlow)
                }
            }

            Spacer(Modifier.height(8.dp))

            // Quick Sample Voice Command Chips
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "আজকের রুটিন বলো।",
                    "সন্ধ্যা ৮টায় Physics পড়ার রুটিন তৈরি করো।",
                    "Set an alarm for 6 AM.",
                    "Start a 45 minute study timer.",
                    "Show today's progress."
                ).forEach { sample ->
                    AssistChip(
                        onClick = { onSubmitTextCommand(sample) },
                        label = { Text(sample) }
                    )
                }
            }

            // Interpreted Intent & Confirmation Preview
            state.parsedIntent?.let { parsed ->
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.06f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = if (isBn) parsed.intentLabelBn else parsed.intentLabelEn,
                            style = MaterialTheme.typography.titleMedium,
                            color = ext.neonGlow,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isBn) parsed.previewSummaryBn else parsed.previewSummaryEn,
                            style = MaterialTheme.typography.bodyMedium
                        )

                        if (state.resultFeedback == null && parsed.requiresConfirmation) {
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onConfirmAction,
                                    modifier = Modifier.testTag("confirm_voice_action_button")
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "নিশ্চিত করুন" else "Confirm")
                                }
                                OutlinedButton(onClick = onDismiss) {
                                    Text(if (isBn) "বাতিল" else "Cancel")
                                }
                            }
                        }

                        state.resultFeedback?.let { fb ->
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = fb,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.success
                            )
                        }
                    }
                }
            }
        }
    }
}
