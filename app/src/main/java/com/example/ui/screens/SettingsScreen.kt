package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.AlarmSoundType
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.VoiceMode
import com.example.domain.time.DateTimeHelper
import com.example.system.voice.BilingualVoiceEngine
import com.example.system.voice.TtsStatus
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonSectionHeader
import com.example.ui.theme.LocalR8Colors
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    ttsStatus: TtsStatus,
    onUpdatePrefs: ((UserPreferences) -> UserPreferences) -> Unit,
    onTestVoice: () -> Unit,
    onTestMorningBriefing: () -> Unit,
    onTestNightSummary: () -> Unit,
    onOpenPermissions: () -> Unit,
    onExportJson: suspend () -> String,
    onImportJson: (String, (Result<Int>) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ext = LocalR8Colors.current
    val isBn = prefs.appLanguage == AppLanguage.BENGALI

    var backupFeedback by remember { mutableStateOf<String?>(null) }
    var showJsonPasteDialog by remember { mutableStateOf(false) }
    var pastedJson by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = onExportJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                }.onSuccess {
                    backupFeedback = if (isBn) "ব্যাকআপ ফাইল সফলভাবে সংরক্ষিত হয়েছে!" else "Backup exported successfully!"
                }.onFailure { err ->
                    backupFeedback = "Export failed: ${err.localizedMessage}"
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val readRes = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                }
                readRes.onSuccess { content ->
                    onImportJson(content) { res ->
                        backupFeedback = res.fold(
                            onSuccess = { count ->
                                if (isBn) "$count টি আইটেম পুনরুদ্ধার হয়েছে।" else "Restored $count items successfully!"
                            },
                            onFailure = { e -> "Import failed: ${e.localizedMessage}" }
                        )
                    }
                }.onFailure { e ->
                    backupFeedback = "Unable to read file: ${e.localizedMessage}"
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            NeonSectionHeader(
                title = if (isBn) "সেটিংস ও প্রোফাইল" else "Settings & Profile",
                subtitle = if (isBn) "ভাষা, ভয়েস, ব্রিফিং, থিম এবং ব্যাকআপ" else "Language, voice, briefings, theme & backup"
            )
        }

        // Language & Display
        item {
            GlassCard {
                Text(if (isBn) "অ্যাপের ভাষা ও প্রদর্শন" else "Language & Display", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = prefs.appLanguage == lang,
                            onClick = { onUpdatePrefs { it.copy(appLanguage = lang) } },
                            label = { Text("${lang.labelBn} / ${lang.labelEn}") }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                SettingsSwitchRow(
                    title = if (isBn) "২৪-ঘণ্টা ফরম্যাট" else "24-Hour Clock Format",
                    checked = prefs.use24HourFormat,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(use24HourFormat = c) } }
                )
                SettingsSwitchRow(
                    title = if (isBn) "বাংলা তারিখ দেখান" else "Show Bengali Date",
                    checked = prefs.showBengaliDate,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(showBengaliDate = c) } }
                )
                SettingsSwitchRow(
                    title = if (isBn) "ডার্ক ফিউচারিস্টিক থিম" else "Futuristic Dark Theme",
                    checked = prefs.useDarkTheme,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(useDarkTheme = c) } }
                )
                SettingsSwitchRow(
                    title = if (isBn) "হ্যাপটিক ফিডব্যাক" else "Haptic Feedback",
                    checked = prefs.hapticFeedbackEnabled,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(hapticFeedbackEnabled = c) } }
                )
            }
        }

        // Bilingual Voice Engine Controls
        item {
            GlassCard(accentBorder = ext.neonGlow.copy(alpha = 0.5f)) {
                Text(if (isBn) "দ্বিভাষিক ভয়েস ইঞ্জিন" else "Bilingual Voice Engine (TTS)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VoiceMode.entries.forEach { vm ->
                        FilterChip(
                            selected = prefs.voiceMode == vm,
                            onClick = { onUpdatePrefs { it.copy(voiceMode = vm) } },
                            label = { Text(if (isBn) vm.labelBn else vm.labelEn) }
                        )
                    }
                }

                if (!ttsStatus.isBengaliAvailable) {
                    Spacer(Modifier.height(8.dp))
                    GlassCard(accentBorder = ext.warning) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = ext.warning)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.tts_bengali_missing_title), style = MaterialTheme.typography.titleMedium, color = ext.warning)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(R.string.tts_bengali_missing_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { BilingualVoiceEngine.openTtsSettings(context) }) {
                            Text(if (isBn) "TTS সেটিংস খুলুন" else "Install Bengali Voice")
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(if (isBn) "ভয়েস স্পিড: ${"%.1f".format(prefs.voiceSpeed)}x" else "Voice Speed: ${"%.1f".format(prefs.voiceSpeed)}x")
                Slider(
                    value = prefs.voiceSpeed,
                    onValueChange = { v -> onUpdatePrefs { it.copy(voiceSpeed = v) } },
                    valueRange = 0.6f..1.8f
                )
                Text(if (isBn) "ভয়েস পিচ: ${"%.1f".format(prefs.voicePitch)}" else "Voice Pitch: ${"%.1f".format(prefs.voicePitch)}")
                Slider(
                    value = prefs.voicePitch,
                    onValueChange = { v -> onUpdatePrefs { it.copy(voicePitch = v) } },
                    valueRange = 0.6f..1.6f
                )
                Text(if (isBn) "ভয়েস ভলিউম: ${(prefs.voiceVolume * 100).toInt()}%" else "Voice Volume: ${(prefs.voiceVolume * 100).toInt()}%")
                Slider(
                    value = prefs.voiceVolume,
                    onValueChange = { v -> onUpdatePrefs { it.copy(voiceVolume = v) } },
                    valueRange = 0.2f..1.0f
                )
                Button(
                    onClick = onTestVoice,
                    modifier = Modifier.testTag("test_voice_button")
                ) {
                    Icon(Icons.Filled.RecordVoiceOver, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBn) "ভয়েস টেস্ট করুন" else "Test Voice")
                }
            }
        }

        // Alarm Sound & Notifications
        item {
            GlassCard {
                Text(if (isBn) "অ্যালার্ম সাউন্ড ও নোটিফিকেশন" else "Alarm Sound & Notifications", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AlarmSoundType.entries.forEach { st ->
                        FilterChip(
                            selected = prefs.defaultAlarmSound == st,
                            onClick = { onUpdatePrefs { it.copy(defaultAlarmSound = st) } },
                            label = { Text(if (isBn) st.displayBn else st.displayEn) }
                        )
                    }
                }
                SettingsSwitchRow(
                    title = if (isBn) "রিমাইন্ডার নোটিফিকেশন" else "Reminder Notifications",
                    checked = prefs.notificationsEnabled,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(notificationsEnabled = c) } }
                )
                SettingsSwitchRow(
                    title = if (isBn) "প্রি-অ্যালার্ম নোটিফিকেশন" else "Pre-Alarm Notifications",
                    checked = prefs.preAlarmNotificationsEnabled,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(preAlarmNotificationsEnabled = c) } }
                )
            }
        }

        // Morning Briefing & Night Summary
        item {
            GlassCard {
                Text(if (isBn) "সকালের ব্রিফিং ও রাতের সারসংক্ষেপ" else "Morning Briefing & Night Summary", style = MaterialTheme.typography.titleMedium)
                SettingsSwitchRow(
                    title = if (isBn) "সকালের স্বয়ংক্রিয় ব্রিফিং" else "Auto Morning Briefing",
                    checked = prefs.morningBriefingEnabled,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(morningBriefingEnabled = c) } }
                )
                TimeStepperRow(
                    label = if (isBn) "সকাল" else "Morning",
                    hour = prefs.morningBriefingHour,
                    minute = prefs.morningBriefingMinute,
                    onHourChange = { h -> onUpdatePrefs { it.copy(morningBriefingHour = h) } },
                    onMinuteChange = { m -> onUpdatePrefs { it.copy(morningBriefingMinute = m) } }
                )
                SettingsSwitchRow(
                    title = if (isBn) "আজকের কাজ অন্তর্ভুক্ত করুন" else "Include Today's Tasks",
                    checked = prefs.morningIncludeTasks,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(morningIncludeTasks = c) } }
                )
                SettingsSwitchRow(
                    title = if (isBn) "দৈনিক স্টাডি লক্ষ্য অন্তর্ভুক্ত করুন" else "Include Study Target",
                    checked = prefs.morningIncludeStudyGoal,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(morningIncludeStudyGoal = c) } }
                )
                OutlinedButton(onClick = onTestMorningBriefing) {
                    Text(if (isBn) "সকালের ব্রিফিং শুনুন" else "Play Morning Briefing Now")
                }

                Spacer(Modifier.height(10.dp))
                SettingsSwitchRow(
                    title = if (isBn) "রাতের স্বয়ংক্রিয় সারসংক্ষেপ" else "Auto Night Summary",
                    checked = prefs.nightSummaryEnabled,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(nightSummaryEnabled = c) } }
                )
                TimeStepperRow(
                    label = if (isBn) "রাত" else "Night",
                    hour = prefs.nightSummaryHour,
                    minute = prefs.nightSummaryMinute,
                    onHourChange = { h -> onUpdatePrefs { it.copy(nightSummaryHour = h) } },
                    onMinuteChange = { m -> onUpdatePrefs { it.copy(nightSummaryMinute = m) } }
                )
                OutlinedButton(onClick = onTestNightSummary) {
                    Text(if (isBn) "রাতের সারসংক্ষেপ শুনুন" else "Play Night Summary Now")
                }
            }
        }

        // Privacy, AI & Permissions
        item {
            GlassCard {
                Text(if (isBn) "প্রাইভেসি ও অনুমতি" else "Privacy, AI & Permissions", style = MaterialTheme.typography.titleMedium)
                SettingsSwitchRow(
                    title = if (isBn) "অনলাইন Gemini AI সহকারী" else "Enable Online Gemini AI",
                    checked = prefs.aiCloudEnabled,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(aiCloudEnabled = c) } }
                )
                SettingsSwitchRow(
                    title = if (isBn) "লোকাল ভয়েস কমান্ড ইতিহাস" else "Keep Local Voice History",
                    checked = prefs.privacyStoreVoiceHistory,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(privacyStoreVoiceHistory = c) } }
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = onOpenPermissions) {
                    Icon(Icons.Filled.Shield, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBn) "অনুমতি ও ভয়েস স্ট্যাটাস" else "Permissions & Voice Status")
                }
            }
        }

        // Backup & Restore (JSON Export / Import)
        item {
            GlassCard {
                Text(if (isBn) "ব্যাকআপ ও রিস্টোর (JSON)" else "Backup & Restore (JSON)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { exportLauncher.launch("r8_daily_assistant_backup.json") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Upload, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "এক্সপোর্ট" else "Export")
                    }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "ইমপোর্ট" else "Import")
                    }
                }
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { showJsonPasteDialog = true }) {
                    Text(if (isBn) "অথবা JSON পেস্ট করে রিস্টোর করুন" else "Or Paste JSON Backup")
                }
                backupFeedback?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodyMedium, color = ext.neonGlow)
                }
            }
        }

        // Branding & About Card
        item {
            GlassCard(accentBorder = ext.purpleAccent.copy(alpha = 0.6f)) {
                Text(
                    text = "R8 DAILY ASSISTANT",
                    style = MaterialTheme.typography.titleLarge,
                    color = ext.neonGlow,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.app_tagline),
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.app_developer),
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.purpleAccent
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Offline-first Room database • AlarmManager exact scheduling • Bilingual Bengali & English Voice • Optional Firebase AI Logic",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showJsonPasteDialog) {
        AlertDialog(
            onDismissRequest = { showJsonPasteDialog = false },
            title = { Text(if (isBn) "JSON ইমপোর্ট" else "Import JSON Backup") },
            text = {
                OutlinedTextField(
                    value = pastedJson,
                    onValueChange = { pastedJson = it },
                    label = { Text("JSON") },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onImportJson(pastedJson) { res ->
                        backupFeedback = res.fold(
                            onSuccess = { "Restored $it items!" },
                            onFailure = { "Invalid JSON: ${it.localizedMessage}" }
                        )
                    }
                    showJsonPasteDialog = false
                }) { Text(if (isBn) "রিস্টোর" else "Restore") }
            },
            dismissButton = {
                TextButton(onClick = { showJsonPasteDialog = false }) { Text(if (isBn) "বাতিল" else "Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
