package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.CompletedTaskEntity
import com.example.data.local.entity.DailyActivityEntity
import com.example.data.local.entity.RoutineCategory
import com.example.data.local.entity.StudySessionEntity
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.UserPreferences
import com.example.domain.time.DateTimeHelper
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonSectionHeader
import com.example.ui.components.QuickMetricTile
import com.example.ui.theme.LocalR8Colors

@Composable
fun AnalyticsScreen(
    prefs: UserPreferences,
    dailyActivities: List<DailyActivityEntity>,
    allCompletedTasks: List<CompletedTaskEntity>,
    studySessions: List<StudySessionEntity>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalR8Colors.current
    val isBn = prefs.appLanguage == AppLanguage.BENGALI
    var periodIndex by remember { mutableIntStateOf(0) } // 0=Daily, 1=Weekly, 2=Monthly

    val todayEpoch = DateTimeHelper.currentEpochDay()
    val daysWindow = when (periodIndex) {
        0 -> 1L
        1 -> 7L
        else -> 30L
    }
    val cutoffEpoch = todayEpoch - (daysWindow - 1)

    val filteredActivities = dailyActivities.filter { it.dateEpochDay >= cutoffEpoch }
    val filteredTasks = allCompletedTasks.filter { it.dateEpochDay >= cutoffEpoch }

    val completedCount = filteredTasks.count { it.status == "COMPLETED" }
    val missedOrSkippedCount = filteredTasks.count { it.status == "MISSED" || it.status == "SKIPPED" }
    val totalLoggedTasks = filteredActivities.sumOf { it.totalTasks }.coerceAtLeast(completedCount + missedOrSkippedCount)
    val productivityPct = if (totalLoggedTasks > 0) (completedCount * 100) / totalLoggedTasks else 0

    val cutoffMillis = System.currentTimeMillis() - (daysWindow * 86_400_000L)
    val studyMinutes = studySessions.filter { it.completedAtMillis >= cutoffMillis }.sumOf { it.durationMinutes }

    // Calculate daily streak
    val activeDaySet = dailyActivities.filter { it.completedTasks > 0 }.map { it.dateEpochDay }.toSet()
    var streak = 0
    var cursor = todayEpoch
    while (cursor in activeDaySet) {
        streak++
        cursor--
    }

    // Last 7 days bar points
    val chartDays = (6 downTo 0).map { offset ->
        val day = todayEpoch - offset
        val act = dailyActivities.find { it.dateEpochDay == day }
        val pct = if (act != null && act.totalTasks > 0) (act.completedTasks * 100f) / act.totalTasks else 0f
        day to pct
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(4.dp))
                NeonSectionHeader(
                    title = if (isBn) "উৎপাদনশীলতা বিশ্লেষণ" else "Productivity Analytics",
                    subtitle = if (isBn) "দৈনিক, সাপ্তাহিক ও মাসিক পরিসংখ্যান" else "Daily, Weekly & Monthly performance"
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val labels = if (isBn) listOf("দৈনিক", "সাপ্তাহিক", "মাসিক") else listOf("Daily", "Weekly", "Monthly")
                labels.forEachIndexed { idx, lbl ->
                    FilterChip(
                        selected = periodIndex == idx,
                        onClick = { periodIndex = idx },
                        label = { Text(lbl) }
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickMetricTile(
                    title = if (isBn) "সম্পন্ন কাজ" else "Completed",
                    value = "$completedCount ($productivityPct%)",
                    icon = Icons.Filled.CheckCircle,
                    accent = ext.success,
                    modifier = Modifier.weight(1f)
                )
                QuickMetricTile(
                    title = if (isBn) "বাদ/মিস" else "Missed/Skip",
                    value = "$missedOrSkippedCount",
                    icon = Icons.Filled.Warning,
                    accent = ext.warning,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickMetricTile(
                    title = if (isBn) "পড়াশোনার সময়" else "Study Time",
                    value = "${studyMinutes}m",
                    icon = Icons.Filled.Schedule,
                    accent = ext.neonGlow,
                    modifier = Modifier.weight(1f)
                )
                QuickMetricTile(
                    title = if (isBn) "দৈনিক ধারা" else "Daily Streak",
                    value = if (isBn) "${DateTimeHelper.toBengaliNumber(streak)} দিন" else "$streak days",
                    icon = Icons.Filled.LocalFireDepartment,
                    accent = ext.purpleAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 7-Day Productivity Chart
        item {
            GlassCard(accentBorder = ext.neonGlow.copy(alpha = 0.45f)) {
                Text(
                    text = if (isBn) "৭ দিনের অগ্রগতি চার্ট" else "7-Day Productivity Trend",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(14.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                ) {
                    val barCount = chartDays.size
                    val slotWidth = size.width / barCount
                    val barWidth = slotWidth * 0.48f
                    chartDays.forEachIndexed { idx, (_, pct) ->
                        val ratio = (pct / 100f).coerceIn(0.04f, 1f)
                        val barH = size.height * ratio
                        val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                        val top = size.height - barH

                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.08f),
                            topLeft = Offset(left, 0f),
                            size = Size(barWidth, size.height),
                            cornerRadius = CornerRadius(12f, 12f)
                        )
                        drawRoundRect(
                            brush = Brush.verticalGradient(listOf(ext.neonGlow, ext.electricAccent, ext.purpleAccent)),
                            topLeft = Offset(left, top),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(12f, 12f)
                        )
                    }
                }
            }
        }

        // Category-wise breakdown
        item {
            GlassCard {
                Text(
                    text = if (isBn) "ক্যাটাগরি অনুযায়ী পারফরম্যান্স" else "Category Performance",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(10.dp))
                val maxCatCount = RoutineCategory.entries.maxOf { cat ->
                    filteredTasks.count { it.category == cat.name && it.status == "COMPLETED" }
                }.coerceAtLeast(1)

                RoutineCategory.entries.forEach { cat ->
                    val count = filteredTasks.count { it.category == cat.name && it.status == "COMPLETED" }
                    val ratio = count.toFloat() / maxCatCount
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isBn) cat.displayNameBn else cat.displayNameEn,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "$count",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(cat.colorHex)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { ratio },
                            color = Color(cat.colorHex),
                            trackColor = Color.White.copy(alpha = 0.08f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                        )
                    }
                }
            }
        }
    }
}
