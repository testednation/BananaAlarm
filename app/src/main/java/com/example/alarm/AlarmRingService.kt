package com.example.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.audio.NaturalSoundEngine
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.repository.WeatherRepository
import com.example.domain.WeatherIntelligence
import com.example.domain.WeatherWakeupVolumeService
import com.example.model.ActiveAlarmRingState
import com.example.model.AlarmEntity
import com.example.model.NaturalSound
import com.example.util.TimeFormatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.roundToInt

class AlarmRingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val soundEngine = NaturalSoundEngine()

    companion object {
        const val CHANNEL_ID = "shachar_gentle_alarm_channel"
        const val NOTIFICATION_ID = 7701

        const val ACTION_START = "com.example.alarm.ACTION_START"
        const val ACTION_DISMISS = "com.example.alarm.ACTION_DISMISS"
        const val ACTION_SMART_SNOOZE = "com.example.alarm.ACTION_SMART_SNOOZE"

        fun createStartIntent(
            context: Context,
            alarmId: Int,
            label: String,
            soundId: String,
            durationSeconds: Int,
            weatherVolumeEnabled: Boolean,
            smartSnoozeEnabled: Boolean,
            vibrateEnabled: Boolean,
            isTestPreview: Boolean = false
        ): Intent = Intent(context, AlarmRingService::class.java).apply {
            action = ACTION_START
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmScheduler.EXTRA_ALARM_LABEL, label)
            putExtra(AlarmScheduler.EXTRA_SOUND_ID, soundId)
            putExtra(AlarmScheduler.EXTRA_DURATION_SECONDS, durationSeconds)
            putExtra(AlarmScheduler.EXTRA_WEATHER_VOLUME, weatherVolumeEnabled)
            putExtra(AlarmScheduler.EXTRA_SMART_SNOOZE, smartSnoozeEnabled)
            putExtra(AlarmScheduler.EXTRA_VIBRATE, vibrateEnabled)
            putExtra(AlarmScheduler.EXTRA_IS_TEST, isTestPreview)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISMISS -> {
                stopRingingAndSelf()
                return START_NOT_STICKY
            }

            ACTION_SMART_SNOOZE -> {
                val state = AlarmRingStateHolder.ringState.value
                if (state.isRinging) {
                    AlarmScheduler.scheduleSmartSnooze(
                        context = this,
                        alarmId = state.alarmId,
                        label = state.label,
                        soundId = state.soundId,
                        durationSeconds = state.totalDurationSeconds,
                        snoozeMinutes = state.smartSnoozeMinutes
                    )
                }
                stopRingingAndSelf()
                return START_NOT_STICKY
            }

            else -> {
                val alarmId = intent?.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1) ?: -1
                val label = intent?.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL) ?: "Gentle Wakeup"
                val soundId = intent?.getStringExtra(AlarmScheduler.EXTRA_SOUND_ID) ?: NaturalSound.DAWN_SONGBIRDS.id
                val durationSec = intent?.getIntExtra(
                    AlarmScheduler.EXTRA_DURATION_SECONDS,
                    AlarmEntity.DEFAULT_ALARM_DURATION_SECONDS
                ) ?: AlarmEntity.DEFAULT_ALARM_DURATION_SECONDS
                val weatherVol = intent?.getBooleanExtra(AlarmScheduler.EXTRA_WEATHER_VOLUME, true) ?: true
                val vibrate = intent?.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true) ?: true
                val isTest = intent?.getBooleanExtra(AlarmScheduler.EXTRA_IS_TEST, false) ?: false

                startGentleWakeup(
                    alarmId = alarmId,
                    label = label,
                    soundId = soundId,
                    durationSeconds = durationSec.coerceIn(
                        AlarmEntity.MIN_DURATION_SECONDS,
                        AlarmEntity.MAX_DURATION_SECONDS
                    ),
                    weatherVolumeEnabled = weatherVol,
                    vibrateEnabled = vibrate,
                    isTestPreview = isTest
                )
            }
        }
        return START_NOT_STICKY
    }

    private fun startGentleWakeup(
        alarmId: Int,
        label: String,
        soundId: String,
        durationSeconds: Int,
        weatherVolumeEnabled: Boolean,
        vibrateEnabled: Boolean,
        isTestPreview: Boolean
    ) {
        ensureNotificationChannel()
        val fallbackSound = NaturalSound.fromId(soundId)
        val initialTitle = if (soundId.startsWith(AlarmEntity.CUSTOM_SOUND_PREFIX)) "Custom Music" else fallbackSound.title
        val initialNotification = buildNotification(label, initialTitle, durationSeconds, 8)
        startForeground(NOTIFICATION_ID, initialNotification)

        serviceScope.launch {
            val prefsRepo = PreferencesRepository(applicationContext)
            val customRingtone = if (soundId.startsWith(AlarmEntity.CUSTOM_SOUND_PREFIX)) {
                runCatching {
                    AppDatabase.getInstance(applicationContext).customRingtoneDao().findById(soundId)
                }.getOrNull()
            } else {
                null
            }
            val resolvedSoundTitle = customRingtone?.title ?: fallbackSound.title
            val isCustomRingtone = customRingtone != null
            val weatherRepo = WeatherRepository(prefsRepo)
            val volumeService = WeatherWakeupVolumeService(weatherRepo, prefsRepo)
            val settings = prefsRepo.getSettingsOnce()

            // Fetch fresh local weather (with fast timeout + cache fallback) and scale volume proportionally
            val resolution = volumeService.resolveWakeupVolume(
                location = settings.location,
                weatherVolumeEnabled = weatherVolumeEnabled && settings.weatherVolumeEnabled,
                scalingBasis = settings.volumeScalingBasis,
                gentlenessBias = settings.gentlenessBias,
                durationSeconds = durationSeconds
            )
            val resolvedWeather = resolution.weather
            val volumeProfile = resolution.profile

            val snoozeRec = WeatherIntelligence.calculateSmartSnooze(
                weather = resolvedWeather,
                mode = settings.smartSnoozeMode
            )
            val weatherSummary = if (resolvedWeather != null) {
                val sourceTag = if (resolution.isFreshFetch) "Live" else "Cached"
                "$sourceTag · ${resolvedWeather.category.label} · ${volumeProfile.adjustmentSummary}"
            } else {
                volumeProfile.adjustmentSummary
            }

            // Update foreground notification with exact smart snooze minutes & resolved ringtone title
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(
                NOTIFICATION_ID,
                buildNotification(label, resolvedSoundTitle, durationSeconds, snoozeRec.minutes)
            )

            AlarmRingStateHolder.update(
                ActiveAlarmRingState(
                    alarmId = alarmId,
                    label = label,
                    soundId = soundId,
                    sound = fallbackSound,
                    soundTitle = resolvedSoundTitle,
                    isCustomRingtone = isCustomRingtone,
                    totalDurationSeconds = durationSeconds,
                    remainingSeconds = durationSeconds,
                    currentVolumePercent = volumeProfile.startPercent,
                    targetPeakVolumePercent = volumeProfile.peakPercent,
                    smartSnoozeMinutes = snoozeRec.minutes,
                    smartSnoozeReason = snoozeRec.rationale,
                    weatherSummary = weatherSummary,
                    isRinging = true,
                    isTestPreview = isTestPreview
                )
            )

            if (vibrateEnabled) {
                triggerGentleVibration()
            }

            val volumeCurve: (Float) -> Float = { elapsed ->
                WeatherIntelligence.volumeAtSecond(
                    elapsedSeconds = elapsed,
                    totalSeconds = durationSeconds.toFloat(),
                    profile = volumeProfile
                )
            }
            val onTickCallback: (Float, Float) -> Unit = { elapsed, gain ->
                val remaining = ceil((durationSeconds - elapsed).toDouble()).toInt().coerceAtLeast(0)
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

            if (customRingtone != null) {
                soundEngine.playCustomAudio(
                    filePath = customRingtone.filePath,
                    durationSeconds = durationSeconds,
                    isAlarmStream = !isTestPreview,
                    volumeAtSecond = volumeCurve,
                    onTick = onTickCallback,
                    onComplete = { stopRingingAndSelf() }
                )
            } else {
                soundEngine.play(
                    sound = fallbackSound,
                    durationSeconds = durationSeconds,
                    isAlarmStream = !isTestPreview,
                    volumeAtSecond = volumeCurve,
                    onTick = onTickCallback,
                    onComplete = { stopRingingAndSelf() }
                )
            }
        }
    }

    private fun triggerGentleVibration() {
        try {
            val pattern = longArrayOf(200, 180, 900, 220, 1200, 260)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun stopRingingAndSelf() {
        soundEngine.stop()
        AlarmRingStateHolder.clear()
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Throwable) {
        }
        stopSelf()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.alarm_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = getString(R.string.alarm_channel_desc)
                    setSound(null, null) // Audio handled by NaturalSoundEngine
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(
        label: String,
        soundTitle: String,
        durationSeconds: Int,
        smartSnoozeMin: Int
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, AlarmRingService::class.java).apply { action = ACTION_DISMISS },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, AlarmRingService::class.java).apply { action = ACTION_SMART_SNOOZE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val durationLabel = TimeFormatters.formatDurationCompact(durationSeconds)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$label · $durationLabel Gentle Alarm")
            .setContentText("$soundTitle · Auto-silences in $durationLabel")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(0, "Smart Snooze (${smartSnoozeMin}m)", snoozeIntent)
            .addAction(0, "Dismiss", dismissIntent)
            .build()
    }

    override fun onDestroy() {
        soundEngine.stop()
        AlarmRingStateHolder.clear()
        serviceScope.cancel()
        super.onDestroy()
    }
}
