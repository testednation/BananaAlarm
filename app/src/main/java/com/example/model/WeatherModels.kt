package com.example.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

enum class WeatherConditionCategory(val label: String) {
    CLEAR("Clear Sky"),
    PARTLY_CLOUDY("Partly Cloudy"),
    OVERCAST("Overcast"),
    FOG("Misty & Foggy"),
    DRIZZLE("Light Drizzle"),
    RAIN("Rain Showers"),
    HEAVY_RAIN("Heavy Rain"),
    SNOW("Snowfall"),
    THUNDERSTORM("Thunderstorm")
}

enum class VolumeScalingBasis(val label: String, val shortLabel: String) {
    COMBINED("Temperature & Rain", "Temp + Rain"),
    TEMPERATURE("Outside Temperature", "Temp"),
    RAIN_INTENSITY("Rain Intensity", "Rain");

    companion object {
        fun fromName(name: String?): VolumeScalingBasis =
            entries.firstOrNull { it.name == name } ?: COMBINED
    }
}

data class WeatherSnapshot(
    val locationName: String,
    val temperatureC: Double,
    val apparentTemperatureC: Double,
    val humidityPercent: Int,
    val windSpeedKmh: Double,
    val precipitationMm: Double,
    val cloudCoverPercent: Int,
    val weatherCode: Int,
    val isDay: Boolean,
    val fetchedAtMillis: Long,
    val isFallbackCache: Boolean = false,
    val rainIntensityMmPerHr: Double = precipitationMm
) {
    val category: WeatherConditionCategory
        get() = when (weatherCode) {
            0 -> WeatherConditionCategory.CLEAR
            1, 2 -> WeatherConditionCategory.PARTLY_CLOUDY
            3 -> WeatherConditionCategory.OVERCAST
            45, 48 -> WeatherConditionCategory.FOG
            51, 53, 55, 56, 57 -> WeatherConditionCategory.DRIZZLE
            61, 63, 80, 81 -> WeatherConditionCategory.RAIN
            65, 66, 67, 82 -> WeatherConditionCategory.HEAVY_RAIN
            71, 73, 75, 77, 85, 86 -> WeatherConditionCategory.SNOW
            95, 96, 99 -> WeatherConditionCategory.THUNDERSTORM
            else -> WeatherConditionCategory.PARTLY_CLOUDY
        }

    val temperatureF: Double
        get() = temperatureC * 9.0 / 5.0 + 32.0

    val effectiveRainMmPerHr: Double
        get() = maxOf(rainIntensityMmPerHr, precipitationMm).coerceAtLeast(0.0)
}

data class SmartSnoozeRecommendation(
    val minutes: Int,
    val headline: String,
    val rationale: String,
    val weatherTag: String,
    val mode: SmartSnoozeMode
)

data class WeatherVolumeProfile(
    val startVolume: Float,
    val peakVolume: Float,
    val rampSeconds: Float,
    val ambientNoiseLabel: String,
    val adjustmentSummary: String,
    val weatherDeltaPercent: Int,
    val curveSamples: List<Float>,
    val scalingBasis: VolumeScalingBasis = VolumeScalingBasis.COMBINED,
    val temperatureDeltaPercent: Int = 0,
    val rainIntensityDeltaPercent: Int = 0,
    val scalingMultiplier: Float = 1.0f,
    val temperatureC: Double? = null,
    val rainIntensityMmPerHr: Double = 0.0
) {
    val startPercent: Int get() = (startVolume * 100).toInt()
    val peakPercent: Int get() = (peakVolume * 100).toInt()
}

// Open-Meteo Forecast API Moshi DTOs
@JsonClass(generateAdapter = true)
data class OpenMeteoResponse(
    @Json(name = "current") val current: OpenMeteoCurrent?
)

@JsonClass(generateAdapter = true)
data class OpenMeteoCurrent(
    @Json(name = "temperature_2m") val temperature2m: Double = 18.0,
    @Json(name = "relative_humidity_2m") val relativeHumidity2m: Int = 55,
    @Json(name = "apparent_temperature") val apparentTemperature: Double = 18.0,
    @Json(name = "is_day") val isDay: Int = 1,
    @Json(name = "precipitation") val precipitation: Double = 0.0,
    @Json(name = "rain") val rain: Double = 0.0,
    @Json(name = "weather_code") val weatherCode: Int = 0,
    @Json(name = "cloud_cover") val cloudCover: Int = 15,
    @Json(name = "wind_speed_10m") val windSpeed10m: Double = 6.0
)

// Open-Meteo Geocoding API Moshi DTOs
@JsonClass(generateAdapter = true)
data class GeocodingResponse(
    @Json(name = "results") val results: List<GeocodingResult>?
)

@JsonClass(generateAdapter = true)
data class GeocodingResult(
    @Json(name = "name") val name: String,
    @Json(name = "latitude") val latitude: Double,
    @Json(name = "longitude") val longitude: Double,
    @Json(name = "country") val country: String? = null,
    @Json(name = "admin1") val admin1: String? = null
) {
    val displayTitle: String
        get() = listOfNotNull(name, admin1?.takeIf { it != name }, country)
            .joinToString(", ")
}
