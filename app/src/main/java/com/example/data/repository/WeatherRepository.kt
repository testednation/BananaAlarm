package com.example.data.repository

import com.example.data.local.PreferencesRepository
import com.example.data.remote.OpenMeteoClient
import com.example.model.GeoLocation
import com.example.model.WeatherSnapshot

class WeatherRepository(private val preferencesRepository: PreferencesRepository) {

    suspend fun fetchLiveWeather(location: GeoLocation): Result<WeatherSnapshot> {
        return try {
            val response = OpenMeteoClient.forecastApi.getCurrentWeather(
                latitude = location.latitude,
                longitude = location.longitude
            )
            val current = response.current
                ?: return Result.failure(IllegalStateException("Weather payload missing current block"))

            val snapshot = WeatherSnapshot(
                locationName = location.name,
                temperatureC = current.temperature2m,
                apparentTemperatureC = current.apparentTemperature,
                humidityPercent = current.relativeHumidity2m,
                windSpeedKmh = current.windSpeed10m,
                precipitationMm = current.precipitation,
                cloudCoverPercent = current.cloudCover,
                weatherCode = current.weatherCode,
                isDay = current.isDay == 1,
                fetchedAtMillis = System.currentTimeMillis(),
                isFallbackCache = false,
                rainIntensityMmPerHr = maxOf(current.rain, current.precipitation).coerceAtLeast(0.0)
            )
            preferencesRepository.saveCachedWeather(snapshot)
            Result.success(snapshot)
        } catch (t: Throwable) {
            val cached = preferencesRepository.getCachedWeather()
            if (cached != null) {
                Result.success(cached.copy(locationName = location.name, isFallbackCache = true))
            } else {
                Result.failure(t)
            }
        }
    }

    suspend fun searchCities(query: String): List<GeoLocation> {
        if (query.trim().length < 2) return emptyList()
        return try {
            val response = OpenMeteoClient.geocodingApi.searchCities(query.trim())
            response.results.orEmpty().map {
                GeoLocation(
                    name = it.displayTitle,
                    latitude = it.latitude,
                    longitude = it.longitude
                )
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }
}
