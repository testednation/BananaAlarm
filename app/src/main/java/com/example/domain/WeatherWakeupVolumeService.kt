package com.example.domain

import com.example.data.local.PreferencesRepository
import com.example.data.repository.WeatherRepository
import com.example.model.GeoLocation
import com.example.model.VolumeScalingBasis
import com.example.model.WeatherConditionCategory
import com.example.model.WeatherSnapshot
import com.example.model.WeatherVolumeProfile
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt

/**
 * Result of resolving live local weather data and scaling the alarm wakeup volume.
 */
data class WakeupVolumeResolution(
    val weather: WeatherSnapshot?,
    val profile: WeatherVolumeProfile,
    val isFreshFetch: Boolean
)

/**
 * Dedicated logic service that fetches local weather data and scales alarm wakeup volume
 * proportionally to outside temperature and/or rain intensity (mm/h).
 */
class WeatherWakeupVolumeService(
    private val fetchLiveWeather: suspend (GeoLocation) -> Result<WeatherSnapshot>,
    private val getCachedWeather: suspend () -> WeatherSnapshot?
) {

    constructor(
        weatherRepository: WeatherRepository,
        preferencesRepository: PreferencesRepository
    ) : this(
        fetchLiveWeather = { location -> weatherRepository.fetchLiveWeather(location) },
        getCachedWeather = { preferencesRepository.getCachedWeather() }
    )

    /**
     * Fetches fresh local weather data (bounded by [fetchTimeoutMillis] so alarms never stall),
     * falls back to the latest cached snapshot if offline or timed out, and computes the
     * proportionally scaled wakeup volume profile.
     */
    suspend fun resolveWakeupVolume(
        location: GeoLocation,
        weatherVolumeEnabled: Boolean,
        scalingBasis: VolumeScalingBasis = VolumeScalingBasis.COMBINED,
        gentlenessBias: Float = 0.55f,
        durationSeconds: Int = 10,
        fetchTimeoutMillis: Long = 2_500L,
        alwaysFetchWeather: Boolean = false
    ): WakeupVolumeResolution {
        if (!weatherVolumeEnabled && !alwaysFetchWeather) {
            val cached = runCatching { getCachedWeather() }.getOrNull()
            return WakeupVolumeResolution(
                weather = cached,
                profile = calculateProportionalVolumeProfile(
                    weather = cached,
                    weatherVolumeEnabled = false,
                    scalingBasis = scalingBasis,
                    gentlenessBias = gentlenessBias,
                    durationSeconds = durationSeconds
                ),
                isFreshFetch = false
            )
        }

        val liveResult = withTimeoutOrNull(fetchTimeoutMillis) {
            runCatching { fetchLiveWeather(location) }.getOrNull()
        }
        val liveSnapshot = liveResult?.getOrNull()
        val resolvedWeather = liveSnapshot ?: runCatching { getCachedWeather() }.getOrNull()
        val isFresh = liveSnapshot != null && !liveSnapshot.isFallbackCache

        val profile = calculateProportionalVolumeProfile(
            weather = resolvedWeather,
            weatherVolumeEnabled = weatherVolumeEnabled,
            scalingBasis = scalingBasis,
            gentlenessBias = gentlenessBias,
            durationSeconds = durationSeconds
        )

        return WakeupVolumeResolution(
            weather = resolvedWeather,
            profile = profile,
            isFreshFetch = isFresh
        )
    }

    companion object {
        private const val NEUTRAL_TEMP_C = 20.0
        private const val COLD_RANGE_C = 30.0 // 20°C down to -10°C -> up to +18%
        private const val WARM_RANGE_C = 8.0  // 20°C up to 28°C -> down to -8%
        private const val HOT_RANGE_C = 12.0  // 28°C up to 40°C -> -8% up to +6%
        private const val MAX_COLD_BOOST = 0.18
        private const val MAX_WARM_ATTENUATION = 0.08
        private const val MAX_HOT_RECOVERY = 0.14

        private const val MAX_RAIN_REFERENCE_MM_PER_HR = 15.0
        private const val MAX_RAIN_BOOST = 0.24

        /**
         * Continuous proportional volume delta driven by outside temperature (°C):
         * - 20°C (comfortable mild dawn): 0.00
         * - Below 20°C down to -10°C: scales proportionally upward up to +0.18 (+18%)
         * - Above 20°C up to 28°C: scales proportionally softer down to -0.08 (-8%)
         * - Above 28°C up to 40°C: scales gently back up toward +0.06 (+6%) for fan/AC noise
         */
        fun computeProportionalTemperatureDelta(temperatureC: Double): Float {
            val delta = when {
                temperatureC < NEUTRAL_TEMP_C -> {
                    val coldFraction = ((NEUTRAL_TEMP_C - temperatureC) / COLD_RANGE_C).coerceIn(0.0, 1.0)
                    coldFraction * MAX_COLD_BOOST
                }
                temperatureC <= 28.0 -> {
                    val warmFraction = ((temperatureC - NEUTRAL_TEMP_C) / WARM_RANGE_C).coerceIn(0.0, 1.0)
                    -warmFraction * MAX_WARM_ATTENUATION
                }
                else -> {
                    val hotFraction = ((temperatureC - 28.0) / HOT_RANGE_C).coerceIn(0.0, 1.0)
                    -MAX_WARM_ATTENUATION + (hotFraction * MAX_HOT_RECOVERY)
                }
            }
            return delta.toFloat()
        }

        /**
         * Resolves effective rain intensity in mm/h, preferring direct Open-Meteo precipitation/rain
         * measurements and applying a small floor if the WMO weather code indicates active rainfall
         * while instantaneous mm reads 0.0.
         */
        fun computeEffectiveRainIntensityMm(weather: WeatherSnapshot): Double {
            val direct = weather.effectiveRainMmPerHr
            if (direct > 0.0) return direct
            return when (weather.category) {
                WeatherConditionCategory.DRIZZLE -> 0.4
                WeatherConditionCategory.RAIN -> 2.2
                WeatherConditionCategory.HEAVY_RAIN -> 8.0
                WeatherConditionCategory.THUNDERSTORM -> 10.5
                else -> 0.0
            }
        }

        /**
         * Continuous proportional volume delta driven by rain intensity (mm/h):
         * - 0.0 mm/h (dry): 0.00
         * - Scales linearly up to +0.24 (+24%) at 15.0+ mm/h heavy rainfall.
         */
        fun computeProportionalRainDelta(rainIntensityMmPerHr: Double): Float {
            val normalized = (rainIntensityMmPerHr.coerceAtLeast(0.0) / MAX_RAIN_REFERENCE_MM_PER_HR)
                .coerceIn(0.0, 1.0)
            return (normalized * MAX_RAIN_BOOST).toFloat()
        }

        /**
         * Calculates the full wakeup volume profile proportionally scaled by outside temperature
         * and/or rain intensity according to [scalingBasis].
         */
        fun calculateProportionalVolumeProfile(
            weather: WeatherSnapshot?,
            weatherVolumeEnabled: Boolean,
            scalingBasis: VolumeScalingBasis = VolumeScalingBasis.COMBINED,
            gentlenessBias: Float = 0.55f,
            durationSeconds: Int = 10
        ): WeatherVolumeProfile {
            val baseNeutralPeak = (0.70f - gentlenessBias * 0.24f).coerceIn(0.42f, 0.76f)
            val ramp = (durationSeconds * 0.45f).coerceIn(2.5f, 7.0f)

            if (!weatherVolumeEnabled || weather == null) {
                val start = (baseNeutralPeak * 0.26f).coerceIn(0.10f, 0.28f)
                return WeatherVolumeProfile(
                    startVolume = start,
                    peakVolume = baseNeutralPeak,
                    rampSeconds = ramp,
                    ambientNoiseLabel = if (!weatherVolumeEnabled) "Manual Gentle Profile" else "Awaiting Local Weather",
                    adjustmentSummary = "Steady silk fade-in to ${(baseNeutralPeak * 100f).roundToInt()}%",
                    weatherDeltaPercent = 0,
                    curveSamples = buildCurveSamples(start, baseNeutralPeak, ramp, durationSeconds),
                    scalingBasis = scalingBasis,
                    temperatureDeltaPercent = 0,
                    rainIntensityDeltaPercent = 0,
                    scalingMultiplier = 1.0f,
                    temperatureC = weather?.temperatureC,
                    rainIntensityMmPerHr = weather?.let { computeEffectiveRainIntensityMm(it) } ?: 0.0
                )
            }

            val effectiveRainMm = computeEffectiveRainIntensityMm(weather)
            val rawTempDelta = computeProportionalTemperatureDelta(weather.temperatureC)
            val rawRainDelta = computeProportionalRainDelta(effectiveRainMm)

            val appliedTempDelta = when (scalingBasis) {
                VolumeScalingBasis.COMBINED, VolumeScalingBasis.TEMPERATURE -> rawTempDelta
                VolumeScalingBasis.RAIN_INTENSITY -> 0f
            }
            val appliedRainDelta = when (scalingBasis) {
                VolumeScalingBasis.COMBINED, VolumeScalingBasis.RAIN_INTENSITY -> rawRainDelta
                VolumeScalingBasis.TEMPERATURE -> 0f
            }

            val totalDelta = (appliedTempDelta + appliedRainDelta).coerceIn(-0.12f, 0.28f)
            val peak = (baseNeutralPeak + totalDelta).coerceIn(0.32f, 0.94f)
            val start = (peak * 0.24f).coerceIn(0.08f, 0.28f)
            val multiplier = (peak / baseNeutralPeak).coerceIn(0.5f, 2.0f)

            val tempDeltaPct = (appliedTempDelta * 100f).roundToInt()
            val rainDeltaPct = (appliedRainDelta * 100f).roundToInt()
            val totalDeltaPct = (totalDelta * 100f).roundToInt()

            val ambientLabel = when {
                appliedRainDelta >= 0.12f -> "Heavy Rain Proportional Lift (${formatMm(effectiveRainMm)})"
                appliedRainDelta >= 0.03f -> "Rain-Scaled Wakeup (${formatMm(effectiveRainMm)})"
                appliedTempDelta >= 0.09f -> "Cold-Morning Proportional Boost (${weather.temperatureC.roundToInt()}°C)"
                appliedTempDelta <= -0.04f -> "Warm-Dawn Whisper Attenuation (${weather.temperatureC.roundToInt()}°C)"
                else -> "Balanced Proportional Wakeup"
            }

            val multStr = String.format(Locale.US, "%.2f×", multiplier)
            val summary = when (scalingBasis) {
                VolumeScalingBasis.TEMPERATURE ->
                    "Outside ${weather.temperatureC.roundToInt()}°C (${formatSignedPct(tempDeltaPct)}) · $multStr scale"
                VolumeScalingBasis.RAIN_INTENSITY ->
                    "Rain ${formatMm(effectiveRainMm)} (${formatSignedPct(rainDeltaPct)}) · $multStr scale"
                VolumeScalingBasis.COMBINED ->
                    "Temp ${weather.temperatureC.roundToInt()}°C (${formatSignedPct(tempDeltaPct)}) · Rain ${formatMm(effectiveRainMm)} (${formatSignedPct(rainDeltaPct)}) · $multStr"
            }

            return WeatherVolumeProfile(
                startVolume = start,
                peakVolume = peak,
                rampSeconds = ramp,
                ambientNoiseLabel = ambientLabel,
                adjustmentSummary = summary,
                weatherDeltaPercent = totalDeltaPct,
                curveSamples = buildCurveSamples(start, peak, ramp, durationSeconds),
                scalingBasis = scalingBasis,
                temperatureDeltaPercent = tempDeltaPct,
                rainIntensityDeltaPercent = rainDeltaPct,
                scalingMultiplier = multiplier,
                temperatureC = weather.temperatureC,
                rainIntensityMmPerHr = effectiveRainMm
            )
        }

        /**
         * Evaluates smooth cosine-eased volume at elapsed seconds during an active ring,
         * with a soft 1.0s tail fade-out before the 10-second auto-silence.
         */
        fun volumeAtSecond(
            elapsedSeconds: Float,
            totalSeconds: Float,
            profile: WeatherVolumeProfile
        ): Float {
            val fadeInFactor = if (profile.rampSeconds <= 0.1f) {
                1f
            } else {
                val t = (elapsedSeconds / profile.rampSeconds).coerceIn(0f, 1f)
                (0.5 - 0.5 * cos(PI * t)).toFloat()
            }
            val base = profile.startVolume + (profile.peakVolume - profile.startVolume) * fadeInFactor
            val tailRemaining = (totalSeconds - elapsedSeconds).coerceAtLeast(0f)
            val tailFactor = if (tailRemaining < 1.0f && totalSeconds >= 3f) {
                (tailRemaining / 1.0f).coerceIn(0f, 1f)
            } else {
                1f
            }
            return (base * tailFactor).coerceIn(0.02f, 1f)
        }

        private fun buildCurveSamples(
            start: Float,
            peak: Float,
            rampSeconds: Float,
            durationSeconds: Int
        ): List<Float> {
            val dummyProfile = WeatherVolumeProfile(
                startVolume = start,
                peakVolume = peak,
                rampSeconds = rampSeconds,
                ambientNoiseLabel = "",
                adjustmentSummary = "",
                weatherDeltaPercent = 0,
                curveSamples = emptyList()
            )
            val steps = 28
            val total = durationSeconds.coerceAtLeast(5).toFloat()
            return List(steps) { idx ->
                val sec = total * idx / (steps - 1).toFloat()
                volumeAtSecond(sec, total, dummyProfile)
            }
        }

        private fun formatSignedPct(pct: Int): String = when {
            pct > 0 -> "+$pct%"
            else -> "$pct%"
        }

        private fun formatMm(mm: Double): String =
            if (mm <= 0.05) "0 mm/h" else String.format(Locale.US, "%.1f mm/h", mm)
    }
}
