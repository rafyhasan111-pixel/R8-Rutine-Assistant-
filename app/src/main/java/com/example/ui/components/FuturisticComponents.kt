package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalR8Colors
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun FuturisticBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val ext = LocalR8Colors.current
    val bgTop = MaterialTheme.colorScheme.background
    val bgBottom = MaterialTheme.colorScheme.surface
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(bgTop, bgBottom, bgTop)
                )
            )
    ) {
        if (ext.isDark) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ext.electricAccent.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.12f),
                        radius = size.width * 0.65f
                    ),
                    center = Offset(size.width * 0.85f, size.height * 0.12f),
                    radius = size.width * 0.65f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ext.purpleAccent.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.68f),
                        radius = size.width * 0.55f
                    ),
                    center = Offset(size.width * 0.12f, size.height * 0.68f),
                    radius = size.width * 0.55f
                )
            }
        }
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    accentBorder: Color? = null,
    cornerRadius: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalR8Colors.current
    val borderColor = accentBorder ?: ext.glassBorder
    val shape = RoundedCornerShape(cornerRadius)
    val baseMod = modifier
        .clip(shape)
        .background(
            Brush.linearGradient(
                colors = listOf(
                    ext.glassSurface,
                    ext.glassSurface.copy(alpha = 0.72f)
                )
            )
        )
        .border(
            BorderStroke(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(borderColor, borderColor.copy(alpha = 0.25f))
                )
            ),
            shape = shape
        )
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }

    Column(
        modifier = baseMod.padding(16.dp),
        content = content
    )
}

@Composable
fun NeonSectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun AnimatedVoiceOrbButton(
    isListening: Boolean,
    rmsDb: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalR8Colors.current
    val transition = rememberInfiniteTransition(label = "voice_orb")
    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isListening) 650 else 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200)
        ),
        label = "phase"
    )

    Box(
        modifier = modifier.size(84.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val dynamicBoost = if (isListening) (rmsDb / 12f) * 8.dp.toPx() else 0f
            val outerR = (size.minDimension / 2f - 4.dp.toPx()) * (0.88f + (pulse - 0.88f) * 0.4f)
            val innerR = outerR * 0.78f + dynamicBoost * 0.35f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ext.neonGlow.copy(alpha = if (isListening) 0.42f else 0.22f),
                        ext.purpleAccent.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = outerR
                ),
                radius = outerR,
                center = center
            )

            // Rotating soundwave arc rings
            drawArc(
                brush = Brush.sweepGradient(listOf(ext.neonGlow, ext.electricAccent, ext.purpleAccent, ext.neonGlow)),
                startAngle = (wavePhase * 57.29f),
                sweepAngle = 240f,
                useCenter = false,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                topLeft = Offset(center.x - innerR, center.y - innerR),
                size = androidx.compose.ui.geometry.Size(innerR * 2, innerR * 2)
            )
        }

        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = Color.Transparent,
            modifier = Modifier
                .size(60.dp)
                .shadow(12.dp, CircleShape, ambientColor = ext.neonGlow, spotColor = ext.neonGlow)
                .background(
                    Brush.linearGradient(
                        colors = if (isListening) {
                            listOf(ext.purpleAccent, ext.neonGlow)
                        } else {
                            listOf(ext.electricAccent, ext.neonGlow)
                        }
                    ),
                    CircleShape
                )
                .testTag("floating_voice_assistant_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isListening) Icons.Filled.GraphicEq else Icons.Filled.Mic,
                    contentDescription = "AI Voice Assistant",
                    tint = Color(0xFF04070F),
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
fun SoundWaveVisualizer(
    isActive: Boolean,
    rmsDb: Float,
    modifier: Modifier = Modifier
) {
    val ext = LocalR8Colors.current
    val transition = rememberInfiniteTransition(label = "wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(animation = tween(900)),
        label = "wave_phase"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        val bars = 26
        val spacing = size.width / (bars + 1)
        val midY = size.height / 2f
        val ampFactor = if (isActive) (0.45f + (rmsDb / 12f).coerceIn(0f, 0.8f)) else 0.16f

        for (i in 0 until bars) {
            val x = spacing * (i + 1)
            val norm = sin(phase + i * 0.45f)
            val h = ((0.25f + 0.75f * kotlin.math.abs(norm)) * ampFactor * size.height).coerceAtLeast(4.dp.toPx())
            val color = if (i % 3 == 0) ext.purpleAccent else if (i % 2 == 0) ext.neonGlow else ext.electricAccent
            drawLine(
                color = color,
                start = Offset(x, midY - h / 2f),
                end = Offset(x, midY + h / 2f),
                strokeWidth = 3.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun QuickMetricTile(
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    GlassCard(
        modifier = modifier,
        accentBorder = accent.copy(alpha = 0.45f),
        cornerRadius = 18.dp,
        onClick = onClick
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
