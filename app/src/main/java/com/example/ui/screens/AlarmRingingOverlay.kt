package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CameraFront
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.system.alarm.ActiveAlarmAlert
import com.example.ui.theme.LocalR8Colors

@Composable
fun AlarmRingingOverlay(
    alert: ActiveAlarmAlert?,
    isBn: Boolean,
    onStop: () -> Unit,
    onSnooze: () -> Unit
) {
    if (alert == null) return
    val ext = LocalR8Colors.current
    val pulse by rememberInfiniteTransition(label = "alarm_ring").animateFloat(
        initialValue = 0.94f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF04070F), Color(0xFF0E1A3C), Color(0xFF04070F))
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!alert.isUltraProSelfie) {
                Box(
                    modifier = Modifier
                        .size(112.dp)
                        .scale(pulse)
                        .background(ext.neonGlow.copy(alpha = 0.18f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Alarm,
                        contentDescription = "Alarm ringing",
                        tint = ext.neonGlow,
                        modifier = Modifier.size(60.dp)
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ext.purpleAccent.copy(alpha = 0.25f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Filled.CameraFront,
                            contentDescription = null,
                            tint = ext.neonGlow,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isBn) "আল্ট্রা প্রো অ্যালার্ম • সেলফি আবশ্যক" else "ULTRA PRO ALARM • SELFIE TO STOP",
                            style = MaterialTheme.typography.labelLarge,
                            color = ext.neonGlow,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Text(
                text = if (alert.isUltraProSelfie) {
                    if (isBn) "বন্ধ করতে সেলফি তুলুন" else "WAKE UP & TAKE A SELFIE"
                } else {
                    if (isBn) "বন্ধ না করা পর্যন্ত বাজতে থাকবে" else "RINGING UNTIL YOU STOP"
                },
                style = MaterialTheme.typography.labelSmall,
                color = ext.neonGlow,
                textAlign = TextAlign.Center
            )

            Text(
                text = alert.title,
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            if (alert.isUltraProSelfie) {
                UltraProSelfieCapture(
                    isBn = isBn,
                    onSelfieVerified = onStop
                )
            } else {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OutlinedButton(
                        onClick = onSnooze,
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                    ) {
                        Icon(Icons.Filled.Snooze, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBn) "স্নুজ ${alert.snoozeMinutes}মি." else "Snooze ${alert.snoozeMinutes}m")
                    }

                    Button(
                        onClick = onStop,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.neonGlow,
                            contentColor = Color(0xFF04070F)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .testTag("stop_alarm_button")
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBn) "অ্যালার্ম বন্ধ" else "Stop Alarm")
                    }
                }
            }
        }
    }
}
