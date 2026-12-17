package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.AlarmEntity
import com.example.data.local.entity.CompletedTaskEntity
import com.example.data.local.entity.RoutineCategory
import com.example.data.local.entity.RoutineEntity
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.UserPreferences
import com.example.domain.time.DateTimeHelper
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonSectionHeader
import com.example.ui.components.QuickMetricTile
import com.example.ui.theme.LocalR8Colors
import java.util.Calendar

@Composable
fun HomeDashboardScreen(
    nowMillis: Long,
    prefs: UserPreferences,
    todayRoutines: List<RoutineEntity>,
    todayLogs: List<CompletedTaskEntity>,
    nextAlarm: Pair<AlarmEntity, Long>?,
    onQuickAddTask: () -> Unit,
    onToggleRoutineComplete: (RoutineEntity) -> Unit,
    onSkipRoutine: (RoutineEntity) -> Unit,
    onOpenStudyPlanner: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenPermissions: () -> Unit,
    onPlayMorningBriefing: () -> Unit,
    onPlayNightSummary: () -> Unit,
    onOpenRoutineTab: () -> Unit,
    onOpenAlarmTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalR8Colors.current
    val isBn = prefs.appLanguage == AppLanguage.BENGALI

    val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val minute = cal.get(Calendar.MINUTE)
    val second = cal.get(Calendar.SECOND)
    val nowMinutes = hour * 60 + minute

    val clockStr = DateTimeHelper.formatTime(hour, minute, prefs.use24HourFormat, isBn)
    val secStr = String.format("%02d", second).let { if (isBn) DateTimeHelper.toBengaliDigits(it) else it }
    val greeting = DateTimeHelper.getGreeting(isBn, hour)
    val enDate = DateTimeHelper.formatEnglishDate(nowMillis)
    val bnDate = DateTimeHelper.formatBengaliGregorianDate(nowMillis)
    val banglaCalendar = DateTimeHelper.formatBanglaCalendarDate(nowMillis)

    val completedIds = todayLogs.filter { it.status == "COMPLETED" }.map { it.routineId }.toSet()
    val skippedIds = todayLogs.filter { it.status == "SKIPPED" }.map { it.routineId }.toSet()
    val totalCount = todayRoutines.size
    val completedCount = todayRoutines.count { it.id in completedIds }
    val productivityPct = if (totalCount > 0) (completedCount * 100) / totalCount else 0
    val animatedPct by animateFloatAsState(
        targetValue = productivityPct / 100f,
        animationSpec = tween(700),
        label = "prod_ring"
    )

    val nextRoutine = todayRoutines
        .filter { it.id !in completedIds && it.id !in skippedIds && it.startMinutesOfDay >= nowMinutes }
        .minByOrNull { it.startMinutesOfDay }
    val nextRoutineCountdown = nextRoutine?.let { r ->
        val diffMin = (r.startMinutesOfDay - nowMinutes).coerceAtLeast(0)
        val h = diffMin / 60
        val m = diffMin % 60
        if (isBn) {
            if (h > 0) "${DateTimeHelper.toBengaliNumber(h)} ঘণ্টা ${DateTimeHelper.toBengaliNumber(m)} মি."
            else "${DateTimeHelper.toBengaliNumber(m)} মিনিট"
        } else {
            if (h > 0) "${h}h ${m}m" else "${m}m"
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Brand & Greeting Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "R8 DAILY ASSISTANT",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.neonGlow
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Surface(
                    onClick = onOpenPermissions,
                    shape = RoundedCornerShape(50),
                    color = ext.glassSurface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, ext.glassBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Filled.Shield,
                            contentDescription = "System Permissions & Voice Status",
                            tint = ext.neonGlow,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isBn) "অবস্থা" else "Status",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }

        // Futuristic Live Digital Clock & Bilingual Date Card
        item {
            GlassCard(
                accentBorder = ext.neonGlow.copy(alpha = 0.6f),
                cornerRadius = 26.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = clockStr,
                                style = MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = ":$secStr",
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.neonGlow,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (isBn) bnDate else enDate,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (prefs.showBengaliDate) {
                            Text(
                                text = if (isBn) "$banglaCalendar • $enDate" else "$bnDate • $banglaCalendar",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Productivity Ring
                    Box(
                        modifier = Modifier.size(84.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 7.dp.toPx()
                            drawArc(
                                color = Color.White.copy(alpha = 0.09f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            drawArc(
                                brush = Brush.sweepGradient(listOf(ext.neonGlow, ext.electricAccent, ext.purpleAccent, ext.neonGlow)),
                                startAngle = -90f,
                                sweepAngle = 360f * animatedPct,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${if (isBn) DateTimeHelper.toBengaliNumber(productivityPct) else productivityPct}%",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = ext.neonGlow
                            )
                            Text(
                                text = if (isBn) "$completedCount/$totalCount" else "$completedCount/$totalCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Next Alarm & Next Activity KPI Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickMetricTile(
                    title = if (isBn) "পরবর্তী অ্যালার্ম" else "Next Alarm",
                    value = nextAlarm?.let { (alarm, triggerMs) ->
                        val t = DateTimeHelper.formatTime(alarm.hour, alarm.minute, prefs.use24HourFormat, isBn)
                        val cd = DateTimeHelper.formatCountdown(triggerMs, nowMillis, isBn)
                        "$t ($cd)"
                    } ?: if (isBn) "সেট নেই" else "None Set",
                    icon = Icons.Filled.Alarm,
                    accent = ext.neonGlow,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenAlarmTab
                )
                QuickMetricTile(
                    title = if (isBn) "পরবর্তী কাজ" else "Next Activity",
                    value = nextRoutine?.let { "${it.title} • $nextRoutineCountdown" }
                        ?: if (isBn) "সব সম্পন্ন" else "Clear Ahead",
                    icon = Icons.Filled.Schedule,
                    accent = ext.purpleAccent,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenRoutineTab
                )
            }
        }

        // Quick Actions & Feature Modules Carousel
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Button(
                        onClick = onQuickAddTask,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.neonGlow,
                            contentColor = Color(0xFF04070F)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("quick_add_task_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "কাজ যোগ" else "Quick Task")
                    }
                }
                item {
                    FilledTonalButton(
                        onClick = onOpenStudyPlanner,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_study_planner_button")
                    ) {
                        Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "স্টাডি প্ল্যানার" else "Study Planner")
                    }
                }
                item {
                    FilledTonalButton(
                        onClick = onOpenAnalytics,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_analytics_button")
                    ) {
                        Icon(Icons.Filled.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "পরিসংখ্যান" else "Analytics")
                    }
                }
                item {
                    FilledTonalButton(
                        onClick = onOpenReminders,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_reminders_button")
                    ) {
                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "রিমাইন্ডার" else "Reminders")
                    }
                }
                item {
                    FilledTonalButton(
                        onClick = onPlayMorningBriefing,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Filled.WbSunny, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "সকালের ব্রিফিং" else "Morning Briefing")
                    }
                }
                item {
                    FilledTonalButton(
                        onClick = onPlayNightSummary,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Filled.Bedtime, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "রাতের সারসংক্ষেপ" else "Night Summary")
                    }
                }
            }
        }

        // Today's Routine Timeline Header
        item {
            NeonSectionHeader(
                title = if (isBn) "আজকের রুটিন টাইমলাইন" else "Today's Routine Timeline",
                subtitle = if (isBn) "$completedCount / $totalCount সম্পন্ন হয়েছে" else "$completedCount of $totalCount tasks completed",
                trailing = {
                    FilledTonalButton(
                        onClick = onOpenRoutineTab,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(if (isBn) "সব দেখুন" else "Manage")
                    }
                }
            )
        }

        if (todayRoutines.isEmpty()) {
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentBorder = ext.electricAccent.copy(alpha = 0.4f)
                ) {
                    Text(
                        text = if (isBn) "আজকের জন্য এখনো কোনো রুটিন তৈরি করা হয়নি।" else "No routines scheduled for today yet.",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isBn) {
                            "ভয়েস কমান্ড দিন অথবা '+ কাজ যোগ' বাটনে ট্যাপ করে আপনার প্রথম রুটিন তৈরি করুন।"
                        } else {
                            "Tap 'Quick Task' or use the Voice Orb to add your first daily activity."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(todayRoutines, key = { it.id }) { routine ->
                val isCompleted = routine.id in completedIds
                val isSkipped = routine.id in skippedIds
                val cat = runCatching { RoutineCategory.valueOf(routine.category) }
                    .getOrDefault(RoutineCategory.OTHER)
                val accentColor = Color(cat.colorHex)

                GlassCard(
                    accentBorder = when {
                        isCompleted -> ext.success.copy(alpha = 0.6f)
                        isSkipped -> ext.warning.copy(alpha = 0.5f)
                        else -> accentColor.copy(alpha = 0.4f)
                    },
                    cornerRadius = 18.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(46.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(accentColor)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = routine.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${DateTimeHelper.formatMinutesOfDay(routine.startMinutesOfDay, prefs.use24HourFormat, isBn)} - " +
                                    "${DateTimeHelper.formatMinutesOfDay(routine.endMinutesOfDay, prefs.use24HourFormat, isBn)} • " +
                                    (if (isBn) cat.displayNameBn else cat.displayNameEn),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onSkipRoutine(routine) }) {
                            Icon(
                                imageVector = Icons.Filled.SkipNext,
                                contentDescription = "Skip routine",
                                tint = if (isSkipped) ext.warning else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onToggleRoutineComplete(routine) }) {
                            Icon(
                                imageVector = if (isCompleted) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = "Mark routine completed",
                                tint = if (isCompleted) ext.success else ext.neonGlow
                            )
                        }
                    }
                }
            }
        }
    }
}
