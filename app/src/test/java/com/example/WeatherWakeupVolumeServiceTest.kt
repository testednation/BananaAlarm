package com.example

import com.example.domain.WeatherWakeupVolumeService
import com.example.model.GeoLocation
import com.example.model.VolumeScalingBasis
import com.example.model.WeatherSnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherWakeupVolumeServiceTest {

    private fun snapshot(
        tempC: Double = 20.0,
        rainMmPerHr: Double = 0.0,
        weatherCode: Int = 0,
        isFallbackCache: Boolean = false
    ) = WeatherSnapshot(
        locationName = "Test City",
        temperatureC = tempC,
        apparentTemperatureC = tempC,
        humidityPercent = 60,
        windSpeedKmh = 8.0,
        precipitationMm = rainMmPerHr,
        cloudCoverPercent = 20,
        weatherCode = weatherCode,
        isDay = true,
        fetchedAtMillis = 1_700_000_000_000L,
        isFallbackCache = isFallbackCache,
        rainIntensityMmPerHr = rainMmPerHr
    )

    @Test
    fun temperatureScaling_scalesProportionallyWithOutsideTemperature() {
        val warm = WeatherWakeupVolumeService.calculateProportionalVolumeProfile(
            weather = snapshot(tempC = 24.0, rainMmPerHr = 0.0),
            weatherVolumeEnabled = true,
            scalingBasis = VolumeScalingBasis.TEMPERATURE
        )
        val mild = WeatherWakeupVolumeService.calculateProportionalVolumeProfile(
            weather = snapshot(tempC = 20.0, rainMmPerHr = 0.0),
            weatherVolumeEnabled = true,
            scalingBasis = VolumeScalingBasis.TEMPERATURE
        )
        val cool = WeatherWakeupVolumeService.calculateProportionalVolumeProfile(
            weather = snapshot(tempC = 10.0, rainMmPerHr = 0.0),
            weatherVolumeEnabled = true,
            scalingBasis = VolumeScalingBasis.TEMPERATURE
        )
        val freezing = WeatherWakeupVolumeService.calculateProportionalVolumeProfile(
            weather = snapshot(tempC = -5.0, rainMmPerHr = 0.0),
            weatherVolumeEnabled = true,
            scalingBasis = VolumeScalingBasis.TEMPERATURE
        )

        assertTrue("Freezing should be louder than cool", freezing.peakVolume > cool.peakVolume)
        assertTrue("Cool should be louder than mild 20C", cool.peakVolume > mild.peakVolume)
        assertTrue("Mild 20C should be louder than warm 24C", mild.peakVolume > warm.peakVolume)
        assertEquals(0, freezing.rainIntensityDeltaPercent)
        assertTrue(freezing.temperatureDeltaPercent > cool.temperatureDeltaPercent)
    }

    @Test
    fun rainIntensityScaling_scalesProportionallyWithRainfallRate() {
        val dry = WeatherWakeupVolumeService.calculateProportionalVolumeProfile(
            weather = snapshot(tempC = 20.0, rainMmPerHr = 0.0, weatherCode = 0),
            weatherVolumeEnabled = true,
            scalingBasis = VolumeScalingBasis.RAIN_INTENSITY
        )
        val lightRain = WeatherWakeupVolumeService.calculateProportionalVolumeProfile(
            weather = snapshot(tempC = 20.0, rainMmPerHr = 2.5, weatherCode = 61),
            weatherVolumeEnabled = true,
            scalingBasis = VolumeScalingBasis.RAIN_INTENSITY
        )
        val moderateRain = WeatherWakeupVolumeService.calculateProportionalVolumeProfile(
            weather = snapshot(tempC = 20.0, rainMmPerHr = 7.5, weatherCode = 63),
            weatherVolumeEnabled = true,
            scalingBasis = VolumeScalingBasis.RAIN_INTENSITY
        )
        val downpour = WeatherWakeupVolumeService.calculateProportionalVolumeProfile(
            weather = snapshot(tempC = 20.0, rainMmPerHr = 15.0, weatherCode = 65),
            weatherVolumeEnabled = true,
            scalingBasis = VolumeScalingBasis.RAIN_INTENSITY
        )

        assertTrue(downpour.peakVolume > moderateRain.peakVolume)
        assertTrue(moderateRain.peakVolume > lightRain.peakVolume)
        assertTrue(lightRain.peakVolume > dry.peakVolume)
        assertEquals(0, downpour.temperatureDeltaPercent)
        assertEquals(0, dry.rainIntensityDeltaPercent)
        assertEquals(24, downpour.rainIntensityDeltaPercent)
    }

    @Test
    fun combinedScaling_combinesTemperatureAndRainProportionally() {
        val mildDry = WeatherWakeupVolumeService.calculateProportionalVolumeProfile(
            weather = snapshot(tempC = 20.0, rainMmPerHr = 0.0),
            weatherVolumeEnabled = true,
            scalingBasis = VolumeScalingBasis.COMBINED
        )
        val coldRain = WeatherWakeupVolumeService.calculateProportionalVolumeProfile(
            weather = snapshot(tempC = 5.0, rainMmPerHr = 6.0, weatherCode = 63),
            weatherVolumeEnabled = true,
            scalingBasis = VolumeScalingBasis.COMBINED
        )

        assertTrue(coldRain.temperatureDeltaPercent > 0)
        assertTrue(coldRain.rainIntensityDeltaPercent > 0)
        assertTrue(coldRain.peakVolume > mildDry.peakVolume)
        assertTrue(coldRain.scalingMultiplier > 1.0f)
    }

    @Test
    fun resolveWakeupVolume_fetchesLiveWeatherAndScalesVolume() = runTest {
        val liveSnap = snapshot(tempC = 4.0, rainMmPerHr = 9.0, weatherCode = 65)
        val service = WeatherWakeupVolumeService(
            fetchLiveWeather = { Result.success(liveSnap) },
            getCachedWeather = { null }
        )

        val resolution = service.resolveWakeupVolume(
            location = GeoLocation.DEFAULT_JERUSALEM,
            weatherVolumeEnabled = true,
            scalingBasis = VolumeScalingBasis.COMBINED
        )

        assertTrue(resolution.isFreshFetch)
        assertEquals(liveSnap, resolution.weather)
        assertTrue(resolution.profile.rainIntensityDeltaPercent > 0)
        assertTrue(resolution.profile.temperatureDeltaPercent > 0)
    }

    @Test
    fun resolveWakeupVolume_fallsBackToCachedWeatherOnFailureOrTimeout() = runTest {
        val cachedSnap = snapshot(tempC = 2.0, rainMmPerHr = 5.0, weatherCode = 63, isFallbackCache = true)
        val slowService = WeatherWakeupVolumeService(
            fetchLiveWeather = {
                delay(5_000L)
                Result.success(snapshot(tempC = 25.0, rainMmPerHr = 0.0))
            },
            getCachedWeather = { cachedSnap }
        )

        val resolution = slowService.resolveWakeupVolume(
            location = GeoLocation.DEFAULT_JERUSALEM,
            weatherVolumeEnabled = true,
            scalingBasis = VolumeScalingBasis.COMBINED,
            fetchTimeoutMillis = 100L
        )

        assertFalse(resolution.isFreshFetch)
        assertEquals(cachedSnap, resolution.weather)
        assertTrue(resolution.profile.peakVolume > 0.6f)
    }
}
