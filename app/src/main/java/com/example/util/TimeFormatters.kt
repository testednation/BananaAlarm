package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object TimeFormatters {

    fun formatClockTime(hour24: Int, minute: Int, use24Hour: Boolean): Pair<String, String> {
        return if (use24Hour) {
            String.format(Locale.US, "%02d:%02d", hour24, minute) to ""
        } else {
            val amPm = if (hour24 < 12) "AM" else "PM"
            val hour12 = when {
                hour24 == 0 -> 12
                hour24 > 12 -> hour24 - 12
                else -> hour24
            }
            String.format(Locale.US, "%d:%02d", hour12, minute) to amPm
        }
    }

    fun formatMillisTime(millis: Long, use24Hour: Boolean, includeSeconds: Boolean = false): String {
        val pattern = when {
            use24Hour && includeSeconds -> "HH:mm:ss"
            use24Hour -> "HH:mm"
            includeSeconds -> "h:mm:ss a"
            else -> "h:mm a"
        }
        return SimpleDateFormat(pattern, Locale.US).format(Date(millis))
    }

    fun formatMillisClockParts(
        millis: Long,
        use24Hour: Boolean,
        includeSeconds: Boolean = false
    ): Triple<String, String, String> {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val h24 = cal.get(Calendar.HOUR_OF_DAY)
        val min = cal.get(Calendar.MINUTE)
        val sec = cal.get(Calendar.SECOND)
        val (hm, amPm) = formatClockTime(h24, min, use24Hour)
        val secStr = if (includeSeconds) String.format(Locale.US, ":%02d", sec) else ""
        return Triple(hm, secStr, amPm)
    }

    fun formatDateHeader(millis: Long): String {
        return SimpleDateFormat("EEE, MMM d", Locale.US).format(Date(millis))
    }

    fun formatFullDate(millis: Long): String {
        return SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.US).format(Date(millis))
    }

    fun formatCountdown(targetMillis: Long, nowMillis: Long): String {
        val diff = (targetMillis - nowMillis).coerceAtLeast(0L)
        val totalMinutes = diff / 60_000L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        val seconds = (diff / 1000L) % 60L
        return when {
            hours > 0 -> "${hours}h ${minutes}m"
            minutes > 0 -> "${minutes}m ${seconds}s"
            else -> "${seconds}s"
        }
    }

    fun formatRepeatDays(mask: Int): String {
        if (mask == 0) return "Once"
        if (mask == 0b1111111) return "Every day"
        if (mask == 0b0111110) return "Weekdays"
        if (mask == 0b1000001) return "Weekends"
        val labels = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        return labels.filterIndexed { index, _ -> (mask and (1 shl index)) != 0 }
            .joinToString(", ")
    }

    fun formatTemp(tempC: Double, useCelsius: Boolean): String {
        return if (useCelsius) {
            "${Math.round(tempC)}°C"
        } else {
            "${Math.round(tempC * 9.0 / 5.0 + 32.0)}°F"
        }
    }

    fun formatDurationCompact(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return when {
            mins == 0 -> "${secs}s"
            secs == 0 -> "${mins}m"
            else -> "${mins}m ${secs}s"
        }
    }
}
