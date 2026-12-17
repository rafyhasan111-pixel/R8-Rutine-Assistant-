package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.CompletedTaskEntity
import com.example.data.local.entity.RepeatFrequency
import com.example.data.local.entity.RoutineCategory
import com.example.data.local.entity.RoutineEntity
import com.example.data.local.entity.TaskPriority
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.UserPreferences
import com.example.domain.time.DateTimeHelper
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonSectionHeader
import com.example.ui.theme.LocalR8Colors
import java.util.Calendar
import java.util.concurrent.TimeUnit

private enum class RoutineViewScope {
    ALL, TODAY, TOMORROW, CUSTOM_DATE
}

@Composable
fun RoutineManagerScreen(
    routines: List<RoutineEntity>,
    todayLogs: List<CompletedTaskEntity>,
    prefs: UserPreferences,
    showAddDialogInitially: Boolean,
    onDismissInitialDialog: () -> Unit,
    onSaveRoutine: (RoutineEntity) -> Unit,
    onDuplicateRoutine: (RoutineEntity) -> Unit,
    onDeleteRoutine: (RoutineEntity) -> Unit,
    onToggleComplete: (RoutineEntity) -> Unit,
    onSkipRoutine: (RoutineEntity) -> Unit,
    onRescheduleRoutine: (RoutineEntity, Int, Int) -> Unit,
    onSpeakRoutine: (RoutineEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalR8Colors.current
    val isBn = prefs.appLanguage == AppLanguage.BENGALI
    val todayEpoch = remember { DateTimeHelper.currentEpochDay() }

    var viewScope by remember { mutableStateOf(RoutineViewScope.ALL) }
    var selectedCustomEpoch by remember { mutableLongStateOf(todayEpoch) }
    var selectedCategory by remember { mutableStateOf<RoutineCategory?>(null) }
    var editingRoutine by remember { mutableStateOf<RoutineEntity?>(null) }
    var showEditor by remember(showAddDialogInitially) { mutableStateOf(showAddDialogInitially) }
    var reschedulingRoutine by remember { mutableStateOf<RoutineEntity?>(null) }

    val targetEpochForView = when (viewScope) {
        RoutineViewScope.TODAY -> todayEpoch
        RoutineViewScope.TOMORROW -> todayEpoch + 1L
        RoutineViewScope.CUSTOM_DATE -> selectedCustomEpoch
        RoutineViewScope.ALL -> null
    }

    val filtered = remember(routines, selectedCategory, viewScope, selectedCustomEpoch) {
        val byDate = if (targetEpochForView == null) {
            routines
        } else {
            val cal = Calendar.getInstance().apply {
                timeInMillis = TimeUnit.DAYS.toMillis(targetEpochForView) + 12 * 3600_000L
            }
            routines.filter { r ->
                when (r.repeatFrequency) {
                    RepeatFrequency.ONCE.name -> r.scheduledDateEpochDay == targetEpochForView
                    RepeatFrequency.DAILY.name -> true
                    else -> DateTimeHelper.isDayIncludedInMask(r.repeatDaysMask, cal)
                }
            }
        }
        if (selectedCategory == null) byDate
        else byDate.filter { it.category == selectedCategory?.name }
    }
    val completedIds = todayLogs.filter { it.status == "COMPLETED" }.map { it.routineId }.toSet()
    val skippedIds = todayLogs.filter { it.status == "SKIPPED" }.map { it.routineId }.toSet()

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingRoutine = null
                    showEditor = true
                },
                containerColor = ext.neonGlow,
                contentColor = Color(0xFF04070F),
                modifier = Modifier.testTag("add_routine_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Routine")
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
                title = if (isBn) "দৈনিক ও দীর্ঘমেয়াদী রুটিন" else "Daily & Long-Term Routines",
                subtitle = if (isBn) "প্রতিদিন নতুন রুটিন বা দীর্ঘমেয়াদী বার সিলেক্ট করুন" else "Create per-day routines, long-term daily, or weekday schedules"
            )

            // Date & Schedule Scope Selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = viewScope == RoutineViewScope.ALL,
                    onClick = { viewScope = RoutineViewScope.ALL },
                    label = { Text(if (isBn) "সব রুটিন" else "All Routines") }
                )
                FilterChip(
                    selected = viewScope == RoutineViewScope.TODAY,
                    onClick = { viewScope = RoutineViewScope.TODAY },
                    label = { Text(if (isBn) "আজকের" else "Today") }
                )
                FilterChip(
                    selected = viewScope == RoutineViewScope.TOMORROW,
                    onClick = { viewScope = RoutineViewScope.TOMORROW },
                    label = { Text(if (isBn) "আগামীকাল" else "Tomorrow") }
                )
                FilterChip(
                    selected = viewScope == RoutineViewScope.CUSTOM_DATE,
                    onClick = {
                        val cal = Calendar.getInstance().apply {
                            timeInMillis = TimeUnit.DAYS.toMillis(selectedCustomEpoch) + 12 * 3600_000L
                        }
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                val picked = Calendar.getInstance().apply {
                                    set(y, m, d, 0, 0, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }
                                selectedCustomEpoch = DateTimeHelper.epochDayFromCalendar(picked)
                                viewScope = RoutineViewScope.CUSTOM_DATE
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    leadingIcon = { Icon(Icons.Filled.CalendarMonth, contentDescription = null) },
                    label = {
                        Text(
                            if (viewScope == RoutineViewScope.CUSTOM_DATE) {
                                DateTimeHelper.formatEnglishDate(TimeUnit.DAYS.toMillis(selectedCustomEpoch) + 12 * 3600_000L)
                            } else {
                                if (isBn) "তারিখ বাছুন" else "Pick Date"
                            }
                        )
                    }
                )
            }

            // Category Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text(if (isBn) "সব" else "All") }
                )
                RoutineCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text(if (isBn) cat.displayNameBn else cat.displayNameEn) }
                    )
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    GlassCard {
                        Text(
                            text = if (isBn) "এই ফিল্টারে কোনো রুটিন নেই।" else "No routines match this filter.",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (isBn) {
                                "নিচের '+' বাটনে ট্যাপ করে আজকের জন্য নতুন রুটিন বা দীর্ঘমেয়াদী/নির্দিষ্ট বারের রুটিন যোগ করুন।"
                            } else {
                                "Tap '+' to create a one-day routine for this date or a long-term weekday routine."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.id }) { routine ->
                        val cat = runCatching { RoutineCategory.valueOf(routine.category) }.getOrDefault(RoutineCategory.OTHER)
                        val priority = runCatching { TaskPriority.valueOf(routine.priority) }.getOrDefault(TaskPriority.MEDIUM)
                        val catColor = Color(cat.colorHex)
                        val isDone = routine.id in completedIds
                        val isSkipped = routine.id in skippedIds

                        val scheduleTag = when (routine.repeatFrequency) {
                            RepeatFrequency.ONCE.name -> {
                                val epoch = routine.scheduledDateEpochDay ?: todayEpoch
                                val dateLabel = DateTimeHelper.formatEnglishDate(TimeUnit.DAYS.toMillis(epoch) + 12 * 3600_000L)
                                if (isBn) "শুধু এই দিন ($dateLabel)" else "One-Day ($dateLabel)"
                            }
                            RepeatFrequency.DAILY.name -> if (isBn) "দীর্ঘমেয়াদী (প্রতিদিন)" else "Long-Term (Daily)"
                            else -> DateTimeHelper.formatDayMaskShort(routine.repeatDaysMask, isBn)
                        }

                        GlassCard(
                            accentBorder = when {
                                isDone -> ext.success.copy(alpha = 0.65f)
                                isSkipped -> ext.warning.copy(alpha = 0.55f)
                                else -> catColor.copy(alpha = 0.45f)
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(5.dp)
                                        .height(58.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(catColor)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = routine.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (isBn) priority.displayBn else priority.displayEn,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when (priority) {
                                                TaskPriority.HIGH -> MaterialTheme.colorScheme.error
                                                TaskPriority.MEDIUM -> ext.neonGlow
                                                TaskPriority.LOW -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "${DateTimeHelper.formatMinutesOfDay(routine.startMinutesOfDay, prefs.use24HourFormat, isBn)} - " +
                                            "${DateTimeHelper.formatMinutesOfDay(routine.endMinutesOfDay, prefs.use24HourFormat, isBn)} • " +
                                            (if (isBn) cat.displayNameBn else cat.displayNameEn),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ext.neonGlow
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color.White.copy(alpha = 0.08f)
                                    ) {
                                        Text(
                                            text = "$scheduleTag • " +
                                                (if (isBn) "${routine.reminderOffsetMinutes} মি. আগে" else "Remind ${routine.reminderOffsetMinutes}m before"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    if (routine.notes.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = routine.notes,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = { onToggleComplete(routine) }) {
                                    Icon(
                                        if (isDone) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = "Complete task",
                                        tint = if (isDone) ext.success else ext.neonGlow
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                IconButton(onClick = { onSpeakRoutine(routine) }) {
                                    Icon(Icons.Filled.VolumeUp, contentDescription = "Announce routine", tint = ext.neonGlow)
                                }
                                IconButton(onClick = { onSkipRoutine(routine) }) {
                                    Icon(
                                        Icons.Filled.SkipNext,
                                        contentDescription = "Skip routine",
                                        tint = if (isSkipped) ext.warning else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { reschedulingRoutine = routine }) {
                                    Icon(Icons.Filled.Schedule, contentDescription = "Reschedule routine")
                                }
                                IconButton(onClick = { onDuplicateRoutine(routine) }) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate routine")
                                }
                                IconButton(onClick = {
                                    editingRoutine = routine
                                    showEditor = true
                                }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit routine")
                                }
                                IconButton(onClick = { onDeleteRoutine(routine) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete routine", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        RoutineEditorDialog(
            initial = editingRoutine,
            defaultEpochDay = targetEpochForView ?: todayEpoch,
            isBn = isBn,
            onDismiss = {
                showEditor = false
                onDismissInitialDialog()
            },
            onSave = { entity ->
                onSaveRoutine(entity)
                showEditor = false
                onDismissInitialDialog()
            }
        )
    }

    reschedulingRoutine?.let { target ->
        RescheduleRoutineDialog(
            routine = target,
            isBn = isBn,
            onDismiss = { reschedulingRoutine = null },
            onConfirm = { newStart, newEnd ->
                onRescheduleRoutine(target, newStart, newEnd)
                reschedulingRoutine = null
            }
        )
    }
}

@Composable
private fun RoutineEditorDialog(
    initial: RoutineEntity?,
    defaultEpochDay: Long,
    isBn: Boolean,
    onDismiss: () -> Unit,
    onSave: (RoutineEntity) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var category by remember {
        mutableStateOf(
            initial?.category?.let { runCatching { RoutineCategory.valueOf(it) }.getOrNull() }
                ?: RoutineCategory.STUDY
        )
    }
    var startHour by remember { mutableIntStateOf((initial?.startMinutesOfDay ?: 480) / 60) }
    var startMin by remember { mutableIntStateOf((initial?.startMinutesOfDay ?: 480) % 60) }
    var endHour by remember { mutableIntStateOf((initial?.endMinutesOfDay ?: 540) / 60) }
    var endMin by remember { mutableIntStateOf((initial?.endMinutesOfDay ?: 540) % 60) }
    var priority by remember {
        mutableStateOf(
            initial?.priority?.let { runCatching { TaskPriority.valueOf(it) }.getOrNull() }
                ?: TaskPriority.MEDIUM
        )
    }
    var repeatFreq by remember {
        mutableStateOf(
            initial?.repeatFrequency?.let { runCatching { RepeatFrequency.valueOf(it) }.getOrNull() }
                ?: RepeatFrequency.DAILY
        )
    }
    var selectedDateEpoch by remember {
        mutableLongStateOf(initial?.scheduledDateEpochDay ?: defaultEpochDay)
    }
    var daysMask by remember { mutableIntStateOf(initial?.repeatDaysMask ?: 127) }
    var reminderOffset by remember { mutableIntStateOf(initial?.reminderOffsetMinutes ?: 10) }
    var voiceEnabled by remember { mutableStateOf(initial?.voiceAnnouncementEnabled ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) (if (isBn) "নতুন রুটিন যোগ করুন" else "Add Daily Routine")
                else (if (isBn) "রুটিন সম্পাদনা" else "Edit Routine")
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
                    label = { Text(if (isBn) "কাজের নাম" else "Activity Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(if (isBn) "নোট (ঐচ্ছিক)" else "Notes (Optional)") },
                    modifier = Modifier.fillMaxWidth()
                )

                Text(if (isBn) "ক্যাটাগরি" else "Category", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RoutineCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(if (isBn) cat.displayNameBn else cat.displayNameEn) }
                        )
                    }
                }

                TimeStepperRow(
                    label = if (isBn) "শুরু" else "Start",
                    hour = startHour,
                    minute = startMin,
                    onHourChange = { startHour = it },
                    onMinuteChange = { startMin = it }
                )
                TimeStepperRow(
                    label = if (isBn) "শেষ" else "End",
                    hour = endHour,
                    minute = endMin,
                    onHourChange = { endHour = it },
                    onMinuteChange = { endMin = it }
                )

                Text(if (isBn) "রুটিন সময়কাল ও বার" else "Schedule Mode & Weekdays", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = repeatFreq == RepeatFrequency.ONCE,
                        onClick = {
                            repeatFreq = RepeatFrequency.ONCE
                            daysMask = 0
                        },
                        label = { Text(if (isBn) "শুধু নির্দিষ্ট দিন" else "One-Day Date") }
                    )
                    FilterChip(
                        selected = repeatFreq == RepeatFrequency.DAILY,
                        onClick = {
                            repeatFreq = RepeatFrequency.DAILY
                            daysMask = 127
                        },
                        label = { Text(if (isBn) "দীর্ঘমেয়াদী প্রতিদিন" else "Long-Term Daily") }
                    )
                    FilterChip(
                        selected = repeatFreq == RepeatFrequency.CUSTOM || repeatFreq == RepeatFrequency.WEEKLY,
                        onClick = {
                            repeatFreq = RepeatFrequency.CUSTOM
                            if (daysMask == 0) daysMask = 31
                        },
                        label = { Text(if (isBn) "বার নির্বাচন (সোম-রবি)" else "Select Weekdays") }
                    )
                }

                if (repeatFreq == RepeatFrequency.ONCE) {
                    val dateLabel = DateTimeHelper.formatEnglishDate(
                        TimeUnit.DAYS.toMillis(selectedDateEpoch) + 12 * 3600_000L
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(dateLabel, style = MaterialTheme.typography.bodyMedium)
                        TextButton(
                            onClick = {
                                val cal = Calendar.getInstance().apply {
                                    timeInMillis = TimeUnit.DAYS.toMillis(selectedDateEpoch) + 12 * 3600_000L
                                }
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d ->
                                        val picked = Calendar.getInstance().apply {
                                            set(y, m, d, 0, 0, 0)
                                            set(Calendar.MILLISECOND, 0)
                                        }
                                        selectedDateEpoch = DateTimeHelper.epochDayFromCalendar(picked)
                                    },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            }
                        ) {
                            Text(if (isBn) "তারিখ পরিবর্তন" else "Change Date")
                        }
                    }
                }

                if (repeatFreq == RepeatFrequency.CUSTOM || repeatFreq == RepeatFrequency.WEEKLY) {
                    val dayLabels = if (isBn) listOf("সোম", "মঙ্গল", "বুধ", "বৃহঃ", "শুক্র", "শনি", "রবি")
                    else listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        dayLabels.forEachIndexed { idx, lbl ->
                            val bit = 1 shl idx
                            val selected = (daysMask and bit) != 0
                            FilterChip(
                                selected = selected,
                                onClick = { daysMask = daysMask xor bit },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { daysMask = 31 }) { Text(if (isBn) "সোম-শুক্র" else "Mon-Fri") }
                        TextButton(onClick = { daysMask = 96 }) { Text(if (isBn) "সপ্তাহান্ত" else "Weekend") }
                        TextButton(onClick = { daysMask = 127 }) { Text(if (isBn) "সব বার" else "All 7 Days") }
                    }
                }

                Text(if (isBn) "অগ্রাধিকার" else "Priority", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(if (isBn) p.displayBn else p.displayEn) }
                        )
                    }
                }

                Text(
                    text = if (isBn) "রিমাইন্ডার আগে (মিনিট): $reminderOffset" else "Advance Reminder: ${reminderOffset}m",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0, 5, 10, 15, 30).forEach { min ->
                        FilterChip(
                            selected = reminderOffset == min,
                            onClick = { reminderOffset = min },
                            label = { Text(if (min == 0) "At time" else "${min}m") }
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
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        val startTotal = startHour * 60 + startMin
                        val endTotal = (endHour * 60 + endMin).coerceAtLeast(startTotal + 15).coerceAtMost(1439)
                        val effectiveMask = when (repeatFreq) {
                            RepeatFrequency.DAILY -> 127
                            RepeatFrequency.ONCE -> 0
                            else -> if (daysMask == 0) 127 else daysMask
                        }
                        onSave(
                            RoutineEntity(
                                id = initial?.id ?: 0L,
                                title = title.trim(),
                                notes = notes.trim(),
                                category = category.name,
                                startMinutesOfDay = startTotal,
                                endMinutesOfDay = endTotal,
                                repeatDaysMask = effectiveMask,
                                repeatFrequency = repeatFreq.name,
                                scheduledDateEpochDay = if (repeatFreq == RepeatFrequency.ONCE) selectedDateEpoch else null,
                                reminderOffsetMinutes = reminderOffset,
                                priority = priority.name,
                                isEnabled = initial?.isEnabled ?: true,
                                voiceAnnouncementEnabled = voiceEnabled
                            )
                        )
                    }
                }
            ) {
                Text(if (isBn) "সংরক্ষণ" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isBn) "বাতিল" else "Cancel")
            }
        }
    )
}

