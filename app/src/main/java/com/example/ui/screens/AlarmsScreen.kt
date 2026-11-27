package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmAdd
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AlarmEntity
import com.example.ui.components.soundIcon
import com.example.ui.components.weatherIcon
import com.example.util.TimeFormatters
import com.example.viewmodel.ShacharUiState

@Composable
fun AlarmsScreen(
    uiState: ShacharUiState,
    onOpenLocationPicker: () -> Unit,
    onRefreshWeather: () -> Unit,
    onOpenAmbientMode: () -> Unit,
    onOpenNightlight: () -> Unit,
    onOpenTestMode: () -> Unit,
    onOpenZmanDisplayPicker: () -> Unit,
    onCreateQuickAlarm: (Int) -> Unit,
    onOpenQuickAlarmSheet: () -> Unit,
    onClearTestOverride: () -> Unit,
    onCancelDelayedTest: () -> Unit,
    onTestGentleWakeup: (AlarmEntity?) -> Unit,
    onEditAlarm: (AlarmEntity) -> Unit,
    onToggleAlarm: (AlarmEntity, Boolean) -> Unit,
    onAddAlarmClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Dawn Horizon Card with Live Clock, Weather & Customizable On-Screen Zmanim
            item(key = "hero_dawn_card") {
                DawnHeroCard(
                    uiState = uiState,
                    onOpenLocationPicker = onOpenLocationPicker,
                    onRefreshWeather = onRefreshWeather,
                    onOpenZmanDisplayPicker = onOpenZmanDisplayPicker
                )
            }

            // Weather Smart Snooze + Weather-Responsive Volume Dual Intelligence Cards
            item(key = "weather_intelligence_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IntelligenceMiniCard(
                        icon = Icons.Rounded.Snooze,
                        iconTint = MaterialTheme.colorScheme.primary,
                        eyebrow = "SMART SNOOZE",
                        headline = "${uiState.smartSnooze.minutes} min",
                        detail = uiState.smartSnooze.weatherTag,
                        modifier = Modifier.weight(1f)
                    )
                    IntelligenceMiniCard(
                        icon = Icons.Rounded.GraphicEq,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        eyebrow = "GENTLE VOLUME",
                        headline = "${uiState.volumeProfile.startPercent}% → ${uiState.volumeProfile.peakPercent}%",
                        detail = if (uiState.settings.weatherVolumeEnabled) {
                            val d = uiState.volumeProfile.weatherDeltaPercent
                            if (d > 0) "+${d}% weather lift" else if (d < 0) "${d}% quiet hush" else "Balanced dawn"
                        } else {
                            "Manual gentle"
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Active Test Mode Indicator Banner (when weather override or 5s countdown is running)
            if (uiState.testWeatherOverride != null || uiState.delayedTestCountdownSeconds != null) {
                item(key = "active_test_mode_banner") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f),
                                RoundedCornerShape(18.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Science,
                                contentDescription = "Test mode active",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = when {
                                    uiState.delayedTestCountdownSeconds != null ->
                                        "TEST MODE: Alarm firing in ${uiState.delayedTestCountdownSeconds}s..."
                                    else ->
                                        "TEST MODE: Simulating ${uiState.testWeatherOverride?.label}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = if (uiState.delayedTestCountdownSeconds != null) "Cancel" else "Reset",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    if (uiState.delayedTestCountdownSeconds != null) onCancelDelayedTest()
                                    else onClearTestOverride()
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // 1-Tap Quick Alarm Strip (+5m, +10m, +15m, +30m, Custom...)
            item(key = "quick_alarm_strip") {
                QuickAlarmStripCard(
                    defaultDurationSeconds = uiState.settings.defaultDurationSeconds,
                    onQuickPreset = onCreateQuickAlarm,
                    onOpenCustomQuickAlarm = onOpenQuickAlarmSheet
                )
            }

            // Quick Actions: Test Gentle Wakeup + Test Mode + Nightlight + Ambient
            item(key = "quick_actions") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onTestGentleWakeup(uiState.alarms.firstOrNull { it.isEnabled }) },
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("test_10s_wakeup_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Test 10 second gentle wakeup",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Test ${TimeFormatters.formatDurationCompact(uiState.settings.defaultDurationSeconds)} Ring",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenTestMode,
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_test_mode_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Science,
                                contentDescription = "Open Test Mode diagnostics",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Test Mode", maxLines = 1)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenNightlight,
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_nightlight_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LightMode,
                                contentDescription = "Open bedside nightlight",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Nightlight", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = onOpenAmbientMode,
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_ambient_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bedtime,
                                contentDescription = "Open ambient display mode",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ambient", maxLines = 1)
                        }
                    }
                }
            }

            // Section Header
            item(key = "alarms_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Dawn Alarms",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        val nextAlarm = uiState.nextEnabledAlarm
                        Text(
                            text = if (nextAlarm != null) {
                                "Next ring in ${TimeFormatters.formatCountdown(nextAlarm.second, uiState.nowMillis)}"
                            } else {
                                "All alarms paused · Default ${TimeFormatters.formatDurationCompact(uiState.settings.defaultDurationSeconds)} ring"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${uiState.alarms.count { it.isEnabled }} active",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            if (uiState.alarms.isEmpty()) {
                item(key = "empty_alarms") {
                    EmptyAlarmsCard(onAddAlarmClick = onAddAlarmClick)
                }
            } else {
                items(uiState.alarms, key = { it.id }) { alarm ->
                    AlarmItemCard(
                        alarm = alarm,
                        soundTitle = uiState.resolveSoundTitle(alarm.soundId),
                        use24Hour = uiState.settings.use24HourClock,
                        smartSnoozeMinutes = uiState.smartSnooze.minutes,
                        onClick = { onEditAlarm(alarm) },
                        onToggle = { enabled -> onToggleAlarm(alarm, enabled) },
                        onTestRing = { onTestGentleWakeup(alarm) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DawnHeroCard(
    uiState: ShacharUiState,
    onOpenLocationPicker: () -> Unit,
    onRefreshWeather: () -> Unit,
    onOpenZmanDisplayPicker: () -> Unit
) {
    val (hm, _, amPm) = TimeFormatters.formatMillisClockParts(
        millis = uiState.nowMillis,
        use24Hour = uiState.settings.use24HourClock,
        includeSeconds = false
    )
    val weather = uiState.weather

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                shape = RoundedCornerShape(28.dp)
            )
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_dawn_horizon),
            contentDescription = stringResource(id = R.string.cd_dawn_backdrop),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
                .alpha(0.68f)
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xCC080D18),
                            Color(0x990F172A),
                            Color(0xE60B1220)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar: Location Selector + Weather Refresh
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.10f))
                        .clickable(onClick = onOpenLocationPicker)
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("location_picker_chip"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = "Change location",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = uiState.settings.location.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFF5F0E6),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onRefreshWeather,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .testTag("refresh_weather_button")
                ) {
                    if (uiState.isWeatherLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh live weather",
                            tint = Color(0xFFF5F0E6),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Live Clock + Live Weather side-by-side
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = hm,
                            style = MaterialTheme.typography.displayLarge,
                            color = Color(0xFFF8F4EC)
                        )
                        if (amPm.isNotEmpty()) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = amPm,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                        }
                    }
                    Text(
                        text = TimeFormatters.formatFullDate(uiState.nowMillis),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFC5D0E6)
                    )
                }

                // Live Weather Pill
                Column(horizontalAlignment = Alignment.End) {
                    if (weather != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = weatherIcon(weather.category, weather.isDay),
                                contentDescription = weather.category.label,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = TimeFormatters.formatTemp(
                                    weather.temperatureC,
                                    uiState.settings.useCelsius
                                ),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color(0xFFF8F4EC)
                            )
                        }
                        Text(
                            text = weather.category.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    } else {
                        Text(
                            text = if (uiState.isWeatherLoading) "Loading weather..." else "Tap refresh",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFC5D0E6)
                        )
                    }
                }
            }

            // Customizable On-Screen Zmanim Strip (e.g., Shema, Netz, Next Zman)
            val displayedZmanim = uiState.displayedZmanim
            if (displayedZmanim.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onOpenZmanDisplayPicker)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("hero_onscreen_zmanim_strip"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                imageVector = Icons.Rounded.WbTwilight,
                                contentDescription = "On-screen Zmanim",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "ON-SCREEN ZMANIM",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFC5D0E6)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Customize displayed Zmanim",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Customize",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    displayedZmanim.take(4).forEach { entry ->
                        val z = entry.item
                        val formatted = TimeFormatters.formatMillisTime(
                            z.timeMillis,
                            uiState.settings.use24HourClock
                        )
                        val suffix = if (z.timeMillis > uiState.nowMillis) {
                            " · ${TimeFormatters.formatCountdown(z.timeMillis, uiState.nowMillis)}"
                        } else {
                            ""
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (entry.isAutoNext) "Next: ${z.title}" else z.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFF5F0E6),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "$formatted$suffix",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (entry.isAutoNext) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IntelligenceMiniCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    eyebrow: String,
    headline: String,
    detail: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                RoundedCornerShape(22.dp)
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = eyebrow,
                tint = iconTint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = headline,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickAlarmStripCard(
    defaultDurationSeconds: Int,
    onQuickPreset: (Int) -> Unit,
    onOpenCustomQuickAlarm: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                RoundedCornerShape(22.dp)
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("quick_alarm_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = "Quick Alarm",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Quick Alarm",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "1-tap · ${TimeFormatters.formatDurationCompact(defaultDurationSeconds)} ring",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(5, 10, 15, 30, 60).forEach { mins ->
                AssistChip(
                    onClick = { onQuickPreset(mins) },
                    label = { Text(if (mins == 60) "+1h" else "+${mins}m") },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.testTag("quick_alarm_chip_${mins}m")
                )
            }
            AssistChip(
                onClick = onOpenCustomQuickAlarm,
                label = { Text("Custom...") },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    labelColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("open_custom_quick_alarm_button")
            )
        }
    }
}

