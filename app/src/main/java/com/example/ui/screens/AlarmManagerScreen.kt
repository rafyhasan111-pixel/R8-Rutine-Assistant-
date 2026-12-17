package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraFront
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.core.content.ContextCompat
import com.example.data.local.entity.AlarmEntity
import com.example.data.local.entity.AlarmRepeatType
import com.example.data.local.entity.AlarmSoundType
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.UserPreferences
import com.example.domain.time.DateTimeHelper
import com.example.system.alarm.AlarmScheduler
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonSectionHeader
import com.example.ui.theme.LocalR8Colors

@Composable
fun AlarmManagerScreen(
    alarms: List<AlarmEntity>,
    prefs: UserPreferences,
    onSaveAlarm: (AlarmEntity) -> Unit,
    onToggleAlarm: (AlarmEntity, Boolean) -> Unit,
    onSkipNext: (AlarmEntity) -> Unit,
    onDeleteAlarm: (AlarmEntity) -> Unit,
    onTestVoice: (AlarmEntity) -> Unit,
    onTestRingAlarm: (AlarmEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalR8Colors.current
    val isBn = prefs.appLanguage == AppLanguage.BENGALI
    val canExact = remember(alarms) { AlarmScheduler(context).canScheduleExactAlarms() }

    var showEditor by remember { mutableStateOf(false) }
    var editingAlarm by remember { mutableStateOf<AlarmEntity?>(null) }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingAlarm = null
                    showEditor = true
                },
                containerColor = ext.neonGlow,
                contentColor = Color(0xFF04070F),
                modifier = Modifier.testTag("add_alarm_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Smart Alarm")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(10.dp))
            NeonSectionHeader(
                title = if (isBn) "স্মার্ট ও আল্ট্রা প্রো অ্যালার্ম" else "Smart & Ultra Pro Alarms",
                subtitle = if (isBn) "বন্ধ না করা পর্যন্ত বাজবে • আল্ট্রা প্রো-তে সেলফি" else "Rings until stopped • Ultra Pro requires selfie"
            )

            if (!canExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Spacer(Modifier.height(8.dp))
                GlassCard(accentBorder = ext.warning) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = ext.warning)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBn) "সঠিক সময়ে অ্যালার্মের অনুমতি প্রয়োজন" else "Exact Alarm Permission Recommended",
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.warning
                            )
                            Text(
                                text = if (isBn) {
                                    "সঠিক সেকেন্ডে অ্যালার্ম বাজাতে অ্যান্ড্রয়েড সেটিংস থেকে অনুমোদন দিন।"
                                } else {
                                    "Grant exact alarm access so alarms fire precisely even in Doze mode."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                            runCatching { context.startActivity(intent) }
                        }
                    ) {
                        Text(if (isBn) "অনুমতি দিন" else "Grant Exact Alarm")
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (alarms.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    GlassCard {
                        Text(
                            text = if (isBn) "কোনো অ্যালার্ম সেট করা নেই" else "No Smart Alarms Yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (isBn) {
                                "নিচের '+' বাটনে ট্যাপ করে সাধারণ বা আল্ট্রা প্রো (সেলফি) অ্যালার্ম তৈরি করুন।"
                            } else {
                                "Tap '+' to schedule a continuous alarm or an Ultra Pro Selfie alarm."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(alarms, key = { it.id }) { alarm ->
                        GlassCard(
                            accentBorder = when {
                                alarm.isEnabled && alarm.isUltraProSelfie -> ext.purpleAccent
                                alarm.isEnabled -> ext.neonGlow.copy(alpha = 0.55f)
                                else -> ext.glassBorder
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    if (alarm.isUltraProSelfie) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = ext.purpleAccent.copy(alpha = 0.24f)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    Icons.Filled.CameraFront,
                                                    contentDescription = null,
                                                    tint = ext.neonGlow,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = if (isBn) "আল্ট্রা প্রো • সেলফি" else "ULTRA PRO • SELFIE",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ext.neonGlow,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                    }
                                    Text(
                                        text = DateTimeHelper.formatTime(alarm.hour, alarm.minute, prefs.use24HourFormat, isBn),
                                        style = MaterialTheme.typography.displaySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (alarm.isEnabled) ext.neonGlow else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = alarm.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = "${DateTimeHelper.formatDayMaskShort(alarm.repeatDaysMask, isBn)} • " +
                                            (if (alarm.voiceAnnouncementEnabled) (if (isBn) "ভয়েস চালু" else "Voice ON") else (if (isBn) "ভয়েস বন্ধ" else "Voice OFF")) +
                                            (if (alarm.preAlarmMinutes > 0) " • Pre ${alarm.preAlarmMinutes}m" else ""),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (alarm.skipNextEpochDay != null) {
                                        Text(
                                            text = if (isBn) "পরবর্তী অ্যালার্ম স্কিপ করা হয়েছে" else "Next occurrence skipped",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.warning
                                        )
                                    }
                                }
                                Switch(
                                    checked = alarm.isEnabled,
                                    onCheckedChange = { onToggleAlarm(alarm, it) }
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                IconButton(onClick = { onTestRingAlarm(alarm) }) {
                                    Icon(
                                        Icons.Filled.NotificationsActive,
                                        contentDescription = "Ring alarm now",
                                        tint = if (alarm.isUltraProSelfie) ext.purpleAccent else ext.neonGlow
                                    )
                                }
                                IconButton(onClick = { onTestVoice(alarm) }) {
                                    Icon(Icons.Filled.RecordVoiceOver, contentDescription = "Test alarm voice", tint = ext.neonGlow)
                                }
                                if (alarm.isEnabled) {
                                    IconButton(onClick = { onSkipNext(alarm) }) {
                                        Icon(Icons.Filled.FastForward, contentDescription = "Skip next occurrence")
                                    }
                                }
                                IconButton(onClick = {
                                    editingAlarm = alarm
                                    showEditor = true
                                }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit alarm")
                                }
                                IconButton(onClick = { onDeleteAlarm(alarm) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete alarm", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        AlarmEditorDialog(
            initial = editingAlarm,
            prefs = prefs,
            onDismiss = { showEditor = false },
            onSave = {
                onSaveAlarm(it)
                showEditor = false
            }
        )
    }
}

@Composable
private fun AlarmEditorDialog(
    initial: AlarmEntity?,
    prefs: UserPreferences,
    onDismiss: () -> Unit,
    onSave: (AlarmEntity) -> Unit
) {
    val context = LocalContext.current
    val ext = LocalR8Colors.current
    val isBn = prefs.appLanguage == AppLanguage.BENGALI
    var title by remember { mutableStateOf(initial?.title ?: "Morning Wake Up") }
    var hour by remember { mutableIntStateOf(initial?.hour ?: 6) }
    var minute by remember { mutableIntStateOf(initial?.minute ?: 0) }
    var repeatType by remember {
        mutableStateOf(
            initial?.repeatType?.let { runCatching { AlarmRepeatType.valueOf(it) }.getOrNull() }
                ?: AlarmRepeatType.DAILY
        )
    }
    var daysMask by remember { mutableIntStateOf(initial?.repeatDaysMask ?: 127) }
    var soundType by remember {
        mutableStateOf(
            initial?.soundType?.let { runCatching { AlarmSoundType.valueOf(it) }.getOrNull() }
                ?: prefs.defaultAlarmSound
        )
    }
    var snoozeMinutes by remember { mutableIntStateOf(initial?.snoozeMinutes ?: 10) }
    var preAlarmMinutes by remember { mutableIntStateOf(initial?.preAlarmMinutes ?: 10) }
    var isUltraProSelfie by remember { mutableStateOf(initial?.isUltraProSelfie ?: false) }
    var voiceEnabled by remember { mutableStateOf(initial?.voiceAnnouncementEnabled ?: true) }
    var customVoiceMessage by remember { mutableStateOf(initial?.customVoiceMessage ?: "") }
    var voiceVolume by remember { mutableFloatStateOf(initial?.voiceVolume ?: prefs.voiceVolume) }
    var speechSpeed by remember { mutableFloatStateOf(initial?.speechSpeed ?: prefs.voiceSpeed) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) (if (isBn) "নতুন অ্যালার্ম" else "New Smart Alarm")
                else (if (isBn) "অ্যালার্ম সম্পাদনা" else "Edit Smart Alarm")
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (isBn) "অ্যালার্মের নাম" else "Alarm Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                TimeStepperRow(
                    label = if (isBn) "সময়" else "Time",
                    hour = hour,
                    minute = minute,
                    onHourChange = { hour = it },
                    onMinuteChange = { minute = it }
                )

                // Ultra Pro Selfie Alarm Mode Card
                GlassCard(
                    accentBorder = if (isUltraProSelfie) ext.purpleAccent else ext.glassBorder,
                    cornerRadius = 16.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBn) "আল্ট্রা প্রো অ্যালার্ম (সেলফি)" else "Ultra Pro Alarm (Selfie)",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isUltraProSelfie) ext.neonGlow else MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isBn) {
                                    "চালু থাকলে অ্যালার্ম বন্ধ করতে লাইভ সেলফি তুলতে হবে।"
                                } else {
                                    "Requires taking a live front-camera selfie to stop the alarm."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isUltraProSelfie,
                            onCheckedChange = { checked ->
                                isUltraProSelfie = checked
                                if (checked) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        cameraLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                }
                            },
                            modifier = Modifier.testTag("ultra_pro_alarm_switch")
                        )
                    }
                }

                Text(if (isBn) "পুনরাবৃত্তি" else "Repeat Schedule", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AlarmRepeatType.entries.forEach { rt ->
                        FilterChip(
                            selected = repeatType == rt,
                            onClick = {
                                repeatType = rt
                                daysMask = when (rt) {
                                    AlarmRepeatType.ONCE -> 0
                                    AlarmRepeatType.DAILY -> 127
                                    AlarmRepeatType.WEEKLY -> 1
                                    AlarmRepeatType.CUSTOM -> if (daysMask == 0) 31 else daysMask
                                }
                            },
                            label = { Text(if (isBn) rt.displayBn else rt.displayEn) }
                        )
                    }
                }

                if (repeatType == AlarmRepeatType.CUSTOM || repeatType == AlarmRepeatType.WEEKLY) {
                    val labels = if (isBn) listOf("সোম", "মঙ্গল", "বুধ", "বৃহঃ", "শুক্র", "শনি", "রবি")
                    else listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        labels.forEachIndexed { idx, lbl ->
                            val bit = 1 shl idx
                            FilterChip(
                                selected = (daysMask and bit) != 0,
                                onClick = { daysMask = daysMask xor bit },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }

                Text(if (isBn) "অ্যালার্ম টোন" else "Alarm Tone", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AlarmSoundType.entries.forEach { st ->
                        FilterChip(
                            selected = soundType == st,
                            onClick = { soundType = st },
                            label = { Text(if (isBn) st.displayBn else st.displayEn) }
                        )
                    }
                }

                Text(if (isBn) "স্নুজ (মিনিট): $snoozeMinutes" else "Snooze: ${snoozeMinutes}m", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5, 10, 15, 20).forEach { m ->
                        FilterChip(
                            selected = snoozeMinutes == m,
                            onClick = { snoozeMinutes = m },
                            label = { Text("${m}m") }
                        )
                    }
                }

                Text(if (isBn) "প্রি-অ্যালার্ম নোটিফিকেশন: ${preAlarmMinutes}m" else "Pre-Alarm Alert: ${preAlarmMinutes}m", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 5, 10, 15).forEach { m ->
                        FilterChip(
                            selected = preAlarmMinutes == m,
                            onClick = { preAlarmMinutes = m },
                            label = { Text(if (m == 0) "Off" else "${m}m") }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (isBn) "ভয়েস ঘোষণা" else "Voice Announcement")
                    Switch(checked = voiceEnabled, onCheckedChange = { voiceEnabled = it })
                }

                if (voiceEnabled) {
                    OutlinedTextField(
                        value = customVoiceMessage,
                        onValueChange = { customVoiceMessage = it },
                        label = { Text(if (isBn) "কাস্টম ভয়েস বার্তা (ঐচ্ছিক)" else "Custom Voice Message (Optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(if (isBn) "ভয়েস ভলিউম: ${(voiceVolume * 100).toInt()}%" else "Voice Volume: ${(voiceVolume * 100).toInt()}%")
                    Slider(value = voiceVolume, onValueChange = { voiceVolume = it }, valueRange = 0.2f..1.0f)

                    Text(if (isBn) "কথার গতি: ${"%.1f".format(speechSpeed)}x" else "Speech Speed: ${"%.1f".format(speechSpeed)}x")
                    Slider(value = speechSpeed, onValueChange = { speechSpeed = it }, valueRange = 0.6f..1.8f)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        AlarmEntity(
                            id = initial?.id ?: 0L,
                            title = title.ifBlank { "Smart Alarm" },
                            hour = hour,
                            minute = minute,
                            repeatDaysMask = if (repeatType == AlarmRepeatType.ONCE) 0 else daysMask,
                            repeatType = repeatType.name,
                            isEnabled = true,
                            snoozeMinutes = snoozeMinutes,
                            soundType = soundType.name,
                            voiceAnnouncementEnabled = voiceEnabled,
                            customVoiceMessage = customVoiceMessage.trim(),
                            voiceVolume = voiceVolume,
                            speechSpeed = speechSpeed,
                            preAlarmMinutes = preAlarmMinutes,
                            isUltraProSelfie = isUltraProSelfie
                        )
                    )
                },
                modifier = Modifier.testTag("save_alarm_button")
            ) {
                Text(if (isBn) "সংরক্ষণ" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isBn) "বাতিল" else "Cancel") }
        }
    )
}
