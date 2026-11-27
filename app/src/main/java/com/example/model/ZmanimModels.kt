package com.example.model

import androidx.room.Entity
import androidx.room.PrimaryKey

data class GeoLocation(
    val name: String,
    val latitude: Double,
    val longitude: Double
) {
    val coordKeyLat: String get() = String.format(java.util.Locale.US, "%.2f", latitude)
    val coordKeyLon: String get() = String.format(java.util.Locale.US, "%.2f", longitude)

    companion object {
        val DEFAULT_JERUSALEM = GeoLocation("Jerusalem, Israel", 31.7683, 35.2137)
        val CURATED_CITIES = listOf(
            GeoLocation("Jerusalem, Israel", 31.7683, 35.2137),
            GeoLocation("New York, USA", 40.7128, -74.0060),
            GeoLocation("Los Angeles, USA", 34.0522, -118.2437),
            GeoLocation("London, UK", 51.5072, -0.1276),
            GeoLocation("Tel Aviv, Israel", 32.0853, 34.7818),
            GeoLocation("Miami, USA", 25.7617, -80.1918),
            GeoLocation("Zurich, Switzerland", 47.3769, 8.5417),
            GeoLocation("Toronto, Canada", 43.6532, -79.3832)
        )
    }
}

enum class ZmanimProvider(val id: String, val label: String, val description: String) {
    HEBCAL(
        id = "hebcal",
        label = "Hebcal",
        description = "Hebcal.com official JSON API · bulk multi-day offline pack"
    ),
    CHABAD(
        id = "chabad",
        label = "Chabad.org",
        description = "Baal HaTanya / Alter Rebbe (Chabad.org method) · instant offline pack"
    ),
    MYZMANIM(
        id = "myzmanim",
        label = "MyZmanim",
        description = "MyZmanim via your secure HTTPS proxy · saved offline"
    );

    companion object {
        fun fromId(id: String?): ZmanimProvider =
            entries.firstOrNull { it.id == id || it.name == id } ?: HEBCAL
    }
}

enum class ZmanCategory {
    DAWN,
    MORNING,
    MIDDAY,
    AFTERNOON,
    EVENING
}

enum class ZmanimSourceType {
    MYZMANIM_LIVE,
    HEBCAL_LIVE,
    CHABAD_BAAL_HATANYA,
    OFFLINE_DOWNLOAD,
    LOCAL_SOLAR_FALLBACK
}

@Entity(tableName = "offline_zmanim")
data class OfflineZmanimEntity(
    @PrimaryKey val cacheKey: String, // "${providerId}_${dateIso}_${latKey}_${lonKey}"
    val providerId: String,
    val dateIso: String,
    val locationName: String,
    val latKey: String,
    val lonKey: String,
    val dateMillis: Long,
    val itemsJson: String,
    val sunriseMillis: Long,
    val sunsetMillis: Long,
    val solarNoonMillis: Long,
    val alotMillis: Long,
    val tzaitMillis: Long,
    val daylightLengthMinutes: Int,
    val shaahZmanitMinutes: Int,
    val hebrewDate: String?,
    val parsha: String?,
    val downloadedAtMillis: Long
)

data class OfflineZmanimPackInfo(
    val provider: ZmanimProvider,
    val cachedDaysCount: Int,
    val firstDateIso: String? = null,
    val lastDateIso: String? = null,
    val downloadedAtMillis: Long = 0L
)

data class ZmanItem(
    val key: String,
    val title: String,
    val hebrewTitle: String,
    val subtitle: String,
    val timeMillis: Long,
    val category: ZmanCategory,
    val isPrimary: Boolean = false
)

