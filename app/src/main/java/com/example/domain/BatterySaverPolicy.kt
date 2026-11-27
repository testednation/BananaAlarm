package com.example.domain

import android.view.WindowManager
import com.example.util.BatteryStatus

enum class BatterySaverTier(val label: String) {
    INACTIVE("Full Power"),
    UNPLUGGED_SAVER("Night Battery Saver"),
    DEEP_LOW_BATTERY("Ultra-Low Power")
}

data class BatterySaverState(
    val isEnabledByUser: Boolean = true,
    val isActive: Boolean = false,
    val tier: BatterySaverTier = BatterySaverTier.INACTIVE,
    val isPluggedIn: Boolean = true,
    val batteryPercent: Int = 100,
    val isSimulatedUnplugged: Boolean = false,
    /** Hardware screen brightness for WindowManager.LayoutParams (0.01f..1f, or -1f for system default). */
    val windowScreenBrightness: Float = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE,
    /** Effective UI dim level (0f = brightest, 0.75f = dimmest). */
    val effectiveAmbientDimLevel: Float = 0.20f,
    /** Forces pure black OLED background & stops breathing aura glow when unplugged. */
    val suppressAmbientAnimations: Boolean = false,
    /** Suppresses per-second ticking when unplugged to keep CPU/display asleep. */
    val effectiveShowSeconds: Boolean = false,
    /** Clock tick cadence in milliseconds. */
    val clockTickIntervalMillis: Long = 1_000L,
    /** Weather API background refresh cadence in milliseconds. */
    val weatherRefreshIntervalMillis: Long = BatterySaverPolicy.WEATHER_INTERVAL_PLUGGED_MS,
    /** MyZmanim API background refresh cadence in milliseconds. */
    val zmanimRefreshIntervalMillis: Long = BatterySaverPolicy.ZMANIM_INTERVAL_PLUGGED_MS,
    val weatherIntervalLabel: String = "15m",
    val zmanimIntervalLabel: String = "3h",
    val brightnessBadgeLabel: String = "System",
    val summaryText: String = "Plugged in · Full ambient brightness · 15m weather sync"
)

/**
 * Computes overnight battery-saving adaptations for the bedside Ambient Display and API refresh loops.
 * When the device is unplugged (and Battery Saver is enabled), it:
 * 1. Lowers hardware window brightness (6% standard, 2% below 25% battery) & deepens OLED dimming
 * 2. Lengthens Weather API refresh intervals (15m -> 60m -> 120m) and Zmanim sync (3h -> 12h -> 24h)
 * 3. Pauses ambient glow animations and reduces clock wakeup ticks in Ambient Display mode
 */
object BatterySaverPolicy {

    const val WEATHER_INTERVAL_PLUGGED_MS = 15L * 60_000L       // 15 minutes
    const val WEATHER_INTERVAL_UNPLUGGED_MS = 60L * 60_000L     // 60 minutes (4x reduction)
    const val WEATHER_INTERVAL_DEEP_SAVER_MS = 120L * 60_000L   // 120 minutes (8x reduction)

    const val ZMANIM_INTERVAL_PLUGGED_MS = 3L * 60L * 60_000L   // 3 hours
    const val ZMANIM_INTERVAL_UNPLUGGED_MS = 12L * 60L * 60_000L // 12 hours
    const val ZMANIM_INTERVAL_DEEP_SAVER_MS = 24L * 60L * 60_000L // 24 hours

    const val BRIGHTNESS_UNPLUGGED = 0.06f      // 6% hardware backlight
    const val BRIGHTNESS_DEEP_SAVER = 0.02f     // 2% hardware backlight (<=25% battery)

    const val LOW_BATTERY_THRESHOLD_PERCENT = 25

