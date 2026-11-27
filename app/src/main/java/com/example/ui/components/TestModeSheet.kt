package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.DiagnosticCheckItem
import com.example.model.DiagnosticStatus
import com.example.model.WeatherConditionCategory
import com.example.viewmodel.ShacharUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TestModeSheet(
    uiState: ShacharUiState,
    onRunDiagnostics: () -> Unit,
    onSelectWeatherOverride: (WeatherConditionCategory?) -> Unit,
    onRingNow10s: () -> Unit,
    onStartDelayedAlarmTest: () -> Unit,
    onCancelDelayedAlarmTest: () -> Unit,
    onTestMyZmanimSync: () -> Unit,
    onOpenNightlight: () -> Unit,
    onToggleSimulateUnplugged: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Science,
                    contentDescription = "Test Mode",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
                Column {
                    Text(
                        text = "Banana Alarm Test Mode",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Verify alarms, weather-adaptive snooze & volume, MyZmanim, and nightlight.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1. Live Alarm Pipeline Trigger Tests
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "1. Alarm & 10s Auto-Silence Verification",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            onDismiss()
                            onRingNow10s()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_mode_ring_now")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Ring 10s Now")
                    }

                    val delayedSec = uiState.delayedTestCountdownSeconds
                    OutlinedButton(
                        onClick = {
                            if (delayedSec != null) {
                                onCancelDelayedAlarmTest()
                            } else {
                                onStartDelayedAlarmTest()
                                onDismiss()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_mode_delayed_5s")
                    ) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (delayedSec != null) "Cancel (${delayedSec}s)" else "Fire in 5s")
                    }
                }
            }

            // 2. Weather Simulation Override (Verify Smart Snooze & Weather-Responsive Volume live!)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "2. Weather Condition Test Override",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = if (uiState.testWeatherOverride == null) "LIVE API" else "TEST OVERRIDE",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.testWeatherOverride == null) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.tertiary
                    )
                }
                Text(
                    text = "Temporarily test how Smart Snooze & Volume Ramp adapt to different weather:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val scenarios = listOf(
                    null to "Live Weather",
                    WeatherConditionCategory.CLEAR to "Clear",
                    WeatherConditionCategory.RAIN to "Rain",
                    WeatherConditionCategory.THUNDERSTORM to "Storm",
                    WeatherConditionCategory.SNOW to "Snow"
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    scenarios.forEach { (cat, label) ->
                        FilterChip(
                            selected = uiState.testWeatherOverride == cat,
                            onClick = { onSelectWeatherOverride(cat) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("test_weather_${cat?.name?.lowercase() ?: "live"}")
                        )
                    }
                }

                // Live Calculated Readout
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Smart Snooze", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "${uiState.smartSnooze.minutes} min (${uiState.smartSnooze.weatherTag})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Volume Ramp", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "${uiState.volumeProfile.startPercent}% → ${uiState.volumeProfile.peakPercent}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                // Battery Saver Unplugged Simulation Override
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Bedside Battery Saver",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = uiState.batterySaver.summaryText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilterChip(
                        selected = uiState.batterySaver.isSimulatedUnplugged,
                        onClick = { onToggleSimulateUnplugged(!uiState.batterySaver.isSimulatedUnplugged) },
                        label = {
                            Text(if (uiState.batterySaver.isSimulatedUnplugged) "Unplugged Sim" else "Sim Unplugged")
                        },
                        modifier = Modifier.testTag("test_simulate_unplugged_chip")
                    )
                }
            }

            // 3. Quick Subsystem Verification Buttons (MyZmanim + Nightlight)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onTestMyZmanimSync,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("test_mode_sync_myzmanim")
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test MyZmanim")
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenNightlight()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("test_mode_open_nightlight")
                ) {
                    Icon(Icons.Rounded.LightMode, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test Nightlight")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // 4. Automated 6-Point System Self-Check Suite
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "3. Automated Self-Check Suite",
                    style = MaterialTheme.typography.titleMedium
                )
                Button(
                    onClick = onRunDiagnostics,
                    enabled = !uiState.isRunningDiagnostics,
                    modifier = Modifier.testTag("run_diagnostics_button")
                ) {
                    if (uiState.isRunningDiagnostics) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Running...")
                    } else {
                        Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Run All Checks")
                    }
                }
            }

            if (uiState.diagnosticChecks.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.diagnosticChecks.forEach { check ->
                        DiagnosticRow(check)
                    }
                }
            } else {
                Text(
                    text = "Tap \"Run All Checks\" to verify the 10s timer, natural sound synthesizer, live Open-Meteo weather, smart snooze/volume math, MyZmanim import, and nightlight readiness.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DiagnosticRow(item: DiagnosticCheckItem) {
    val (icon, tint) = when (item.status) {
        DiagnosticStatus.PASSED -> Icons.Rounded.CheckCircle to MaterialTheme.colorScheme.secondary
        DiagnosticStatus.WARNING -> Icons.Rounded.Warning to MaterialTheme.colorScheme.primary
        DiagnosticStatus.FAILED -> Icons.Rounded.Error to MaterialTheme.colorScheme.tertiary
        else -> Icons.Rounded.Science to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (item.status == DiagnosticStatus.RUNNING) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Icon(
                imageVector = icon,
                contentDescription = item.status.name,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = item.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
