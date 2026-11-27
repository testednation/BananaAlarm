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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AlarmEntity
import com.example.model.AnimalHabitat
import com.example.model.CustomRingtoneEntity
import com.example.model.NaturalSound
import com.example.model.SmartSnoozeMode
import com.example.model.SoundCategory
import com.example.model.VolumeScalingBasis
import com.example.ui.components.VolumeCurveCard
import com.example.ui.components.soundIcon
import com.example.ui.components.weatherIcon
import com.example.util.TimeFormatters
import com.example.viewmodel.ShacharUiState

private enum class SoundStudioTab(val label: String) {
    WEATHER("Weather"),
    ANIMALS("Animals"),
    MY_MUSIC("My Music")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoundsWeatherScreen(
    uiState: ShacharUiState,
    onTogglePreviewSound: (NaturalSound) -> Unit,
    onTestSoundAlarm: (NaturalSound) -> Unit,
    onImportCustomRingtone: () -> Unit,
    onTogglePreviewCustomRingtone: (CustomRingtoneEntity) -> Unit,
    onTestCustomRingtoneAlarm: (CustomRingtoneEntity) -> Unit,
    onDeleteCustomRingtone: (CustomRingtoneEntity) -> Unit,
    onSetSmartSnoozeMode: (SmartSnoozeMode) -> Unit,
    onToggleWeatherVolume: (Boolean) -> Unit,
    onSetVolumeScalingBasis: (VolumeScalingBasis) -> Unit,
    onGentlenessChange: (Float) -> Unit,
    onSetDefaultDuration: (Int) -> Unit,
    onToggleCelsius: (Boolean) -> Unit,
    onToggle24Hour: (Boolean) -> Unit,
    onToggleBatterySaver: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(SoundStudioTab.ANIMALS) }
    var selectedHabitat by remember { mutableStateOf<AnimalHabitat?>(null) }
    val sounds = remember(selectedTab, selectedHabitat) {
        when (selectedTab) {
            SoundStudioTab.WEATHER -> NaturalSound.entries.filter { it.category == SoundCategory.WEATHER }
            SoundStudioTab.ANIMALS -> NaturalSound.entries.filter {
                it.category == SoundCategory.ANIMALS && (selectedHabitat == null || it.habitat == selectedHabitat)
            }
            SoundStudioTab.MY_MUSIC -> emptyList()
        }
    }
    var customDefaultDurationText by remember(uiState.settings.defaultDurationSeconds) {
        mutableStateOf(uiState.settings.defaultDurationSeconds.toString())
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Nature Acoustic Banner
            item(key = "nature_banner") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                            RoundedCornerShape(26.dp)
                        )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_nature_soundscape),
                        contentDescription = stringResource(id = R.string.cd_nature_banner),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .alpha(0.72f)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0x88080D18), Color(0xE60B1320))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "BANANA ALARM · NATURE STUDIO",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Column {
                            Text(
                                text = "Organic Wakeup Acoustics",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color(0xFFF6F2EA)
                            )
                            Text(
                                text = "Real-time synthesized farm, forest, ocean, jungle & weather soundscapes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E8)
                            )
                        }
                    }
                }
            }

            // Weather-Responsive Volume Studio Card
            item(key = "volume_curve_studio") {
                VolumeCurveCard(
                    profile = uiState.volumeProfile,
                    durationSeconds = uiState.settings.defaultDurationSeconds,
                    weatherVolumeEnabled = uiState.settings.weatherVolumeEnabled,
                    gentlenessBias = uiState.settings.gentlenessBias,
                    scalingBasis = uiState.settings.volumeScalingBasis,
                    useCelsius = uiState.settings.useCelsius,
                    onToggleEnabled = onToggleWeatherVolume,
                    onScalingBasisChange = onSetVolumeScalingBasis,
                    onGentlenessChange = onGentlenessChange,
                    showControls = true
                )
            }

            // Smart Snooze Weather Rules Card
            item(key = "smart_snooze_card") {
                SmartSnoozeStudioCard(
                    uiState = uiState,
                    onSetSmartSnoozeMode = onSetSmartSnoozeMode
                )
            }

            // Natural Soundscape & Custom Music Category Switcher
            item(key = "sound_category_picker") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Wakeup Sounds & Music",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Button(
                            onClick = onImportCustomRingtone,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("add_custom_music_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LibraryMusic,
                                contentDescription = "Add custom music ringtone",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Music", maxLines = 1)
                        }
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SoundStudioTab.entries.forEachIndexed { index, tab ->
                            val count = when (tab) {
                                SoundStudioTab.WEATHER -> NaturalSound.entries.count { it.category == SoundCategory.WEATHER }
                                SoundStudioTab.ANIMALS -> NaturalSound.entries.count { it.category == SoundCategory.ANIMALS }
                                SoundStudioTab.MY_MUSIC -> uiState.customRingtones.size
                            }
                            SegmentedButton(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = SoundStudioTab.entries.size
                                ),
                                modifier = Modifier.testTag("sound_tab_${tab.name.lowercase()}")
                            ) {
                                Text("${tab.label} ($count)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    if (selectedTab == SoundStudioTab.ANIMALS) {
                        val totalAnimals = NaturalSound.entries.count { it.category == SoundCategory.ANIMALS }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedHabitat == null,
                                onClick = { selectedHabitat = null },
                                label = { Text("All ($totalAnimals)") },
                                modifier = Modifier.testTag("habitat_chip_all")
                            )
                            AnimalHabitat.entries.forEach { habitat ->
                                val hCount = NaturalSound.entries.count { it.habitat == habitat }
                                FilterChip(
                                    selected = selectedHabitat == habitat,
                                    onClick = { selectedHabitat = habitat },
                                    label = { Text("${habitat.label} ($hCount)") },
                                    modifier = Modifier.testTag("habitat_chip_${habitat.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            if (selectedTab == SoundStudioTab.MY_MUSIC) {
                if (uiState.customRingtones.isEmpty()) {
                    item(key = "empty_custom_music") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                    RoundedCornerShape(22.dp)
                                )
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = "No custom music yet",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "Use Your Own Music as Ringtones",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Import MP3, M4A, WAV, OGG, or FLAC tracks from your device. Custom music automatically fades in with weather-responsive volume.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onImportCustomRingtone,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("empty_add_custom_music_button")
                            ) {
                                Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Choose Audio File")
                            }
                        }
                    }
                } else {
                    items(uiState.customRingtones, key = { it.id }) { ringtone ->
                        val isPlaying = uiState.previewingSoundId == ringtone.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(
                                    if (isPlaying) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.surfaceContainer
                                )
                                .border(
                                    1.dp,
                                    if (isPlaying) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                    RoundedCornerShape(22.dp)
                                )
                                .clickable { onTogglePreviewCustomRingtone(ringtone) }
                                .padding(14.dp)
                                .testTag("custom_ringtone_card_${ringtone.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isPlaying) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.secondaryContainer
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = ringtone.title,
                                    tint = if (isPlaying) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ringtone.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Custom Music · Weather-responsive ramp",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            IconButton(
                                onClick = { onTestCustomRingtoneAlarm(ringtone) },
                                modifier = Modifier.testTag("test_custom_ringtone_${ringtone.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Alarm,
                                    contentDescription = "Test alarm with ${ringtone.title}",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }

                            IconButton(
                                onClick = { onTogglePreviewCustomRingtone(ringtone) },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .testTag("preview_custom_ringtone_${ringtone.id}")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Stop preview" else "Preview ${ringtone.title}"
                                )
                            }

                            IconButton(
                                onClick = { onDeleteCustomRingtone(ringtone) },
                                modifier = Modifier.testTag("delete_custom_ringtone_${ringtone.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete ${ringtone.title}",
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                    }
                }
            } else {
                // Soundscape Cards
                items(sounds, key = { it.id }) { sound ->
                    val isPlaying = uiState.previewingSoundId == sound.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                if (isPlaying) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surfaceContainer
                            )
                            .border(
                                1.dp,
                                if (isPlaying) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                RoundedCornerShape(22.dp)
                            )
                            .clickable { onTogglePreviewSound(sound) }
                            .padding(16.dp)
                            .testTag("sound_card_${sound.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isPlaying) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.secondaryContainer
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = soundIcon(sound),
                                contentDescription = sound.title,
                                tint = if (isPlaying) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sound.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = sound.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = sound.acousticNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }

                        IconButton(
                            onClick = { onTestSoundAlarm(sound) },
                            modifier = Modifier.testTag("test_10s_sound_${sound.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Alarm,
                                contentDescription = "Test ${TimeFormatters.formatDurationCompact(uiState.settings.defaultDurationSeconds)} alarm with ${sound.title}",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        IconButton(
                            onClick = { onTogglePreviewSound(sound) },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .testTag("preview_sound_${sound.id}")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Stop preview" else "Preview ${sound.title}",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Default Ring Duration & Display Preferences Card
            item(key = "default_preferences_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            RoundedCornerShape(24.dp)
                        )
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Default Alarm Ring Duration",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AlarmEntity.DURATION_PRESETS.forEach { preset ->
                            FilterChip(
                                selected = uiState.settings.defaultDurationSeconds == preset,
                                onClick = {
                                    onSetDefaultDuration(preset)
                                    customDefaultDurationText = preset.toString()
                                },
                                label = {
                                    Text(
                                        if (preset == 10) "10s · Default"
                                        else TimeFormatters.formatDurationCompact(preset)
                                    )
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                val next = (uiState.settings.defaultDurationSeconds - 5)
                                    .coerceAtLeast(AlarmEntity.MIN_DURATION_SECONDS)
                                onSetDefaultDuration(next)
                                customDefaultDurationText = next.toString()
                            },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease default duration")
                        }
                        OutlinedTextField(
                            value = customDefaultDurationText,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(3)
                                customDefaultDurationText = digits
                                digits.toIntOrNull()?.let { parsed ->
                                    if (parsed in AlarmEntity.MIN_DURATION_SECONDS..AlarmEntity.MAX_DURATION_SECONDS) {
                                        onSetDefaultDuration(parsed)
                                    }
                                }
                            },
                            label = { Text("Custom Default Seconds (1–600s)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val next = (uiState.settings.defaultDurationSeconds + 5)
                                    .coerceAtMost(AlarmEntity.MAX_DURATION_SECONDS)
                                onSetDefaultDuration(next)
                                customDefaultDurationText = next.toString()
                            },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase default duration")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Use Celsius (°C)", style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = uiState.settings.useCelsius,
                            onCheckedChange = onToggleCelsius
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("24-Hour Clock", style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = uiState.settings.use24HourClock,
                            onCheckedChange = onToggle24Hour
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Bedside Battery Saver",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = uiState.batterySaver.summaryText,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (uiState.batterySaver.isActive) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.settings.ambientBatterySaverEnabled,
                            onCheckedChange = onToggleBatterySaver,
                            modifier = Modifier.testTag("settings_battery_saver_switch")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartSnoozeStudioCard(
    uiState: ShacharUiState,
    onSetSmartSnoozeMode: (SmartSnoozeMode) -> Unit
) {
    val snooze = uiState.smartSnooze
    val weather = uiState.weather

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                RoundedCornerShape(24.dp)
            )
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Snooze,
                    contentDescription = "Weather smart snooze",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "Weather Smart Snooze",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = snooze.headline,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (weather != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = weatherIcon(weather.category, weather.isDay),
                        contentDescription = weather.category.label,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = TimeFormatters.formatTemp(weather.temperatureC, uiState.settings.useCelsius),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        Text(
            text = snooze.rationale,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SmartSnoozeMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = uiState.settings.smartSnoozeMode == mode,
                    onClick = { onSetSmartSnoozeMode(mode) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = SmartSnoozeMode.entries.size
                    ),
                    modifier = Modifier.testTag("snooze_mode_${mode.name.lowercase()}")
                ) {
                    Text(mode.title)
                }
            }
        }

        // Concise Weather-to-Snooze Matrix
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val isCozy = uiState.settings.smartSnoozeMode == SmartSnoozeMode.COZY_WEATHER
            SnoozeRuleColumn("Clear", if (isCozy) "5–6m" else "8m")
            SnoozeRuleColumn("Cloudy", if (isCozy) "8–10m" else "7m")
            SnoozeRuleColumn("Rain", if (isCozy) "12m" else "5m")
            SnoozeRuleColumn("Storm/Snow", if (isCozy) "15m" else "3m")
        }
    }
}

@Composable
private fun SnoozeRuleColumn(label: String, mins: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = mins,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
