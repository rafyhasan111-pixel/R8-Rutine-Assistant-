package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.AiScheduleProposal
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.UserPreferences
import com.example.domain.time.DateTimeHelper
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalR8Colors
import com.example.ui.viewmodel.AiChatMessage
import com.example.ui.viewmodel.AiUiState

@Composable
fun AiAssistantScreen(
    prefs: UserPreferences,
    isOnline: Boolean,
    chatMessages: List<AiChatMessage>,
    aiUiState: AiUiState,
    scheduleProposal: AiScheduleProposal?,
    onSendMessage: (String) -> Unit,
    onGenerateSchedulePlan: (String) -> Unit,
    onConfirmScheduleProposal: () -> Unit,
    onDismissScheduleProposal: () -> Unit,
    onOpenVoiceMic: () -> Unit,
    onSpeakText: (String) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalR8Colors.current
    val isBn = prefs.appLanguage == AppLanguage.BENGALI
    var inputText by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))

        // Futuristic Hero Banner with AI Image Asset
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(118.dp)
                .clip(RoundedCornerShape(22.dp))
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_ai_hero_wave_1797486768423),
                contentDescription = "R8 AI Soundwave Banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBn) "R8 এআই সহকারী" else "R8 AI Assistant",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isOnline && prefs.aiCloudEnabled) ext.success.copy(alpha = 0.22f) else ext.warning.copy(alpha = 0.25f)
                    ) {
                        Text(
                            text = if (!prefs.aiCloudEnabled) "Offline Mode"
                            else if (isOnline) "Gemini Online"
                            else "Internet Required for AI",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOnline && prefs.aiCloudEnabled) ext.success else ext.warning,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = if (isBn) "রুটিন বিশ্লেষণ, স্মার্ট পরামর্শ ও স্টাডি প্ল্যান" else "Routine intelligence, productivity analysis & study scheduling",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFD6E4FF)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Quick Prompt & Schedule Generator Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AssistChip(
                onClick = { onGenerateSchedulePlan("Create an optimized daily study and routine schedule based on my subjects and current tasks.") },
                leadingIcon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text(if (isBn) "স্মার্ট রুটিন সাজেশন" else "Generate Study Plan") }
            )
            AssistChip(
                onClick = { onSendMessage(if (isBn) "আমার আজকের উৎপাদনশীলতা বিশ্লেষণ করো এবং উন্নতির উপায় বলো।" else "Analyze my daily productivity and suggest improvements.") },
                label = { Text(if (isBn) "উৎপাদনশীলতা বিশ্লেষণ" else "Analyze Productivity") }
            )
            AssistChip(
                onClick = { onSendMessage(if (isBn) "মিস হওয়া কাজগুলো পুনরায় সাজানোর পরামর্শ দাও।" else "Suggest how to reschedule my missed or pending tasks.") },
                label = { Text(if (isBn) "রিস্কেডিউল পরামর্শ" else "Reschedule Missed") }
            )
        }

        // Confirmation Card for AI Proposed Routine Changes
        if (scheduleProposal != null) {
            Spacer(Modifier.height(8.dp))
            GlassCard(accentBorder = ext.purpleAccent) {
                Text(
                    text = if (isBn) "প্রস্তাবিত রুটিন (নিশ্চিতকরণ প্রয়োজন)" else "Proposed Schedule (Confirmation Required)",
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.purpleAccent,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = scheduleProposal.rationale,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                scheduleProposal.items.take(4).forEach { item ->
                    Text(
                        text = "• ${DateTimeHelper.formatMinutesOfDay(item.startMinutes, prefs.use24HourFormat)} — ${item.title}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onConfirmScheduleProposal,
                        modifier = Modifier.testTag("confirm_ai_schedule_button")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBn) "রুটিনে যোগ করুন" else "Confirm & Apply")
                    }
                    OutlinedButton(onClick = onDismissScheduleProposal) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBn) "বাতিল" else "Discard")
                    }
                }
            }
        }

        if (aiUiState is AiUiState.Error) {
            Spacer(Modifier.height(8.dp))
            GlassCard(accentBorder = MaterialTheme.colorScheme.error) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = aiUiState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearError) {
                        Icon(Icons.Filled.Close, contentDescription = "Dismiss error")
                    }
                }
            }
        }

        // Chat List
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (chatMessages.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = if (isBn) {
                                "হ্যালো! আমি R8 Assistant। তোমার সেভ করা রুটিন, অ্যালার্ম এবং পড়াশোনার অগ্রগতির উপর ভিত্তি করে প্রশ্ন করতে পারো।"
                            } else {
                                "Hello! I am R8 Assistant. Ask me about your routines, study schedules, time management, or use the Mic for Bengali & English voice commands."
                            },
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
            items(chatMessages, key = { it.id }) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                ) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(0.88f),
                        accentBorder = if (msg.isUser) ext.electricAccent else ext.neonGlow.copy(alpha = 0.55f),
                        cornerRadius = 18.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (msg.isUser) (if (isBn) "আপনি" else "You")
                                else if (msg.isOfflineFallback) "R8 Offline Engine"
                                else "R8 Gemini AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (msg.isUser) ext.electricAccent else ext.neonGlow
                            )
                            if (!msg.isUser && !msg.isStreaming) {
                                IconButton(onClick = { onSpeakText(msg.text) }) {
                                    Icon(Icons.Filled.VolumeUp, contentDescription = "Speak reply", tint = ext.neonGlow)
                                }
                            }
                        }
                        Text(
                            text = msg.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
            if (aiUiState is AiUiState.Loading) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (isBn) "R8 এআই চিন্তা করছে..." else "R8 AI is thinking...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.neonGlow
                        )
                    }
                }
            }
        }

        // Input Bar + Voice Mic
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onOpenVoiceMic,
                modifier = Modifier.testTag("ai_voice_mic_button")
            ) {
                Icon(Icons.Filled.Mic, contentDescription = "Voice command input", tint = ext.neonGlow)
            }
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text(if (isBn) "বাংলা বা ইংরেজিতে লিখুন..." else "Ask AI or type command...") },
                modifier = Modifier.weight(1f),
                maxLines = 3
            )
            IconButton(
                onClick = {
                    if (inputText.isNotBlank()) {
                        onSendMessage(inputText)
                        inputText = ""
                    }
                },
                modifier = Modifier.testTag("ai_send_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message", tint = ext.neonGlow)
            }
        }
    }
}
