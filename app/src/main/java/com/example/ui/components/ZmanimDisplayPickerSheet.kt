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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.DailyZmanim
import com.example.util.TimeFormatters

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ZmanimDisplayPickerSheet(
    dailyZmanim: DailyZmanim,
    pinnedKeys: Set<String>,
    showAutoNext: Boolean,
    use24Hour: Boolean,
    onToggleAutoNext: (Boolean) -> Unit,
    onToggleZmanKey: (String) -> Unit,
    onApplyPreset: (Set<String>, Boolean) -> Unit,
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
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = "Customize on-screen Zmanim",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "On-Screen Zmanim",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Choose which times appear on the home screen, Ambient Display, and Nightlight.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Quick Presets (including Shema Focus!)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = pinnedKeys == setOf("shema_mga", "shema_gra") && !showAutoNext,
                    onClick = { onApplyPreset(setOf("shema_mga", "shema_gra"), false) },
                    label = { Text("Shema (MGA & GRA)") },
                    modifier = Modifier.testTag("preset_zman_shema")
                )
                FilterChip(
                    selected = pinnedKeys == setOf("alot", "netz", "shema_gra", "tefillah_gra") && !showAutoNext,
                    onClick = { onApplyPreset(setOf("alot", "netz", "shema_gra", "tefillah_gra"), false) },
                    label = { Text("Morning Prayer") },
                    modifier = Modifier.testTag("preset_zman_morning")
                )
                FilterChip(
                    selected = pinnedKeys == setOf("mincha_gedolah", "shkiah", "tzait") && !showAutoNext,
                    onClick = { onApplyPreset(setOf("mincha_gedolah", "shkiah", "tzait"), false) },
                    label = { Text("Mincha & Evening") },
                    modifier = Modifier.testTag("preset_zman_evening")
                )
                FilterChip(
                    selected = pinnedKeys.isEmpty() && showAutoNext,
                    onClick = { onApplyPreset(emptySet(), true) },
                    label = { Text("Next Zman Only") },
                    modifier = Modifier.testTag("preset_zman_auto_next")
                )
            }

            // Auto-show Next Zman Switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = "Also Show Next Upcoming Zman",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Automatically updates as the day progresses",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = showAutoNext,
                    onCheckedChange = onToggleAutoNext,
                    modifier = Modifier.testTag("toggle_auto_next_zman")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Text(
                text = "Pin Specific Times (${pinnedKeys.size} selected)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(dailyZmanim.items, key = { it.key }) { zman ->
                    val isPinned = zman.key in pinnedKeys
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (isPinned) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.surfaceContainer
                            )
                            .border(
                                1.dp,
                                if (isPinned) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                RoundedCornerShape(16.dp)
                            )
                            .clickable { onToggleZmanKey(zman.key) }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("pick_onscreen_zman_${zman.key}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (isPinned) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = if (isPinned) "Pinned" else "Not pinned",
                            tint = if (isPinned) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = zman.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = zman.hebrewTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = TimeFormatters.formatMillisTime(zman.timeMillis, use24Hour),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isPinned) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("done_onscreen_zmanim_button")
            ) {
                Text("Done")
            }
        }
    }
}
