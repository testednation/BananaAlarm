package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.model.AlarmEntity
import com.example.model.NaturalSound

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1)
        val label = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL) ?: "Gentle Wakeup"
        val soundId = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_ID) ?: NaturalSound.DAWN_SONGBIRDS.id
        val duration = intent.getIntExtra(
            AlarmScheduler.EXTRA_DURATION_SECONDS,
            AlarmEntity.DEFAULT_ALARM_DURATION_SECONDS
        )
        val weatherVol = intent.getBooleanExtra(AlarmScheduler.EXTRA_WEATHER_VOLUME, true)
        val smartSnooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_SMART_SNOOZE, true)
        val vibrate = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true)

        val serviceIntent = AlarmRingService.createStartIntent(
            context = context,
            alarmId = alarmId,
            label = label,
            soundId = soundId,
            durationSeconds = duration,
            weatherVolumeEnabled = weatherVol,
            smartSnoozeEnabled = smartSnooze,
            vibrateEnabled = vibrate,
            isTestPreview = false
        )
        ContextCompat.startForegroundService(context, serviceIntent)
    }
}