@Composable
private fun RescheduleRoutineDialog(
    routine: RoutineEntity,
    isBn: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    var startHour by remember { mutableIntStateOf(routine.startMinutesOfDay / 60) }
    var startMin by remember { mutableIntStateOf(routine.startMinutesOfDay % 60) }
    val duration = (routine.endMinutesOfDay - routine.startMinutesOfDay).coerceAtLeast(30)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isBn) "সময় পরিবর্তন: ${routine.title}" else "Reschedule: ${routine.title}") },
        text = {
            TimeStepperRow(
                label = if (isBn) "নতুন সময়" else "New Start",
                hour = startHour,
                minute = startMin,
                onHourChange = { startHour = it },
                onMinuteChange = { startMin = it }
            )
        },
        confirmButton = {
            Button(onClick = {
                val startTotal = startHour * 60 + startMin
                onConfirm(startTotal, (startTotal + duration).coerceAtMost(1439))
            }) {
                Text(if (isBn) "আপডেট" else "Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isBn) "বাতিল" else "Cancel") }
        }
    )
}

@Composable
fun TimeStepperRow(
    label: String,
    hour: Int,
    minute: Int,
    onHourChange: (Int) -> Unit,
    onMinuteChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(64.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onHourChange((hour + 23) % 24) }) { Text("-") }
            Text(String.format("%02d", hour), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { onHourChange((hour + 1) % 24) }) { Text("+") }
            Text(":", style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { onMinuteChange((minute + 55) % 60) }) { Text("-") }
            Text(String.format("%02d", minute), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { onMinuteChange((minute + 5) % 60) }) { Text("+") }
        }
    }
}