    fun evaluate(
        batterySaverEnabled: Boolean,
        batteryStatus: BatteryStatus,
        userAmbientDimLevel: Float,
        userAmbientShowSeconds: Boolean,
        isAmbientModeActive: Boolean,
        isSimulatedUnplugged: Boolean = false
    ): BatterySaverState {
        val effectivePluggedIn = if (isSimulatedUnplugged) false else batteryStatus.isPluggedIn
        val shouldActivate = batterySaverEnabled && !effectivePluggedIn

        if (!shouldActivate) {
            val statusLead = if (effectivePluggedIn) "Charging" else "Battery Saver Off"
            return BatterySaverState(
                isEnabledByUser = batterySaverEnabled,
                isActive = false,
                tier = BatterySaverTier.INACTIVE,
                isPluggedIn = effectivePluggedIn,
                batteryPercent = batteryStatus.batteryPercent,
                isSimulatedUnplugged = isSimulatedUnplugged,
                windowScreenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE,
                effectiveAmbientDimLevel = userAmbientDimLevel.coerceIn(0f, 0.75f),
                suppressAmbientAnimations = false,
                effectiveShowSeconds = userAmbientShowSeconds,
                clockTickIntervalMillis = 1_000L,
                weatherRefreshIntervalMillis = WEATHER_INTERVAL_PLUGGED_MS,
                zmanimRefreshIntervalMillis = ZMANIM_INTERVAL_PLUGGED_MS,
                weatherIntervalLabel = "15m",
                zmanimIntervalLabel = "3h",
                brightnessBadgeLabel = "Normal",
                summaryText = "$statusLead · Normal brightness · 15m weather sync"
            )
        }

        val isDeepSaver = batteryStatus.batteryPercent <= LOW_BATTERY_THRESHOLD_PERCENT ||
            batteryStatus.isSystemPowerSave
        val tier = if (isDeepSaver) BatterySaverTier.DEEP_LOW_BATTERY else BatterySaverTier.UNPLUGGED_SAVER

        val baseBrightness = if (isDeepSaver) BRIGHTNESS_DEEP_SAVER else BRIGHTNESS_UNPLUGGED
        // Allow user dimmer slider to nudge slightly lower within the ultra-low power cap
        val dimAdjustment = (1f - userAmbientDimLevel.coerceIn(0f, 0.75f) * 0.4f)
        val screenBrightness = (baseBrightness * dimAdjustment).coerceIn(0.015f, baseBrightness)

        val minDimFloor = if (isDeepSaver) 0.65f else 0.50f
        val effectiveDim = maxOf(userAmbientDimLevel, minDimFloor).coerceIn(0f, 0.75f)

        val weatherInterval = if (isDeepSaver) WEATHER_INTERVAL_DEEP_SAVER_MS else WEATHER_INTERVAL_UNPLUGGED_MS
        val zmanimInterval = if (isDeepSaver) ZMANIM_INTERVAL_DEEP_SAVER_MS else ZMANIM_INTERVAL_UNPLUGGED_MS
        val weatherLabel = if (isDeepSaver) "2h" else "60m"
        val zmanimLabel = if (isDeepSaver) "24h" else "12h"
        val brightnessPct = (screenBrightness * 100f).toInt().coerceAtLeast(1)

        // In Ambient Mode while unplugged, suppress per-second ticking to reduce CPU wakeups 10x
        val clockTick = if (isAmbientModeActive) 10_000L else 1_000L

        return BatterySaverState(
            isEnabledByUser = true,
            isActive = true,
            tier = tier,
            isPluggedIn = false,
            batteryPercent = batteryStatus.batteryPercent,
            isSimulatedUnplugged = isSimulatedUnplugged,
            windowScreenBrightness = screenBrightness,
            effectiveAmbientDimLevel = effectiveDim,
            suppressAmbientAnimations = true,
            effectiveShowSeconds = false,
            clockTickIntervalMillis = clockTick,
            weatherRefreshIntervalMillis = weatherInterval,
            zmanimRefreshIntervalMillis = zmanimInterval,
            weatherIntervalLabel = weatherLabel,
            zmanimIntervalLabel = zmanimLabel,
            brightnessBadgeLabel = "${brightnessPct}%",
            summaryText = "Unplugged (${batteryStatus.batteryPercent}%) · ${brightnessPct}% brightness · ${weatherLabel} weather / ${zmanimLabel} zmanim sync"
        )
    }
}
