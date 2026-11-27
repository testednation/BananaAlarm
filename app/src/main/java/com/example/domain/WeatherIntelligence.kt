package com.example.domain

import com.example.model.SmartSnoozeMode
import com.example.model.SmartSnoozeRecommendation
import com.example.model.WeatherConditionCategory
import com.example.model.WeatherSnapshot
import com.example.model.WeatherVolumeProfile
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt

/**
 * Weather intelligence engine that powers:
 * 1. Smart Snooze durations tailored to live weather conditions (Cozy vs Commute Safe mode)
 * 2. Weather-Responsive Volume Adjustment for gentle wakeups that gently overcome outdoor acoustic noise
 */
object WeatherIntelligence {

    fun calculateSmartSnooze(
        weather: WeatherSnapshot?,
        mode: SmartSnoozeMode
    ): SmartSnoozeRecommendation {
        if (weather == null) {
            return SmartSnoozeRecommendation(
                minutes = 8,
                headline = "8 min gentle snooze",
                rationale = "Balanced default while waiting for local weather data.",
                weatherTag = "Standard",
                mode = mode
            )
        }

        val isChilly = weather.temperatureC <= 7.0
        val isWarmClear = weather.temperatureC >= 18.0 && weather.category == WeatherConditionCategory.CLEAR

        return when (mode) {
            SmartSnoozeMode.COZY_WEATHER -> {
                val baseMinutes = when (weather.category) {
                    WeatherConditionCategory.CLEAR -> if (isChilly) 8 else if (isWarmClear) 5 else 6
                    WeatherConditionCategory.PARTLY_CLOUDY -> if (isChilly) 9 else 8
                    WeatherConditionCategory.OVERCAST -> 10
                    WeatherConditionCategory.FOG -> 10
                    WeatherConditionCategory.DRIZZLE -> 11
                    WeatherConditionCategory.RAIN -> 12
                    WeatherConditionCategory.HEAVY_RAIN -> 14
                    WeatherConditionCategory.SNOW -> 15
                    WeatherConditionCategory.THUNDERSTORM -> 15
                }
                val rationale = when (weather.category) {
                    WeatherConditionCategory.CLEAR ->
                        if (isChilly) "Crisp cold clear skies (${weather.temperatureC.roundToInt()}°C) — a warm extra moment."
                        else "Bright, clear skies — crisp 5–6 min refresh to embrace the morning."
                    WeatherConditionCategory.PARTLY_CLOUDY ->
                        "Mild, partly cloudy skies — calm balanced snooze interval."
                    WeatherConditionCategory.OVERCAST, WeatherConditionCategory.FOG ->
                        "Soft gray & misty skies — gentle extended rest before rising."
                    WeatherConditionCategory.DRIZZLE, WeatherConditionCategory.RAIN ->
                        "Steady rain outside — extra cozy minutes under warm blankets."
                    WeatherConditionCategory.HEAVY_RAIN, WeatherConditionCategory.THUNDERSTORM ->
                        "Stormy downpour outside — maximum cozy rest while the storm passes."
                    WeatherConditionCategory.SNOW ->
                        "Snowfall outside (${weather.temperatureC.roundToInt()}°C) — generous cozy snooze."
                }
                SmartSnoozeRecommendation(
                    minutes = baseMinutes,
                    headline = "$baseMinutes min cozy snooze",
                    rationale = rationale,
                    weatherTag = weather.category.label,
                    mode = mode
                )
            }

            SmartSnoozeMode.COMMUTE_SAFE -> {
                val baseMinutes = when (weather.category) {
                    WeatherConditionCategory.CLEAR -> 8
                    WeatherConditionCategory.PARTLY_CLOUDY -> 8
                    WeatherConditionCategory.OVERCAST -> 7
                    WeatherConditionCategory.FOG -> 5
                    WeatherConditionCategory.DRIZZLE -> 6
                    WeatherConditionCategory.RAIN -> 5
                    WeatherConditionCategory.HEAVY_RAIN -> 4
                    WeatherConditionCategory.SNOW -> 3
                    WeatherConditionCategory.THUNDERSTORM -> 3
                }
                val rationale = when (weather.category) {
                    WeatherConditionCategory.CLEAR, WeatherConditionCategory.PARTLY_CLOUDY ->
                        "Clear roads & calm weather — comfortable 8 min snooze."
                    WeatherConditionCategory.OVERCAST ->
                        "Normal travel conditions — balanced 7 min snooze."
                    WeatherConditionCategory.FOG ->
                        "Reduced morning visibility — trimmed to 5 min for unhurried travel."
                    WeatherConditionCategory.DRIZZLE, WeatherConditionCategory.RAIN ->
                        "Wet roads outside — concise snooze to keep your morning calm."
                    WeatherConditionCategory.HEAVY_RAIN, WeatherConditionCategory.THUNDERSTORM ->
                        "Heavy weather outside — brief snooze for extra commute margin."
                    WeatherConditionCategory.SNOW ->
                        "Snowy conditions — minimal 3 min snooze for winter morning prep."
                }
                SmartSnoozeRecommendation(
                    minutes = baseMinutes,
                    headline = "$baseMinutes min commute snooze",
                    rationale = rationale,
                    weatherTag = weather.category.label,
                    mode = mode
                )
            }
        }
    }

    /**
     * Computes weather-responsive wakeup acoustics proportionally scaled to outside
     * temperature and/or rain intensity via [WeatherWakeupVolumeService].
     */
    fun calculateVolumeProfile(
        weather: WeatherSnapshot?,
        weatherVolumeEnabled: Boolean,
        gentlenessBias: Float = 0.55f,
        durationSeconds: Int = 10,
        scalingBasis: com.example.model.VolumeScalingBasis = com.example.model.VolumeScalingBasis.COMBINED
    ): WeatherVolumeProfile = WeatherWakeupVolumeService.calculateProportionalVolumeProfile(
        weather = weather,
        weatherVolumeEnabled = weatherVolumeEnabled,
        scalingBasis = scalingBasis,
        gentlenessBias = gentlenessBias,
        durationSeconds = durationSeconds
    )

    /**
     * Evaluates the smooth sine-eased volume at elapsed seconds during an active ring,
     * with a soft 1.0s tail fade-out right before auto-silence.
     */
    fun volumeAtSecond(
        elapsedSeconds: Float,
        totalSeconds: Float,
        profile: WeatherVolumeProfile
    ): Float = WeatherWakeupVolumeService.volumeAtSecond(
        elapsedSeconds = elapsedSeconds,
        totalSeconds = totalSeconds,
        profile = profile
    )
}
