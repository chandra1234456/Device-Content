package com.chandra.practice.deviceinfo.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.chandra.practice.deviceinfo.MainActivity
import com.chandra.practice.deviceinfo.R
import com.chandra.practice.deviceinfo.data.repository.BatteryHistoryStore
import com.chandra.practice.deviceinfo.data.repository.DeviceInfoRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Home-screen widget showing battery, RAM and storage use; tapping it opens the app. */
class DeviceStatsWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val repo = DeviceInfoRepository(context.applicationContext)
                val stats = repo.getQuickStats().associateBy { it.label }
                val battery = repo.batteryDetails()
                // The widget refreshes every ~30 min, which also feeds the battery history chart.
                BatteryHistoryStore(context).record(battery.percent, battery.temperatureC, battery.isCharging)

                val open = PendingIntent.getActivity(
                    context, 0, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                val views = RemoteViews(context.packageName, R.layout.widget_device_stats).apply {
                    setOnClickPendingIntent(R.id.widget_root, open)
                    fun bind(valueId: Int, barId: Int, text: String?, ratio: Float?) {
                        setTextViewText(valueId, text ?: "--")
                        setProgressBar(barId, 100, ((ratio ?: 0f) * 100).toInt().coerceIn(0, 100), false)
                    }
                    bind(R.id.battery_value, R.id.battery_bar, "${battery.percent}%", battery.percent / 100f)
                    bind(R.id.ram_value, R.id.ram_bar, stats["RAM"]?.value, stats["RAM"]?.progress)
                    bind(R.id.storage_value, R.id.storage_bar, stats["Storage"]?.value, stats["Storage"]?.progress)
                }
                manager.updateAppWidget(appWidgetIds, views)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        /** Asks every placed widget to refresh, e.g. after the app has been used. */
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, DeviceStatsWidget::class.java))
            if (ids.isNotEmpty()) {
                context.sendBroadcast(
                    Intent(context, DeviceStatsWidget::class.java)
                        .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
                )
            }
        }
    }
}
