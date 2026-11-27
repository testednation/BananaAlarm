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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Timer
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.R
import com.example.model.NaturalSound
import com.example.model.NightlightPreset
import com.example.util.TimeFormatters
import com.example.viewmodel.ShacharUiState
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun NightlightScreen(
    uiState: ShacharUiState,
    onExit: () -> Unit,
    onSelectPreset: (NightlightPreset) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onToggleBreathing: (Boolean) -> Unit,
    onSelectTimerMinutes: (Int) -> Unit,
    onToggleMiniClock: (Boolean) -> Unit,
    onSelectLullaby: (NaturalSound?) -> Unit
) {
    BackHandler(onBack = onExit)

    val context = LocalContext.current
    val view = LocalView.current
    val nightlight = uiState.nightlight

    // Keep screen awake, apply hardware screen brightness, and restore original brightness on exit
    DisposableEffect(Unit) {
        val activity = context as? Activity
        val window = activity?.window
        val originalBrightness = window?.attributes?.screenBrightness
            ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE

        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window?.attributes = window?.attributes?.apply {
                screenBrightness = originalBrightness
            }
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    LaunchedEffect(nightlight.brightness) {
        val activity = context as? Activity
        val window = activity?.window
        window?.attributes = window?.attributes?.apply {
            screenBrightness = nightlight.brightness.coerceIn(0.05f, 1.0f)
        }
    }

    var showControls by remember { mutableStateOf(true) }

    val pulseTransition = rememberInfiniteTransition(label = "nightlight_pulse")
    val pulseFactor by pulseTransition.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "nightlight_breath"
    )

    val effectiveIntensity = (nightlight.brightness.coerceIn(0.15f, 1f)) *
        (if (nightlight.breathingEnabled) pulseFactor else 1f)

    val baseLampColor = Color(nightlight.preset.colorHex)
    val coreGlowColor = Color(nightlight.preset.coreGlowHex)
    val darkRimColor = Color(
        red = baseLampColor.red * 0.28f,
        green = baseLampColor.green * 0.22f,
        blue = baseLampColor.blue * 0.18f,
        alpha = 1f
    )

    val (hm, _, amPm) = TimeFormatters.formatMillisClockParts(
        millis = uiState.nowMillis,
        use24Hour = uiState.settings.use24HourClock,
        includeSeconds = false
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .drawBehind {
                // Full-screen warm radiant screen lamp with smooth radial core
                drawRect(color = darkRimColor.copy(alpha = (0.35f + 0.65f * effectiveIntensity).coerceIn(0.2f, 1f)))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            coreGlowColor.copy(alpha = (0.30f + 0.70f * effectiveIntensity).coerceIn(0.2f, 1f)),
                            baseLampColor.copy(alpha = (0.25f + 0.72f * effectiveIntensity).coerceIn(0.15f, 0.98f)),
                            darkRimColor.copy(alpha = 0.65f)
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.42f),
                        radius = size.maxDimension * 0.78f
                    ),
                    radius = size.maxDimension * 0.78f,
                    center = Offset(size.width * 0.5f, size.height * 0.42f)
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { showControls = !showControls }
            .testTag("nightlight_screen_root")
    ) {
        // Subtle Top Status (Mini Clock + Sleep Timer Countdown + Exit)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (nightlight.showMiniClock) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.28f))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (amPm.isNotEmpty()) "$hm $amPm" else hm,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                    nightlight.remainingTimerSeconds?.let { rem ->
                        val mins = rem / 60
                        val secs = rem % 60
                        Text(
                            text = String.format(Locale.US, "· %d:%02d", mins, secs),
                            style = MaterialTheme.typography.labelMedium,
                            color = coreGlowColor
                        )
                    }
                    uiState.displayedZmanim.firstOrNull()?.let { firstEntry ->
                        val zTime = TimeFormatters.formatMillisTime(
                            firstEntry.item.timeMillis,
                            uiState.settings.use24HourClock
                        )
                        Text(
                            text = "· ${firstEntry.item.title.replace("Sof Zman ", "")} $zTime",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.size(1.dp))
            }

            IconButton(
                onClick = onExit,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = if (showControls) 0.40f else 0.20f))
                    .testTag("nightlight_exit_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(id = R.string.cd_nightlight_exit),
                    tint = Color.White.copy(alpha = 0.9f)
                )
            }
        }

        // Center subtle tap hint when controls are hidden
        if (!showControls) {
            Text(
                text = "Tap anywhere for nightlight controls",
                style = MaterialTheme.typography.labelSmall,
                color = Color.Black.copy(alpha = 0.35f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 26.dp)
            )
        }

        // Floating Bedside Nightlight Controls Dock
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(18.dp)
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xEB0E1422))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LightMode,
                            contentDescription = "Bedside Nightlight",
                            tint = baseLampColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Nightlight · ${nightlight.preset.title}",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFF6F2EA)
                            )
                            Text(
                                text = nightlight.preset.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFA8B5CC)
                            )
                        }
                    }
                    Text(
                        text = "${(nightlight.brightness * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = baseLampColor
                    )
                }

                // 5 Sleep-Safe Color Swatches
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    NightlightPreset.entries.forEach { preset ->
                        val selected = preset == nightlight.preset
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectPreset(preset) }
                                .padding(4.dp)
                                .testTag("nightlight_preset_${preset.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(preset.colorHex))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                        shape = CircleShape
                                    )
                            )
                            Text(
                                text = preset.title.substringBefore(" "),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) Color.White else Color(0xFFA8B5CC)
                            )
                        }
                    }
                }

                // Lamp Brightness Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BrightnessHigh,
                        contentDescription = "Lamp brightness",
                        tint = baseLampColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Slider(
                        value = nightlight.brightness,
                        onValueChange = onBrightnessChange,
                        valueRange = 0.08f..1.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = baseLampColor,
                            activeTrackColor = baseLampColor
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("nightlight_brightness_slider")
                    )
                }

                // Auto-Off Sleep Timer Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = "Sleep timer",
                        tint = Color(0xFFA8B5CC),
                        modifier = Modifier.size(16.dp)
                    )
                    listOf(0, 15, 30, 45, 60).forEach { mins ->
                        FilterChip(
                            selected = nightlight.timerMinutes == mins,
                            onClick = { onSelectTimerMinutes(mins) },
                            label = { Text(if (mins == 0) "Off" else "${mins}m") },
                            modifier = Modifier.testTag("nightlight_timer_$mins")
                        )
                    }
                }

                // Optional Soft Nature Lullaby Sound Bed
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = "Lullaby sound",
                        tint = Color(0xFFA8B5CC),
                        modifier = Modifier.size(16.dp)
                    )
                    val lullabyOptions = listOf(
                        null to "Silent",
                        NaturalSound.GENTLE_RAIN to "Rain",
                        NaturalSound.OCEAN_SURF to "Surf",
                        NaturalSound.ALPINE_WIND to "Wind"
                    )
                    lullabyOptions.forEach { (sound, label) ->
                        FilterChip(
                            selected = nightlight.ambientLullabySound == sound,
                            onClick = { onSelectLullaby(sound) },
                            label = { Text(label) }
                        )
                    }
                }

                // Breathing Glow & Mini Clock Toggles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Breathing Glow", style = MaterialTheme.typography.bodySmall, color = Color(0xFFDCE3F0))
                        Switch(
                            checked = nightlight.breathingEnabled,
                            onCheckedChange = onToggleBreathing
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Clock", style = MaterialTheme.typography.bodySmall, color = Color(0xFFDCE3F0))
                        Switch(
                            checked = nightlight.showMiniClock,
                            onCheckedChange = onToggleMiniClock
                        )
                    }
                }
            }
        }
    }
}
