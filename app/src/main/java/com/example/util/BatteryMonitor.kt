package com.example.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

data class BatteryStatus(
    val isPluggedIn: Boolean = true,
    val batteryPercent: Int = 100,
    val isSystemPowerSave: Boolean = false
)

/**
 * Observes real Android battery & charging state via ACTION_BATTERY_CHANGED
 * and PowerManager without requiring any manifest permissions.
 */
object BatteryMonitor {

    fun readCurrentStatus(context: Context): BatteryStatus {
        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        return parseBatteryIntent(context, batteryIntent)
    }

    fun observeBatteryStatus(context: Context): Flow<BatteryStatus> = callbackFlow {
        val appContext = context.applicationContext
        trySend(readCurrentStatus(appContext))

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val status = if (intent?.action == Intent.ACTION_BATTERY_CHANGED) {
                    parseBatteryIntent(appContext, intent)
                } else {
                    readCurrentStatus(appContext)
                }
                trySend(status)
            }
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            appContext.registerReceiver(receiver, filter)
        }

        awaitClose {
            runCatching { appContext.unregisterReceiver(receiver) }
        }
    }.distinctUntilChanged()

    private fun parseBatteryIntent(context: Context, intent: Intent?): BatteryStatus {
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
        val isPlugged = plugged == BatteryManager.BATTERY_PLUGGED_AC ||
            plugged == BatteryManager.BATTERY_PLUGGED_USB ||
            plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                plugged == BatteryManager.BATTERY_PLUGGED_DOCK)

        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val percent = if (level >= 0 && scale > 0) {
            ((level * 100f) / scale.toFloat()).toInt().coerceIn(0, 100)
        } else {
            100
        }

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val systemPowerSave = runCatching { pm?.isPowerSaveMode == true }.getOrDefault(false)

        return BatteryStatus(
            isPluggedIn = isPlugged,
            batteryPercent = percent,
            isSystemPowerSave = systemPowerSave
        )
    }
}
