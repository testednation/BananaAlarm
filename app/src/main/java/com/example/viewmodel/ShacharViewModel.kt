package com.example.viewmodel

import android.annotation.SuppressLint
import android.app.Application
import android.content.Intent
import android.location.Geocoder
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.alarm.AlarmRingService
import com.example.alarm.AlarmRingStateHolder
import com.example.alarm.AlarmScheduler
import com.example.audio.NaturalSoundEngine
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.UserSettings
import com.example.data.repository.AlarmRepository
import com.example.data.repository.CustomRingtoneRepository
import com.example.data.repository.WeatherRepository
import com.example.data.repository.ZmanimRepository
import com.example.domain.BatterySaverPolicy
import com.example.domain.BatterySaverState
import com.example.domain.WeatherIntelligence
import com.example.domain.WeatherWakeupVolumeService
import com.example.domain.ZmanimCalculator
import com.example.model.ActiveAlarmRingState
import com.example.model.AlarmEntity
import com.example.model.AmbientThemeStyle
import com.example.model.CustomRingtoneEntity
import com.example.model.DailyZmanim
import com.example.model.DiagnosticCheckItem
import com.example.model.DiagnosticStatus
import com.example.model.DisplayedZmanEntry
import com.example.model.GeoLocation
import com.example.model.NaturalSound
import com.example.model.NightlightPreset
import com.example.model.NightlightState
import com.example.model.OfflineZmanimPackInfo
import com.example.model.SmartSnoozeMode
import com.example.model.SmartSnoozeRecommendation
import com.example.model.VolumeScalingBasis
import com.example.model.WeatherConditionCategory
import com.example.model.WeatherSnapshot
import com.example.model.WeatherVolumeProfile
import com.example.model.ZmanItem
import com.example.model.ZmanimProvider
import com.example.model.ZmanimSourceType
import com.example.util.BatteryMonitor
import com.example.util.BatteryStatus
import com.example.util.TimeFormatters
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

