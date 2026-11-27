package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AlarmEntity
import com.example.model.CustomRingtoneEntity
import com.example.model.NaturalSound
import com.example.util.TimeFormatters
import java.util.Calendar

private val QUICK_MINUTE_PRESETS = listOf(5, 10, 15, 20, 30, 45, 60, 90)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickAlarmSheet(
    nowMillis: Long,
    defaultDurationSeconds: Int,
    use24Hour: Boolean,
    customRingtones: List<CustomRingtoneEntity>,
    previewingSoundId: String?,
    onPreviewNaturalSound: (NaturalSound) -> Unit,
    onPreviewCustomRingtone: (CustomRingtoneEntity) -> Unit,
    onStopPreview: () -> Unit,
    onAddCustomMusic: () -> Unit,
    onDismiss: () -> Unit,
    onCreateQuickAlarm: (minutesFromNow: Int, label: String, durationSeconds: Int, soundId: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var minutesFromNow by remember { mutableIntStateOf(15) }
    var minutesInputText by remember { mutableStateOf("15") }
    var label by remember { mutableStateOf("") }
    var durationSeconds by remember { mutableIntStateOf(defaultDurationSeconds) }
    var durationInputText by remember { mutableStateOf(defaultDurationSeconds.toString()) }
    var selectedSoundId by remember { mutableStateOf(NaturalSound.DAWN_SONGBIRDS.id) }

    val targetCal = remember(nowMillis, minutesFromNow) {
        Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.MINUTE, minutesFromNow)
        }
    }
    val (targetTime, targetAmPm) = TimeFormatters.formatClockTime(
        targetCal.get(Calendar.HOUR_OF_DAY),
        targetCal.get(Calendar.MINUTE),
        use24Hour
    )
    val formattedTarget = if (targetAmPm.isNotEmpty()) "$targetTime $targetAmPm" else targetTime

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
                .padding(bottom = 24.dp)
                .testTag("quick_alarm_sheet"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = "Quick Alarm",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
                Column {
                    Text(
                        text = "Quick Alarm",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "One-shot countdown alarm · Rings at $formattedTarget",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Live Target Time & Minute Stepper Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        val next = (minutesFromNow - 5).coerceAtLeast(1)
                        minutesFromNow = next
                        minutesInputText = next.toString()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .testTag("quick_alarm_minus_5m")
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Subtract 5 minutes")
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "+${minutesFromNow} min",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Rings at $formattedTarget",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = {
                        val next = (minutesFromNow + 5).coerceAtMost(720)
                        minutesFromNow = next
                        minutesInputText = next.toString()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .testTag("quick_alarm_plus_5m")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add 5 minutes")
                }
            }

            // Quick Minute Presets + Exact Minutes Field
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QUICK_MINUTE_PRESETS.forEach { preset ->
                    FilterChip(
                        selected = minutesFromNow == preset,
                        onClick = {
                            minutesFromNow = preset
                            minutesInputText = preset.toString()
                        },
                        label = { Text(if (preset >= 60 && preset % 60 == 0) "+${preset / 60}h" else "+${preset}m") },
                        modifier = Modifier.testTag("quick_preset_${preset}m")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = minutesInputText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(3)
                        minutesInputText = digits
                        digits.toIntOrNull()?.let { parsed ->
                            if (parsed in 1..720) minutesFromNow = parsed
                        }
                    },
                    label = { Text("Minutes (1–720)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_alarm_minutes_input")
                )
                OutlinedTextField(
                    value = durationInputText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(3)
                        durationInputText = digits
                        digits.toIntOrNull()?.let { parsed ->
                            if (parsed in AlarmEntity.MIN_DURATION_SECONDS..AlarmEntity.MAX_DURATION_SECONDS) {
                                durationSeconds = parsed
                            }
                        }
                    },
                    label = { Text("Ring Secs (1–600)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_alarm_duration_input")
                )
            }

            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text("Label (Optional)") },
                placeholder = { Text("e.g. Power Nap, Oven, Mincha Prep") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_alarm_label_input")
            )

            // Sound Choice: Top Natural Sounds + Custom Music
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Alarm Ringtone",
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedButton(
                        onClick = onAddCustomMusic,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("quick_alarm_add_music_button")
                    ) {
                        Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Music")
                    }
                }

                // Imported Custom Music Ringtones first if any exist
                customRingtones.forEach { ringtone ->
                    val isSelected = selectedSoundId == ringtone.id
                    val isPlaying = previewingSoundId == ringtone.id
                    QuickSoundOptionRow(
                        title = ringtone.title,
                        subtitle = "Custom Music Ringtone",
                        icon = Icons.Rounded.MusicNote,
                        isSelected = isSelected,
                        isPlaying = isPlaying,
                        onSelect = { selectedSoundId = ringtone.id },
                        onPreview = { onPreviewCustomRingtone(ringtone) }
                    )
                }

                // Curated Natural & Animal Sounds for Quick Alarm
                listOf(
                    NaturalSound.DAWN_SONGBIRDS,
                    NaturalSound.PASTURE_COWS,
                    NaturalSound.MEADOW_SHEEP,
                    NaturalSound.MORNING_ROOSTER,
                    NaturalSound.JUNGLE_MONKEYS,
                    NaturalSound.GENTLE_RAIN
                ).forEach { sound ->
                    val isSelected = selectedSoundId == sound.id
                    val isPlaying = previewingSoundId == sound.id
                    QuickSoundOptionRow(
                        title = sound.title,
                        subtitle = sound.subtitle,
                        icon = soundIcon(sound),
                        isSelected = isSelected,
                        isPlaying = isPlaying,
                        onSelect = { selectedSoundId = sound.id },
                        onPreview = { onPreviewNaturalSound(sound) }
                    )
                }
            }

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
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onStopPreview()
                        val finalLabel = label.trim().ifBlank { "Quick Alarm (+${minutesFromNow}m)" }
                        onCreateQuickAlarm(minutesFromNow, finalLabel, durationSeconds, selectedSoundId)
                    },
                    modifier = Modifier
                        .weight(1.5f)
                        .height(52.dp)
                        .testTag("confirm_quick_alarm_button")
                ) {
                    Text(
                        text = "Arm +${minutesFromNow}m (${TimeFormatters.formatDurationCompact(durationSeconds)})",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickSoundOptionRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    isPlaying: Boolean,
    onSelect: () -> Unit,
    onPreview: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.surfaceContainer
            )
            .border(
                1.dp,
                if (isSelected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onSelect)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        IconButton(onClick = onPreview, modifier = Modifier.size(40.dp)) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Stop preview" else "Preview $title",
                tint = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
