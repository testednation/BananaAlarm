package com.example.data.repository

import com.example.data.local.AlarmDao
import com.example.model.AlarmEntity
import com.example.model.NaturalSound
import kotlinx.coroutines.flow.Flow

class AlarmRepository(private val alarmDao: AlarmDao) {

    val alarms: Flow<List<AlarmEntity>> = alarmDao.observeAllAlarms()

    suspend fun getAllAlarmsOnce(): List<AlarmEntity> = alarmDao.getAllAlarmsOnce()

    suspend fun getAlarmById(id: Int): AlarmEntity? = alarmDao.getAlarmById(id)

    suspend fun saveAlarm(alarm: AlarmEntity): Long = alarmDao.insertAlarm(alarm)

    suspend fun updateAlarm(alarm: AlarmEntity) = alarmDao.updateAlarm(alarm)

    suspend fun setEnabled(id: Int, enabled: Boolean) = alarmDao.setAlarmEnabled(id, enabled)

    suspend fun deleteAlarm(id: Int) = alarmDao.deleteAlarmById(id)

    suspend fun seedStarterAlarmsIfEmpty() {
        if (alarmDao.countAlarms() == 0) {
            alarmDao.insertAlarm(
                AlarmEntity(
                    hour = 6,
                    minute = 30,
                    label = "Sunrise Awakening",
                    isEnabled = true,
                    durationSeconds = AlarmEntity.DEFAULT_ALARM_DURATION_SECONDS,
                    soundId = NaturalSound.DAWN_SONGBIRDS.id,
                    smartSnoozeEnabled = true,
                    weatherVolumeEnabled = true,
                    repeatDaysMask = 0b0111110 // Mon–Fri
                )
            )
            alarmDao.insertAlarm(
                AlarmEntity(
                    hour = 7,
                    minute = 15,
                    label = "Rainy Morning Rest",
                    isEnabled = false,
                    durationSeconds = AlarmEntity.DEFAULT_ALARM_DURATION_SECONDS,
                    soundId = NaturalSound.GENTLE_RAIN.id,
                    smartSnoozeEnabled = true,
                    weatherVolumeEnabled = true,
                    repeatDaysMask = 0b1000001 // Sun & Sat
                )
            )
        }
    }
}
