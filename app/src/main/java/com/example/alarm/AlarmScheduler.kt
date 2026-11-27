package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.model.AlarmEntity
import java.util.Calendar

object AlarmScheduler {

    const val EXTRA_ALARM_ID = "extra_alarm_id"
    const val EXTRA_ALARM_LABEL = "extra_alarm_label"
    const val EXTRA_SOUND_ID = "extra_sound_id"
    const val EXTRA_DURATION_SECONDS = "extra_duration_seconds"
    const val EXTRA_WEATHER_VOLUME = "extra_weather_volume"
    const val EXTRA_SMART_SNOOZE = "extra_smart_snooze"
    const val EXTRA_VIBRATE = "extra_vibrate"
    const val EXTRA_IS_TEST = "extra_is_test"

    fun computeNextTriggerMillis(alarm: AlarmEntity, nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, alarm.hour)
            set(Calendar.MINUTE, alarm.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (alarm.repeatDaysMask == 0) {
            if (cal.timeInMillis <= nowMillis) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            return cal.timeInMillis
        }

        for (dayAdvance in 0..7) {
            val candidate = (cal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, dayAdvance)
            }
            val dowBit = 1 shl (candidate.get(Calendar.DAY_OF_WEEK) - 1)
            if ((alarm.repeatDaysMask and dowBit) != 0 && candidate.timeInMillis > nowMillis) {
                return candidate.timeInMillis
            }
        }
        cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }

    fun scheduleAlarm(context: Context, alarm: AlarmEntity) {
        if (!alarm.isEnabled) {
            cancelAlarm(context, alarm.id)
            return
        }
        val triggerAtMillis = computeNextTriggerMillis(alarm)
        scheduleExactAt(
            context = context,
            requestCode = alarm.id,
            triggerAtMillis = triggerAtMillis,
            alarmId = alarm.id,
            label = alarm.label,
            soundId = alarm.soundId,
            durationSeconds = alarm.durationSeconds,
            weatherVolumeEnabled = alarm.weatherVolumeEnabled,
            smartSnoozeEnabled = alarm.smartSnoozeEnabled,
            vibrateEnabled = alarm.vibrateEnabled
        )
    }

    fun scheduleSmartSnooze(
        context: Context,
        alarmId: Int,
        label: String,
        soundId: String,
        durationSeconds: Int,
        snoozeMinutes: Int
    ): Long {
        val triggerAtMillis = System.currentTimeMillis() + snoozeMinutes * 60_000L
        scheduleExactAt(
            context = context,
            requestCode = 90_000 + alarmId.coerceAtLeast(1),
            triggerAtMillis = triggerAtMillis,
            alarmId = alarmId,
            label = "$label (Snoozed)",
            soundId = soundId,
            durationSeconds = durationSeconds,
            weatherVolumeEnabled = true,
            smartSnoozeEnabled = true,
            vibrateEnabled = true
        )
        return triggerAtMillis
    }

    fun cancelAlarm(context: Context, alarmId: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            alarmId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    private fun scheduleExactAt(
        context: Context,
        requestCode: Int,
        triggerAtMillis: Long,
        alarmId: Int,
        label: String,
        soundId: String,
        durationSeconds: Int,
        weatherVolumeEnabled: Boolean,
        smartSnoozeEnabled: Boolean,
        vibrateEnabled: Boolean
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val receiverIntent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_ALARM_LABEL, label)
            putExtra(EXTRA_SOUND_ID, soundId)
            putExtra(EXTRA_DURATION_SECONDS, durationSeconds)
            putExtra(EXTRA_WEATHER_VOLUME, weatherVolumeEnabled)
            putExtra(EXTRA_SMART_SNOOZE, smartSnoozeEnabled)
            putExtra(EXTRA_VIBRATE, vibrateEnabled)
        }
        val operation = PendingIntent.getBroadcast(
            context,
            requestCode,
            receiverIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val showIntent = PendingIntent.getActivity(
            context,
            requestCode,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                val alarmClockInfo = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
                alarmManager.setAlarmClock(alarmClockInfo, operation)
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    operation
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                operation
            )
        }
    }
}
