package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.VolumeScalingBasis
import com.example.model.WeatherVolumeProfile
import com.example.util.TimeFormatters
import java.util.Locale

@Composable
fun VolumeCurveCard(
    profile: WeatherVolumeProfile,
    durationSeconds: Int,
    weatherVolumeEnabled: Boolean,
    gentlenessBias: Float,
    scalingBasis: VolumeScalingBasis = VolumeScalingBasis.COMBINED,
    useCelsius: Boolean = true,
    onToggleEnabled: (Boolean) -> Unit,
    onScalingBasisChange: (VolumeScalingBasis) -> Unit = {},
    onGentlenessChange: (Float) -> Unit,
    showControls: Boolean = true,
    modifier: Modifier = Modifier
) {
    val teal = MaterialTheme.colorScheme.secondary
    val gold = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, outline.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = "Weather-responsive volume curve",
                    tint = teal,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "Weather-Responsive Volume",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = profile.ambientNoiseLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (showControls) {
                Switch(
                    checked = weatherVolumeEnabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("weather_volume_switch")
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Acoustic Volume Ramp Visualization (0s -> durationSeconds)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
        ) {
            val w = size.width
            val h = size.height
            val padTop = 8.dp.toPx()
            val padBottom = 10.dp.toPx()
            val plotH = (h - padTop - padBottom).coerceAtLeast(1f)

            listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                val y = padTop + plotH * (1f - frac)
                drawLine(
                    color = outline.copy(alpha = 0.35f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val samples = profile.curveSamples
            if (samples.size >= 2) {
                val strokePath = Path()
                val fillPath = Path()
                samples.forEachIndexed { idx, value ->
                    val x = w * idx / (samples.size - 1).toFloat()
                    val y = padTop + plotH * (1f - value.coerceIn(0f, 1f))
                    if (idx == 0) {
                        strokePath.moveTo(x, y)
                        fillPath.moveTo(x, h - padBottom)
                        fillPath.lineTo(x, y)
                    } else {
                        strokePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(w, h - padBottom)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(teal.copy(alpha = 0.28f), Color.Transparent),
                        startY = padTop,
                        endY = h - padBottom
                    )
                )
                drawPath(
                    path = strokePath,
                    brush = Brush.horizontalGradient(listOf(teal, gold, teal.copy(alpha = 0.6f))),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "0s · ${profile.startPercent}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Peak ${profile.peakPercent}%",
                style = MaterialTheme.typography.labelMedium,
                color = gold
            )
            Text(
                text = "${durationSeconds}s auto-fade",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Live Proportional Telemetry Breakdown (Temperature & Rain Intensity)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val tempDisplay = profile.temperatureC?.let { TimeFormatters.formatTemp(it, useCelsius) } ?: "—"
            val tempDeltaText = signedPercent(profile.temperatureDeltaPercent)
            val rainDisplay = if (profile.rainIntensityMmPerHr <= 0.05) "0 mm/h"
            else String.format(Locale.US, "%.1f mm/h", profile.rainIntensityMmPerHr)
            val rainDeltaText = signedPercent(profile.rainIntensityDeltaPercent)
            val scaleText = String.format(Locale.US, "%.2f×", profile.scalingMultiplier)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Thermostat,
                    contentDescription = "Outside temperature scaling",
                    tint = gold,
                    modifier = Modifier.size(16.dp)
                )
                Column {
                    Text(
                        text = "Temp $tempDisplay",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = tempDeltaText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (scalingBasis == VolumeScalingBasis.RAIN_INTENSITY || !weatherVolumeEnabled)
                            MaterialTheme.colorScheme.onSurfaceVariant
                        else gold
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WaterDrop,
                    contentDescription = "Rain intensity scaling",
                    tint = teal,
                    modifier = Modifier.size(16.dp)
                )
                Column {
                    Text(
                        text = "Rain $rainDisplay",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = rainDeltaText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (scalingBasis == VolumeScalingBasis.TEMPERATURE || !weatherVolumeEnabled)
                            MaterialTheme.colorScheme.onSurfaceVariant
                        else teal
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Scale",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = scaleText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = profile.adjustmentSummary,
            style = MaterialTheme.typography.bodySmall,
            color = teal
        )

        if (showControls) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Proportional Scaling Driver",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                VolumeScalingBasis.entries.forEachIndexed { index, basis ->
                    SegmentedButton(
                        selected = scalingBasis == basis,
                        onClick = { onScalingBasisChange(basis) },
                        enabled = weatherVolumeEnabled,
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = VolumeScalingBasis.entries.size
                        ),
                        modifier = Modifier.testTag("volume_basis_${basis.name.lowercase()}")
                    ) {
                        Text(basis.shortLabel)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Wakeup Gentleness",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = when {
                        gentlenessBias >= 0.72f -> "Whisper Soft"
                        gentlenessBias >= 0.35f -> "Gentle Dawn"
                        else -> "Crisp & Clear"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = gentlenessBias,
                onValueChange = onGentlenessChange,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = gold,
                    activeTrackColor = teal
                ),
                modifier = Modifier.testTag("gentleness_slider")
            )
        }
    }
}

private fun signedPercent(pct: Int): String = when {
    pct > 0 -> "+$pct%"
    else -> "$pct%"
}
