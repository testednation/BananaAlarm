package com.example

import android.view.WindowManager
import com.example.domain.BatterySaverPolicy
import com.example.domain.BatterySaverTier
import com.example.util.BatteryStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatterySaverPolicyTest {

    @Test
    fun pluggedIn_keepsNormalBrightnessAndStandardRefreshIntervals() {
        val state = BatterySaverPolicy.evaluate(
            batterySaverEnabled = true,
            batteryStatus = BatteryStatus(isPluggedIn = true, batteryPercent = 90),
            userAmbientDimLevel = 0.20f,
            userAmbientShowSeconds = true,
            isAmbientModeActive = true
        )

        assertFalse(state.isActive)
        assertEquals(BatterySaverTier.INACTIVE, state.tier)
        assertEquals(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE, state.windowScreenBrightness, 0.001f)
        assertEquals(BatterySaverPolicy.WEATHER_INTERVAL_PLUGGED_MS, state.weatherRefreshIntervalMillis)
        assertEquals(BatterySaverPolicy.ZMANIM_INTERVAL_PLUGGED_MS, state.zmanimRefreshIntervalMillis)
        assertTrue(state.effectiveShowSeconds)
        assertFalse(state.suppressAmbientAnimations)
    }

    @Test
    fun unplugged_lowersBrightnessAndReducesApiRefreshFrequency() {
        val state = BatterySaverPolicy.evaluate(
            batterySaverEnabled = true,
            batteryStatus = BatteryStatus(isPluggedIn = false, batteryPercent = 72),
            userAmbientDimLevel = 0.20f,
            userAmbientShowSeconds = true,
            isAmbientModeActive = true
        )

        assertTrue(state.isActive)
        assertEquals(BatterySaverTier.UNPLUGGED_SAVER, state.tier)
        assertTrue("Hardware brightness should be lowered <= 6%", state.windowScreenBrightness in 0.015f..0.06f)
        assertTrue("Dimming floor should be deepened", state.effectiveAmbientDimLevel >= 0.50f)
        assertEquals(BatterySaverPolicy.WEATHER_INTERVAL_UNPLUGGED_MS, state.weatherRefreshIntervalMillis)
        assertEquals(BatterySaverPolicy.ZMANIM_INTERVAL_UNPLUGGED_MS, state.zmanimRefreshIntervalMillis)
        assertFalse("Seconds should pause when unplugged in ambient mode", state.effectiveShowSeconds)
        assertTrue("Animations should pause when unplugged", state.suppressAmbientAnimations)
        assertTrue("Clock ticks should slow down in ambient mode", state.clockTickIntervalMillis >= 10_000L)
    }

    @Test
    fun lowBatteryUnplugged_activatesDeepUltraLowPowerTier() {
        val normalUnplugged = BatterySaverPolicy.evaluate(
            batterySaverEnabled = true,
            batteryStatus = BatteryStatus(isPluggedIn = false, batteryPercent = 65),
            userAmbientDimLevel = 0.20f,
            userAmbientShowSeconds = false,
            isAmbientModeActive = true
        )
        val lowBattery = BatterySaverPolicy.evaluate(
            batterySaverEnabled = true,
            batteryStatus = BatteryStatus(isPluggedIn = false, batteryPercent = 18),
            userAmbientDimLevel = 0.20f,
            userAmbientShowSeconds = false,
            isAmbientModeActive = true
        )

        assertEquals(BatterySaverTier.DEEP_LOW_BATTERY, lowBattery.tier)
        assertTrue(lowBattery.windowScreenBrightness < normalUnplugged.windowScreenBrightness)
        assertTrue(lowBattery.weatherRefreshIntervalMillis > normalUnplugged.weatherRefreshIntervalMillis)
        assertTrue(lowBattery.zmanimRefreshIntervalMillis > normalUnplugged.zmanimRefreshIntervalMillis)
    }

    @Test
    fun disabledByUser_doesNotActivateEvenWhenUnplugged() {
        val state = BatterySaverPolicy.evaluate(
            batterySaverEnabled = false,
            batteryStatus = BatteryStatus(isPluggedIn = false, batteryPercent = 40),
            userAmbientDimLevel = 0.20f,
            userAmbientShowSeconds = true,
            isAmbientModeActive = true
        )

        assertFalse(state.isActive)
        assertEquals(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE, state.windowScreenBrightness, 0.001f)
        assertEquals(BatterySaverPolicy.WEATHER_INTERVAL_PLUGGED_MS, state.weatherRefreshIntervalMillis)
    }
}
