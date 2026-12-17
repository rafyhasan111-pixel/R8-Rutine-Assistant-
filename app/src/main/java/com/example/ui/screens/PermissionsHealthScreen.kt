package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.UserPreferences
import com.example.system.alarm.AlarmScheduler
import com.example.system.notification.NotificationHelper
import com.example.system.voice.BilingualVoiceEngine
import com.example.system.voice.SpeechInputState
import com.example.system.voice.TtsStatus
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonSectionHeader
import com.example.ui.theme.LocalR8Colors

@Composable
fun PermissionsHealthScreen(
    prefs: UserPreferences,
    ttsStatus: TtsStatus,
    speechState: SpeechInputState,
    onBack: () -> Unit,
    onRefreshTts: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val ext = LocalR8Colors.current
    val isBn = prefs.appLanguage == AppLanguage.BENGALI
    var refreshTrigger by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTrigger++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifGranted = remember(refreshTrigger) { NotificationHelper.hasNotificationPermission(context) }
    val exactGranted = remember(refreshTrigger) { AlarmScheduler(context).canScheduleExactAlarms() }
    val micGranted = remember(refreshTrigger) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    val cameraGranted = remember(refreshTrigger) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }
    val batteryUnrestricted = remember(refreshTrigger) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refreshTrigger++
    }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refreshTrigger++
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refreshTrigger++
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(4.dp))
                NeonSectionHeader(
                    title = if (isBn) "অনুমতি ও ভয়েস স্ট্যাটাস" else "Permissions & Voice Health",
                    subtitle = if (isBn) "সর্বনিম্ন প্রয়োজনীয় অনুমতি" else "Least-privilege Android compatibility"
                )
            }
        }

        // Notifications
        item {
            PermissionStatusCard(
                title = if (isBn) "নোটিফিকেশন অনুমতি (POST_NOTIFICATIONS)" else "Notifications (POST_NOTIFICATIONS)",
                explanation = if (isBn) {
                    "অ্যালার্ম, প্রি-অ্যালার্ম এবং রুটিন রিমাইন্ডার সময়মতো দেখানোর জন্য প্রয়োজন।"
                } else {
                    "Required on Android 13+ to show alarm alerts, pre-alarm warnings, and routine reminders."
                },
                isGranted = notifGranted,
                actionLabel = if (isBn) "অনুমতি দিন" else "Allow Notifications",
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            )
        }

        // Exact Alarms
        item {
            PermissionStatusCard(
                title = if (isBn) "সঠিক সময়ে অ্যালার্ম (SCHEDULE_EXACT_ALARM)" else "Exact Alarms (SCHEDULE_EXACT_ALARM)",
                explanation = if (isBn) {
                    "ডিভাইস স্লিপ বা Doze মোডে থাকলেও ঠিক সময়ে অ্যালার্ম বাজানোর জন্য প্রয়োজন। অনুমতি না থাকলে ফলব্যাক মোড ব্যবহৃত হবে।"
                } else {
                    "Allows AlarmManager to fire alarms reliably at exact times even when the app is closed or in Doze mode."
                },
                isGranted = exactGranted,
                actionLabel = if (isBn) "সেটিংস খুলুন" else "Open Alarm Settings",
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        runCatching { context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)) }
                    }
                }
            )
        }

        // Microphone
        item {
            PermissionStatusCard(
                title = if (isBn) "মাইক্রোফোন (RECORD_AUDIO)" else "Microphone (RECORD_AUDIO)",
                explanation = if (isBn) {
                    "বাংলা ও ইংরেজিতে ভয়েস কমান্ড শোনার জন্য প্রয়োজন। টেক্সট ইনপুট সবসময় অনুমতির ছাড়াই কাজ করে।"
                } else {
                    "Needed only for live SpeechRecognizer voice commands. Text command input always works without mic permission."
                },
                isGranted = micGranted,
                actionLabel = if (isBn) "মাইক্রোফোন অনুমোদন" else "Allow Microphone",
                onAction = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
            )
        }

        // Camera for Ultra Pro Selfie Alarm
        item {
            PermissionStatusCard(
                title = if (isBn) "ক্যামেরা (Ultra Pro সেলফি অ্যালার্ম)" else "Camera (Ultra Pro Selfie Alarm)",
                explanation = if (isBn) {
                    "Ultra Pro অ্যালার্ম বন্ধ করার সময় লাইভ সেলফি যাচাইয়ের জন্য ফ্রন্ট ক্যামেরা প্রয়োজন।"
                } else {
                    "Required only for Ultra Pro Alarms so you must capture a live selfie before the alarm stops."
                },
                isGranted = cameraGranted,
                actionLabel = if (isBn) "ক্যামেরা অনুমোদন" else "Allow Camera",
                onAction = { cameraLauncher.launch(Manifest.permission.CAMERA) }
            )
        }

        // Battery Optimization / Background Persistence
        item {
            PermissionStatusCard(
                title = if (isBn) "ব্যাকগ্রাউন্ড ও ব্যাটারি অপ্টিমাইজেশন" else "Background & Battery Optimization",
                explanation = if (isBn) {
                    "অ্যাপ বন্ধ বা স্ক্রিন লক থাকলেও অ্যালার্ম, রুটিন রিমাইন্ডার ও ভয়েস অ্যালার্ট নিরবচ্ছিন্নভাবে কাজ করার জন্য 'Unrestricted' সেট করা উত্তম।"
                } else {
                    "Keeps background alarms, continuous ringing, and boot rescheduling reliable even during deep sleep. Set R8 to Unrestricted if OEM limits background apps."
                },
                isGranted = batteryUnrestricted,
                actionLabel = if (isBn) "ব্যাটারি সেটিংস খুলুন" else "Battery Optimization Settings",
                onAction = {
                    val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    runCatching { context.startActivity(intent) }
                }
            )
        }

        // Bengali TTS Availability Check (Section 6 critical requirement)
        item {
            GlassCard(
                accentBorder = if (ttsStatus.isBengaliAvailable) ext.success else ext.warning
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (ttsStatus.isBengaliAvailable) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        contentDescription = null,
                        tint = if (ttsStatus.isBengaliAvailable) ext.success else ext.warning
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (ttsStatus.isBengaliAvailable) {
                            if (isBn) "বাংলা ভয়েস ইঞ্জিন প্রস্তুত (${ttsStatus.availableBengaliLocale})" else "Bengali TTS Available (${ttsStatus.availableBengaliLocale})"
                        } else {
                            stringResource(R.string.tts_bengali_missing_title)
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (ttsStatus.isBengaliAvailable) {
                        if (isBn) "বাংলা এবং ইংরেজি উভয় ভাষায় ভয়েস ঘোষণা সক্রিয় আছে।" else "Both Bengali and English TTS voices are ready."
                    } else {
                        stringResource(R.string.tts_bengali_missing_desc)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { BilingualVoiceEngine.openTtsSettings(context) }) {
                        Text(if (isBn) "TTS সেটিংস খুলুন" else "Install / Open TTS Settings")
                    }
                    OutlinedButton(onClick = onRefreshTts) {
                        Text(if (isBn) "পুনরায় যাচাই" else "Recheck")
                    }
                }
            }
        }

        // Speech Recognition Availability
        item {
            GlassCard(accentBorder = if (speechState.isAvailable) ext.success else ext.warning) {
                Text(
                    text = if (speechState.isAvailable) {
                        if (isBn) "স্পিচ রিকগনিশন উপলব্ধ" else "Speech Recognition Available"
                    } else {
                        if (isBn) "স্পিচ রিকগনিশন পাওয়া যায়নি (টেক্সট বিকল্প সক্রিয়)" else "Speech Recognition Unavailable (Text Alternative Active)"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isBn) {
                        "রিবুট রিসিভার (BOOT_COMPLETED) এবং অ্যালার্ম ফোরগ্রাউন্ড সার্ভিস (mediaPlayback) স্বয়ংক্রিয়ভাবে সক্রিয় রয়েছে।"
                    } else {
                        "Boot rescheduling (BOOT_COMPLETED) and Alarm Foreground Service (mediaPlayback) are configured."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PermissionStatusCard(
    title: String,
    explanation: String,
    isGranted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    val ext = LocalR8Colors.current
    GlassCard(accentBorder = if (isGranted) ext.success.copy(alpha = 0.6f) else ext.warning.copy(alpha = 0.6f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (isGranted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                    contentDescription = null,
                    tint = if (isGranted) ext.success else ext.warning
                )
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = if (isGranted) "GRANTED" else "NEEDED",
                style = MaterialTheme.typography.labelSmall,
                color = if (isGranted) ext.success else ext.warning
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = explanation,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!isGranted) {
            Spacer(Modifier.height(10.dp))
            Button(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}
