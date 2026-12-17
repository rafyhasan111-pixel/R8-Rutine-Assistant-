package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.StudySessionEntity
import com.example.data.local.entity.StudySubjectEntity
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.UserPreferences
import com.example.domain.time.DateTimeHelper
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonSectionHeader
import com.example.ui.theme.LocalR8Colors
import com.example.ui.viewmodel.StudyTimerState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StudyPlannerScreen(
    prefs: UserPreferences,
    subjects: List<StudySubjectEntity>,
    sessions: List<StudySessionEntity>,
    timerState: StudyTimerState,
    onBack: () -> Unit,
    onStartTimer: (Long?, String, Int, Int) -> Unit,
    onTogglePause: () -> Unit,
    onResetTimer: () -> Unit,
    onSaveSubject: (StudySubjectEntity) -> Unit,
    onDeleteSubject: (StudySubjectEntity) -> Unit,
    onUpdateChapters: (StudySubjectEntity, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalR8Colors.current
    val isBn = prefs.appLanguage == AppLanguage.BENGALI
    var selectedSubject by remember(subjects) { mutableStateOf(subjects.firstOrNull()) }
    var customStudyMins by remember { mutableIntStateOf(25) }
    var customBreakMins by remember { mutableIntStateOf(5) }
    var showSubjectEditor by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<StudySubjectEntity?>(null) }

    val totalPhaseSeconds = (if (timerState.isBreakPhase) timerState.breakMinutes else timerState.studyMinutes) * 60
    val progress = if (totalPhaseSeconds > 0) timerState.remainingSeconds.toFloat() / totalPhaseSeconds else 1f
    val mins = timerState.remainingSeconds / 60
    val secs = timerState.remainingSeconds % 60
    val timerDisplay = String.format(Locale.US, "%02d:%02d", mins, secs).let {
        if (isBn) DateTimeHelper.toBengaliDigits(it) else it
    }

    val todayEpoch = DateTimeHelper.currentEpochDay()

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingSubject = null
                    showSubjectEditor = true
                },
                containerColor = ext.neonGlow,
                contentColor = Color(0xFF04070F),
                modifier = Modifier.testTag("add_subject_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Study Subject")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Spacer(Modifier.width(4.dp))
                    NeonSectionHeader(
                        title = if (isBn) "স্টাডি প্ল্যানার ও পোমোডোরো" else "Study Planner & Pomodoro",
                        subtitle = if (isBn) "বিষয়, অধ্যায় ও পরীক্ষার কাউন্টডাউন" else "Subjects, chapters, timer & exam countdown"
                    )
                }
            }

            // Pomodoro / Custom Timer Card
            item {
                GlassCard(accentBorder = ext.neonGlow.copy(alpha = 0.6f), cornerRadius = 24.dp) {
                    Text(
                        text = if (timerState.isBreakPhase) {
                            if (isBn) "বিরতির সময় (${timerState.subjectName})" else "Break Time (${timerState.subjectName})"
                        } else {
                            if (isBn) "ফোকাস টাইমার: ${timerState.subjectName}" else "Focus Timer: ${timerState.subjectName}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = ext.neonGlow
                    )
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(164.dp)) {
                            val stroke = 10.dp.toPx()
                            drawArc(
                                color = Color.White.copy(alpha = 0.1f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            drawArc(
                                brush = Brush.sweepGradient(listOf(ext.neonGlow, ext.electricAccent, ext.purpleAccent, ext.neonGlow)),
                                startAngle = -90f,
                                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = timerDisplay,
                                style = MaterialTheme.typography.displayLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = if (timerState.isBreakPhase) "BREAK" else "FOCUS",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (timerState.isBreakPhase) ext.success else ext.purpleAccent
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(25 to 5, 45 to 10, 60 to 15).forEach { (st, br) ->
                            FilterChip(
                                selected = customStudyMins == st && customBreakMins == br,
                                onClick = {
                                    customStudyMins = st
                                    customBreakMins = br
                                },
                                label = { Text("${st}m / ${br}m") }
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (timerState.isRunning || timerState.remainingSeconds != timerState.studyMinutes * 60) {
                                    onTogglePause()
                                } else {
                                    onStartTimer(
                                        selectedSubject?.id,
                                        selectedSubject?.name ?: "Study",
                                        customStudyMins,
                                        customBreakMins
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("study_timer_start_button")
                        ) {
                            Icon(
                                if (timerState.isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (timerState.isRunning) (if (isBn) "বিরতি" else "Pause")
                                else (if (isBn) "শুরু করুন" else "Start")
                            )
                        }
                        OutlinedButton(onClick = onResetTimer) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Reset timer")
                            Spacer(Modifier.width(4.dp))
                            Text(if (isBn) "রিসেট" else "Reset")
                        }
                    }
                }
            }

            // Subjects & Chapter Progress
            item {
                NeonSectionHeader(
                    title = if (isBn) "বিষয়সমূহ ও অধ্যায়" else "Subjects & Chapter Tracker",
                    subtitle = if (isBn) "টাইমারের জন্য বিষয় নির্বাচন করুন" else "Tap a subject to focus or update chapters"
                )
            }

            items(subjects, key = { it.id }) { subj ->
                val accent = Color(subj.colorHex)
                val chapterRatio = if (subj.totalChapters > 0) {
                    subj.completedChapters.toFloat() / subj.totalChapters
                } else 0f
                val examDaysLeft = subj.examDateEpochDay?.let { (it - todayEpoch).coerceAtLeast(0L) }
                val loggedMins = sessions.filter { it.subjectId == subj.id }.sumOf { it.durationMinutes }

                GlassCard(
                    accentBorder = if (selectedSubject?.id == subj.id) ext.neonGlow else accent.copy(alpha = 0.4f),
                    onClick = { selectedSubject = subj }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = subj.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "${subj.completedChapters}/${subj.totalChapters} chapters • " +
                                    "Goal ${subj.targetMinutesPerDay}m/day • Logged ${loggedMins}m" +
                                    (if (examDaysLeft != null) " • Exam in ${examDaysLeft}d" else ""),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row {
                            IconButton(onClick = {
                                editingSubject = subj
                                showSubjectEditor = true
                            }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit subject")
                            }
                            IconButton(onClick = { onDeleteSubject(subj) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete subject", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { chapterRatio.coerceIn(0f, 1f) },
                        color = accent,
                        trackColor = Color.White.copy(alpha = 0.1f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isBn) "সম্পন্ন অধ্যায়" else "Completed Chapters",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onUpdateChapters(subj, subj.completedChapters - 1) }) { Text("-1") }
                            Text("${subj.completedChapters}/${subj.totalChapters}", style = MaterialTheme.typography.labelLarge)
                            TextButton(onClick = { onUpdateChapters(subj, subj.completedChapters + 1) }) { Text("+1") }
                        }
                    }
                }
            }

            // Recent Study History
            item {
                NeonSectionHeader(
                    title = if (isBn) "সাম্প্রতিক স্টাডি সেশন" else "Study History",
                    subtitle = "${sessions.size} completed sessions"
                )
            }

            if (sessions.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = if (isBn) "এখনো কোনো স্টাডি সেশন রেকর্ড হয়নি।" else "No study sessions recorded yet. Start the focus timer above!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(sessions.take(10), key = { it.id }) { session ->
                    val sdf = remember { SimpleDateFormat("MMM d, hh:mm a", Locale.ENGLISH) }
                    GlassCard(cornerRadius = 16.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(session.subjectName, style = MaterialTheme.typography.titleMedium)
                                Text(sdf.format(Date(session.completedAtMillis)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = "${session.durationMinutes} min",
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.neonGlow
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSubjectEditor) {
        SubjectEditorDialog(
            initial = editingSubject,
            isBn = isBn,
            onDismiss = { showSubjectEditor = false },
            onSave = {
                onSaveSubject(it)
                showSubjectEditor = false
            }
        )
    }
}

@Composable
private fun SubjectEditorDialog(
    initial: StudySubjectEntity?,
    isBn: Boolean,
    onDismiss: () -> Unit,
    onSave: (StudySubjectEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var totalChapters by remember { mutableStateOf((initial?.totalChapters ?: 12).toString()) }
    var targetMins by remember { mutableStateOf((initial?.targetMinutesPerDay ?: 60).toString()) }
    var examDaysAhead by remember {
        val today = DateTimeHelper.currentEpochDay()
        val diff = initial?.examDateEpochDay?.let { (it - today).coerceAtLeast(0L).toString() } ?: ""
        mutableStateOf(diff)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) (if (isBn) "নতুন বিষয় যোগ" else "Add Subject") else (if (isBn) "বিষয় সম্পাদনা" else "Edit Subject")) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (isBn) "বিষয়ের নাম" else "Subject Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = totalChapters,
                    onValueChange = { totalChapters = it.filter { c -> c.isDigit() } },
                    label = { Text(if (isBn) "মোট অধ্যায়" else "Total Chapters") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetMins,
                    onValueChange = { targetMins = it.filter { c -> c.isDigit() } },
                    label = { Text(if (isBn) "দৈনিক লক্ষ্য (মিনিট)" else "Daily Target (minutes)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = examDaysAhead,
                    onValueChange = { examDaysAhead = it.filter { c -> c.isDigit() } },
                    label = { Text(if (isBn) "পরীক্ষা কত দিন পর (ঐচ্ছিক)" else "Exam in Days (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        val today = DateTimeHelper.currentEpochDay()
                        val examEpoch = examDaysAhead.toLongOrNull()?.let { today + it }
                        onSave(
                            StudySubjectEntity(
                                id = initial?.id ?: 0L,
                                name = name.trim(),
                                iconKey = initial?.iconKey ?: "menu_book",
                                examDateEpochDay = examEpoch,
                                targetMinutesPerDay = targetMins.toIntOrNull()?.coerceIn(10, 600) ?: 60,
                                totalChapters = totalChapters.toIntOrNull()?.coerceIn(1, 200) ?: 10,
                                completedChapters = initial?.completedChapters ?: 0,
                                colorHex = initial?.colorHex ?: 0xFF00F5FF
                            )
                        )
                    }
                }
            ) { Text(if (isBn) "সংরক্ষণ" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (isBn) "বাতিল" else "Cancel") } }
    )
}
