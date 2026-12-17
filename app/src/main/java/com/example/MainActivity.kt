package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ai.configureAppCheck
import com.example.data.preferences.AppLanguage
import com.example.domain.time.DateTimeHelper
import com.example.ui.components.AnimatedVoiceOrbButton
import com.example.ui.components.FuturisticBackdrop
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AlarmManagerScreen
import com.example.ui.screens.AlarmRingingOverlay
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.PermissionsHealthScreen
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.RoutineManagerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudyPlannerScreen
import com.example.ui.screens.VoiceCommandOverlay
import com.example.ui.theme.R8DailyTheme
import com.example.ui.viewmodel.R8MainViewModel
import java.util.Calendar

object R8Routes {
    const val HOME = "home"
    const val ROUTINE = "routine"
    const val ALARM = "alarm"
    const val AI_ASSISTANT = "ai_assistant"
    const val SETTINGS = "settings"
    const val STUDY_PLANNER = "study_planner"
    const val ANALYTICS = "analytics"
    const val REMINDERS = "reminders"
    const val PERMISSIONS = "permissions"
}

private data class NavTab(
    val route: String,
    val labelEn: String,
    val labelBn: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val bottomTabs = listOf(
    NavTab(R8Routes.HOME, "Home", "হোম", Icons.Filled.Home, Icons.Outlined.Home),
    NavTab(R8Routes.ROUTINE, "Routine", "রুটিন", Icons.Filled.CalendarToday, Icons.Outlined.CalendarToday),
    NavTab(R8Routes.ALARM, "Alarm", "অ্যালার্ম", Icons.Filled.Alarm, Icons.Outlined.Alarm),
    NavTab(R8Routes.AI_ASSISTANT, "AI", "এআই", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    NavTab(R8Routes.SETTINGS, "Settings", "সেটিংস", Icons.Filled.Settings, Icons.Outlined.Settings)
)

class MainActivity : ComponentActivity() {

    private val viewModel: R8MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure App Check with launch intent before any UI or Firebase operation
        configureAppCheck(this, intent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }

        enableEdgeToEdge()
        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            R8DailyTheme(darkTheme = prefs.useDarkTheme) {
                R8MainApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun R8MainApp(viewModel: R8MainViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: R8Routes.HOME

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val alarms by viewModel.alarms.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val studySessions by viewModel.studySessions.collectAsStateWithLifecycle()
    val todayLogs by viewModel.todayTaskLogs.collectAsStateWithLifecycle()
    val allCompleted by viewModel.allCompletedTasks.collectAsStateWithLifecycle()
    val dailyActivities by viewModel.dailyActivities.collectAsStateWithLifecycle()
    val nextAlarm by viewModel.nextAlarmTriggerInfo.collectAsStateWithLifecycle()
    val nowMillis by viewModel.nowMillis.collectAsStateWithLifecycle()
    val ttsStatus by viewModel.ttsStatus.collectAsStateWithLifecycle()
    val speechState by viewModel.speechState.collectAsStateWithLifecycle()
    val voiceCommandState by viewModel.voiceCommandState.collectAsStateWithLifecycle()
    val studyTimer by viewModel.studyTimer.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val aiUiState by viewModel.aiUiState.collectAsStateWithLifecycle()
    val scheduleProposal by viewModel.aiScheduleProposal.collectAsStateWithLifecycle()
    val activeAlarmAlert by viewModel.activeAlarmAlert.collectAsStateWithLifecycle()
    val navigateToStudy by viewModel.navigateToStudyTrigger.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var openAddRoutineOnNav by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(navigateToStudy) {
        if (navigateToStudy) {
            viewModel.consumeStudyNavTrigger()
            navController.navigate(R8Routes.STUDY_PLANNER)
        }
    }

    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    LaunchedEffect(ttsStatus.errorMessage) {
        ttsStatus.errorMessage?.let { err ->
            snackbarHostState.showSnackbar(err)
            viewModel.voiceEngine.clearError()
        }
    }

    val isBn = prefs.appLanguage == AppLanguage.BENGALI
    val todayCal = Calendar.getInstance()
    val todayEpoch = DateTimeHelper.currentEpochDay(nowMillis)
    val todayRoutines = remember(routines, todayEpoch) {
        val repo = (context.applicationContext as R8Application).repository
        routines.filter { repo.isRoutineScheduledForCalendar(it, todayCal, todayEpoch) }
    }

    val isTopLevelRoute = bottomTabs.any { it.route == currentRoute }

    FuturisticBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail && isTopLevelRoute) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                        ) {
                            bottomTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.labelEn
                                        )
                                    },
                                    label = { Text(if (isBn) tab.labelBn else tab.labelEn) },
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail && isTopLevelRoute) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                        ) {
                            bottomTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.labelEn
                                        )
                                    },
                                    label = { Text(if (isBn) tab.labelBn else tab.labelEn) }
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = R8Routes.HOME,
                            modifier = Modifier
                                .widthIn(max = 760.dp)
                                .fillMaxSize()
                        ) {
                            composable(R8Routes.HOME) {
                                HomeDashboardScreen(
                                    nowMillis = nowMillis,
                                    prefs = prefs,
                                    todayRoutines = todayRoutines,
                                    todayLogs = todayLogs,
                                    nextAlarm = nextAlarm,
                                    onQuickAddTask = {
                                        openAddRoutineOnNav = true
                                        navController.navigate(R8Routes.ROUTINE)
                                    },
                                    onToggleRoutineComplete = { r -> viewModel.toggleRoutineStatus(r, "COMPLETED") },
                                    onSkipRoutine = { r -> viewModel.toggleRoutineStatus(r, "SKIPPED") },
                                    onOpenStudyPlanner = { navController.navigate(R8Routes.STUDY_PLANNER) },
                                    onOpenAnalytics = { navController.navigate(R8Routes.ANALYTICS) },
                                    onOpenReminders = { navController.navigate(R8Routes.REMINDERS) },
                                    onOpenPermissions = { navController.navigate(R8Routes.PERMISSIONS) },
                                    onPlayMorningBriefing = { viewModel.triggerMorningBriefingNow() },
                                    onPlayNightSummary = { viewModel.triggerNightSummaryNow() },
                                    onOpenRoutineTab = { navController.navigate(R8Routes.ROUTINE) },
                                    onOpenAlarmTab = { navController.navigate(R8Routes.ALARM) }
                                )
                            }

                            composable(R8Routes.ROUTINE) {
                                RoutineManagerScreen(
                                    routines = routines,
                                    todayLogs = todayLogs,
                                    prefs = prefs,
                                    showAddDialogInitially = openAddRoutineOnNav,
                                    onDismissInitialDialog = { openAddRoutineOnNav = false },
                                    onSaveRoutine = { viewModel.saveRoutine(it) },
                                    onDuplicateRoutine = { viewModel.duplicateRoutine(it) },
                                    onDeleteRoutine = { viewModel.deleteRoutine(it) },
                                    onToggleComplete = { viewModel.toggleRoutineStatus(it, "COMPLETED") },
                                    onSkipRoutine = { viewModel.toggleRoutineStatus(it, "SKIPPED") },
                                    onRescheduleRoutine = { r, s, e -> viewModel.rescheduleRoutine(r, s, e) },
                                    onSpeakRoutine = { r ->
                                        val bnT = DateTimeHelper.formatMinutesOfDay(r.startMinutesOfDay, prefs.use24HourFormat, true)
                                        val enT = DateTimeHelper.formatMinutesOfDay(r.startMinutesOfDay, prefs.use24HourFormat, false)
                                        viewModel.voiceEngine.speakBilingual(
                                            bengaliText = "$bnT বাজে। এখন তোমার ${r.title} করার সময়।",
                                            englishText = "It is $enT. Time for ${r.title}.",
                                            prefs = prefs
                                        )
                                    }
                                )
                            }

                            composable(R8Routes.ALARM) {
                                AlarmManagerScreen(
                                    alarms = alarms,
                                    prefs = prefs,
                                    onSaveAlarm = { viewModel.saveAlarm(it) },
                                    onToggleAlarm = { a, en -> viewModel.toggleAlarm(a, en) },
                                    onSkipNext = { viewModel.skipNextAlarmOccurrence(it) },
                                    onDeleteAlarm = { viewModel.deleteAlarm(it) },
                                    onTestVoice = { alarm ->
                                        val msg = alarm.customVoiceMessage.ifBlank {
                                            "Alarm test: ${alarm.title} at ${DateTimeHelper.formatTime(alarm.hour, alarm.minute, prefs.use24HourFormat)}"
                                        }
                                        viewModel.speakCustomMessage(msg)
                                    },
                                    onTestRingAlarm = { viewModel.testRingAlarm(it) }
                                )
                            }

                            composable(R8Routes.AI_ASSISTANT) {
                                val online = remember(currentRoute, chatMessages.size) {
                                    (context.applicationContext as R8Application).geminiRepository.isOnline()
                                }
                                AiAssistantScreen(
                                    prefs = prefs,
                                    isOnline = online,
                                    chatMessages = chatMessages,
                                    aiUiState = aiUiState,
                                    scheduleProposal = scheduleProposal,
                                    onSendMessage = { viewModel.sendAiMessage(it) },
                                    onGenerateSchedulePlan = { viewModel.requestScheduleProposal(it) },
                                    onConfirmScheduleProposal = { viewModel.confirmAndApplyScheduleProposal() },
                                    onDismissScheduleProposal = { viewModel.dismissScheduleProposal() },
                                    onOpenVoiceMic = { viewModel.openVoiceCommandSheet() },
                                    onSpeakText = { viewModel.speakCustomMessage(it) },
                                    onClearError = { viewModel.clearAiError() }
                                )
                            }

                            composable(R8Routes.SETTINGS) {
                                SettingsScreen(
                                    prefs = prefs,
                                    ttsStatus = ttsStatus,
                                    onUpdatePrefs = { viewModel.updatePreferences(it) },
                                    onTestVoice = { viewModel.speakTestVoice() },
                                    onTestMorningBriefing = { viewModel.triggerMorningBriefingNow() },
                                    onTestNightSummary = { viewModel.triggerNightSummaryNow() },
                                    onOpenPermissions = { navController.navigate(R8Routes.PERMISSIONS) },
                                    onExportJson = { viewModel.exportBackupJson() },
                                    onImportJson = { json, cb -> viewModel.importBackupJson(json, cb) }
                                )
                            }

                            composable(R8Routes.STUDY_PLANNER) {
                                StudyPlannerScreen(
                                    prefs = prefs,
                                    subjects = subjects,
                                    sessions = studySessions,
                                    timerState = studyTimer,
                                    onBack = { navController.popBackStack() },
                                    onStartTimer = { id, name, st, br -> viewModel.startStudyTimer(id, name, st, br) },
                                    onTogglePause = { viewModel.toggleStudyTimerPause() },
                                    onResetTimer = { viewModel.resetStudyTimer() },
                                    onSaveSubject = { viewModel.saveSubject(it) },
                                    onDeleteSubject = { viewModel.deleteSubject(it) },
                                    onUpdateChapters = { s, count -> viewModel.updateCompletedChapters(s, count) }
                                )
                            }

                            composable(R8Routes.ANALYTICS) {
                                AnalyticsScreen(
                                    prefs = prefs,
                                    dailyActivities = dailyActivities,
                                    allCompletedTasks = allCompleted,
                                    studySessions = studySessions,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(R8Routes.REMINDERS) {
                                RemindersScreen(
                                    prefs = prefs,
                                    reminders = reminders,
                                    onBack = { navController.popBackStack() },
                                    onSaveReminder = { viewModel.saveReminder(it) },
                                    onCompleteReminder = { viewModel.completeReminder(it) },
                                    onSnoozeReminder = { viewModel.snoozeReminder(it) },
                                    onDeleteReminder = { viewModel.deleteReminder(it) },
                                    onSpeakReminder = { rem ->
                                        val msg = rem.customAnnouncementText.ifBlank {
                                            "Reminder: ${rem.title}. ${rem.message}"
                                        }
                                        viewModel.speakCustomMessage(msg)
                                    }
                                )
                            }

                            composable(R8Routes.PERMISSIONS) {
                                PermissionsHealthScreen(
                                    prefs = prefs,
                                    ttsStatus = ttsStatus,
                                    speechState = speechState,
                                    onBack = { navController.popBackStack() },
                                    onRefreshTts = { viewModel.voiceEngine.initTts() }
                                )
                            }
                        }

                        // Floating AI Voice Assistant Button with animated sound-wave graphics on Home Dashboard
                        if (currentRoute == R8Routes.HOME) {
                            AnimatedVoiceOrbButton(
                                isListening = speechState.isListening,
                                rmsDb = speechState.rmsDb,
                                onClick = { viewModel.openVoiceCommandSheet() },
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 16.dp, bottom = 14.dp)
                            )
                        }
                    }
                }
            }
        }

        VoiceCommandOverlay(
            state = voiceCommandState,
            speechState = speechState,
            prefs = prefs,
            onStartListening = { viewModel.speechInput.startListening() },
            onStopListening = { viewModel.speechInput.stopListening() },
            onToggleSpeechLocale = { viewModel.speechInput.toggleLocale() },
            onSubmitTextCommand = { viewModel.processCommandInput(it) },
            onConfirmAction = { viewModel.confirmAndExecuteVoiceCommand() },
            onDismiss = { viewModel.closeVoiceCommandSheet() }
        )

        AlarmRingingOverlay(
            alert = activeAlarmAlert,
            isBn = isBn,
            onStop = { viewModel.stopActiveAlarm() },
            onSnooze = { viewModel.snoozeActiveAlarm() }
        )
    }
}
