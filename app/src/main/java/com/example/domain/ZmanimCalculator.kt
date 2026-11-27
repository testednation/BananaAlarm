package com.example.domain

import com.example.model.DailyZmanim
import com.example.model.GeoLocation
import com.example.model.ZmanCategory
import com.example.model.ZmanItem
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * Pure astronomical NOAA solar position calculator for Halachic Zmanim.
 * Computes exact solar depression angles (Alot 16.1°, Misheyakir 10.2°, Sunrise/Sunset 90.833°,
 * Tzait 8.5°) and GRA/MGA proportional hours (Sha'ot Zmaniot) for any coordinates and date.
 */
object ZmanimCalculator {

    private const val ZENITH_SUNRISE_SUNSET = 90.833
    private const val ZENITH_ALOT_16_1 = 90.0 + 16.1
    private const val ZENITH_MISHEYAKIR_10_2 = 90.0 + 10.2
    private const val ZENITH_TZAIT_8_5 = 90.0 + 8.5

    fun calculate(
        location: GeoLocation,
        dayOffset: Int = 0,
        timeZone: TimeZone = TimeZone.getDefault()
    ): DailyZmanim {
        val cal = Calendar.getInstance(timeZone).apply {
            add(Calendar.DAY_OF_YEAR, dayOffset)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val midnightMillis = cal.timeInMillis
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val tzOffsetMinutes = timeZone.getOffset(midnightMillis + 12L * 3600_000L) / 60_000.0

        val jdNoon = julianDay(year, month, day)
        val t = (jdNoon - 2451545.0) / 36525.0

        val geomMeanLongSun = (280.46646 + t * (36000.76983 + t * 0.0003032)) % 360.0
        val geomMeanAnomSun = 357.52911 + t * (35999.05029 - 0.0001537 * t)
        val eccentEarthOrbit = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)

        val anomRad = Math.toRadians(geomMeanAnomSun)
        val sunEqOfCtr = sin(anomRad) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
            sin(2.0 * anomRad) * (0.019993 - 0.000101 * t) +
            sin(3.0 * anomRad) * 0.000289

        val sunTrueLong = geomMeanLongSun + sunEqOfCtr
        val omega = 125.04 - 1934.136 * t
        val sunAppLong = sunTrueLong - 0.00569 - 0.00478 * sin(Math.toRadians(omega))

        val meanObliqEcliptic =
            23.0 + (26.0 + ((21.448 - t * (46.815 + t * (0.00059 - t * 0.001813)))) / 60.0) / 60.0
        val obliqCorr = meanObliqEcliptic + 0.00256 * cos(Math.toRadians(omega))

        val sunDeclinRad = asin(
            sin(Math.toRadians(obliqCorr)) * sin(Math.toRadians(sunAppLong))
        )

        val y = tan(Math.toRadians(obliqCorr / 2.0)).let { it * it }
        val longRad = Math.toRadians(geomMeanLongSun)
        val eqOfTimeMinutes = 4.0 * Math.toDegrees(
            y * sin(2.0 * longRad) -
                2.0 * eccentEarthOrbit * sin(anomRad) +
                4.0 * eccentEarthOrbit * y * sin(anomRad) * cos(2.0 * longRad) -
                0.5 * y * y * sin(4.0 * longRad) -
                1.25 * eccentEarthOrbit * eccentEarthOrbit * sin(2.0 * anomRad)
        )

        val solarNoonMinutes = 720.0 - 4.0 * location.longitude - eqOfTimeMinutes + tzOffsetMinutes

        fun minutesForZenith(zenithDeg: Double, isMorning: Boolean): Double {
            val latRad = Math.toRadians(location.latitude)
            val zenithRad = Math.toRadians(zenithDeg)
            val cosHa = (cos(zenithRad) / (cos(latRad) * cos(sunDeclinRad))) -
                tan(latRad) * tan(sunDeclinRad)
            val clamped = cosHa.coerceIn(-0.9999, 0.9999)
            val haDeg = Math.toDegrees(acos(clamped))
            return if (isMorning) {
                solarNoonMinutes - haDeg * 4.0
            } else {
                solarNoonMinutes + haDeg * 4.0
            }
        }

        val alotMin = minutesForZenith(ZENITH_ALOT_16_1, isMorning = true)
        val misheyakirMin = minutesForZenith(ZENITH_MISHEYAKIR_10_2, isMorning = true)
        val sunriseMin = minutesForZenith(ZENITH_SUNRISE_SUNSET, isMorning = true)
        val sunsetMin = minutesForZenith(ZENITH_SUNRISE_SUNSET, isMorning = false)
        val tzaitMin = minutesForZenith(ZENITH_TZAIT_8_5, isMorning = false)

        // Proportional Halachic hours (GRA: Sunrise to Sunset, MGA: Alot 72m/16.1° to Tzait)
        val shaahGra = (sunsetMin - sunriseMin) / 12.0
        val shaahMga = (tzaitMin - alotMin) / 12.0

        val shemaMgaMin = alotMin + 3.0 * shaahMga
        val shemaGraMin = sunriseMin + 3.0 * shaahGra
        val tefillahGraMin = sunriseMin + 4.0 * shaahGra
        val chatzotMin = solarNoonMinutes
        val minchaGedolahMin = chatzotMin + maxOf(30.0, 0.5 * shaahGra)
        val minchaKetanahMin = sunriseMin + 9.5 * shaahGra
        val plagHaMinchaMin = sunriseMin + 10.75 * shaahGra

        fun toMillis(minutesFromMidnight: Double): Long =
            midnightMillis + (minutesFromMidnight * 60_000.0).toLong()

        val items = listOf(
            ZmanItem(
                key = "alot",
                title = "Alot HaShachar",
                hebrewTitle = "עלות השחר",
                subtitle = "Dawn · 16.1° solar depression",
                timeMillis = toMillis(alotMin),
                category = ZmanCategory.DAWN,
                isPrimary = true
            ),
            ZmanItem(
                key = "misheyakir",
                title = "Misheyakir",
                hebrewTitle = "משיכיר",
                subtitle = "Earliest Tallit & Tefillin · 10.2°",
                timeMillis = toMillis(misheyakirMin),
                category = ZmanCategory.DAWN
            ),
            ZmanItem(
                key = "netz",
                title = "Netz HaChamah",
                hebrewTitle = "נץ החמה",
                subtitle = "Sunrise · Vasikin prayer",
                timeMillis = toMillis(sunriseMin),
                category = ZmanCategory.MORNING,
                isPrimary = true
            ),
            ZmanItem(
                key = "shema_mga",
                title = "Sof Zman Shema (MGA)",
                hebrewTitle = "סוף זמן ק״ש (מג״א)",
                subtitle = "Latest Shema · Magen Avraham",
                timeMillis = toMillis(shemaMgaMin),
                category = ZmanCategory.MORNING
            ),
            ZmanItem(
                key = "shema_gra",
                title = "Sof Zman Shema (GRA)",
                hebrewTitle = "סוף זמן ק״ש (גר״א)",
                subtitle = "Latest Shema · Vilna Gaon",
                timeMillis = toMillis(shemaGraMin),
                category = ZmanCategory.MORNING,
                isPrimary = true
            ),
            ZmanItem(
                key = "tefillah_gra",
                title = "Sof Zman Tefillah",
                hebrewTitle = "סוף זמן תפילה",
                subtitle = "Latest Shacharit · GRA",
                timeMillis = toMillis(tefillahGraMin),
                category = ZmanCategory.MORNING
            ),
            ZmanItem(
                key = "chatzot",
                title = "Chatzot HaYom",
                hebrewTitle = "חצות היום",
                subtitle = "Solar midday",
                timeMillis = toMillis(chatzotMin),
                category = ZmanCategory.MIDDAY
            ),
            ZmanItem(
                key = "mincha_gedolah",
                title = "Mincha Gedolah",
                hebrewTitle = "מנחה גדולה",
                subtitle = "Earliest Mincha",
                timeMillis = toMillis(minchaGedolahMin),
                category = ZmanCategory.AFTERNOON
            ),
            ZmanItem(
                key = "mincha_ketanah",
                title = "Mincha Ketanah",
                hebrewTitle = "מנחה קטנה",
                subtitle = "Preferred Mincha start",
                timeMillis = toMillis(minchaKetanahMin),
                category = ZmanCategory.AFTERNOON
            ),
            ZmanItem(
                key = "plag",
                title = "Plag HaMincha",
                hebrewTitle = "פלג המנחה",
                subtitle = "1.25 halachic hours before sunset",
                timeMillis = toMillis(plagHaMinchaMin),
                category = ZmanCategory.AFTERNOON
            ),
            ZmanItem(
                key = "shkiah",
                title = "Shkiah",
                hebrewTitle = "שקיעה",
                subtitle = "Sunset · End of halachic day",
                timeMillis = toMillis(sunsetMin),
                category = ZmanCategory.EVENING,
                isPrimary = true
            ),
            ZmanItem(
                key = "tzait",
                title = "Tzait HaKochavim",
                hebrewTitle = "צאת הכוכבים",
                subtitle = "Nightfall · 8.5° · Three stars",
                timeMillis = toMillis(tzaitMin),
                category = ZmanCategory.EVENING,
                isPrimary = true
            )
        )

        return DailyZmanim(
            dateMillis = midnightMillis,
            location = location,
            items = items,
            sunriseMillis = toMillis(sunriseMin),
            sunsetMillis = toMillis(sunsetMin),
            solarNoonMillis = toMillis(chatzotMin),
            alotMillis = toMillis(alotMin),
            tzaitMillis = toMillis(tzaitMin),
            daylightLengthMinutes = (sunsetMin - sunriseMin).roundToInt(),
            shaahZmanitMinutes = shaahGra.roundToInt()
        )
    }

    /**
     * Calculates Zmanim according to the Baal HaTanya (Alter Rebbe / Chabad.org standard):
     * - Alot HaShachar: 16.9° solar depression (72 min in Jerusalem equinox)
     * - Netz Amiti / Shkiah Amitis: 1.583° below horizon (used for Sha'ot Zmaniot)
     * - Tzeit HaKochavim (3 small stars): 6.0° solar depression
     */
    fun calculateChabadBaalHaTanya(
        location: GeoLocation,
        dayOffset: Int = 0,
        timeZone: TimeZone = TimeZone.getDefault()
    ): DailyZmanim {
        val cal = Calendar.getInstance(timeZone).apply {
            add(Calendar.DAY_OF_YEAR, dayOffset)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val midnightMillis = cal.timeInMillis
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val tzOffsetMinutes = timeZone.getOffset(midnightMillis + 12L * 3600_000L) / 60_000.0

        val jdNoon = julianDay(year, month, day)
        val t = (jdNoon - 2451545.0) / 36525.0

        val geomMeanLongSun = (280.46646 + t * (36000.76983 + t * 0.0003032)) % 360.0
        val geomMeanAnomSun = 357.52911 + t * (35999.05029 - 0.0001537 * t)
        val eccentEarthOrbit = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
        val anomRad = Math.toRadians(geomMeanAnomSun)
        val sunEqOfCtr = sin(anomRad) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
            sin(2.0 * anomRad) * (0.019993 - 0.000101 * t) +
            sin(3.0 * anomRad) * 0.000289
        val sunTrueLong = geomMeanLongSun + sunEqOfCtr
        val omega = 125.04 - 1934.136 * t
        val sunAppLong = sunTrueLong - 0.00569 - 0.00478 * sin(Math.toRadians(omega))
        val meanObliqEcliptic =
            23.0 + (26.0 + ((21.448 - t * (46.815 + t * (0.00059 - t * 0.001813)))) / 60.0) / 60.0
        val obliqCorr = meanObliqEcliptic + 0.00256 * cos(Math.toRadians(omega))
        val sunDeclinRad = asin(sin(Math.toRadians(obliqCorr)) * sin(Math.toRadians(sunAppLong)))
        val y = tan(Math.toRadians(obliqCorr / 2.0)).let { it * it }
        val longRad = Math.toRadians(geomMeanLongSun)
        val eqOfTimeMinutes = 4.0 * Math.toDegrees(
            y * sin(2.0 * longRad) -
                2.0 * eccentEarthOrbit * sin(anomRad) +
                4.0 * eccentEarthOrbit * y * sin(anomRad) * cos(2.0 * longRad) -
                0.5 * y * y * sin(4.0 * longRad) -
                1.25 * eccentEarthOrbit * eccentEarthOrbit * sin(2.0 * anomRad)
        )
        val solarNoonMinutes = 720.0 - 4.0 * location.longitude - eqOfTimeMinutes + tzOffsetMinutes

        fun minutesForZenith(zenithDeg: Double, isMorning: Boolean): Double {
            val latRad = Math.toRadians(location.latitude)
            val zenithRad = Math.toRadians(zenithDeg)
            val cosHa = (cos(zenithRad) / (cos(latRad) * cos(sunDeclinRad))) -
                tan(latRad) * tan(sunDeclinRad)
            val haDeg = Math.toDegrees(acos(cosHa.coerceIn(-0.9999, 0.9999)))
            return if (isMorning) solarNoonMinutes - haDeg * 4.0 else solarNoonMinutes + haDeg * 4.0
        }

        val alotMin = minutesForZenith(90.0 + 16.9, isMorning = true)
        val misheyakirMin = minutesForZenith(90.0 + 10.2, isMorning = true)
        val netzAmitiMin = minutesForZenith(90.0 + 1.583, isMorning = true)
        val visibleSunriseMin = minutesForZenith(ZENITH_SUNRISE_SUNSET, isMorning = true)
        val visibleSunsetMin = minutesForZenith(ZENITH_SUNRISE_SUNSET, isMorning = false)
        val shkiahAmitisMin = minutesForZenith(90.0 + 1.583, isMorning = false)
        val tzaitMin = minutesForZenith(90.0 + 6.0, isMorning = false)
        val tzaitStringentMin = minutesForZenith(90.0 + 8.5, isMorning = false)

        // Baal HaTanya proportional hour (Netz Amiti to Shkiah Amitis)
        val shaahTanya = (shkiahAmitisMin - netzAmitiMin) / 12.0
        val shaahMga = (tzaitStringentMin - alotMin) / 12.0

        val shemaMgaMin = alotMin + 3.0 * shaahMga
        val shemaTanyaMin = netzAmitiMin + 3.0 * shaahTanya
        val tefillahTanyaMin = netzAmitiMin + 4.0 * shaahTanya
        val chatzotMin = solarNoonMinutes
        val minchaGedolahMin = chatzotMin + maxOf(30.0, 0.5 * shaahTanya)
        val minchaKetanahMin = netzAmitiMin + 9.5 * shaahTanya
        val plagHaMinchaMin = netzAmitiMin + 10.75 * shaahTanya

        fun toMillis(minutesFromMidnight: Double): Long =
            midnightMillis + (minutesFromMidnight * 60_000.0).toLong()

        val items = listOf(
            ZmanItem("alot", "Alot HaShachar", "עלות השחר", "Chabad.org · Baal HaTanya (16.9°)", toMillis(alotMin), ZmanCategory.DAWN, true),
            ZmanItem("misheyakir", "Misheyakir", "משיכיר", "Chabad.org · Earliest Tallit & Tefillin", toMillis(misheyakirMin), ZmanCategory.DAWN),
            ZmanItem("netz", "Netz HaChamah", "נץ החמה", "Chabad.org · Visible Sunrise", toMillis(visibleSunriseMin), ZmanCategory.MORNING, true),
            ZmanItem("shema_mga", "Sof Zman Shema (MGA)", "סוף זמן ק״ש (מג״א)", "Chabad.org · Magen Avraham", toMillis(shemaMgaMin), ZmanCategory.MORNING),
            ZmanItem("shema_gra", "Sof Zman Shema (Alter Rebbe)", "סוף זמן ק״ש (בעל התניא)", "Chabad.org · Baal HaTanya", toMillis(shemaTanyaMin), ZmanCategory.MORNING, true),
            ZmanItem("tefillah_gra", "Sof Zman Tefillah", "סוף זמן תפילה", "Chabad.org · Baal HaTanya", toMillis(tefillahTanyaMin), ZmanCategory.MORNING),
            ZmanItem("chatzot", "Chatzot HaYom", "חצות היום", "Chabad.org · Midday", toMillis(chatzotMin), ZmanCategory.MIDDAY),
            ZmanItem("mincha_gedolah", "Mincha Gedolah", "מנחה גדולה", "Chabad.org · Earliest Mincha", toMillis(minchaGedolahMin), ZmanCategory.AFTERNOON),
            ZmanItem("mincha_ketanah", "Mincha Ketanah", "מנחה קטנה", "Chabad.org · Mincha Ketanah", toMillis(minchaKetanahMin), ZmanCategory.AFTERNOON),
            ZmanItem("plag", "Plag HaMincha", "פלג המנחה", "Chabad.org · Baal HaTanya", toMillis(plagHaMinchaMin), ZmanCategory.AFTERNOON),
            ZmanItem("shkiah", "Shkiah", "שקיעה", "Chabad.org · Sunset (Shkiah Amitis)", toMillis(visibleSunsetMin), ZmanCategory.EVENING, true),
            ZmanItem("tzait", "Tzait HaKochavim", "צאת הכוכבים", "Chabad.org · 3 Small Stars (6.0°)", toMillis(tzaitMin), ZmanCategory.EVENING, true)
        )

        return DailyZmanim(
            dateMillis = midnightMillis,
            location = location,
            items = items,
            sunriseMillis = toMillis(visibleSunriseMin),
            sunsetMillis = toMillis(visibleSunsetMin),
            solarNoonMillis = toMillis(chatzotMin),
            alotMillis = toMillis(alotMin),
            tzaitMillis = toMillis(tzaitMin),
            daylightLengthMinutes = (visibleSunsetMin - visibleSunriseMin).roundToInt(),
            shaahZmanitMinutes = shaahTanya.roundToInt(),
            sourceType = com.example.model.ZmanimSourceType.CHABAD_BAAL_HATANYA,
            sourceStatusMessage = "Chabad.org (Baal HaTanya / Alter Rebbe) calculation"
        )
    }

    private fun julianDay(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2.0 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }
}
