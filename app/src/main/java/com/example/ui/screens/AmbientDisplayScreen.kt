package com.example.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.R
import com.example.model.AmbientThemeStyle
import com.example.ui.components.weatherIcon
import com.example.ui.theme.AmbientAmberDim
import com.example.ui.theme.AmbientAmberText
import com.example.ui.theme.AmbientOledPure
import com.example.ui.theme.CormorantDisplayFamily
import com.example.ui.theme.DawnGold
import com.example.ui.theme.NatureTeal
import com.example.ui.theme.TwilightAbyss
import com.example.util.TimeFormatters
import com.example.viewmodel.ShacharUiState
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun AmbientDisplayScreen(
    uiState: ShacharUiState,
    onExit: () -> Unit,
    onOpenNightlight: () -> Unit,
    onOpenZmanDisplayPicker: () -> Unit,
    onSelectStyle: (AmbientThemeStyle) -> Unit,
    onDimChange: (Float) -> Unit,
    onToggleSeconds: (Boolean) -> Unit,
    onToggleDrift: (Boolean) -> Unit,
    onToggleBatterySaver: (Boolean) -> Unit,
    onTestGentleWakeup: () -> Unit
) {
    BackHandler(onBack = onExit)

    val context = LocalContext.current
    val view = LocalView.current
    val batterySaver = uiState.batterySaver

    // Keep screen awake & enter clean immersive bedside mode while active
    DisposableEffect(Unit) {
        val activity = context as? Activity
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                win.attributes = lp
            }
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Dynamically lower hardware window brightness when Battery Saver activates (unplugged)
    DisposableEffect(batterySaver.windowScreenBrightness) {
        val window = (context as? Activity)?.window
        window?.let { win ->
            val lp = win.attributes
            lp.screenBrightness = batterySaver.windowScreenBrightness
            win.attributes = lp
        }
        onDispose { }
    }

    var showControls by remember { mutableStateOf(false) }

    val style = uiState.settings.ambientThemeStyle
    val dimAlpha = (1f - batterySaver.effectiveAmbientDimLevel).coerceIn(0.20f, 1f)

    // Subtle breathing aura animation (paused automatically in Battery Saver to save GPU/OLED power)
    val breathe = if (batterySaver.suppressAmbientAnimations) {
        0f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "ambient_breathe")
        val animated by infiniteTransition.animateFloat(
            initialValue = 0.72f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5200),
                repeatMode = RepeatMode.Reverse
            ),
            label = "breathe_alpha"
        )
        animated
    }

    // Gentle minute-based OLED pixel drift (prevents burn-in on nightstand OLED displays)
    val minuteBucket = (uiState.nowMillis / 60_000L).toInt()
    val driftX = if (uiState.settings.oledDriftEnabled) (sin(minuteBucket * 0.7) * 14.0).roundToInt() else 0
    val driftY = if (uiState.settings.oledDriftEnabled) (cos(minuteBucket * 0.5) * 16.0).roundToInt() else 0

    // Force pure black OLED pixels when Battery Saver is active to minimize screen power draw
    val bgColor = if (batterySaver.suppressAmbientAnimations) {
        AmbientOledPure
    } else {
        when (style) {
            AmbientThemeStyle.OLED_NOIR -> AmbientOledPure
            AmbientThemeStyle.CELESTIAL_TWILIGHT -> TwilightAbyss
            AmbientThemeStyle.WARM_AMBER -> Color(0xFF0A0603)
        }
    }
    val primaryText = when (style) {
        AmbientThemeStyle.OLED_NOIR -> Color(0xFFEBE6DC)
        AmbientThemeStyle.CELESTIAL_TWILIGHT -> Color(0xFFF6F1E7)
        AmbientThemeStyle.WARM_AMBER -> AmbientAmberText
    }
    val accentColor = when (style) {
        AmbientThemeStyle.OLED_NOIR -> DawnGold.copy(alpha = 0.85f)
        AmbientThemeStyle.CELESTIAL_TWILIGHT -> DawnGold
        AmbientThemeStyle.WARM_AMBER -> AmbientAmberText
    }
    val secondaryText = when (style) {
        AmbientThemeStyle.OLED_NOIR -> Color(0xFF8C97AB)
        AmbientThemeStyle.CELESTIAL_TWILIGHT -> NatureTeal
        AmbientThemeStyle.WARM_AMBER -> AmbientAmberDim
    }

    val (hm, secPart, amPm) = TimeFormatters.formatMillisClockParts(
        millis = uiState.nowMillis,
        use24Hour = uiState.settings.use24HourClock,
        includeSeconds = batterySaver.effectiveShowSeconds
    )
    val nextAlarm = uiState.nextEnabledAlarm
    val weather = uiState.weather

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .drawBehind {
                if (!batterySaver.suppressAmbientAnimations && style != AmbientThemeStyle.OLED_NOIR) {
                    val glowColor = if (style == AmbientThemeStyle.WARM_AMBER) {
                        AmbientAmberText.copy(alpha = 0.12f * breathe * dimAlpha)
                    } else {
                        DawnGold.copy(alpha = 0.14f * breathe * dimAlpha)
                    }
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowColor, Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.42f),
                            radius = size.minDimension * 0.72f
                        ),
                        radius = size.minDimension * 0.72f,
                        center = Offset(size.width * 0.5f, size.height * 0.42f)
                    )
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { showControls = !showControls }
            .testTag("ambient_display_root")
    ) {
        // Core Bedside Clock & Atmospheric Data (with OLED drift & dimmer)
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 560.dp)
                .padding(horizontal = 28.dp)
                .offset { IntOffset(driftX, driftY) }
                .alpha(dimAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Date & City
            Text(
                text = "${TimeFormatters.formatDateHeader(uiState.nowMillis)} · ${uiState.settings.location.name.substringBefore(",")}",
                style = MaterialTheme.typography.labelLarge,
                color = secondaryText
            )

            // Monumental Nightstand Clock
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = hm,
                    fontFamily = CormorantDisplayFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 86.sp,
                    lineHeight = 88.sp,
                    letterSpacing = (-2).sp,
                    color = primaryText
                )
                if (secPart.isNotEmpty()) {
                    Text(
                        text = secPart,
                        style = MaterialTheme.typography.headlineMedium,
                        color = accentColor.copy(alpha = 0.8f),
                        modifier = Modifier.padding(bottom = 14.dp, start = 2.dp)
                    )
                }
                if (amPm.isNotEmpty()) {
                    Text(
                        text = amPm,
                        style = MaterialTheme.typography.titleMedium,
                        color = accentColor,
                        modifier = Modifier.padding(bottom = 16.dp, start = 8.dp)
                    )
                }
            }

            // Live Weather + Smart Snooze + Weather Volume Strip
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.05f))
                    .border(1.dp, accentColor.copy(alpha = 0.22f), RoundedCornerShape(50))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (weather != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = weatherIcon(weather.category, weather.isDay),
                            contentDescription = weather.category.label,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "${TimeFormatters.formatTemp(weather.temperatureC, uiState.settings.useCelsius)} ${weather.category.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = primaryText
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Snooze,
                        contentDescription = null,
                        tint = secondaryText,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "${uiState.smartSnooze.minutes}m",
                        style = MaterialTheme.typography.labelMedium,
                        color = secondaryText
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = secondaryText,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "${uiState.volumeProfile.peakPercent}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = secondaryText
                    )
                }
            }

            // Next Alarm Pill
            if (nextAlarm != null) {
                val (alarm, triggerMillis) = nextAlarm
                val (aTime, aAmPm) = TimeFormatters.formatClockTime(
                    alarm.hour,
                    alarm.minute,
                    uiState.settings.use24HourClock
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = "Next alarm",
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "$aTime $aAmPm · ${alarm.durationSeconds}s ${alarm.naturalSound.title}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = primaryText.copy(alpha = 0.88f)
                    )
                }
                Text(
                    text = "Rings in ${TimeFormatters.formatCountdown(triggerMillis, uiState.nowMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryText
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Customizable On-Screen Zmanim (e.g., Shema GRA/MGA, Netz, Shkiah, or Auto Next)
            val displayedZmanim = uiState.displayedZmanim
            if (displayedZmanim.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(1.dp, accentColor.copy(alpha = 0.16f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    displayedZmanim.take(4).forEach { entry ->
                        val z = entry.item
                        val formatted = TimeFormatters.formatMillisTime(
                            z.timeMillis,
                            uiState.settings.use24HourClock
                        )
                        val countdown = if (z.timeMillis > uiState.nowMillis) {
                            " · in ${TimeFormatters.formatCountdown(z.timeMillis, uiState.nowMillis)}"
                        } else {
                            ""
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WbTwilight,
                                    contentDescription = z.title,
                                    tint = if (entry.isAutoNext) accentColor else secondaryText,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (entry.isAutoNext) "Next: ${z.title}" else z.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (entry.isAutoNext) accentColor else primaryText
                                )
                            }
                            Text(
                                text = "$formatted$countdown",
                                style = MaterialTheme.typography.labelMedium,
                                color = primaryText.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            if (!showControls) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Tap screen for bedside controls",
                    style = MaterialTheme.typography.labelSmall,
                    color = primaryText.copy(alpha = 0.35f)
                )
            }
        }

        // Top-Left Bedside Battery Saver / Charging Status Pill
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(16.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    if (batterySaver.isActive) NatureTeal.copy(alpha = if (showControls) 0.22f else 0.10f)
                    else Color.White.copy(alpha = if (showControls) 0.12f else 0.04f)
                )
                .border(
                    1.dp,
                    if (batterySaver.isActive) NatureTeal.copy(alpha = if (showControls) 0.5f else 0.25f)
                    else Color.White.copy(alpha = 0.08f),
                    RoundedCornerShape(50)
                )
                .padding(horizontal = 12.dp, vertical = 7.dp)
                .testTag("ambient_battery_saver_badge"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (batterySaver.isActive) Icons.Rounded.BatterySaver
                else Icons.Rounded.BatteryChargingFull,
                contentDescription = if (batterySaver.isActive) "Night Battery Saver active" else "Device charging",
                tint = if (batterySaver.isActive) NatureTeal else primaryText.copy(alpha = 0.65f),
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = if (batterySaver.isActive) {
                    "Saver ${batterySaver.batteryPercent}% · ${batterySaver.brightnessBadgeLabel} · ${batterySaver.weatherIntervalLabel}"
                } else {
                    "${if (batterySaver.isPluggedIn) "Plugged" else "Normal"} ${batterySaver.batteryPercent}% · ${batterySaver.weatherIntervalLabel}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (batterySaver.isActive) NatureTeal.copy(alpha = if (showControls) 1f else 0.78f)
                else primaryText.copy(alpha = if (showControls) 0.85f else 0.48f)
            )
        }

        // Top Exit Button (always reachable when controls shown, or faint corner icon)
        IconButton(
            onClick = onExit,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(16.dp)
                .size(48.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = if (showControls) 0.14f else 0.05f))
                .testTag("ambient_exit_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(id = R.string.cd_ambient_exit),
                tint = primaryText.copy(alpha = if (showControls) 0.9f else 0.45f)
            )
        }

        // Floating Bedside Control Dock (revealed on tap)
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color(0xEB131C2E))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(26.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ambient Nightstand",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFF5F0E6)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.12f))
                                .clickable(onClick = onOpenZmanDisplayPicker)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("ambient_pick_zmanim_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Customize on-screen times",
                                tint = NatureTeal,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Times",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFF5F0E6)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.12f))
                                .clickable(onClick = onOpenNightlight)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("ambient_open_nightlight_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LightMode,
                                contentDescription = "Open Nightlight",
                                tint = DawnGold,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Lamp",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFF5F0E6)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(DawnGold.copy(alpha = 0.18f))
                                .clickable(onClick = onTestGentleWakeup)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("ambient_test_alarm_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Test gentle wakeup",
                                tint = DawnGold,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "${uiState.settings.defaultDurationSeconds}s",
                                style = MaterialTheme.typography.labelMedium,
                                color = DawnGold
                            )
                        }
                    }
                }

                // Style chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AmbientThemeStyle.entries.forEach { option ->
                        FilterChip(
                            selected = style == option,
                            onClick = { onSelectStyle(option) },
                            label = { Text(option.title) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ambient_style_${option.name.lowercase()}")
                        )
                    }
                }

                // Dimmer slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Brightness4,
                        contentDescription = "Nightstand dimmer",
                        tint = DawnGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Slider(
                        value = uiState.settings.ambientDimLevel,
                        onValueChange = onDimChange,
                        valueRange = 0f..0.72f,
                        colors = SliderDefaults.colors(thumbColor = DawnGold, activeTrackColor = DawnGold),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${((1f - uiState.settings.ambientDimLevel) * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFA8B5CC)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (batterySaver.isActive) "Seconds (Paused)" else "Seconds",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFDCE3F0)
                        )
                        Switch(
                            checked = batterySaver.effectiveShowSeconds,
                            onCheckedChange = onToggleSeconds,
                            enabled = !batterySaver.isActive
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("OLED Drift", style = MaterialTheme.typography.bodySmall, color = Color(0xFFDCE3F0))
                        Switch(
                            checked = uiState.settings.oledDriftEnabled,
                            onCheckedChange = onToggleDrift
                        )
                    }
                }

                // Night Battery Saver toggle & live policy summary
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (batterySaver.isActive) NatureTeal.copy(alpha = 0.14f)
                            else Color.White.copy(alpha = 0.06f)
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BatterySaver,
                            contentDescription = "Night Battery Saver",
                            tint = if (batterySaver.isActive) NatureTeal else DawnGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Auto Battery Saver (Unplugged)",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFF5F0E6)
                            )
                            Text(
                                text = batterySaver.summaryText,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFA8B5CC)
                            )
                        }
                    }
                    Switch(
                        checked = uiState.settings.ambientBatterySaverEnabled,
                        onCheckedChange = onToggleBatterySaver,
                        modifier = Modifier.testTag("ambient_battery_saver_switch")
                    )
                }
            }
        }
    }
}