@Composable
private fun AlarmItemCard(
    alarm: AlarmEntity,
    soundTitle: String,
    use24Hour: Boolean,
    smartSnoozeMinutes: Int,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onTestRing: () -> Unit
) {
    val (timeText, amPm) = TimeFormatters.formatClockTime(alarm.hour, alarm.minute, use24Hour)
    val cardAlpha = if (alarm.isEnabled) 1f else 0.65f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                if (alarm.isEnabled) MaterialTheme.colorScheme.surfaceContainer
                else MaterialTheme.colorScheme.surfaceContainerLow
            )
            .border(
                width = 1.dp,
                color = if (alarm.isEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                shape = RoundedCornerShape(24.dp)
            )
            .clickable(onClick = onClick)
            .padding(18.dp)
            .testTag("alarm_card_${alarm.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).alpha(cardAlpha)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (amPm.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = amPm,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                }
                Text(
                    text = "${alarm.label} · ${TimeFormatters.formatRepeatDays(alarm.repeatDaysMask)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onTestRing,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("ring_preview_alarm_${alarm.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Test alarm ${alarm.label}",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
                Switch(
                    checked = alarm.isEnabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("toggle_alarm_${alarm.id}")
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Feature Badges Row: 10s duration + Natural Sound + Smart Snooze
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(cardAlpha),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AlarmTagPill(
                icon = Icons.Rounded.Timer,
                text = "${TimeFormatters.formatDurationCompact(alarm.durationSeconds)} ring",
                tint = MaterialTheme.colorScheme.primary
            )
            AlarmTagPill(
                icon = if (alarm.isCustomSound) Icons.Rounded.MusicNote else soundIcon(alarm.naturalSound),
                text = soundTitle,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (alarm.smartSnoozeEnabled) {
                AlarmTagPill(
                    icon = Icons.Rounded.Snooze,
                    text = "${smartSnoozeMinutes}m",
                    tint = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}

@Composable
private fun AlarmTagPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(tint.copy(alpha = 0.13f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmptyAlarmsCard(onAddAlarmClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Alarm,
            contentDescription = "No alarms scheduled",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(40.dp)
        )
        Text(
            text = "Quiet Horizon",
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = stringResource(id = R.string.label_empty_alarms),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(onClick = onAddAlarmClick) {
            Icon(Icons.Rounded.AlarmAdd, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Create 10s Dawn Alarm")
        }
    }
}
