package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.ReminderEntity
import com.example.data.local.entity.TaskPriority
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.UserPreferences
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonSectionHeader
import com.example.ui.theme.LocalR8Colors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun RemindersScreen(
    prefs: UserPreferences,
    reminders: List<ReminderEntity>,
    onBack: () -> Unit,
    onSaveReminder: (ReminderEntity) -> Unit,
    onCompleteReminder: (ReminderEntity) -> Unit,
    onSnoozeReminder: (ReminderEntity) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit,
    onSpeakReminder: (ReminderEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalR8Colors.current
    val isBn = prefs.appLanguage == AppLanguage.BENGALI
    var showHistory by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val displayed = remember(reminders, showHistory) {
        if (showHistory) reminders.filter { it.isCompleted || it.isMissed || !it.isEnabled }
        else reminders.filter { !it.isCompleted && it.isEnabled }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = ext.neonGlow,
                contentColor = Color(0xFF04070F),
                modifier = Modifier.testTag("add_reminder_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Reminder")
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(4.dp))
                NeonSectionHeader(
                    title = if (isBn) "স্মার্ট রিমাইন্ডার" else "Smart Reminders",
                    subtitle = if (isBn) "অগ্রিম সতর্কতা, স্নুজ ও ইতিহাস" else "Advance alerts, snooze & history"
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showHistory,
                    onClick = { showHistory = false },
                    label = { Text(if (isBn) "সক্রিয়" else "Active") }
                )
                FilterChip(
                    selected = showHistory,
                    onClick = { showHistory = true },
                    label = { Text(if (isBn) "ইতিহাস" else "History") }
                )
            }

            Spacer(Modifier.height(10.dp))

            if (displayed.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    GlassCard {
                        Text(
                            text = if (showHistory) {
                                if (isBn) "রিমাইন্ডার ইতিহাস খালি।" else "No reminder history yet."
                            } else {
                                if (isBn) "কোনো সক্রিয় রিমাইন্ডার নেই।" else "No active reminders. Tap '+' to add one."
                            },
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            } else {
                val sdf = remember { SimpleDateFormat("EEE, MMM d • hh:mm a", Locale.ENGLISH) }
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(displayed, key = { it.id }) { rem ->
                        GlassCard(
                            accentBorder = when {
                                rem.isMissed -> MaterialTheme.colorScheme.error
                                rem.isCompleted -> ext.success
                                else -> ext.neonGlow.copy(alpha = 0.5f)
                            }
                        ) {
                            Text(rem.title, style = MaterialTheme.typography.titleMedium)
                            if (rem.message.isNotBlank()) {
                                Text(rem.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${sdf.format(Date(rem.triggerTimeMillis))} • Advance ${rem.advanceMinutes}m" +
                                    (if (rem.repeatIntervalMinutes > 0) " • Every ${rem.repeatIntervalMinutes}m" else "") +
                                    (if (rem.isMissed) " • MISSED" else ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (rem.isMissed) MaterialTheme.colorScheme.error else ext.neonGlow
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                IconButton(onClick = { onSpeakReminder(rem) }) {
                                    Icon(Icons.Filled.VolumeUp, contentDescription = "Announce reminder", tint = ext.neonGlow)
                                }
                                if (!rem.isCompleted) {
                                    IconButton(onClick = { onSnoozeReminder(rem) }) {
                                        Icon(Icons.Filled.Snooze, contentDescription = "Snooze 10m")
                                    }
                                    IconButton(onClick = { onCompleteReminder(rem) }) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = "Complete reminder", tint = ext.success)
                                    }
                                }
                                IconButton(onClick = { onDeleteReminder(rem) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete reminder", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateReminderDialog(
            isBn = isBn,
            onDismiss = { showCreateDialog = false },
            onSave = {
                onSaveReminder(it)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun CreateReminderDialog(
    isBn: Boolean,
    onDismiss: () -> Unit,
    onSave: (ReminderEntity) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var customAnnouncement by remember { mutableStateOf("") }
    var hour by remember { mutableIntStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) }
    var minute by remember { mutableIntStateOf((Calendar.getInstance().get(Calendar.MINUTE) + 15) % 60) }
    var advanceMinutes by remember { mutableIntStateOf(10) }
    var repeatInterval by remember { mutableIntStateOf(0) }
    var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isBn) "নতুন রিমাইন্ডার" else "New Smart Reminder") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (isBn) "শিরোনাম" else "Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text(if (isBn) "বিবরণ" else "Notes / Details") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = customAnnouncement,
                    onValueChange = { customAnnouncement = it },
                    label = { Text(if (isBn) "কাস্টম ভয়েস বার্তা (ঐচ্ছিক)" else "Custom Voice Text (Optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                TimeStepperRow(
                    label = if (isBn) "সময়" else "Time",
                    hour = hour,
                    minute = minute,
                    onHourChange = { hour = it },
                    onMinuteChange = { minute = it }
                )
                Text(if (isBn) "অগ্রিম সতর্কতা" else "Advance Alert", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0, 5, 10, 15, 30).forEach { m ->
                        FilterChip(
                            selected = advanceMinutes == m,
                            onClick = { advanceMinutes = m },
                            label = { Text(if (m == 0) "At time" else "${m}m") }
                        )
                    }
                }
                Text(if (isBn) "পুনরাবৃত্তি ব্যবধান" else "Repeat Interval", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0 to "Once", 30 to "30m", 60 to "1h", 1440 to "Daily").forEach { (mins, lbl) ->
                        FilterChip(
                            selected = repeatInterval == mins,
                            onClick = { repeatInterval = mins },
                            label = { Text(lbl) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(if (isBn) p.displayBn else p.displayEn) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        val cal = Calendar.getInstance().apply {
                            set(Calendar.HOUR_OF_DAY, hour)
                            set(Calendar.MINUTE, minute)
                            set(Calendar.SECOND, 0)
                            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
                        }
                        onSave(
                            ReminderEntity(
                                title = title.trim(),
                                message = message.trim(),
                                customAnnouncementText = customAnnouncement.trim(),
                                triggerTimeMillis = cal.timeInMillis,
                                repeatIntervalMinutes = repeatInterval,
                                priority = priority.name,
                                advanceMinutes = advanceMinutes
                            )
                        )
                    }
                }
            ) { Text(if (isBn) "সংরক্ষণ" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (isBn) "বাতিল" else "Cancel") } }
    )
}