data class DailyZmanim(
    val dateMillis: Long,
    val location: GeoLocation,
    val items: List<ZmanItem>,
    val sunriseMillis: Long,
    val sunsetMillis: Long,
    val solarNoonMillis: Long,
    val alotMillis: Long,
    val tzaitMillis: Long,
    val daylightLengthMinutes: Int,
    val shaahZmanitMinutes: Int,
    val sourceType: ZmanimSourceType = ZmanimSourceType.LOCAL_SOLAR_FALLBACK,
    val sourceStatusMessage: String = "Local astronomical calculation",
    val myZmanimLocationId: String? = null,
    val hebrewDate: String? = null,
    val parsha: String? = null
) {
    fun nextZman(nowMillis: Long): ZmanItem? =
        items.firstOrNull { it.timeMillis > nowMillis }

    /**
     * Resolves the list of Zmanim to show on the home screen & Ambient Display based on
     * user-pinned keys (e.g., Shema GRA, Shema MGA, Netz, Shkiah) and optional auto-next Zman.
     */
    fun resolveDisplayedZmanim(
        pinnedKeys: Set<String>,
        showAutoNext: Boolean,
        nowMillis: Long
    ): List<DisplayedZmanEntry> {
        val result = mutableListOf<DisplayedZmanEntry>()
        val seenKeys = mutableSetOf<String>()

        if (showAutoNext) {
            nextZman(nowMillis)?.let { next ->
                result.add(DisplayedZmanEntry(item = next, isAutoNext = true))
                seenKeys.add(next.key)
            }
        }

        items.filter { it.key in pinnedKeys && it.key !in seenKeys }.forEach { pinned ->
            result.add(DisplayedZmanEntry(item = pinned, isAutoNext = false))
            seenKeys.add(pinned.key)
        }

        // Fallback so screen is never blank if user unchecks everything
        if (result.isEmpty()) {
            val fallback = nextZman(nowMillis) ?: items.firstOrNull()
            if (fallback != null) {
                result.add(DisplayedZmanEntry(item = fallback, isAutoNext = true))
            }
        }
        return result
    }

    fun sunProgress(nowMillis: Long): Float {
        if (nowMillis <= alotMillis) return 0f
        if (nowMillis >= tzaitMillis) return 1f
        val span = (tzaitMillis - alotMillis).coerceAtLeast(1L)
        return ((nowMillis - alotMillis).toDouble() / span.toDouble()).toFloat().coerceIn(0f, 1f)
    }
}

data class DisplayedZmanEntry(
    val item: ZmanItem,
    val isAutoNext: Boolean
)

enum class NightlightPreset(
    val title: String,
    val subtitle: String,
    val colorHex: Long,
    val coreGlowHex: Long
) {
    CANDLELIGHT(
        title = "Candlelight",
        subtitle = "Warm 2000K circadian amber",
        colorHex = 0xFFFF9B42,
        coreGlowHex = 0xFFFFD18A
    ),
    SALT_LAMP(
        title = "Salt Lamp",
        subtitle = "Cozy Himalayan peach glow",
        colorHex = 0xFFFF7854,
        coreGlowHex = 0xFFFFB496
    ),
    NIGHT_RED(
        title = "Red Vision",
        subtitle = "Zero-melatonin deep crimson",
        colorHex = 0xFFD93629,
        coreGlowHex = 0xFFFF6E5C
    ),
    DAWN_GOLD(
        title = "Dawn Gold",
        subtitle = "Gentle sunrise radiance",
        colorHex = 0xFFF4B860,
        coreGlowHex = 0xFFFFE4A8
    ),
    MOONBEAM(
        title = "Moonbeam",
        subtitle = "Soft cool reading glow",
        colorHex = 0xFFBCD3EE,
        coreGlowHex = 0xFFF0F6FF
    )
}

data class NightlightState(
    val preset: NightlightPreset = NightlightPreset.CANDLELIGHT,
    val brightness: Float = 0.65f,
    val breathingEnabled: Boolean = true,
    val timerMinutes: Int = 30,
    val remainingTimerSeconds: Int? = null,
    val showMiniClock: Boolean = true,
    val ambientLullabySound: NaturalSound? = null
)

enum class DiagnosticStatus {
    IDLE,
    RUNNING,
    PASSED,
    WARNING,
    FAILED
}

data class DiagnosticCheckItem(
    val id: String,
    val title: String,
    val detail: String,
    val status: DiagnosticStatus
)
