package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.AlarmAdd
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ZmanItem
import com.example.model.ZmanimProvider
import com.example.model.ZmanimSourceType
import com.example.ui.components.SolarArcCanvas
import com.example.util.TimeFormatters
import com.example.viewmodel.ShacharUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZmanimScreen(
    uiState: ShacharUiState,
    onOpenLocationPicker: () -> Unit,
    onOpenZmanDisplayPicker: () -> Unit,
    onSelectProvider: (ZmanimProvider) -> Unit,
    onDownloadOfflinePack: (ZmanimProvider, Int) -> Unit,
    onClearOfflinePack: (ZmanimProvider) -> Unit,
    onSaveProxyUrl: (String) -> Unit,
    onSyncMyZmanim: () -> Unit,
    onImportMyZmanimPostal: (String) -> Unit,
    onTogglePinZman: (String) -> Unit,
    onShiftDay: (Int) -> Unit,
    onResetToday: () -> Unit,
    onSetAlarmForZman: (ZmanItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val daily = uiState.dailyZmanim
    val nextZman = if (uiState.zmanimDayOffset == 0) daily.nextZman(uiState.nowMillis) else null
    val selectedProvider = uiState.settings.zmanimProvider
    var downloadDays by remember { mutableIntStateOf(30) }
    var postalInput by remember(uiState.myZmanimPostalQuery) { mutableStateOf(uiState.myZmanimPostalQuery) }
    var proxyUrlInput by remember(uiState.settings.myZmanimProxyUrl) { mutableStateOf(uiState.settings.myZmanimProxyUrl) }
    var showProxyEditor by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header: Location Chip + Day Switcher
            item(key = "zmanim_header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Daily Zmanim",
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Solar Observatory · Halachic Times",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(50)
                                )
                                .clickable(onClick = onOpenLocationPicker)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("zmanim_location_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = "Change Zmanim city",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = daily.location.name.substringBefore(","),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }
                    }

                    // Date Selector Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onShiftDay(-1) },
                            modifier = Modifier.testTag("zmanim_prev_day")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Previous day"
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onResetToday)
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = when (uiState.zmanimDayOffset) {
                                    0 -> "Today"
                                    1 -> "Tomorrow"
                                    -1 -> "Yesterday"
                                    else -> TimeFormatters.formatDateHeader(daily.dateMillis)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = TimeFormatters.formatFullDate(daily.dateMillis),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = { onShiftDay(1) },
                            modifier = Modifier.testTag("zmanim_next_day")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Next day"
                            )
                        }
                    }
                }
            }

            // Multi-Provider Zmanim Source & Offline Pack Downloader (Hebcal, Chabad.org, MyZmanim)
            item(key = "zmanim_offline_source_card") {
                val isOfflineSaved = daily.sourceType == ZmanimSourceType.OFFLINE_DOWNLOAD
                val isLiveConnected = daily.sourceType == ZmanimSourceType.MYZMANIM_LIVE ||
                    daily.sourceType == ZmanimSourceType.HEBCAL_LIVE ||
                    daily.sourceType == ZmanimSourceType.CHABAD_BAAL_HATANYA

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .border(
                            1.dp,
                            if (isOfflineSaved || isLiveConnected) MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            RoundedCornerShape(22.dp)
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = when {
                                    isOfflineSaved -> Icons.Rounded.DownloadDone
                                    isLiveConnected -> Icons.Rounded.CloudDone
                                    else -> Icons.Rounded.Shield
                                },
                                contentDescription = "Zmanim source status",
                                tint = if (isOfflineSaved || isLiveConnected) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "${selectedProvider.label} · Zmanim Source",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = daily.sourceStatusMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(
                            onClick = onSyncMyZmanim,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .testTag("sync_myzmanim_button")
                        ) {
                            if (uiState.isZmanimSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = "Refresh Zmanim",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Provider Switcher: Hebcal | Chabad.org | MyZmanim
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ZmanimProvider.entries.forEachIndexed { index, provider ->
                            SegmentedButton(
                                selected = selectedProvider == provider,
                                onClick = { onSelectProvider(provider) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = ZmanimProvider.entries.size
                                ),
                                modifier = Modifier.testTag("zmanim_provider_${provider.id}")
                            ) {
                                Text(
                                    text = provider.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (!daily.hebrewDate.isNullOrBlank() || !daily.parsha.isNullOrBlank()) {
                        Text(
                            text = listOfNotNull(daily.hebrewDate, daily.parsha).joinToString(" · "),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    // Offline Pack Downloader Controls (7d, 30d, 90d)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Download Offline Times",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = selectedProvider.description,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(7, 30, 90).forEach { days ->
                                FilterChip(
                                    selected = downloadDays == days,
                                    onClick = { downloadDays = days },
                                    label = { Text("$days days") },
                                    modifier = Modifier.testTag("offline_days_$days")
                                )
                            }
                        }

                        if (uiState.isDownloadingOfflinePack) {
                            val prog = uiState.offlineDownloadProgress
                            val fraction = if (prog != null && prog.second > 0) {
                                (prog.first.toFloat() / prog.second.toFloat()).coerceIn(0f, 1f)
                            } else 0f
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                                Text(
                                    text = "Saving ${selectedProvider.label} offline (${prog?.first ?: 0}/${prog?.second ?: downloadDays} days)...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else {
                            Button(
                                onClick = { onDownloadOfflinePack(selectedProvider, downloadDays) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("download_offline_zmanim_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDownload,
                                    contentDescription = "Download offline Zmanim",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Save $downloadDays Days Offline (${selectedProvider.label})")
                            }
                        }

                        // Saved Offline Packs Badges
                        if (uiState.offlineZmanimPacks.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                uiState.offlineZmanimPacks.forEach { pack ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainer)
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DownloadDone,
                                                contentDescription = "Offline pack saved",
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = "${pack.provider.label}: ${pack.cachedDaysCount} days offline",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = { onClearOfflinePack(pack.provider) },
                                            modifier = Modifier
                                                .size(32.dp)
                                                .testTag("clear_offline_${pack.provider.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Clear offline ${pack.provider.label} pack",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (selectedProvider == ZmanimProvider.MYZMANIM) {
                            OutlinedButton(
                                onClick = { showProxyEditor = !showProxyEditor },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("toggle_proxy_url_editor")
                            ) {
                                Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(if (showProxyEditor) "Hide Proxy" else "Proxy URL")
                            }
                        }

                        OutlinedButton(
                            onClick = onOpenZmanDisplayPicker,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("open_onscreen_zmanim_picker")
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("On-Screen (${uiState.settings.pinnedZmanKeys.size})")
                        }
                    }

                    if (selectedProvider == ZmanimProvider.MYZMANIM && showProxyEditor) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = proxyUrlInput,
                                onValueChange = { proxyUrlInput = it },
                                placeholder = { Text("https://your-proxy.example.com") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("myzmanim_proxy_url_input")
                            )
                            Button(
                                onClick = {
                                    onSaveProxyUrl(proxyUrlInput)
                                    showProxyEditor = false
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("save_proxy_url_button")
                            ) {
                                Text("Save")
                            }
                        }
                        Text(
                            text = "No API keys are stored in this app. Your HTTPS proxy keeps MyZmanim credentials safely on the server.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (selectedProvider == ZmanimProvider.MYZMANIM) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = postalInput,
                                onValueChange = { postalInput = it },
                                placeholder = { Text("ZIP / Postal code via MyZmanim") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("myzmanim_postal_input")
                            )
                            Button(
                                onClick = { onImportMyZmanimPostal(postalInput) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("myzmanim_postal_import_button")
                            ) {
                                Text("Import")
                            }
                        }
                    }
                }
            }

            // Solar Arc + Next Zman Spotlight Card
            item(key = "solar_arc_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                    MaterialTheme.colorScheme.surfaceContainer
                                )
                            )
                        )
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                            RoundedCornerShape(26.dp)
                        )
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WbTwilight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (nextZman != null) "NEXT UPCOMING ZMAN" else "SOLAR DAY OVERVIEW",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            if (nextZman != null) {
                                Text(
                                    text = nextZman.title,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${nextZman.hebrewTitle} · in ${TimeFormatters.formatCountdown(nextZman.timeMillis, uiState.nowMillis)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            } else {
                                Text(
                                    text = "Sha'ah Zmanit · ${daily.shaahZmanitMinutes} min",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        if (nextZman != null) {
                            Text(
                                text = TimeFormatters.formatMillisTime(
                                    nextZman.timeMillis,
                                    uiState.settings.use24HourClock
                                ),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    SolarArcCanvas(
                        dailyZmanim = daily,
                        nowMillis = if (uiState.zmanimDayOffset == 0) uiState.nowMillis else daily.solarNoonMillis,
                        use24Hour = uiState.settings.use24HourClock
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val dayHours = daily.daylightLengthMinutes / 60
                        val dayMins = daily.daylightLengthMinutes % 60
                        Text(
                            text = "Daylight: ${dayHours}h ${dayMins}m",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Sha'ah Zmanit (GRA): ${daily.shaahZmanitMinutes} min",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Full Halachic Zmanim List with One-Tap Pin-to-Screen & 10s Alarm Buttons
            items(daily.items, key = { it.key }) { item ->
                val isNext = nextZman?.key == item.key
                val isPinned = item.key in uiState.settings.pinnedZmanKeys
                val isPast = uiState.zmanimDayOffset == 0 && item.timeMillis < uiState.nowMillis

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (isNext) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.surfaceContainer
                        )
                        .border(
                            width = if (isNext || isPinned) 1.5.dp else 1.dp,
                            color = when {
                                isNext -> MaterialTheme.colorScheme.primary
                                isPinned -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            },
                            shape = RoundedCornerShape(20.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                        .alpha(if (isPast) 0.58f else 1f)
                        .testTag("zman_row_${item.key}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isNext) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${item.hebrewTitle} · ${item.subtitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = TimeFormatters.formatMillisTime(
                            item.timeMillis,
                            uiState.settings.use24HourClock
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isNext) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface
                    )

                    IconButton(
                        onClick = { onTogglePinZman(item.key) },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                if (isPinned) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                            .testTag("pin_zman_${item.key}")
                    ) {
                        Icon(
                            imageVector = if (isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (isPinned) "Unpin ${item.title} from screen" else "Show ${item.title} on screen",
                            tint = if (isPinned) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    IconButton(
                        onClick = { onSetAlarmForZman(item) },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .testTag("set_zman_alarm_${item.key}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AlarmAdd,
                            contentDescription = "Set 10-second alarm for ${item.title}",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
