package com.chandra.practice.deviceinfo.data.repository

import android.content.Context
import androidx.compose.runtime.Immutable

@Immutable
data class BatteryHistoryPoint(val timeMs: Long, val percent: Int, val tempC: Float, val charging: Boolean)

/**
 * Tiny on-device log of battery level/temperature over time (SharedPreferences, newest last).
 * Points are throttled to one per [MIN_GAP_MS] and capped at [MAX_POINTS] (~2 weeks at 30 min).
 * Fed by the Battery screen and the home-screen widget; never leaves the device.
 */
class BatteryHistoryStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("battery_history", Context.MODE_PRIVATE)

    @Synchronized
    fun record(percent: Int, tempC: Float, charging: Boolean, now: Long = System.currentTimeMillis()) {
        val points = load().toMutableList()
        if (points.isNotEmpty() && now - points.last().timeMs < MIN_GAP_MS) return
        points += BatteryHistoryPoint(now, percent, tempC, charging)
        val trimmed = points.takeLast(MAX_POINTS)
        prefs.edit().putString(KEY, trimmed.joinToString(";") { "${it.timeMs},${it.percent},${it.tempC},${if (it.charging) 1 else 0}" }).apply()
    }

    @Synchronized
    fun load(): List<BatteryHistoryPoint> =
        prefs.getString(KEY, null).orEmpty().split(';').mapNotNull { row ->
            val f = row.split(',')
            if (f.size != 4) null else runCatching {
                BatteryHistoryPoint(f[0].toLong(), f[1].toInt(), f[2].toFloat(), f[3] == "1")
            }.getOrNull()
        }

    @Synchronized
    fun clear() = prefs.edit().remove(KEY).apply()

    private companion object {
        const val KEY = "points"
        const val MIN_GAP_MS = 10 * 60 * 1000L
        const val MAX_POINTS = 700
    }
}
