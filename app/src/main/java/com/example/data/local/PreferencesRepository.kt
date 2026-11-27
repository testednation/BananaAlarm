package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AmbientThemeStyle
import com.example.model.GeoLocation
import com.example.model.SmartSnoozeMode
import com.example.model.VolumeScalingBasis
import com.example.model.WeatherSnapshot
import com.example.model.ZmanimProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.shacharDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "shachar_preferences"
)

data class UserSettings(
    val location: GeoLocation = GeoLocation.DEFAULT_JERUSALEM,
    val smartSnoozeMode: SmartSnoozeMode = SmartSnoozeMode.COZY_WEATHER,
    val weatherVolumeEnabled: Boolean = true,
    val volumeScalingBasis: VolumeScalingBasis = VolumeScalingBasis.COMBINED,
    val gentlenessBias: Float = 0.55f,
    val defaultDurationSeconds: Int = 10,
    val useCelsius: Boolean = true,
    val use24HourClock: Boolean = false,
    val ambientThemeStyle: AmbientThemeStyle = AmbientThemeStyle.CELESTIAL_TWILIGHT,
    val ambientDimLevel: Float = 0.20f,
    val ambientShowSeconds: Boolean = false,
    val oledDriftEnabled: Boolean = true,
    val ambientBatterySaverEnabled: Boolean = true,
    val zmanimProvider: ZmanimProvider = ZmanimProvider.HEBCAL,
    val myZmanimProxyUrl: String = "",
    val showAutoNextZman: Boolean = true,
    val pinnedZmanKeys: Set<String> = DEFAULT_PINNED_ZMAN_KEYS
) {
    companion object {
        val DEFAULT_PINNED_ZMAN_KEYS = setOf("shema_gra")
    }
}

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val LOC_NAME = stringPreferencesKey("loc_name")
        val LOC_LAT = doublePreferencesKey("loc_lat")
        val LOC_LON = doublePreferencesKey("loc_lon")
        val SMART_SNOOZE_MODE = stringPreferencesKey("smart_snooze_mode")
        val WEATHER_VOLUME_ENABLED = booleanPreferencesKey("weather_volume_enabled")
        val VOLUME_SCALING_BASIS = stringPreferencesKey("volume_scaling_basis")
        val GENTLENESS_BIAS = floatPreferencesKey("gentleness_bias")
        val DEFAULT_DURATION_SEC = intPreferencesKey("default_duration_sec")
        val USE_CELSIUS = booleanPreferencesKey("use_celsius")
        val USE_24_HOUR = booleanPreferencesKey("use_24_hour")
        val AMBIENT_STYLE = stringPreferencesKey("ambient_style")
        val AMBIENT_DIM = floatPreferencesKey("ambient_dim")
        val AMBIENT_SECONDS = booleanPreferencesKey("ambient_seconds")
        val OLED_DRIFT = booleanPreferencesKey("oled_drift")
        val AMBIENT_BATTERY_SAVER = booleanPreferencesKey("ambient_battery_saver")
        val ZMANIM_PROVIDER = stringPreferencesKey("zmanim_provider")
        val MYZMANIM_PROXY_URL = stringPreferencesKey("myzmanim_proxy_url")
        val SHOW_AUTO_NEXT_ZMAN = booleanPreferencesKey("show_auto_next_zman")
        val PINNED_ZMAN_KEYS = stringSetPreferencesKey("pinned_zman_keys")

        // Cached weather snapshot for graceful offline resilience
        val CACHE_TEMP_C = doublePreferencesKey("cache_temp_c")
        val CACHE_APPARENT_C = doublePreferencesKey("cache_apparent_c")
        val CACHE_HUMIDITY = intPreferencesKey("cache_humidity")
        val CACHE_WIND = doublePreferencesKey("cache_wind")
        val CACHE_PRECIP = doublePreferencesKey("cache_precip")
        val CACHE_RAIN_MM = doublePreferencesKey("cache_rain_mm")
        val CACHE_CLOUD = intPreferencesKey("cache_cloud")
        val CACHE_WMO = intPreferencesKey("cache_wmo")
        val CACHE_IS_DAY = booleanPreferencesKey("cache_is_day")
        val CACHE_FETCHED_AT = longPreferencesKey("cache_fetched_at")
        val CACHE_LOC_NAME = stringPreferencesKey("cache_loc_name")
    }

    val settingsFlow: Flow<UserSettings> = context.shacharDataStore.data.map { prefs ->
        UserSettings(
            location = GeoLocation(
                name = prefs[Keys.LOC_NAME] ?: GeoLocation.DEFAULT_JERUSALEM.name,
                latitude = prefs[Keys.LOC_LAT] ?: GeoLocation.DEFAULT_JERUSALEM.latitude,
                longitude = prefs[Keys.LOC_LON] ?: GeoLocation.DEFAULT_JERUSALEM.longitude
            ),
            smartSnoozeMode = SmartSnoozeMode.fromName(prefs[Keys.SMART_SNOOZE_MODE]),
            weatherVolumeEnabled = prefs[Keys.WEATHER_VOLUME_ENABLED] ?: true,
            volumeScalingBasis = VolumeScalingBasis.fromName(prefs[Keys.VOLUME_SCALING_BASIS]),
            gentlenessBias = prefs[Keys.GENTLENESS_BIAS] ?: 0.55f,
            defaultDurationSeconds = prefs[Keys.DEFAULT_DURATION_SEC] ?: 10,
            useCelsius = prefs[Keys.USE_CELSIUS] ?: true,
            use24HourClock = prefs[Keys.USE_24_HOUR] ?: false,
            ambientThemeStyle = AmbientThemeStyle.fromName(prefs[Keys.AMBIENT_STYLE]),
            ambientDimLevel = prefs[Keys.AMBIENT_DIM] ?: 0.20f,
            ambientShowSeconds = prefs[Keys.AMBIENT_SECONDS] ?: false,
            oledDriftEnabled = prefs[Keys.OLED_DRIFT] ?: true,
            ambientBatterySaverEnabled = prefs[Keys.AMBIENT_BATTERY_SAVER] ?: true,
            zmanimProvider = ZmanimProvider.fromId(prefs[Keys.ZMANIM_PROVIDER]),
            myZmanimProxyUrl = prefs[Keys.MYZMANIM_PROXY_URL] ?: "",
            showAutoNextZman = prefs[Keys.SHOW_AUTO_NEXT_ZMAN] ?: true,
            pinnedZmanKeys = prefs[Keys.PINNED_ZMAN_KEYS] ?: UserSettings.DEFAULT_PINNED_ZMAN_KEYS
        )
    }

    suspend fun getSettingsOnce(): UserSettings = settingsFlow.first()

    suspend fun setLocation(location: GeoLocation) {
        context.shacharDataStore.edit { prefs ->
            prefs[Keys.LOC_NAME] = location.name
            prefs[Keys.LOC_LAT] = location.latitude
            prefs[Keys.LOC_LON] = location.longitude
        }
    }

    suspend fun setSmartSnoozeMode(mode: SmartSnoozeMode) {
        context.shacharDataStore.edit { it[Keys.SMART_SNOOZE_MODE] = mode.name }
    }

    suspend fun setWeatherVolumeEnabled(enabled: Boolean) {
        context.shacharDataStore.edit { it[Keys.WEATHER_VOLUME_ENABLED] = enabled }
    }

    suspend fun setVolumeScalingBasis(basis: VolumeScalingBasis) {
        context.shacharDataStore.edit { it[Keys.VOLUME_SCALING_BASIS] = basis.name }
    }

    suspend fun setGentlenessBias(bias: Float) {
        context.shacharDataStore.edit { it[Keys.GENTLENESS_BIAS] = bias.coerceIn(0f, 1f) }
    }

    suspend fun setDefaultDurationSeconds(seconds: Int) {
        context.shacharDataStore.edit { it[Keys.DEFAULT_DURATION_SEC] = seconds.coerceIn(1, 600) }
    }

    suspend fun setUseCelsius(celsius: Boolean) {
        context.shacharDataStore.edit { it[Keys.USE_CELSIUS] = celsius }
    }

    suspend fun setUse24HourClock(use24: Boolean) {
        context.shacharDataStore.edit { it[Keys.USE_24_HOUR] = use24 }
    }

    suspend fun setAmbientThemeStyle(style: AmbientThemeStyle) {
        context.shacharDataStore.edit { it[Keys.AMBIENT_STYLE] = style.name }
    }

    suspend fun setAmbientDimLevel(dim: Float) {
        context.shacharDataStore.edit { it[Keys.AMBIENT_DIM] = dim.coerceIn(0f, 0.75f) }
    }

    suspend fun setAmbientShowSeconds(show: Boolean) {
        context.shacharDataStore.edit { it[Keys.AMBIENT_SECONDS] = show }
    }

    suspend fun setOledDriftEnabled(enabled: Boolean) {
        context.shacharDataStore.edit { it[Keys.OLED_DRIFT] = enabled }
    }

    suspend fun setAmbientBatterySaverEnabled(enabled: Boolean) {
        context.shacharDataStore.edit { it[Keys.AMBIENT_BATTERY_SAVER] = enabled }
    }

    suspend fun setZmanimProvider(provider: ZmanimProvider) {
        context.shacharDataStore.edit { it[Keys.ZMANIM_PROVIDER] = provider.id }
    }

    suspend fun setMyZmanimProxyUrl(url: String) {
        context.shacharDataStore.edit { it[Keys.MYZMANIM_PROXY_URL] = url.trim() }
    }

    suspend fun setShowAutoNextZman(show: Boolean) {
        context.shacharDataStore.edit { it[Keys.SHOW_AUTO_NEXT_ZMAN] = show }
    }

    suspend fun setPinnedZmanKeys(keys: Set<String>) {
        context.shacharDataStore.edit { it[Keys.PINNED_ZMAN_KEYS] = keys }
    }

    suspend fun togglePinnedZmanKey(key: String) {
        context.shacharDataStore.edit { prefs ->
            val current = prefs[Keys.PINNED_ZMAN_KEYS] ?: UserSettings.DEFAULT_PINNED_ZMAN_KEYS
            prefs[Keys.PINNED_ZMAN_KEYS] = if (key in current) current - key else current + key
        }
    }

    suspend fun saveCachedWeather(snapshot: WeatherSnapshot) {
        context.shacharDataStore.edit { prefs ->
            prefs[Keys.CACHE_LOC_NAME] = snapshot.locationName
            prefs[Keys.CACHE_TEMP_C] = snapshot.temperatureC
            prefs[Keys.CACHE_APPARENT_C] = snapshot.apparentTemperatureC
            prefs[Keys.CACHE_HUMIDITY] = snapshot.humidityPercent
            prefs[Keys.CACHE_WIND] = snapshot.windSpeedKmh
            prefs[Keys.CACHE_PRECIP] = snapshot.precipitationMm
            prefs[Keys.CACHE_RAIN_MM] = snapshot.rainIntensityMmPerHr
            prefs[Keys.CACHE_CLOUD] = snapshot.cloudCoverPercent
            prefs[Keys.CACHE_WMO] = snapshot.weatherCode
            prefs[Keys.CACHE_IS_DAY] = snapshot.isDay
            prefs[Keys.CACHE_FETCHED_AT] = snapshot.fetchedAtMillis
        }
    }

    suspend fun getCachedWeather(): WeatherSnapshot? {
        val prefs = context.shacharDataStore.data.first()
        val fetchedAt = prefs[Keys.CACHE_FETCHED_AT] ?: return null
        val precip = prefs[Keys.CACHE_PRECIP] ?: 0.0
        return WeatherSnapshot(
            locationName = prefs[Keys.CACHE_LOC_NAME] ?: GeoLocation.DEFAULT_JERUSALEM.name,
            temperatureC = prefs[Keys.CACHE_TEMP_C] ?: 18.0,
            apparentTemperatureC = prefs[Keys.CACHE_APPARENT_C] ?: 18.0,
            humidityPercent = prefs[Keys.CACHE_HUMIDITY] ?: 55,
            windSpeedKmh = prefs[Keys.CACHE_WIND] ?: 8.0,
            precipitationMm = precip,
            cloudCoverPercent = prefs[Keys.CACHE_CLOUD] ?: 20,
            weatherCode = prefs[Keys.CACHE_WMO] ?: 0,
            isDay = prefs[Keys.CACHE_IS_DAY] ?: true,
            fetchedAtMillis = fetchedAt,
            isFallbackCache = true,
            rainIntensityMmPerHr = prefs[Keys.CACHE_RAIN_MM] ?: precip
        )
    }
}