data class ShacharUiState(
    val nowMillis: Long = System.currentTimeMillis(),
    val alarms: List<AlarmEntity> = emptyList(),
    val settings: UserSettings = UserSettings(),
    val weather: WeatherSnapshot? = null,
    val isWeatherLoading: Boolean = false,
    val weatherError: String? = null,
    val smartSnooze: SmartSnoozeRecommendation = WeatherIntelligence.calculateSmartSnooze(null, SmartSnoozeMode.COZY_WEATHER),
    val volumeProfile: WeatherVolumeProfile = WeatherIntelligence.calculateVolumeProfile(null, true),
    val zmanimDayOffset: Int = 0,
    val dailyZmanim: DailyZmanim = ZmanimCalculator.calculate(GeoLocation.DEFAULT_JERUSALEM, 0),
    val todayZmanim: DailyZmanim = ZmanimCalculator.calculate(GeoLocation.DEFAULT_JERUSALEM, 0),
    val isZmanimSyncing: Boolean = false,
    val myZmanimPostalQuery: String = "",
    val previewingSoundId: String? = null,
    val ringState: ActiveAlarmRingState = ActiveAlarmRingState(),
    val citySearchResults: List<GeoLocation> = emptyList(),
    val isSearchingCities: Boolean = false,
    val statusBanner: String? = null,
    // Offline Zmanim & Custom Music Ringtones
    val customRingtones: List<CustomRingtoneEntity> = emptyList(),
    val offlineZmanimPacks: List<OfflineZmanimPackInfo> = emptyList(),
    val isDownloadingOfflinePack: Boolean = false,
    val offlineDownloadProgress: Pair<Int, Int>? = null,
    // Nightlight & Bedside Battery Saver state
    val nightlight: NightlightState = NightlightState(),
    val isNightlightOpen: Boolean = false,
    val batterySaver: BatterySaverState = BatterySaverState(),
    // Test Mode state
    val testWeatherOverride: WeatherConditionCategory? = null,
    val diagnosticChecks: List<DiagnosticCheckItem> = emptyList(),
    val isRunningDiagnostics: Boolean = false,
    val delayedTestCountdownSeconds: Int? = null
) {
    val nextEnabledAlarm: Pair<AlarmEntity, Long>?
        get() = alarms
            .filter { it.isEnabled }
            .map { it to AlarmScheduler.computeNextTriggerMillis(it, nowMillis) }
            .minByOrNull { it.second }

    val displayedZmanim: List<DisplayedZmanEntry>
        get() = todayZmanim.resolveDisplayedZmanim(
            pinnedKeys = settings.pinnedZmanKeys,
            showAutoNext = settings.showAutoNextZman,
            nowMillis = nowMillis
        )

    fun resolveSoundTitle(soundId: String): String {
        if (soundId.startsWith(AlarmEntity.CUSTOM_SOUND_PREFIX)) {
            return customRingtones.firstOrNull { it.id == soundId }?.title ?: "Custom Music"
        }
        return NaturalSound.fromId(soundId).title
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ShacharViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val database = AppDatabase.getInstance(appContext)
    private val alarmRepository = AlarmRepository(database.alarmDao())
    private val customRingtoneRepository = CustomRingtoneRepository(appContext, database.customRingtoneDao())
    private val preferencesRepository = PreferencesRepository(appContext)
    private val weatherRepository = WeatherRepository(preferencesRepository)
    private val weatherVolumeService = WeatherWakeupVolumeService(weatherRepository, preferencesRepository)
    private val zmanimRepository = ZmanimRepository(database.offlineZmanimDao())

    private val previewSoundEngine = NaturalSoundEngine()
    private val testAlarmEngine = NaturalSoundEngine()
    private val nightlightSoundEngine = NaturalSoundEngine()

    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    private val _liveWeather = MutableStateFlow<WeatherSnapshot?>(null)
    private val _isWeatherLoading = MutableStateFlow(false)
    private val _weatherError = MutableStateFlow<String?>(null)
    private val _zmanimDayOffset = MutableStateFlow(0)
    private val _displayZmanim = MutableStateFlow(ZmanimCalculator.calculate(GeoLocation.DEFAULT_JERUSALEM, 0))
    private val _todayZmanim = MutableStateFlow(ZmanimCalculator.calculate(GeoLocation.DEFAULT_JERUSALEM, 0))
    private val _isZmanimSyncing = MutableStateFlow(false)
    private val _myZmanimPostalQuery = MutableStateFlow("")
    private val _previewingSoundId = MutableStateFlow<String?>(null)
    private val _citySearchResults = MutableStateFlow<List<GeoLocation>>(emptyList())
    private val _isSearchingCities = MutableStateFlow(false)
    private val _statusBanner = MutableStateFlow<String?>(null)

    private val _nightlight = MutableStateFlow(NightlightState())
    private val _isNightlightOpen = MutableStateFlow(false)
    private val _isAmbientModeActive = MutableStateFlow(false)
    private val _batteryStatus = MutableStateFlow(BatteryMonitor.readCurrentStatus(appContext))
    private val _testUnpluggedOverride = MutableStateFlow(false)

    private val _testWeatherOverride = MutableStateFlow<WeatherConditionCategory?>(null)
    private val _diagnosticChecks = MutableStateFlow<List<DiagnosticCheckItem>>(emptyList())
    private val _isRunningDiagnostics = MutableStateFlow(false)
    private val _delayedTestCountdownSeconds = MutableStateFlow<Int?>(null)
    private val _isDownloadingOfflinePack = MutableStateFlow(false)
    private val _offlineDownloadProgress = MutableStateFlow<Pair<Int, Int>?>(null)

    private var searchJob: Job? = null
    private var bannerJob: Job? = null
    private var zmanimSyncJob: Job? = null
    private var offlineDownloadJob: Job? = null
    private var delayedTestJob: Job? = null
    private var nightlightTimerJob: Job? = null

    private data class WeatherAndZmanimBundle(
        val liveWeather: WeatherSnapshot?,
        val isWeatherLoading: Boolean,
        val weatherError: String?,
        val zmanimDayOffset: Int,
        val displayZmanim: DailyZmanim,
        val todayZmanim: DailyZmanim,
        val isZmanimSyncing: Boolean,
        val postalQuery: String,
        val offlinePacks: List<OfflineZmanimPackInfo>,
        val isDownloadingOfflinePack: Boolean,
        val offlineDownloadProgress: Pair<Int, Int>?
    )

    private data class InteractiveBundle(
        val previewingSoundId: String?,
        val ringState: ActiveAlarmRingState,
        val citySearchResults: List<GeoLocation>,
        val isSearchingCities: Boolean,
        val statusBanner: String?,
        val nightlight: NightlightState,
        val isNightlightOpen: Boolean,
        val testWeatherOverride: WeatherConditionCategory?,
        val diagnosticChecks: List<DiagnosticCheckItem>,
        val isRunningDiagnostics: Boolean,
        val delayedTestCountdownSeconds: Int?,
        val batteryStatus: BatteryStatus,
        val isAmbientModeActive: Boolean,
        val testUnpluggedOverride: Boolean,
        val customRingtones: List<CustomRingtoneEntity>
    )

    private val offlinePacksFlow = preferencesRepository.settingsFlow
        .map { it.location }
        .distinctUntilChanged()
        .flatMapLatest { loc -> zmanimRepository.observeOfflinePacks(loc) }

    private val weatherZmanimFlow = combine(
        combine(_liveWeather, _isWeatherLoading, _weatherError, _zmanimDayOffset) { w, l, e, o ->
            listOf<Any?>(w, l, e, o)
        },
        combine(_displayZmanim, _todayZmanim, _isZmanimSyncing, _myZmanimPostalQuery) { d, t, s, p ->
            listOf<Any?>(d, t, s, p)
        },
        combine(offlinePacksFlow, _isDownloadingOfflinePack, _offlineDownloadProgress) { packs, dl, prog ->
            Triple(packs, dl, prog)
        }
    ) { a, b, offline ->
        WeatherAndZmanimBundle(
            liveWeather = a[0] as WeatherSnapshot?,
            isWeatherLoading = a[1] as Boolean,
            weatherError = a[2] as String?,
            zmanimDayOffset = a[3] as Int,
            displayZmanim = b[0] as DailyZmanim,
            todayZmanim = b[1] as DailyZmanim,
            isZmanimSyncing = b[2] as Boolean,
            postalQuery = b[3] as String,
            offlinePacks = offline.first,
            isDownloadingOfflinePack = offline.second,
            offlineDownloadProgress = offline.third
        )
    }

    private val powerAndMediaFlow = combine(
        _batteryStatus,
        _isAmbientModeActive,
        _testUnpluggedOverride,
        customRingtoneRepository.ringtones
    ) { battery, ambient, simUnplugged, ringtones ->
        listOf<Any?>(battery, ambient, simUnplugged, ringtones)
    }

    private val interactiveFlow = combine(
        combine(_previewingSoundId, AlarmRingStateHolder.ringState, _citySearchResults, _isSearchingCities, _statusBanner) { p, r, c, s, b ->
            listOf<Any?>(p, r, c, s, b)
        },
        combine(_nightlight, _isNightlightOpen, _testWeatherOverride, _diagnosticChecks, _isRunningDiagnostics) { n, no, to, dc, rd ->
            listOf<Any?>(n, no, to, dc, rd)
        },
        _delayedTestCountdownSeconds,
        powerAndMediaFlow
    ) { a, b, delayedSec, pm ->
        @Suppress("UNCHECKED_CAST")
        InteractiveBundle(
            previewingSoundId = a[0] as String?,
            ringState = a[1] as ActiveAlarmRingState,
            citySearchResults = a[2] as List<GeoLocation>,
            isSearchingCities = a[3] as Boolean,
            statusBanner = a[4] as String?,
            nightlight = b[0] as NightlightState,
            isNightlightOpen = b[1] as Boolean,
            testWeatherOverride = b[2] as WeatherConditionCategory?,
            diagnosticChecks = b[3] as List<DiagnosticCheckItem>,
            isRunningDiagnostics = b[4] as Boolean,
            delayedTestCountdownSeconds = delayedSec,
            batteryStatus = pm[0] as BatteryStatus,
            isAmbientModeActive = pm[1] as Boolean,
            testUnpluggedOverride = pm[2] as Boolean,
            customRingtones = pm[3] as List<CustomRingtoneEntity>
        )
    }

    val uiState: StateFlow<ShacharUiState> = combine(
        _nowMillis,
        alarmRepository.alarms,
        preferencesRepository.settingsFlow,
        weatherZmanimFlow,
        interactiveFlow
    ) { now, alarms, settings, wz, inter ->
        val effectiveWeather = applyTestWeatherOverride(wz.liveWeather, inter.testWeatherOverride, settings.location)
        val smartSnooze = WeatherIntelligence.calculateSmartSnooze(effectiveWeather, settings.smartSnoozeMode)
        val volumeProfile = WeatherWakeupVolumeService.calculateProportionalVolumeProfile(
            weather = effectiveWeather,
            weatherVolumeEnabled = settings.weatherVolumeEnabled,
            scalingBasis = settings.volumeScalingBasis,
            gentlenessBias = settings.gentlenessBias,
            durationSeconds = settings.defaultDurationSeconds
        )
        val batterySaver = BatterySaverPolicy.evaluate(
            batterySaverEnabled = settings.ambientBatterySaverEnabled,
            batteryStatus = inter.batteryStatus,
            userAmbientDimLevel = settings.ambientDimLevel,
            userAmbientShowSeconds = settings.ambientShowSeconds,
            isAmbientModeActive = inter.isAmbientModeActive,
            isSimulatedUnplugged = inter.testUnpluggedOverride
        )

        ShacharUiState(
            nowMillis = now,
            alarms = alarms,
            settings = settings,
            weather = effectiveWeather,
            isWeatherLoading = wz.isWeatherLoading,
            weatherError = wz.weatherError,
            smartSnooze = smartSnooze,
            volumeProfile = volumeProfile,
            zmanimDayOffset = wz.zmanimDayOffset,
            dailyZmanim = wz.displayZmanim,
            todayZmanim = wz.todayZmanim,
            isZmanimSyncing = wz.isZmanimSyncing,
            myZmanimPostalQuery = wz.postalQuery,
            previewingSoundId = inter.previewingSoundId,
            ringState = inter.ringState,
            citySearchResults = inter.citySearchResults,
            isSearchingCities = inter.isSearchingCities,
            statusBanner = inter.statusBanner,
            customRingtones = inter.customRingtones,
            offlineZmanimPacks = wz.offlinePacks,
            isDownloadingOfflinePack = wz.isDownloadingOfflinePack,
            offlineDownloadProgress = wz.offlineDownloadProgress,
            nightlight = inter.nightlight,
            isNightlightOpen = inter.isNightlightOpen,
            batterySaver = batterySaver,
            testWeatherOverride = inter.testWeatherOverride,
            diagnosticChecks = inter.diagnosticChecks,
            isRunningDiagnostics = inter.isRunningDiagnostics,
            delayedTestCountdownSeconds = inter.delayedTestCountdownSeconds
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ShacharUiState()
    )

    init {
        // Real-time Android charging & battery level monitor
        viewModelScope.launch {
            BatteryMonitor.observeBatteryStatus(appContext).collect { status ->
                _batteryStatus.value = status
            }
        }

        // Adaptive clock tick cadence (1s normally, 10s when unplugged in Ambient Display Battery Saver)
        viewModelScope.launch {
            uiState
                .map { it.batterySaver.clockTickIntervalMillis }
                .distinctUntilChanged()
                .collectLatest { tickMs ->
                    while (isActive) {
                        _nowMillis.value = System.currentTimeMillis()
                        delay(tickMs)
                    }
                }
        }

        // Initial seed + immediate weather & zmanim sync
        viewModelScope.launch {
            alarmRepository.seedStarterAlarmsIfEmpty()
            val settings = preferencesRepository.getSettingsOnce()
            preferencesRepository.getCachedWeather()?.let { _liveWeather.value = it }
            refreshWeather(settings.location)
            syncMyZmanim(
                locationOverride = settings.location,
                dayOffsetOverride = 0,
                proxyUrlOverride = settings.myZmanimProxyUrl
            )
        }

        // Adaptive periodic Weather API refresh loop (15m plugged in -> 60m / 120m unplugged)
        viewModelScope.launch {
            uiState
                .map { it.batterySaver.weatherRefreshIntervalMillis }
                .distinctUntilChanged()
                .collectLatest { intervalMs ->
                    while (isActive) {
                        delay(intervalMs)
                        refreshWeather()
                    }
                }
        }

        // Adaptive periodic Zmanim API sync loop (3h plugged in -> 12h / 24h unplugged)
        viewModelScope.launch {
            uiState
                .map { it.batterySaver.zmanimRefreshIntervalMillis }
                .distinctUntilChanged()
                .collectLatest { intervalMs ->
                    while (isActive) {
                        delay(intervalMs)
                        syncMyZmanim(announce = false)
                    }
                }
        }
    }

    private fun applyTestWeatherOverride(
        live: WeatherSnapshot?,
        override: WeatherConditionCategory?,
        location: GeoLocation
    ): WeatherSnapshot? {
        if (override == null) return live
        val (wmo, tempC, wind, precip, clouds) = when (override) {
            WeatherConditionCategory.CLEAR -> listOf(0, 22.0, 5.0, 0.0, 5)
            WeatherConditionCategory.RAIN -> listOf(63, 13.0, 22.0, 4.2, 88)
            WeatherConditionCategory.THUNDERSTORM -> listOf(95, 11.0, 42.0, 12.0, 98)
            WeatherConditionCategory.SNOW -> listOf(73, -2.0, 10.0, 2.5, 92)
            else -> listOf(2, 18.0, 9.0, 0.0, 40)
        }
        return WeatherSnapshot(
            locationName = "${location.name} (Test Mode)",
            temperatureC = tempC as Double,
            apparentTemperatureC = tempC,
            humidityPercent = 72,
            windSpeedKmh = wind as Double,
            precipitationMm = precip as Double,
            cloudCoverPercent = clouds as Int,
            weatherCode = wmo as Int,
            isDay = true,
            fetchedAtMillis = System.currentTimeMillis(),
            isFallbackCache = false
        )
    }

    // --- Multi-Provider Zmanim (Hebcal, Chabad.org, MyZmanim) + Offline Downloader ---
    fun setZmanimProvider(provider: ZmanimProvider) {
        viewModelScope.launch {
            preferencesRepository.setZmanimProvider(provider)
            syncMyZmanim(providerOverride = provider, preferOfflineCache = true, announce = true)
        }
    }

    fun downloadOfflineZmanimPack(provider: ZmanimProvider, daysCount: Int = 30) {
        offlineDownloadJob?.cancel()
        offlineDownloadJob = viewModelScope.launch {
            val settings = preferencesRepository.getSettingsOnce()
            _isDownloadingOfflinePack.value = true
            _offlineDownloadProgress.value = 0 to daysCount
            val result = zmanimRepository.downloadOfflinePack(
                location = settings.location,
                provider = provider,
                daysCount = daysCount,
                proxyBaseUrl = settings.myZmanimProxyUrl,
                postalQuery = _myZmanimPostalQuery.value.takeIf { it.isNotBlank() },
                onProgress = { done, total ->
                    _offlineDownloadProgress.value = done to total
                }
            )
            _isDownloadingOfflinePack.value = false
            _offlineDownloadProgress.value = null

            result.onSuccess { savedDays ->
                preferencesRepository.setZmanimProvider(provider)
                syncMyZmanim(providerOverride = provider, preferOfflineCache = true, announce = false)
                showBanner("Saved $savedDays days of ${provider.label} Zmanim for offline use")
            }.onFailure { err ->
                showBanner(err.message ?: "Could not download offline ${provider.label} Zmanim")
            }
        }
    }

    fun clearOfflineZmanimPack(provider: ZmanimProvider) {
        viewModelScope.launch {
            val loc = preferencesRepository.getSettingsOnce().location
            zmanimRepository.clearOfflinePack(loc, provider)
            showBanner("Cleared offline ${provider.label} cache for ${loc.name.substringBefore(",")}")
        }
    }

    fun saveMyZmanimProxyUrl(rawUrl: String) {
        viewModelScope.launch {
            val cleaned = rawUrl.trim()
            if (cleaned.isEmpty()) {
                preferencesRepository.setMyZmanimProxyUrl("")
                syncMyZmanim(proxyUrlOverride = "", preferOfflineCache = false, announce = true)
                return@launch
            }
            val validated = zmanimRepository.validateProxyUrl(cleaned)
            validated.onSuccess {
                preferencesRepository.setMyZmanimProxyUrl(cleaned)
                preferencesRepository.setZmanimProvider(ZmanimProvider.MYZMANIM)
                syncMyZmanim(
                    providerOverride = ZmanimProvider.MYZMANIM,
                    proxyUrlOverride = cleaned,
                    preferOfflineCache = false,
                    announce = true
                )
            }.onFailure { err ->
                showBanner(err.message ?: "Enter a valid HTTPS proxy URL")
            }
        }
    }

    fun syncMyZmanim(
        locationOverride: GeoLocation? = null,
        dayOffsetOverride: Int? = null,
        postalQueryOverride: String? = null,
        proxyUrlOverride: String? = null,
        providerOverride: ZmanimProvider? = null,
        preferOfflineCache: Boolean = true,
        announce: Boolean = false
    ) {
        zmanimSyncJob?.cancel()
        zmanimSyncJob = viewModelScope.launch {
            val settings = preferencesRepository.getSettingsOnce()
            val loc = locationOverride ?: settings.location
            val offset = dayOffsetOverride ?: _zmanimDayOffset.value
            val postal = postalQueryOverride ?: _myZmanimPostalQuery.value.takeIf { it.isNotBlank() }
            val proxyUrl = proxyUrlOverride ?: settings.myZmanimProxyUrl
            val provider = providerOverride ?: settings.zmanimProvider

            _isZmanimSyncing.value = true
            val fetchedDisplay = zmanimRepository.fetchZmanim(
                location = loc,
                provider = provider,
                proxyBaseUrl = proxyUrl,
                dayOffset = offset,
                postalQuery = postal,
                preferOfflineCache = preferOfflineCache
            )
            _displayZmanim.value = fetchedDisplay
            if (offset == 0) {
                _todayZmanim.value = fetchedDisplay
            } else {
                _todayZmanim.value = zmanimRepository.fetchZmanim(
                    location = loc,
                    provider = provider,
                    proxyBaseUrl = proxyUrl,
                    dayOffset = 0,
                    postalQuery = postal,
                    preferOfflineCache = preferOfflineCache
                )
            }
            _isZmanimSyncing.value = false

            if (announce) {
                showBanner(fetchedDisplay.sourceStatusMessage)
            }
        }
    }

    fun importMyZmanimByPostal(postalCode: String) {
        val cleaned = postalCode.trim()
        _myZmanimPostalQuery.value = cleaned
        viewModelScope.launch {
            preferencesRepository.setZmanimProvider(ZmanimProvider.MYZMANIM)
            syncMyZmanim(
                providerOverride = ZmanimProvider.MYZMANIM,
                postalQueryOverride = cleaned.takeIf { it.isNotEmpty() },
                preferOfflineCache = false,
                announce = true
            )
        }
    }

    // --- On-Screen Zmanim Display Customization ---
    fun setShowAutoNextZman(show: Boolean) {
        viewModelScope.launch { preferencesRepository.setShowAutoNextZman(show) }
    }

    fun togglePinnedZmanKey(key: String) {
        viewModelScope.launch { preferencesRepository.togglePinnedZmanKey(key) }
    }

    fun applyPinnedZmanPreset(keys: Set<String>, showAutoNext: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setPinnedZmanKeys(keys)
            preferencesRepository.setShowAutoNextZman(showAutoNext)
        }
    }

    // --- Live Weather & Location ---
    fun refreshWeather(locationOverride: GeoLocation? = null) {
        viewModelScope.launch {
            val settings = uiState.value.settings
            val loc = locationOverride ?: settings.location
            _isWeatherLoading.value = true
            _weatherError.value = null
            val resolution = weatherVolumeService.resolveWakeupVolume(
                location = loc,
                weatherVolumeEnabled = settings.weatherVolumeEnabled,
                scalingBasis = settings.volumeScalingBasis,
                gentlenessBias = settings.gentlenessBias,
                durationSeconds = settings.defaultDurationSeconds,
                fetchTimeoutMillis = 10_000L,
                alwaysFetchWeather = true
            )
            if (resolution.weather != null) {
                _liveWeather.value = resolution.weather
                _weatherError.value = null
            } else {
                _weatherError.value = "Unable to fetch live weather"
            }
            _isWeatherLoading.value = false
        }
    }

    fun selectLocation(location: GeoLocation) {
        viewModelScope.launch {
            preferencesRepository.setLocation(location)
            _citySearchResults.value = emptyList()
            _myZmanimPostalQuery.value = ""
            refreshWeather(location)
            syncMyZmanim(locationOverride = location, dayOffsetOverride = _zmanimDayOffset.value)
            showBanner("Location updated to ${location.name}")
        }
    }

    fun searchCities(query: String) {
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _citySearchResults.value = emptyList()
            _isSearchingCities.value = false
            return
        }
        searchJob = viewModelScope.launch {
            delay(320L)
            _isSearchingCities.value = true
            val results = weatherRepository.searchCities(query)
            _citySearchResults.value = results
            _isSearchingCities.value = false
        }
    }

    @SuppressLint("MissingPermission")
    fun detectCoarseLocation() {
        val fusedClient = LocationServices.getFusedLocationProviderClient(appContext)
        val cts = CancellationTokenSource()
        _isWeatherLoading.value = true
        fusedClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    viewModelScope.launch {
                        val resolvedName = reverseGeocodeCity(loc.latitude, loc.longitude)
                            ?: String.format(Locale.US, "%.2f°, %.2f°", loc.latitude, loc.longitude)
                        val geo = GeoLocation(resolvedName, loc.latitude, loc.longitude)
                        preferencesRepository.setLocation(geo)
                        _myZmanimPostalQuery.value = ""
                        refreshWeather(geo)
                        syncMyZmanim(locationOverride = geo, dayOffsetOverride = _zmanimDayOffset.value)
                        showBanner("Using your location: $resolvedName")
                    }
                } else {
                    _isWeatherLoading.value = false
                    showBanner("Location unavailable — choose a city below")
                }
            }
            .addOnFailureListener {
                _isWeatherLoading.value = false
                showBanner("Could not read GPS — select a city manually")
            }
    }

    private suspend fun reverseGeocodeCity(lat: Double, lon: Double): String? =
        withContext(Dispatchers.IO) {
            try {
                if (!Geocoder.isPresent()) return@withContext null
                val geocoder = Geocoder(appContext, Locale.getDefault())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    var resultName: String? = null
                    val latch = java.util.concurrent.CountDownLatch(1)
                    geocoder.getFromLocation(lat, lon, 1) { addresses ->
                        val addr = addresses.firstOrNull()
                        resultName = listOfNotNull(addr?.locality ?: addr?.subAdminArea, addr?.countryName)
                            .joinToString(", ")
                            .ifBlank { null }
                        latch.countDown()
                    }
                    latch.await(2, java.util.concurrent.TimeUnit.SECONDS)
                    resultName
                } else {
                    @Suppress("DEPRECATION")
                    val addr = geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
                    listOfNotNull(addr?.locality ?: addr?.subAdminArea, addr?.countryName)
                        .joinToString(", ")
                        .ifBlank { null }
                }
            } catch (_: Throwable) {
                null
            }
        }

    // --- Test Mode Diagnostics & Simulator ---
    fun setTestWeatherOverride(category: WeatherConditionCategory?) {
        _testWeatherOverride.value = category
        showBanner(
            if (category == null) "Restored live weather data"
            else "Test Mode: Simulating ${category.label}"
        )
    }

    fun startDelayedAlarmTest(delaySeconds: Int = 5) {
        delayedTestJob?.cancel()
        delayedTestJob = viewModelScope.launch {
            for (sec in delaySeconds downTo 1) {
                _delayedTestCountdownSeconds.value = sec
                delay(1_000L)
            }
            _delayedTestCountdownSeconds.value = null
            triggerTestAlarm(
                uiState.value.alarms.firstOrNull { it.isEnabled }
                    ?: AlarmEntity(
                        id = 998,
                        hour = 7,
                        minute = 0,
                        label = "Test Mode Delayed Alarm",
                        durationSeconds = uiState.value.settings.defaultDurationSeconds,
                        soundId = NaturalSound.DAWN_SONGBIRDS.id
                    )
            )
        }
        showBanner("Test alarm armed — ringing in ${delaySeconds}s")
    }

    fun cancelDelayedAlarmTest() {
        delayedTestJob?.cancel()
        delayedTestJob = null
        _delayedTestCountdownSeconds.value = null
        showBanner("Cancelled 5s test alarm")
    }

    fun runSystemDiagnostics() {
        if (_isRunningDiagnostics.value) return
        viewModelScope.launch {
            _isRunningDiagnostics.value = true
            val checks = mutableListOf(
                DiagnosticCheckItem("timer", "10s Default Ring & Auto-Fade", "Checking default duration...", DiagnosticStatus.RUNNING),
                DiagnosticCheckItem("audio", "Natural Soundscape Synthesizer", "Checking Weather & Animal DSP...", DiagnosticStatus.RUNNING),
                DiagnosticCheckItem("weather", "Live Weather Feed (Open-Meteo)", "Querying forecast API...", DiagnosticStatus.RUNNING),
                DiagnosticCheckItem("intelligence", "Smart Snooze & Volume Ramp Math", "Validating weather adaptation...", DiagnosticStatus.RUNNING),
                DiagnosticCheckItem("myzmanim", "MyZmanim Import & Solar Fallback", "Testing MyZmanim endpoint...", DiagnosticStatus.RUNNING),
                DiagnosticCheckItem("nightlight", "Bedside Nightlight & Sleep Timer", "Checking presets & brightness range...", DiagnosticStatus.RUNNING),
                DiagnosticCheckItem("battery_saver", "Night Battery Saver (Unplugged)", "Checking dimming & API intervals...", DiagnosticStatus.RUNNING)
            )
            _diagnosticChecks.value = checks.toList()

            fun updateCheck(id: String, status: DiagnosticStatus, detail: String) {
                val idx = checks.indexOfFirst { it.id == id }
                if (idx >= 0) {
                    checks[idx] = checks[idx].copy(status = status, detail = detail)
                    _diagnosticChecks.value = checks.toList()
                }
            }

            // 1. Default 10s & custom duration range
            delay(180L)
            val dur = uiState.value.settings.defaultDurationSeconds
            updateCheck(
                "timer",
                if (dur in AlarmEntity.MIN_DURATION_SECONDS..AlarmEntity.MAX_DURATION_SECONDS) DiagnosticStatus.PASSED else DiagnosticStatus.FAILED,
                "Active default is ${TimeFormatters.formatDurationCompact(dur)} (supports 1s–10m custom durations)."
            )

            // 2. Natural Soundscapes
            delay(180L)
            val weatherSounds = NaturalSound.entries.count { it.category.name == "WEATHER" }
            val animalSounds = NaturalSound.entries.count { it.category.name == "ANIMALS" }
            updateCheck(
                "audio",
                DiagnosticStatus.PASSED,
                "$weatherSounds Weather + $animalSounds Animal soundscapes ready on AudioTrack PCM synth."
            )

            // 3. Live Open-Meteo Weather
            val loc = uiState.value.settings.location
            val weatherRes = weatherRepository.fetchLiveWeather(loc)
            weatherRes.onSuccess { snap ->
                _liveWeather.value = snap
                updateCheck(
                    "weather",
                    if (snap.isFallbackCache) DiagnosticStatus.WARNING else DiagnosticStatus.PASSED,
                    if (snap.isFallbackCache) "Using cached weather (${snap.temperatureC.roundToInt()}°C · ${snap.category.label})."
                    else "Live: ${snap.temperatureC.roundToInt()}°C, ${snap.category.label}, wind ${snap.windSpeedKmh.roundToInt()} km/h."
                )
            }.onFailure { err ->
                updateCheck(
                    "weather",
                    DiagnosticStatus.WARNING,
                    "Offline (${err.javaClass.simpleName}) — Smart Snooze & Volume fallback active."
                )
            }

            // 4. Proportional Temperature & Rain Intensity Volume Scaling + Smart Snooze Math
            delay(150L)
            val clearSnap = applyTestWeatherOverride(null, WeatherConditionCategory.CLEAR, loc)
            val stormSnap = applyTestWeatherOverride(null, WeatherConditionCategory.THUNDERSTORM, loc)
            val snowSnap = applyTestWeatherOverride(null, WeatherConditionCategory.SNOW, loc)
            val clearSnooze = WeatherIntelligence.calculateSmartSnooze(clearSnap, SmartSnoozeMode.COZY_WEATHER)
            val stormSnooze = WeatherIntelligence.calculateSmartSnooze(stormSnap, SmartSnoozeMode.COZY_WEATHER)
            val warmTempVol = WeatherWakeupVolumeService.calculateProportionalVolumeProfile(
                weather = clearSnap,
                weatherVolumeEnabled = true,
                scalingBasis = VolumeScalingBasis.TEMPERATURE
            )
            val coldTempVol = WeatherWakeupVolumeService.calculateProportionalVolumeProfile(
                weather = snowSnap,
                weatherVolumeEnabled = true,
                scalingBasis = VolumeScalingBasis.TEMPERATURE
            )
            val dryRainVol = WeatherWakeupVolumeService.calculateProportionalVolumeProfile(
                weather = clearSnap,
                weatherVolumeEnabled = true,
                scalingBasis = VolumeScalingBasis.RAIN_INTENSITY
            )
            val heavyRainVol = WeatherWakeupVolumeService.calculateProportionalVolumeProfile(
                weather = stormSnap,
                weatherVolumeEnabled = true,
                scalingBasis = VolumeScalingBasis.RAIN_INTENSITY
            )
            val adaptiveOk = stormSnooze.minutes > clearSnooze.minutes &&
                coldTempVol.peakVolume > warmTempVol.peakVolume &&
                heavyRainVol.peakVolume > dryRainVol.peakVolume
            updateCheck(
                "intelligence",
                if (adaptiveOk) DiagnosticStatus.PASSED else DiagnosticStatus.FAILED,
                "Temp: 22°C (${warmTempVol.peakPercent}%) → -2°C (${coldTempVol.peakPercent}%) · Rain: 0→12 mm/h (${dryRainVol.peakPercent}%→${heavyRainVol.peakPercent}%)."
            )

            // 5. Zmanim Source (Hebcal / Chabad.org / MyZmanim) & Offline Pack Verification
            val latestSettings = preferencesRepository.getSettingsOnce()
            val zmanimResult = zmanimRepository.fetchZmanim(
                location = loc,
                provider = latestSettings.zmanimProvider,
                proxyBaseUrl = latestSettings.myZmanimProxyUrl,
                dayOffset = 0,
                postalQuery = _myZmanimPostalQuery.value.takeIf { it.isNotBlank() },
                preferOfflineCache = true
            )
            _displayZmanim.value = zmanimResult
            _todayZmanim.value = zmanimResult
            val zmanimStatus = when (zmanimResult.sourceType) {
                ZmanimSourceType.MYZMANIM_LIVE,
                ZmanimSourceType.HEBCAL_LIVE,
                ZmanimSourceType.CHABAD_BAAL_HATANYA,
                ZmanimSourceType.OFFLINE_DOWNLOAD -> DiagnosticStatus.PASSED
                ZmanimSourceType.LOCAL_SOLAR_FALLBACK -> DiagnosticStatus.WARNING
            }
            updateCheck(
                "myzmanim",
                zmanimStatus,
                "${zmanimResult.sourceStatusMessage} (${zmanimResult.items.size} zmanim)."
            )

            // 6. Nightlight Readiness
            delay(140L)
            val nl = _nightlight.value
            updateCheck(
                "nightlight",
                DiagnosticStatus.PASSED,
                "${NightlightPreset.entries.size} circadian presets ready · Brightness ${(nl.brightness * 100).roundToInt()}% · Timer ${if (nl.timerMinutes == 0) "Off" else "${nl.timerMinutes}m"}."
            )

            // 7. Bedside Battery Saver Policy (Plugged vs Unplugged)
            delay(120L)
            val pluggedEval = BatterySaverPolicy.evaluate(
                batterySaverEnabled = true,
                batteryStatus = BatteryStatus(isPluggedIn = true, batteryPercent = 85),
                userAmbientDimLevel = 0.20f,
                userAmbientShowSeconds = true,
                isAmbientModeActive = true
            )
            val unpluggedEval = BatterySaverPolicy.evaluate(
                batterySaverEnabled = true,
                batteryStatus = BatteryStatus(isPluggedIn = false, batteryPercent = 68),
                userAmbientDimLevel = 0.20f,
                userAmbientShowSeconds = true,
                isAmbientModeActive = true
            )
            val saverOk = !pluggedEval.isActive &&
                unpluggedEval.isActive &&
                unpluggedEval.windowScreenBrightness in 0.01f..0.10f &&
                unpluggedEval.weatherRefreshIntervalMillis > pluggedEval.weatherRefreshIntervalMillis &&
                unpluggedEval.zmanimRefreshIntervalMillis > pluggedEval.zmanimRefreshIntervalMillis
            updateCheck(
                "battery_saver",
                if (saverOk) DiagnosticStatus.PASSED else DiagnosticStatus.FAILED,
                "Unplugged dims to ${unpluggedEval.brightnessBadgeLabel} & slows sync (${pluggedEval.weatherIntervalLabel}→${unpluggedEval.weatherIntervalLabel} weather, ${pluggedEval.zmanimIntervalLabel}→${unpluggedEval.zmanimIntervalLabel} zmanim)."
            )

            _isRunningDiagnostics.value = false
        }
    }

    // --- Nightlight Controls ---
    fun openNightlight() {
        stopPreviewSound()
        _isNightlightOpen.value = true
        val current = _nightlight.value
        if (current.timerMinutes > 0) {
            startNightlightTimer(current.timerMinutes)
        }
        current.ambientLullabySound?.let { startNightlightLullaby(it) }
    }

    fun closeNightlight() {
        _isNightlightOpen.value = false
        nightlightTimerJob?.cancel()
        nightlightTimerJob = null
        nightlightSoundEngine.stop()
        _nightlight.value = _nightlight.value.copy(remainingTimerSeconds = null)
    }

    fun setNightlightPreset(preset: NightlightPreset) {
        _nightlight.value = _nightlight.value.copy(preset = preset)
    }

    fun setNightlightBrightness(brightness: Float) {
        _nightlight.value = _nightlight.value.copy(brightness = brightness.coerceIn(0.08f, 1.0f))
    }

    fun setNightlightBreathing(enabled: Boolean) {
        _nightlight.value = _nightlight.value.copy(breathingEnabled = enabled)
    }

    fun setNightlightMiniClock(show: Boolean) {
        _nightlight.value = _nightlight.value.copy(showMiniClock = show)
    }

    fun setNightlightTimerMinutes(minutes: Int) {
        _nightlight.value = _nightlight.value.copy(timerMinutes = minutes)
        if (minutes <= 0) {
            nightlightTimerJob?.cancel()
            nightlightTimerJob = null
            _nightlight.value = _nightlight.value.copy(remainingTimerSeconds = null)
        } else if (_isNightlightOpen.value) {
            startNightlightTimer(minutes)
        }
    }

    fun setNightlightLullaby(sound: NaturalSound?) {
        _nightlight.value = _nightlight.value.copy(ambientLullabySound = sound)
        if (sound == null) {
            nightlightSoundEngine.stop()
        } else if (_isNightlightOpen.value) {
            startNightlightLullaby(sound)
        }
    }

    private fun startNightlightTimer(minutes: Int) {
        nightlightTimerJob?.cancel()
        nightlightTimerJob = viewModelScope.launch {
            var remaining = minutes * 60
            while (isActive && remaining > 0) {
                _nightlight.value = _nightlight.value.copy(remainingTimerSeconds = remaining)
                delay(1_000L)
                remaining--
            }
            if (isActive) {
                closeNightlight()
                showBanner("Nightlight sleep timer finished")
            }
        }
    }

    private fun startNightlightLullaby(sound: NaturalSound) {
        nightlightSoundEngine.stop()
        val durationSec = (_nightlight.value.timerMinutes.takeIf { it > 0 } ?: 60) * 60
        nightlightSoundEngine.play(
            sound = sound,
            durationSeconds = durationSec,
            isAlarmStream = false,
            volumeAtSecond = { elapsed ->
                val fadeIn = (elapsed / 2.5f).coerceIn(0.05f, 1f)
                0.28f * fadeIn
            }
        )
    }

    // --- Custom Music Ringtone Management (Zero-Permission SAF) ---
    fun importCustomRingtone(uri: Uri) {
        viewModelScope.launch {
            val result = customRingtoneRepository.importAudioUri(uri)
            result.onSuccess { added ->
                showBanner("Added custom ringtone: \"${added.title}\"")
            }.onFailure { err ->
                showBanner(err.message ?: "Could not import audio file")
            }
        }
    }

    fun deleteCustomRingtone(ringtone: CustomRingtoneEntity) {
        viewModelScope.launch {
            if (_previewingSoundId.value == ringtone.id) {
                stopPreviewSound()
            }
            customRingtoneRepository.deleteRingtone(ringtone)
            showBanner("Removed ringtone \"${ringtone.title}\"")
        }
    }

    fun togglePreviewCustomRingtone(ringtone: CustomRingtoneEntity) {
        if (_previewingSoundId.value == ringtone.id) {
            stopPreviewSound()
            return
        }
        stopPreviewSound()
        _previewingSoundId.value = ringtone.id
        val profile = uiState.value.volumeProfile
        previewSoundEngine.playCustomAudio(
            filePath = ringtone.filePath,
            durationSeconds = 8,
            isAlarmStream = false,
            volumeAtSecond = { elapsed ->
                WeatherIntelligence.volumeAtSecond(
                    elapsedSeconds = elapsed,
                    totalSeconds = 8f,
                    profile = profile.copy(rampSeconds = 1.4f)
                )
            },
            onComplete = {
                _previewingSoundId.value = null
            }
        )
    }

    // --- Alarm CRUD, Quick Alarms + Scheduling ---
    fun saveAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            val safeAlarm = alarm.copy(
                durationSeconds = alarm.durationSeconds.coerceIn(
                    AlarmEntity.MIN_DURATION_SECONDS,
                    AlarmEntity.MAX_DURATION_SECONDS
                )
            )
            val savedId = if (safeAlarm.id == 0) {
                alarmRepository.saveAlarm(safeAlarm).toInt()
            } else {
                alarmRepository.updateAlarm(safeAlarm)
                safeAlarm.id
            }
            val finalAlarm = safeAlarm.copy(id = savedId)
            AlarmScheduler.scheduleAlarm(appContext, finalAlarm)
            val soundName = uiState.value.resolveSoundTitle(finalAlarm.soundId)
            showBanner("Saved ${TimeFormatters.formatDurationCompact(finalAlarm.durationSeconds)} alarm · $soundName")
        }
    }

    fun createQuickAlarm(
        minutesFromNow: Int,
        label: String? = null,
        durationSeconds: Int? = null,
        soundId: String? = null
    ) {
        viewModelScope.launch {
            val safeMins = minutesFromNow.coerceIn(1, 720)
            val targetCal = Calendar.getInstance().apply {
                add(Calendar.MINUTE, safeMins)
            }
            val settings = uiState.value.settings
            val dur = (durationSeconds ?: settings.defaultDurationSeconds).coerceIn(
                AlarmEntity.MIN_DURATION_SECONDS,
                AlarmEntity.MAX_DURATION_SECONDS
            )
            val chosenSoundId = soundId ?: NaturalSound.DAWN_SONGBIRDS.id
            val resolvedLabel = label?.trim()?.takeIf { it.isNotEmpty() } ?: "Quick Alarm (+${safeMins}m)"

            val quickAlarm = AlarmEntity(
                hour = targetCal.get(Calendar.HOUR_OF_DAY),
                minute = targetCal.get(Calendar.MINUTE),
                label = resolvedLabel,
                isEnabled = true,
                durationSeconds = dur,
                soundId = chosenSoundId,
                smartSnoozeEnabled = true,
                weatherVolumeEnabled = settings.weatherVolumeEnabled,
                vibrateEnabled = true,
                repeatDaysMask = 0 // One-shot quick alarm
            )
            val id = alarmRepository.saveAlarm(quickAlarm).toInt()
            val scheduled = quickAlarm.copy(id = id)
            AlarmScheduler.scheduleAlarm(appContext, scheduled)
            val (timeStr, amPm) = TimeFormatters.formatClockTime(
                scheduled.hour,
                scheduled.minute,
                settings.use24HourClock
            )
            val formattedClock = if (amPm.isNotEmpty()) "$timeStr $amPm" else timeStr
            showBanner("Quick alarm set for $formattedClock (+${safeMins}m · ${TimeFormatters.formatDurationCompact(dur)})")
        }
    }

    fun toggleAlarm(alarm: AlarmEntity, enabled: Boolean) {
        viewModelScope.launch {
            alarmRepository.setEnabled(alarm.id, enabled)
            val updated = alarm.copy(isEnabled = enabled)
            if (enabled) {
                AlarmScheduler.scheduleAlarm(appContext, updated)
                val soundName = uiState.value.resolveSoundTitle(updated.soundId)
                showBanner("Alarm armed (${TimeFormatters.formatDurationCompact(updated.durationSeconds)} · $soundName)")
            } else {
                AlarmScheduler.cancelAlarm(appContext, alarm.id)
            }
        }
    }

    fun deleteAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            AlarmScheduler.cancelAlarm(appContext, alarm.id)
            alarmRepository.deleteAlarm(alarm.id)
            showBanner("Deleted alarm \"${alarm.label}\"")
        }
    }

    fun createAlarmForZman(zman: ZmanItem, minutesBefore: Int = 15) {
        viewModelScope.launch {
            val targetMillis = zman.timeMillis - minutesBefore * 60_000L
            val cal = Calendar.getInstance().apply { timeInMillis = targetMillis }
            val defaultDur = uiState.value.settings.defaultDurationSeconds
            val alarm = AlarmEntity(
                hour = cal.get(Calendar.HOUR_OF_DAY),
                minute = cal.get(Calendar.MINUTE),
                label = if (minutesBefore > 0) "${zman.title} (-${minutesBefore}m)" else zman.title,
                isEnabled = true,
                durationSeconds = defaultDur,
                soundId = NaturalSound.DAWN_SONGBIRDS.id,
                smartSnoozeEnabled = true,
                weatherVolumeEnabled = true,
                linkedZmanKey = zman.key
            )
            val id = alarmRepository.saveAlarm(alarm).toInt()
            AlarmScheduler.scheduleAlarm(appContext, alarm.copy(id = id))
            showBanner("Set ${TimeFormatters.formatDurationCompact(defaultDur)} alarm for ${zman.title}")
        }
    }

    // --- Sound Preview ---
    fun togglePreviewSound(sound: NaturalSound) {
        if (_previewingSoundId.value == sound.id) {
            stopPreviewSound()
            return
        }
        stopPreviewSound()
        _previewingSoundId.value = sound.id
        val profile = uiState.value.volumeProfile
        previewSoundEngine.play(
            sound = sound,
            durationSeconds = 6,
            isAlarmStream = false,
            volumeAtSecond = { elapsed ->
                WeatherIntelligence.volumeAtSecond(
                    elapsedSeconds = elapsed,
                    totalSeconds = 6f,
                    profile = profile.copy(rampSeconds = 1.4f)
                )
            },
            onComplete = {
                _previewingSoundId.value = null
            }
        )
    }

    fun stopPreviewSound() {
        previewSoundEngine.stop()
        _previewingSoundId.value = null
    }

    // --- Immediate Gentle Wakeup Test Experience (Natural Sound or Custom Music) ---
    fun triggerTestAlarm(alarm: AlarmEntity? = null) {
        stopPreviewSound()
        testAlarmEngine.stop()
        if (_isNightlightOpen.value) {
            nightlightSoundEngine.stop()
        }

        val state = uiState.value
        val soundId = alarm?.soundId ?: NaturalSound.DAWN_SONGBIRDS.id
        val fallbackSound = NaturalSound.fromId(soundId)
        val customRingtone = if (soundId.startsWith(AlarmEntity.CUSTOM_SOUND_PREFIX)) {
            state.customRingtones.firstOrNull { it.id == soundId }
        } else {
            null
        }
        val soundTitle = customRingtone?.title ?: fallbackSound.title
        val durationSec = (alarm?.durationSeconds ?: state.settings.defaultDurationSeconds).coerceIn(
            AlarmEntity.MIN_DURATION_SECONDS,
            AlarmEntity.MAX_DURATION_SECONDS
        )
        val label = alarm?.label ?: "${TimeFormatters.formatDurationCompact(durationSec)} Gentle Wakeup"
        val useWeatherVol = (alarm?.weatherVolumeEnabled ?: true) && state.settings.weatherVolumeEnabled
        val profile = WeatherWakeupVolumeService.calculateProportionalVolumeProfile(
            weather = state.weather,
            weatherVolumeEnabled = useWeatherVol,
            scalingBasis = state.settings.volumeScalingBasis,
            gentlenessBias = state.settings.gentlenessBias,
            durationSeconds = durationSec
        )
        val snooze = state.smartSnooze
        val weatherSummary = state.weather?.let {
            "${it.category.label} · ${profile.adjustmentSummary}"
        } ?: profile.adjustmentSummary

        AlarmRingStateHolder.update(
            ActiveAlarmRingState(
                alarmId = alarm?.id ?: 999,
                label = label,
                soundId = soundId,
                sound = fallbackSound,
                soundTitle = soundTitle,
                isCustomRingtone = customRingtone != null,
                totalDurationSeconds = durationSec,
                remainingSeconds = durationSec,
                currentVolumePercent = profile.startPercent,
                targetPeakVolumePercent = profile.peakPercent,
                smartSnoozeMinutes = snooze.minutes,
                smartSnoozeReason = snooze.rationale,
                weatherSummary = weatherSummary,
                isRinging = true,
                isTestPreview = true
            )
        )

        val volumeCurve: (Float) -> Float = { elapsed ->
            WeatherIntelligence.volumeAtSecond(
                elapsedSeconds = elapsed,
                totalSeconds = durationSec.toFloat(),
                profile = profile
            )
        }
        val onTickCallback: (Float, Float) -> Unit = { elapsed, gain ->
            val remaining = ceil((durationSec - elapsed).toDouble()).toInt().coerceAtLeast(0)
            val cur = AlarmRingStateHolder.ringState.value
            if (cur.isRinging) {
                AlarmRingStateHolder.update(
                    cur.copy(
                        remainingSeconds = remaining,
                        currentVolumePercent = (gain * 100f).roundToInt()
                    )
                )
            }
        }
        val onCompleteCallback: () -> Unit = {
            AlarmRingStateHolder.clear()
            showBanner("Alarm auto-silenced gently after ${TimeFormatters.formatDurationCompact(durationSec)}")
        }

        if (customRingtone != null) {
            testAlarmEngine.playCustomAudio(
                filePath = customRingtone.filePath,
                durationSeconds = durationSec,
                isAlarmStream = false,
                volumeAtSecond = volumeCurve,
                onTick = onTickCallback,
                onComplete = onCompleteCallback
            )
        } else {
            testAlarmEngine.play(
                sound = fallbackSound,
                durationSeconds = durationSec,
                isAlarmStream = false,
                volumeAtSecond = volumeCurve,
                onTick = onTickCallback,
                onComplete = onCompleteCallback
            )
        }
    }

    fun dismissActiveAlarm() {
        testAlarmEngine.stop()
        AlarmRingStateHolder.clear()
        try {
            appContext.startService(
                Intent(appContext, AlarmRingService::class.java).apply {
                    action = AlarmRingService.ACTION_DISMISS
                }
            )
        } catch (_: Throwable) {
        }
        showBanner("Good morning — alarm dismissed")
    }

    fun smartSnoozeActiveAlarm() {
        val current = AlarmRingStateHolder.ringState.value
        val snoozeMinutes = current.smartSnoozeMinutes
        testAlarmEngine.stop()
        AlarmRingStateHolder.clear()
        try {
            appContext.startService(
                Intent(appContext, AlarmRingService::class.java).apply {
                    action = AlarmRingService.ACTION_DISMISS
                }
            )
        } catch (_: Throwable) {
        }
        if (current.alarmId != -1) {
            AlarmScheduler.scheduleSmartSnooze(
                context = appContext,
                alarmId = current.alarmId,
                label = current.label,
                soundId = current.soundId,
                durationSeconds = current.totalDurationSeconds,
                snoozeMinutes = snoozeMinutes
            )
        }
        showBanner("Smart Snoozed for $snoozeMinutes min (${uiState.value.smartSnooze.weatherTag})")
    }

    // --- Settings updates ---
    fun setSmartSnoozeMode(mode: SmartSnoozeMode) {
        viewModelScope.launch { preferencesRepository.setSmartSnoozeMode(mode) }
    }

    fun setWeatherVolumeEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setWeatherVolumeEnabled(enabled) }
    }

    fun setVolumeScalingBasis(basis: VolumeScalingBasis) {
        viewModelScope.launch { preferencesRepository.setVolumeScalingBasis(basis) }
    }

    fun setGentlenessBias(bias: Float) {
        viewModelScope.launch { preferencesRepository.setGentlenessBias(bias) }
    }

    fun setDefaultDurationSeconds(seconds: Int) {
        viewModelScope.launch { preferencesRepository.setDefaultDurationSeconds(seconds) }
    }

    fun setUseCelsius(celsius: Boolean) {
        viewModelScope.launch { preferencesRepository.setUseCelsius(celsius) }
    }

    fun setUse24HourClock(use24: Boolean) {
        viewModelScope.launch { preferencesRepository.setUse24HourClock(use24) }
    }

    fun setAmbientThemeStyle(style: AmbientThemeStyle) {
        viewModelScope.launch { preferencesRepository.setAmbientThemeStyle(style) }
    }

    fun setAmbientDimLevel(dim: Float) {
        viewModelScope.launch { preferencesRepository.setAmbientDimLevel(dim) }
    }

    fun setAmbientShowSeconds(show: Boolean) {
        viewModelScope.launch { preferencesRepository.setAmbientShowSeconds(show) }
    }

    fun setOledDriftEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setOledDriftEnabled(enabled) }
    }

    fun setAmbientBatterySaverEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAmbientBatterySaverEnabled(enabled)
            showBanner(
                if (enabled) "Bedside Battery Saver enabled for unplugged nights"
                else "Bedside Battery Saver turned off"
            )
        }
    }

    fun setAmbientModeActive(active: Boolean) {
        _isAmbientModeActive.value = active
        if (active) {
            _nowMillis.value = System.currentTimeMillis()
        }
    }

    fun setTestUnpluggedOverride(simulatedUnplugged: Boolean) {
        _testUnpluggedOverride.value = simulatedUnplugged
        showBanner(
            if (simulatedUnplugged) "Test Mode: Simulating unplugged battery saver"
            else "Restored live charging state"
        )
    }

    fun shiftZmanimDay(delta: Int) {
        val next = (_zmanimDayOffset.value + delta).coerceIn(-30, 90)
        _zmanimDayOffset.value = next
        syncMyZmanim(dayOffsetOverride = next, preferOfflineCache = true)
    }

    fun resetZmanimToday() {
        _zmanimDayOffset.value = 0
        syncMyZmanim(dayOffsetOverride = 0, preferOfflineCache = true)
    }

    private fun showBanner(message: String) {
        bannerJob?.cancel()
        _statusBanner.value = message
        bannerJob = viewModelScope.launch {
            delay(3_600L)
            _statusBanner.value = null
        }
    }

    override fun onCleared() {
        previewSoundEngine.stop()
        testAlarmEngine.stop()
        nightlightSoundEngine.stop()
        super.onCleared()
    }
}
