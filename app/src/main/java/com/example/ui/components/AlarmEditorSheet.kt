package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AlarmEntity
import com.example.model.AnimalHabitat
import com.example.model.CustomRingtoneEntity
import com.example.model.NaturalSound
import com.example.model.SoundCategory
import com.example.util.TimeFormatters

private enum class EditorSoundTab {
    WEATHER,
    ANIMALS,
    MY_MUSIC
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AlarmEditorSheet(
    initialAlarm: AlarmEntity?,
    defaultDurationSeconds: Int,
    use24Hour: Boolean,
    customRingtones: List<CustomRingtoneEntity>,
    previewingSoundId: String?,
    onPreviewSound: (NaturalSound) -> Unit,
    onPreviewCustomRingtone: (CustomRingtoneEntity) -> Unit,
    onAddCustomMusic: () -> Unit,
    onStopPreview: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (AlarmEntity) -> Unit,
    onDelete: ((AlarmEntity) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var hour by remember(initialAlarm) { mutableIntStateOf(initialAlarm?.hour ?: 6) }
    var minute by remember(initialAlarm) { mutableIntStateOf(initialAlarm?.minute ?: 45) }
    var label by remember(initialAlarm) { mutableStateOf(initialAlarm?.label ?: "Dawn Wakeup") }
    var durationSeconds by remember(initialAlarm) {
        mutableIntStateOf(initialAlarm?.durationSeconds ?: defaultDurationSeconds)
    }
    var customDurationText by remember(initialAlarm) {
        mutableStateOf((initialAlarm?.durationSeconds ?: defaultDurationSeconds).toString())
    }
    var selectedSoundId by remember(initialAlarm) {
        mutableStateOf(initialAlarm?.soundId ?: NaturalSound.DAWN_SONGBIRDS.id)
    }
    var smartSnooze by remember(initialAlarm) { mutableStateOf(initialAlarm?.smartSnoozeEnabled ?: true) }
    var weatherVolume by remember(initialAlarm) { mutableStateOf(initialAlarm?.weatherVolumeEnabled ?: true) }
    var vibrate by remember(initialAlarm) { mutableStateOf(initialAlarm?.vibrateEnabled ?: true) }
    var repeatMask by remember(initialAlarm) { mutableIntStateOf(initialAlarm?.repeatDaysMask ?: 0) }
    var soundTab by remember(initialAlarm) {
        mutableStateOf(
            when {
                initialAlarm?.isCustomSound == true -> EditorSoundTab.MY_MUSIC
                initialAlarm?.naturalSound?.category == SoundCategory.WEATHER -> EditorSoundTab.WEATHER
                else -> EditorSoundTab.ANIMALS
            }
        )
    }
    var selectedHabitat by remember(initialAlarm) {
        mutableStateOf(initialAlarm?.naturalSound?.habitat)
    }

    ModalBottomSheet(
        onDismissRequest = {
            onStopPreview()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (initialAlarm == null) "New Gentle Alarm" else "Edit Alarm",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (initialAlarm != null && onDelete != null) {
                    IconButton(
                        onClick = {
                            onStopPreview()
                            onDelete(initialAlarm)
                        },
                        modifier = Modifier.testTag("delete_alarm_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete alarm",
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }

            // Monumental Time Stepper
            val (formattedTime, amPm) = TimeFormatters.formatClockTime(hour, minute, use24Hour)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(vertical = 18.dp, horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TimeStepperColumn(
                    title = "Hour",
                    onIncrement = { hour = (hour + 1) % 24 },
                    onDecrement = { hour = (hour + 23) % 24 },
                    tagPrefix = "hour"
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (amPm.isNotEmpty()) {
                        Text(
                            text = amPm,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TimeStepperColumn(
                    title = "Min",
                    onIncrement = { minute = (minute + 1) % 60 },
                    onDecrement = { minute = (minute + 59) % 60 },
                    tagPrefix = "minute"
                )
            }

            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text("Alarm Label") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("alarm_label_input")
            )

            // Ring Duration Selector (10s default + full custom duration 1..600s)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ring Duration",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (durationSeconds == 10) "10s gentle default"
                        else "${TimeFormatters.formatDurationCompact(durationSeconds)} auto-silence",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AlarmEntity.DURATION_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = durationSeconds == preset,
                            onClick = {
                                durationSeconds = preset
                                customDurationText = preset.toString()
                            },
                            label = {
                                Text(
                                    text = if (preset == 10) "10s · Default"
                                    else TimeFormatters.formatDurationCompact(preset)
                                )
                            },
                            modifier = Modifier.testTag("duration_chip_$preset")
                        )
                    }
                }

                // Custom Duration Fine Control (1s – 600s / 10 min)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            val next = (durationSeconds - 5).coerceAtLeast(AlarmEntity.MIN_DURATION_SECONDS)
                            durationSeconds = next
                            customDurationText = next.toString()
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .testTag("duration_dec_5s")
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease duration by 5 seconds")
                    }
                    OutlinedTextField(
                        value = customDurationText,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(3)
                            customDurationText = digits
                            digits.toIntOrNull()?.let { parsed ->
                                if (parsed in AlarmEntity.MIN_DURATION_SECONDS..AlarmEntity.MAX_DURATION_SECONDS) {
                                    durationSeconds = parsed
                                }
                            }
                        },
                        label = { Text("Custom Seconds (1–600s)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_duration_input")
                    )
                    IconButton(
                        onClick = {
                            val next = (durationSeconds + 5).coerceAtMost(AlarmEntity.MAX_DURATION_SECONDS)
                            durationSeconds = next
                            customDurationText = next.toString()
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .testTag("duration_inc_5s")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase duration by 5 seconds")
                    }
                }
            }

            // Repeat Days
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Repeat",
                    style = MaterialTheme.typography.titleMedium
                )
                val dayLabels = listOf("S", "M", "T", "W", "T", "F", "S")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    dayLabels.forEachIndexed { idx, letter ->
                        val bit = 1 shl idx
                        val selected = (repeatMask and bit) != 0
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .clickable {
                                    repeatMask = if (selected) repeatMask and bit.inv() else repeatMask or bit
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = letter,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Wakeup Sound Picker (Weather, Animals & Custom Music Ringtones)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Wakeup Sound & Custom Music",
                    style = MaterialTheme.typography.titleMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = soundTab == EditorSoundTab.WEATHER,
                        onClick = { soundTab = EditorSoundTab.WEATHER },
                        label = { Text("Weather") },
                        modifier = Modifier.testTag("editor_tab_weather")
                    )
                    FilterChip(
                        selected = soundTab == EditorSoundTab.ANIMALS,
                        onClick = { soundTab = EditorSoundTab.ANIMALS },
                        label = { Text("Animals") },
                        modifier = Modifier.testTag("editor_tab_animals")
                    )
                    FilterChip(
                        selected = soundTab == EditorSoundTab.MY_MUSIC,
                        onClick = { soundTab = EditorSoundTab.MY_MUSIC },
                        label = { Text("My Music (${customRingtones.size})") },
                        modifier = Modifier.testTag("editor_tab_my_music")
                    )
                }

                if (soundTab == EditorSoundTab.MY_MUSIC) {
                    OutlinedButton(
                        onClick = onAddCustomMusic,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_add_music_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LibraryMusic,
                            contentDescription = "Import custom music file",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Import Audio Track (MP3, M4A, WAV)")
                    }

                    if (customRingtones.isEmpty()) {
                        Text(
                            text = "No custom tracks imported yet. Tap above to pick any song or audio clip from your device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        customRingtones.forEach { ringtone ->
                            val isSelected = selectedSoundId == ringtone.id
                            val isPlaying = previewingSoundId == ringtone.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        else MaterialTheme.colorScheme.surfaceContainer
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .clickable { selectedSoundId = ringtone.id }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = ringtone.title,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ringtone.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Custom Music · Weather-responsive ramp",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected ringtone",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onPreviewCustomRingtone(ringtone) },
                                    modifier = Modifier.testTag("editor_preview_${ringtone.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlaying) "Stop preview" else "Preview ${ringtone.title}",
                                        tint = if (isPlaying) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                } else {
                    if (soundTab == EditorSoundTab.ANIMALS) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedHabitat == null,
                                onClick = { selectedHabitat = null },
                                label = { Text("All") }
                            )
                            AnimalHabitat.entries.forEach { habitat ->
                                FilterChip(
                                    selected = selectedHabitat == habitat,
                                    onClick = { selectedHabitat = habitat },
                                    label = { Text(habitat.label) }
                                )
                            }
                        }
                    }

                    val activeCat = if (soundTab == EditorSoundTab.WEATHER) SoundCategory.WEATHER else SoundCategory.ANIMALS
                    val filteredSounds = NaturalSound.entries.filter {
                        it.category == activeCat && (activeCat != SoundCategory.ANIMALS || selectedHabitat == null || it.habitat == selectedHabitat)
                    }
                    filteredSounds.forEach { sound ->
                        val isSelected = selectedSoundId == sound.id
                        val isPlaying = previewingSoundId == sound.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    else MaterialTheme.colorScheme.surfaceContainer
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable { selectedSoundId = sound.id }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = soundIcon(sound),
                                contentDescription = sound.title,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sound.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = sound.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected sound",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onPreviewSound(sound) },
                                modifier = Modifier.testTag("editor_preview_${sound.id}")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Stop preview" else "Preview ${sound.title}",
                                    tint = if (isPlaying) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Smart Weather Toggles
            EditorToggleRow(
                title = "Weather Smart Snooze",
                subtitle = "Adapts snooze duration to live weather conditions",
                checked = smartSnooze,
                onCheckedChange = { smartSnooze = it }
            )
            EditorToggleRow(
                title = "Weather-Responsive Volume",
                subtitle = "Smoothly adjusts wakeup volume for rain, wind, or calm skies",
                checked = weatherVolume,
                onCheckedChange = { weatherVolume = it }
            )
            EditorToggleRow(
                title = "Gentle Vibration Pulse",
                subtitle = "Soft tactile pulse accompanying natural audio",
                checked = vibrate,
                onCheckedChange = { vibrate = it }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onStopPreview()
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("cancel_alarm_button")
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onStopPreview()
                        onSave(
                            AlarmEntity(
                                id = initialAlarm?.id ?: 0,
                                hour = hour,
                                minute = minute,
                                label = label.ifBlank { "Gentle Wakeup" },
                                isEnabled = true,
                                durationSeconds = durationSeconds.coerceIn(
                                    AlarmEntity.MIN_DURATION_SECONDS,
                                    AlarmEntity.MAX_DURATION_SECONDS
                                ),
                                soundId = selectedSoundId,
                                smartSnoozeEnabled = smartSnooze,
                                weatherVolumeEnabled = weatherVolume,
                                vibrateEnabled = vibrate,
                                repeatDaysMask = repeatMask,
                                linkedZmanKey = initialAlarm?.linkedZmanKey
                            )
                        )
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .height(52.dp)
                        .testTag("save_alarm_button")
                ) {
                    Text("Save ${TimeFormatters.formatDurationCompact(durationSeconds)} Alarm")
                }
            }
        }
    }
}

@Composable
private fun TimeStepperColumn(
    title: String,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    tagPrefix: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onIncrement,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .testTag("${tagPrefix}_inc_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Increase $title",
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 4.dp)
        )
        IconButton(
            onClick = onDecrement,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .testTag("${tagPrefix}_dec_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Remove,
                contentDescription = "Decrease $title",
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun EditorToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
