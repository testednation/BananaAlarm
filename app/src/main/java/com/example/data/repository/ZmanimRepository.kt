package com.example.data.repository

import com.example.data.local.OfflineZmanimDao
import com.example.data.remote.HebcalClient
import com.example.data.remote.MyZmanimProxyClient
import com.example.data.remote.ProxyUrlValidator
import com.example.domain.ZmanimCalculator
import com.example.model.DailyZmanim
import com.example.model.GeoLocation
import com.example.model.OfflineZmanimEntity
import com.example.model.OfflineZmanimPackInfo
import com.example.model.ZmanCategory
import com.example.model.ZmanItem
import com.example.model.ZmanimProvider
import com.example.model.ZmanimSourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

/**
 * Multi-provider Halachic Zmanim repository supporting:
 * 1. Hebcal.com JSON REST API (live + bulk 7/30/90-day offline pack download)
 * 2. Chabad.org (Baal HaTanya / Alter Rebbe calculation + 30/90-day offline pack)
 * 3. MyZmanim (via user's HTTPS backend proxy + multi-day offline pack)
 *
 * Always checks Room offline storage first so downloaded dates work 100% offline.
 */
class ZmanimRepository(
    private val offlineZmanimDao: OfflineZmanimDao? = null
) {

    fun validateProxyUrl(rawUrl: String): Result<String> =
        ProxyUrlValidator.validateAndNormalizeEndpoint(rawUrl)

    fun observeOfflinePacks(location: GeoLocation): Flow<List<OfflineZmanimPackInfo>> {
        val dao = offlineZmanimDao ?: return flowOf(emptyList())
        return dao.observeForLocation(location.coordKeyLat, location.coordKeyLon).map { rows ->
            rows.groupBy { ZmanimProvider.fromId(it.providerId) }
                .map { (provider, entries) ->
                    val sortedDates = entries.map { it.dateIso }.sorted()
                    OfflineZmanimPackInfo(
                        provider = provider,
                        cachedDaysCount = entries.size,
                        firstDateIso = sortedDates.firstOrNull(),
                        lastDateIso = sortedDates.lastOrNull(),
                        downloadedAtMillis = entries.maxOfOrNull { it.downloadedAtMillis } ?: 0L
                    )
                }
                .sortedBy { it.provider.ordinal }
        }
    }

    suspend fun clearOfflinePack(location: GeoLocation, provider: ZmanimProvider) {
        offlineZmanimDao?.clearForProviderAndLocation(
            providerId = provider.id,
            latKey = location.coordKeyLat,
            lonKey = location.coordKeyLon
        )
    }

    /**
     * Downloads and saves an offline pack of [daysCount] days (starting today) into local Room
     * storage from Hebcal, Chabad.org, or MyZmanim (HTTPS Proxy).
     */
    suspend fun downloadOfflinePack(
        location: GeoLocation,
        provider: ZmanimProvider,
        daysCount: Int = 30,
        proxyBaseUrl: String = "",
        postalQuery: String? = null,
        onProgress: (completedDays: Int, totalDays: Int) -> Unit = { _, _ -> }
    ): Result<Int> = withContext(Dispatchers.IO) {
        val dao = offlineZmanimDao
            ?: return@withContext Result.failure(IllegalStateException("Offline storage unavailable"))
        val safeDays = daysCount.coerceIn(1, 90)
        val now = System.currentTimeMillis()

        try {
            val entities = when (provider) {
                ZmanimProvider.HEBCAL -> {
                    onProgress(0, safeDays)
                    val startIso = formatIsoDate(0)
                    val endIso = formatIsoDate(safeDays - 1)
                    val rawJson = HebcalClient.api.getZmanimRange(
                        latitude = location.latitude,
                        longitude = location.longitude,
                        tzid = TimeZone.getDefault().id,
                        startDate = startIso,
                        endDate = endIso
                    ).string()
                    val parsedDays = parseHebcalRangeJson(rawJson, location, safeDays)
                    if (parsedDays.isEmpty()) {
                        return@withContext Result.failure(
                            IllegalStateException("Hebcal returned no Zmanim for the requested date range.")
                        )
                    }
                    onProgress(parsedDays.size, safeDays)
                    parsedDays.map { (dateIso, daily) ->
                        toOfflineEntity(daily, provider, dateIso, now)
                    }
                }

                ZmanimProvider.CHABAD -> {
                    buildList {
                        for (offset in 0 until safeDays) {
                            val dateIso = formatIsoDate(offset)
                            val daily = ZmanimCalculator.calculateChabadBaalHaTanya(location, offset)
                            add(toOfflineEntity(daily, provider, dateIso, now))
                            if (offset % 5 == 0 || offset == safeDays - 1) {
                                onProgress(offset + 1, safeDays)
                            }
                        }
                    }
                }

                ZmanimProvider.MYZMANIM -> {
                    if (proxyBaseUrl.isBlank()) {
                        return@withContext Result.failure(
                            IllegalStateException("Set your MyZmanim HTTPS Proxy URL first, or download from Hebcal / Chabad.org.")
                        )
                    }
                    val endpointUrl = ProxyUrlValidator.validateAndNormalizeEndpoint(proxyBaseUrl)
                        .getOrElse { return@withContext Result.failure(it) }

                    val downloaded = mutableListOf<OfflineZmanimEntity>()
                    for (offset in 0 until safeDays) {
                        val dateIso = formatIsoDate(offset)
                        val fetched = fetchSingleMyZmanimDay(
                            location = location,
                            endpointUrl = endpointUrl,
                            dayOffset = offset,
                            postalQuery = postalQuery
                        )
                        if (fetched != null) {
                            downloaded.add(toOfflineEntity(fetched, provider, dateIso, now))
                        }
                        onProgress(offset + 1, safeDays)
                    }
                    if (downloaded.isEmpty()) {
                        return@withContext Result.failure(
                            IllegalStateException("Unable to reach your MyZmanim HTTPS proxy.")
                        )
                    }
                    downloaded
                }
            }

            dao.upsertAll(entities)
            Result.success(entities.size)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    /**
     * Resolves Zmanim for [location] & [dayOffset]:
     * 1. Checks local offline Room pack for [provider] first (zero network required)
     * 2. Fetches live from [provider] (Hebcal / Chabad.org / MyZmanim HTTPS proxy)
     * 3. Falls back to any other downloaded offline pack for that date, then local NOAA solar
     */
    suspend fun fetchZmanim(
        location: GeoLocation,
        provider: ZmanimProvider = ZmanimProvider.HEBCAL,
        proxyBaseUrl: String = "",
        dayOffset: Int = 0,
        postalQuery: String? = null,
        preferOfflineCache: Boolean = true
    ): DailyZmanim = withContext(Dispatchers.IO) {
        val dateIso = formatIsoDate(dayOffset)

        // 1. Offline pack hit for selected provider (unless user explicitly imported a new postal code)
        if (preferOfflineCache && postalQuery.isNullOrBlank()) {
            offlineZmanimDao?.findByProviderAndDate(
                providerId = provider.id,
                dateIso = dateIso,
                latKey = location.coordKeyLat,
                lonKey = location.coordKeyLon
            )?.let { cached ->
                return@withContext fromOfflineEntity(cached, location)
            }
        }

        // 2. Live provider lookup
        when (provider) {
            ZmanimProvider.CHABAD -> {
                return@withContext ZmanimCalculator.calculateChabadBaalHaTanya(location, dayOffset)
            }

            ZmanimProvider.HEBCAL -> {
                val liveHebcal = runCatching {
                    val rawJson = HebcalClient.api.getZmanimRange(
                        latitude = location.latitude,
                        longitude = location.longitude,
                        tzid = TimeZone.getDefault().id,
                        startDate = dateIso,
                        endDate = dateIso
                    ).string()
                    parseHebcalRangeJson(rawJson, location, 1).firstOrNull()?.second
                }.getOrNull()

                if (liveHebcal != null) {
                    offlineZmanimDao?.upsertAll(
                        listOf(toOfflineEntity(liveHebcal, ZmanimProvider.HEBCAL, dateIso, System.currentTimeMillis()))
                    )
                    return@withContext liveHebcal
                }
            }

            ZmanimProvider.MYZMANIM -> {
                if (proxyBaseUrl.isNotBlank()) {
                    val endpointResult = ProxyUrlValidator.validateAndNormalizeEndpoint(proxyBaseUrl)
                    val endpointUrl = endpointResult.getOrNull()
                    if (endpointUrl != null) {
                        val liveMyZmanim = fetchSingleMyZmanimDay(location, endpointUrl, dayOffset, postalQuery)
                        if (liveMyZmanim != null) {
                            offlineZmanimDao?.upsertAll(
                                listOf(toOfflineEntity(liveMyZmanim, ZmanimProvider.MYZMANIM, dateIso, System.currentTimeMillis()))
                            )
                            return@withContext liveMyZmanim
                        }
                    } else {
                        val errMsg = endpointResult.exceptionOrNull()?.message ?: "Invalid proxy URL"
                        return@withContext ZmanimCalculator.calculate(location, dayOffset).copy(
                            sourceType = ZmanimSourceType.LOCAL_SOLAR_FALLBACK,
                            sourceStatusMessage = "$errMsg (showing NOAA solar)"
                        )
                    }
                } else {
                    return@withContext ZmanimCalculator.calculate(location, dayOffset).copy(
                        sourceType = ZmanimSourceType.LOCAL_SOLAR_FALLBACK,
                        sourceStatusMessage = "No MyZmanim proxy URL set · switch to Hebcal/Chabad or add Proxy"
                    )
                }
            }
        }

        // 3. Fallback to any downloaded offline pack for this location & date
        offlineZmanimDao?.findAnyProviderByDate(
            dateIso = dateIso,
            latKey = location.coordKeyLat,
            lonKey = location.coordKeyLon
        )?.let { cached ->
            return@withContext fromOfflineEntity(cached, location)
        }

        // 4. Built-in NOAA astronomical fallback
        ZmanimCalculator.calculate(location, dayOffset).copy(
            sourceType = ZmanimSourceType.LOCAL_SOLAR_FALLBACK,
            sourceStatusMessage = "${provider.label} offline · showing built-in NOAA solar"
        )
    }

    private suspend fun fetchSingleMyZmanimDay(
        location: GeoLocation,
        endpointUrl: String,
        dayOffset: Int,
        postalQuery: String?
    ): DailyZmanim? {
        val localBaseline = ZmanimCalculator.calculate(location, dayOffset)
        return try {
            val inputDate = formatIsoDate(dayOffset)
            val cleanPostal = postalQuery?.trim()?.takeIf { it.isNotEmpty() }

            val dayResp = MyZmanimProxyClient.api.fetchZmanimFromProxy(
                fullEndpointUrl = endpointUrl,
                latitude = if (cleanPostal == null) location.latitude else null,
                longitude = if (cleanPostal == null) location.longitude else null,
                postal = cleanPostal,
                date = inputDate
            )
            if (!dayResp.errMsg.isNullOrBlank()) return null
            val zmanMap = dayResp.zman ?: return null

            val placeName = dayResp.place?.get("Name")?.toString()?.takeIf { it.isNotBlank() }
                ?: location.name
            val hebrewDate = firstString(dayResp.time, "DateJewishShort", "DateJewishLong", "DateJewish")
            val parsha = firstString(dayResp.time, "ParshaAndHoliday", "Parsha", "Weekday")

            val parsedItems = buildList {
                addIfParsed(zmanMap, listOf("Dawn72", "Dawn72fix", "Dawn", "Dawn161"), "alot", "Alot HaShachar", "עלות השחר", "MyZmanim · Dawn", ZmanCategory.DAWN, true)
                addIfParsed(zmanMap, listOf("YakirDefault", "EarliestTalis", "Yakir115", "Yakir102"), "misheyakir", "Misheyakir", "משיכיר", "MyZmanim · Tallit & Tefillin", ZmanCategory.DAWN)
                addIfParsed(zmanMap, listOf("SunriseDefault", "SunriseElevated", "SunriseLevel", "Sunrise"), "netz", "Netz HaChamah", "נץ החמה", "MyZmanim · Sunrise", ZmanCategory.MORNING, true)
                addIfParsed(zmanMap, listOf("ShemaMA72", "ShemaMA72fix", "ShemaMA90", "ShemaMA"), "shema_mga", "Sof Zman Shema (MGA)", "סוף זמן ק״ש (מג״א)", "MyZmanim · Magen Avraham", ZmanCategory.MORNING)
                addIfParsed(zmanMap, listOf("ShemaGra", "ShemaGRA", "ShemaDefault"), "shema_gra", "Sof Zman Shema (GRA)", "סוף זמן ק״ש (גר״א)", "MyZmanim · Vilna Gaon", ZmanCategory.MORNING, true)
                addIfParsed(zmanMap, listOf("ShachrisGra", "ShachrisGRA", "ShachrisDefault", "TefillahGra"), "tefillah_gra", "Sof Zman Tefillah", "סוף זמן תפילה", "MyZmanim · Shacharit (GRA)", ZmanCategory.MORNING)
                addIfParsed(zmanMap, listOf("Midday", "Chatzos", "MiddayDefault"), "chatzot", "Chatzot HaYom", "חצות היום", "MyZmanim · Solar Midday", ZmanCategory.MIDDAY)
                addIfParsed(zmanMap, listOf("EarliestMincha", "MinchaStrict", "MinchaGedola", "MinchaGedolah"), "mincha_gedolah", "Mincha Gedolah", "מנחה גדולה", "MyZmanim · Earliest Mincha", ZmanCategory.AFTERNOON)
                addIfParsed(zmanMap, listOf("MinchaKetana", "MinchaKetanah"), "mincha_ketanah", "Mincha Ketanah", "מנחה קטנה", "MyZmanim · Preferred Mincha", ZmanCategory.AFTERNOON)
                addIfParsed(zmanMap, listOf("PlagHamincha", "Plag", "PlagGra"), "plag", "Plag HaMincha", "פלג המנחה", "MyZmanim · Plag HaMincha", ZmanCategory.AFTERNOON)
                addIfParsed(zmanMap, listOf("Candles", "CandleLighting"), "candles", "Candle Lighting", "הדלקת נרות", "MyZmanim · Shabbat / Yom Tov", ZmanCategory.EVENING, true)
                addIfParsed(zmanMap, listOf("SunsetDefault", "Sunset", "SunsetLevel"), "shkiah", "Shkiah", "שקיעה", "MyZmanim · Sunset", ZmanCategory.EVENING, true)
                addIfParsed(zmanMap, listOf("Night85", "Nightfall", "NightShabbos", "Night595", "Night72"), "tzait", "Tzait HaKochavim", "צאת הכוכבים", "MyZmanim · Nightfall", ZmanCategory.EVENING, true)
            }

            if (parsedItems.size < 4) return null
            buildDailyFromItems(
                baseline = localBaseline,
                location = location.copy(name = placeName),
                items = parsedItems.sortedBy { it.timeMillis },
                sourceType = ZmanimSourceType.MYZMANIM_LIVE,
                statusMessage = "MyZmanim HTTPS Proxy · ID ${dayResp.locationId ?: "OK"}",
                myZmanimLocationId = dayResp.locationId,
                hebrewDate = hebrewDate,
                parsha = parsha
            )
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Parses Hebcal JSON response for both single-day (`times[key] = "ISO"`)
     * and multi-day range (`times[key] = { "YYYY-MM-DD": "ISO", ... }`).
     */
    internal fun parseHebcalRangeJson(
        rawJson: String,
        location: GeoLocation,
        expectedDays: Int
    ): List<Pair<String, DailyZmanim>> {
        val root = JSONObject(rawJson)
        val timesObj = root.optJSONObject("times") ?: return emptyList()

        // Group timestamps by dateIso -> (hebcalKey -> isoTimestamp)
        val perDate = linkedMapOf<String, MutableMap<String, String>>()
        val keyIter = timesObj.keys()
        while (keyIter.hasNext()) {
            val zKey = keyIter.next()
            val value = timesObj.opt(zKey) ?: continue
            when (value) {
                is String -> {
                    val datePart = value.take(10)
                    if (datePart.length == 10 && datePart[4] == '-') {
                        perDate.getOrPut(datePart) { mutableMapOf() }[zKey] = value
                    }
                }
                is JSONObject -> {
                    val dateIter = value.keys()
                    while (dateIter.hasNext()) {
                        val dateIso = dateIter.next()
                        val ts = value.optString(dateIso, "")
                        if (ts.isNotBlank()) {
                            perDate.getOrPut(dateIso) { mutableMapOf() }[zKey] = ts
                        }
                    }
                }
            }
        }

        val todayMidnight = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        return perDate.entries
            .sortedBy { it.key }
            .take(expectedDays.coerceAtLeast(1))
            .mapNotNull { (dateIso, map) ->
                val dayMillis = parseIsoDateStartMillis(dateIso) ?: todayMidnight
                val dayOffset = ((dayMillis - todayMidnight) / 86_400_000.0).roundToInt()
                val baseline = ZmanimCalculator.calculate(location, dayOffset)

                val items = buildList {
                    addHebcalIfParsed(map, listOf("alotHaShachar"), "alot", "Alot HaShachar", "עלות השחר", "Hebcal · Dawn (16.1°)", ZmanCategory.DAWN, true)
                    addHebcalIfParsed(map, listOf("misheyakir", "misheyakirMachmir"), "misheyakir", "Misheyakir", "משיכיר", "Hebcal · Tallit & Tefillin", ZmanCategory.DAWN)
                    addHebcalIfParsed(map, listOf("sunrise"), "netz", "Netz HaChamah", "נץ החמה", "Hebcal · Sunrise", ZmanCategory.MORNING, true)
                    addHebcalIfParsed(map, listOf("sofZmanShmaMGA", "sofZmanShmaMGA16Point1"), "shema_mga", "Sof Zman Shema (MGA)", "סוף זמן ק״ש (מג״א)", "Hebcal · Magen Avraham", ZmanCategory.MORNING)
                    addHebcalIfParsed(map, listOf("sofZmanShma"), "shema_gra", "Sof Zman Shema (GRA)", "סוף זמן ק״ש (גר״א)", "Hebcal · Vilna Gaon", ZmanCategory.MORNING, true)
                    addHebcalIfParsed(map, listOf("sofZmanTfilla"), "tefillah_gra", "Sof Zman Tefillah", "סוף זמן תפילה", "Hebcal · Shacharit (GRA)", ZmanCategory.MORNING)
                    addHebcalIfParsed(map, listOf("chatzot"), "chatzot", "Chatzot HaYom", "חצות היום", "Hebcal · Solar Midday", ZmanCategory.MIDDAY)
                    addHebcalIfParsed(map, listOf("minchaGedola", "minchaGedolaMGA"), "mincha_gedolah", "Mincha Gedolah", "מנחה גדולה", "Hebcal · Earliest Mincha", ZmanCategory.AFTERNOON)
                    addHebcalIfParsed(map, listOf("minchaKetana", "minchaKetanaMGA"), "mincha_ketanah", "Mincha Ketanah", "מנחה קטנה", "Hebcal · Preferred Mincha", ZmanCategory.AFTERNOON)
                    addHebcalIfParsed(map, listOf("plagHaMincha"), "plag", "Plag HaMincha", "פלג המנחה", "Hebcal · Plag HaMincha", ZmanCategory.AFTERNOON)
                    addHebcalIfParsed(map, listOf("sunset"), "shkiah", "Shkiah", "שקיעה", "Hebcal · Sunset", ZmanCategory.EVENING, true)
                    addHebcalIfParsed(map, listOf("tzeit85deg", "tzeit7083deg", "tzeit42min", "tzeit72min"), "tzait", "Tzait HaKochavim", "צאת הכוכבים", "Hebcal · Nightfall", ZmanCategory.EVENING, true)
                }

                if (items.size < 4) return@mapNotNull null
                val daily = buildDailyFromItems(
                    baseline = baseline.copy(dateMillis = dayMillis),
                    location = location,
                    items = items.sortedBy { it.timeMillis },
                    sourceType = ZmanimSourceType.HEBCAL_LIVE,
                    statusMessage = "Hebcal.com Zmanim · Synced & cached offline"
                )
                dateIso to daily
            }
    }

    private fun buildDailyFromItems(
        baseline: DailyZmanim,
        location: GeoLocation,
        items: List<ZmanItem>,
        sourceType: ZmanimSourceType,
        statusMessage: String,
        myZmanimLocationId: String? = null,
        hebrewDate: String? = null,
        parsha: String? = null
    ): DailyZmanim {
        val sunriseMillis = items.firstOrNull { it.key == "netz" }?.timeMillis ?: baseline.sunriseMillis
        val sunsetMillis = items.firstOrNull { it.key == "shkiah" }?.timeMillis ?: baseline.sunsetMillis
        val noonMillis = items.firstOrNull { it.key == "chatzot" }?.timeMillis ?: baseline.solarNoonMillis
        val alotMillis = items.firstOrNull { it.key == "alot" }?.timeMillis ?: baseline.alotMillis
        val tzaitMillis = items.firstOrNull { it.key == "tzait" }?.timeMillis ?: baseline.tzaitMillis
        val daylightMins = ((sunsetMillis - sunriseMillis) / 60_000L).toInt().coerceAtLeast(60)
        val shaahMins = (daylightMins / 12.0).roundToInt()

        return baseline.copy(
            location = location,
            items = items,
            sunriseMillis = sunriseMillis,
            sunsetMillis = sunsetMillis,
            solarNoonMillis = noonMillis,
            alotMillis = alotMillis,
            tzaitMillis = tzaitMillis,
            daylightLengthMinutes = daylightMins,
            shaahZmanitMinutes = shaahMins,
            sourceType = sourceType,
            sourceStatusMessage = statusMessage,
            myZmanimLocationId = myZmanimLocationId,
            hebrewDate = hebrewDate,
            parsha = parsha
        )
    }

    private fun toOfflineEntity(
        daily: DailyZmanim,
        provider: ZmanimProvider,
        dateIso: String,
        downloadedAtMillis: Long
    ): OfflineZmanimEntity {
        val latKey = daily.location.coordKeyLat
        val lonKey = daily.location.coordKeyLon
        return OfflineZmanimEntity(
            cacheKey = "${provider.id}_${dateIso}_${latKey}_${lonKey}",
            providerId = provider.id,
            dateIso = dateIso,
            locationName = daily.location.name,
            latKey = latKey,
            lonKey = lonKey,
            dateMillis = daily.dateMillis,
            itemsJson = serializeItems(daily.items),
            sunriseMillis = daily.sunriseMillis,
            sunsetMillis = daily.sunsetMillis,
            solarNoonMillis = daily.solarNoonMillis,
            alotMillis = daily.alotMillis,
            tzaitMillis = daily.tzaitMillis,
            daylightLengthMinutes = daily.daylightLengthMinutes,
            shaahZmanitMinutes = daily.shaahZmanitMinutes,
            hebrewDate = daily.hebrewDate,
            parsha = daily.parsha,
            downloadedAtMillis = downloadedAtMillis
        )
    }

    private fun fromOfflineEntity(entity: OfflineZmanimEntity, location: GeoLocation): DailyZmanim {
        val provider = ZmanimProvider.fromId(entity.providerId)
        val items = deserializeItems(entity.itemsJson)
        return DailyZmanim(
            dateMillis = entity.dateMillis,
            location = location.copy(name = entity.locationName.ifBlank { location.name }),
            items = items,
            sunriseMillis = entity.sunriseMillis,
            sunsetMillis = entity.sunsetMillis,
            solarNoonMillis = entity.solarNoonMillis,
            alotMillis = entity.alotMillis,
            tzaitMillis = entity.tzaitMillis,
            daylightLengthMinutes = entity.daylightLengthMinutes,
            shaahZmanitMinutes = entity.shaahZmanitMinutes,
            sourceType = ZmanimSourceType.OFFLINE_DOWNLOAD,
            sourceStatusMessage = "Offline Pack · ${provider.label} · Saved on device",
            hebrewDate = entity.hebrewDate,
            parsha = entity.parsha
        )
    }

    private fun serializeItems(items: List<ZmanItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("key", item.key)
                    put("title", item.title)
                    put("hebrewTitle", item.hebrewTitle)
                    put("subtitle", item.subtitle)
                    put("timeMillis", item.timeMillis)
                    put("category", item.category.name)
                    put("isPrimary", item.isPrimary)
                }
            )
        }
        return arr.toString()
    }

    private fun deserializeItems(json: String): List<ZmanItem> {
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val cat = runCatching { ZmanCategory.valueOf(obj.getString("category")) }
                        .getOrDefault(ZmanCategory.MORNING)
                    add(
                        ZmanItem(
                            key = obj.getString("key"),
                            title = obj.getString("title"),
                            hebrewTitle = obj.optString("hebrewTitle", ""),
                            subtitle = obj.optString("subtitle", ""),
                            timeMillis = obj.getLong("timeMillis"),
                            category = cat,
                            isPrimary = obj.optBoolean("isPrimary", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun MutableList<ZmanItem>.addHebcalIfParsed(
        map: Map<String, String>,
        keys: List<String>,
        key: String,
        title: String,
        hebrewTitle: String,
        subtitle: String,
        category: ZmanCategory,
        isPrimary: Boolean = false
    ) {
        val raw = keys.firstNotNullOfOrNull { k -> map[k]?.takeIf { it.isNotBlank() } } ?: return
        val millis = parseIsoTimestamp(raw) ?: return
        add(ZmanItem(key, title, hebrewTitle, subtitle, millis, category, isPrimary))
    }

    private fun MutableList<ZmanItem>.addIfParsed(
        map: Map<String, Any?>,
        keys: List<String>,
        key: String,
        title: String,
        hebrewTitle: String,
        subtitle: String,
        category: ZmanCategory,
        isPrimary: Boolean = false
    ) {
        val raw = keys.firstNotNullOfOrNull { k ->
            map[k]?.toString()?.takeIf { it.isNotBlank() && !it.startsWith("0001-") }
        } ?: return
        val millis = parseIsoTimestamp(raw) ?: return
        add(ZmanItem(key, title, hebrewTitle, subtitle, millis, category, isPrimary))
    }

    private fun firstString(map: Map<String, Any?>?, vararg keys: String): String? {
        if (map == null) return null
        return keys.firstNotNullOfOrNull { k ->
            map[k]?.toString()?.trim()?.takeIf { it.isNotEmpty() && it != "null" }
        }
    }

    private fun formatIsoDate(dayOffset: Int): String {
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, dayOffset)
        }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    private fun parseIsoDateStartMillis(dateIso: String): Long? {
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateIso)?.time
        }.getOrNull()
    }

    private fun parseIsoTimestamp(raw: String): Long? {
        val clean = raw.trim()
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US)
                if (pattern.endsWith("'Z'")) {
                    sdf.timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed: Date? = sdf.parse(clean)
                if (parsed != null) return parsed.time
            } catch (_: Throwable) {
            }
        }
        return null
    }
}
