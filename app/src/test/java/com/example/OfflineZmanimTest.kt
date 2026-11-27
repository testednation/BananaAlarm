package com.example

import com.example.data.repository.ZmanimRepository
import com.example.domain.ZmanimCalculator
import com.example.model.AlarmEntity
import com.example.model.GeoLocation
import com.example.model.ZmanimSourceType
import com.example.util.TimeFormatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
class OfflineZmanimTest {

    @Test
    fun parseHebcalMultiDayRangeJson_returnsSortedDailyZmanim() {
        val sampleJson = """
            {
              "date": { "start": "2026-05-01", "end": "2026-05-02" },
              "times": {
                "alotHaShachar": {
                  "2026-05-01": "2026-05-01T04:42:00+03:00",
                  "2026-05-02": "2026-05-02T04:41:00+03:00"
                },
                "sunrise": {
                  "2026-05-01": "2026-05-01T05:54:00+03:00",
                  "2026-05-02": "2026-05-02T05:53:00+03:00"
                },
                "sofZmanShma": {
                  "2026-05-01": "2026-05-01T09:15:00+03:00",
                  "2026-05-02": "2026-05-02T09:14:00+03:00"
                },
                "chatzot": {
                  "2026-05-01": "2026-05-01T12:36:00+03:00",
                  "2026-05-02": "2026-05-02T12:36:00+03:00"
                },
                "sunset": {
                  "2026-05-01": "2026-05-01T19:18:00+03:00",
                  "2026-05-02": "2026-05-02T19:19:00+03:00"
                },
                "tzeit85deg": {
                  "2026-05-01": "2026-05-01T19:56:00+03:00",
                  "2026-05-02": "2026-05-02T19:57:00+03:00"
                }
              }
            }
        """.trimIndent()

        val repo = ZmanimRepository(offlineZmanimDao = null)
        val parsed = repo.parseHebcalRangeJson(sampleJson, GeoLocation.DEFAULT_JERUSALEM, expectedDays = 7)

        assertEquals(2, parsed.size)
        assertEquals("2026-05-01", parsed[0].first)
        assertEquals("2026-05-02", parsed[1].first)
        assertEquals(ZmanimSourceType.HEBCAL_LIVE, parsed[0].second.sourceType)
        assertTrue(parsed[0].second.items.any { it.key == "shema_gra" })
        assertTrue(parsed[0].second.sunriseMillis < parsed[0].second.sunsetMillis)
    }

    @Test
    fun parseHebcalSingleDayJson_parsesStringTimestamps() {
        val singleDayJson = """
            {
              "date": "2026-05-01",
              "times": {
                "alotHaShachar": "2026-05-01T04:42:00+03:00",
                "sunrise": "2026-05-01T05:54:00+03:00",
                "sofZmanShma": "2026-05-01T09:15:00+03:00",
                "chatzot": "2026-05-01T12:36:00+03:00",
                "sunset": "2026-05-01T19:18:00+03:00",
                "tzeit85deg": "2026-05-01T19:56:00+03:00"
              }
            }
        """.trimIndent()

        val repo = ZmanimRepository(offlineZmanimDao = null)
        val parsed = repo.parseHebcalRangeJson(singleDayJson, GeoLocation.DEFAULT_JERUSALEM, expectedDays = 1)

        assertEquals(1, parsed.size)
        assertEquals("2026-05-01", parsed[0].first)
        assertEquals(6, parsed[0].second.items.size)
    }

    @Test
    fun calculateChabadBaalHaTanya_producesChronologicalAlterRebbeZmanim() {
        val chabad = ZmanimCalculator.calculateChabadBaalHaTanya(
            location = GeoLocation.DEFAULT_JERUSALEM,
            dayOffset = 0,
            timeZone = TimeZone.getTimeZone("Asia/Jerusalem")
        )

        assertEquals(ZmanimSourceType.CHABAD_BAAL_HATANYA, chabad.sourceType)
        assertTrue(chabad.items.size >= 10)
        assertTrue(chabad.alotMillis < chabad.sunriseMillis)
        assertTrue(chabad.sunriseMillis < chabad.solarNoonMillis)
        assertTrue(chabad.solarNoonMillis < chabad.sunsetMillis)
        assertTrue(chabad.sunsetMillis < chabad.tzaitMillis)
    }

    @Test
    fun formatDurationCompact_andCustomSoundFlag_workProperly() {
        assertEquals("10s", TimeFormatters.formatDurationCompact(10))
        assertEquals("1m", TimeFormatters.formatDurationCompact(60))
        assertEquals("1m 30s", TimeFormatters.formatDurationCompact(90))
        assertEquals("10m", TimeFormatters.formatDurationCompact(600))

        val naturalAlarm = AlarmEntity(hour = 7, minute = 0, soundId = "dawn_songbirds")
        val customAlarm = AlarmEntity(hour = 7, minute = 0, soundId = "${AlarmEntity.CUSTOM_SOUND_PREFIX}abc123")
        assertFalse(naturalAlarm.isCustomSound)
        assertTrue(customAlarm.isCustomSound)
    }
}
