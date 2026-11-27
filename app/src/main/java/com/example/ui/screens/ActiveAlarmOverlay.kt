package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.ActiveAlarmRingState
import com.example.ui.components.soundIcon
import com.example.ui.theme.DawnGold
import com.example.ui.theme.NatureTeal
import com.example.ui.theme.TwilightAbyss
import com.example.ui.theme.TwilightNight
import com.example.util.TimeFormatters

@Composable
fun ActiveAlarmOverlay(
    ringState: ActiveAlarmRingState,
    onSmartSnooze: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val pulseTransition = rememberInfiniteTransition(label = "alarm_pulse")
    val rippleScale by pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ripple_scale"
    )

    val progress = if (ringState.totalDurationSeconds > 0) {
        (ringState.remainingSeconds.toFloat() / ringState.totalDurationSeconds.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(TwilightAbyss, TwilightNight, Color(0xFF1A1E2E))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .testTag("active_alarm_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Alarm Identity & Sound Badge
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 12.dp)
            ) {
                Text(
                    text = if (ringState.isTestPreview) "GENTLE WAKEUP PREVIEW" else "GOOD MORNING",
                    style = MaterialTheme.typography.labelMedium,
                    color = DawnGold
                )
                Text(
                    text = ringState.label,
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color(0xFFF6F1E7),
                    textAlign = TextAlign.Center
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(NatureTeal.copy(alpha = 0.16f))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (ringState.isCustomRingtone) Icons.Rounded.MusicNote else soundIcon(ringState.sound),
                        contentDescription = ringState.soundTitle,
                        tint = NatureTeal,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = ringState.soundTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = NatureTeal
                    )
                }
            }

            // Center 10-Second Auto-Silence Countdown Ring
            Box(
                modifier = Modifier.size(230.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseRadius = size.minDimension * 0.42f

                    // Breathing dawn halo
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(DawnGold.copy(alpha = 0.24f), Color.Transparent),
                            center = center,
                            radius = baseRadius * rippleScale * 1.25f
                        ),
                        radius = baseRadius * rippleScale * 1.25f,
                        center = center
                    )

                    // Track circle
                    drawCircle(
                        color = Color.White.copy(alpha = 0.10f),
                        radius = baseRadius,
                        center = center,
                        style = Stroke(width = 8.dp.toPx())
                    )

                    // Countdown arc
                    val arcSize = Size(baseRadius * 2f, baseRadius * 2f)
                    val topLeft = Offset(center.x - baseRadius, center.y - baseRadius)
                    drawArc(
                        brush = Brush.sweepGradient(listOf(NatureTeal, DawnGold, NatureTeal)),
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = TimeFormatters.formatDurationCompact(ringState.remainingSeconds),
                        style = MaterialTheme.typography.displayLarge,
                        color = Color(0xFFF8F4EC)
                    )
                    Text(
                        text = "of ${TimeFormatters.formatDurationCompact(ringState.totalDurationSeconds)} auto-fade",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFA8B5CC)
                    )
                }
            }

            // Weather-Responsive Live Volume Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Live gentle volume",
                            tint = NatureTeal,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Weather-Responsive Ramp",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFF5F0E6)
                        )
                    }
                    Text(
                        text = "${ringState.currentVolumePercent}% / ${ringState.targetPeakVolumePercent}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = DawnGold
                    )
                }
                LinearProgressIndicator(
                    progress = { (ringState.currentVolumePercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = NatureTeal,
                    trackColor = Color.White.copy(alpha = 0.12f)
                )
                Text(
                    text = ringState.weatherSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFA8B5CC)
                )
            }

            // Bedside Action Buttons: Weather Smart Snooze + Dismiss
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Button(
                    onClick = onSmartSnooze,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("active_smart_snooze_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Snooze,
                        contentDescription = "Smart snooze",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Smart Snooze · ${ringState.smartSnoozeMinutes} min",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                Text(
                    text = ringState.smartSnoozeReason,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFA8B5CC),
                    textAlign = TextAlign.Center
                )

                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFF6F1E7)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("active_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Dismiss alarm",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "I'm Awake · Dismiss",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }
}
