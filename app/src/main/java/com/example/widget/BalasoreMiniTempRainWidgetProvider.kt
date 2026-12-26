package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.core.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Compact 2×1 / 3×1 Interactive Home Screen Widget for quick Balasore temperature,
 * live rain probability, umbrella guidance, and next-hours forecast glanceability.
 *
 * Shares station, temperature unit, and forecast telemetry with [BalasoreQuickRainTempWidgetProvider]
 * so both compact and expanded Balasore weather widgets stay seamlessly synchronized.
 */
class BalasoreMiniTempRainWidgetProvider : AppWidgetProvider() {

    private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
        val pendingResult = goAsync()
        refreshAsync(context, pendingResult)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_MINI_TOGGLE_UNIT -> {
                val state = BalasoreQuickRainTempWidgetProvider.getCachedState(context)
                BalasoreQuickRainTempWidgetProvider.saveUnitPreference(context, !state.isFahrenheit)
                BalasoreQuickRainTempWidgetProvider.syncAllWeatherQuickWidgets(context)
            }
            ACTION_MINI_CYCLE_STATION -> {
                val state = BalasoreQuickRainTempWidgetProvider.getCachedState(context)
                val nextIdx = (state.stationIndex + 1) % BalasoreQuickRainTempWidgetProvider.STATIONS.size
                BalasoreQuickRainTempWidgetProvider.saveStationPreference(context, nextIdx)
                BalasoreQuickRainTempWidgetProvider.syncAllWeatherQuickWidgets(context)
                val pendingResult = goAsync()
                refreshAsync(context, pendingResult)
            }
            ACTION_MINI_REFRESH,
            AppWidgetManager.ACTION_APPWIDGET_UPDATE,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                updateAllWidgets(context)
                val pendingResult = goAsync()
                refreshAsync(context, pendingResult)
            }
        }
    }

    private fun refreshAsync(context: Context, pendingResult: PendingResult?) {
        widgetScope.launch {
            try {
                BalasoreQuickRainTempWidgetProvider.refreshTelemetrySuspend(context)
            } catch (e: Exception) {
                android.util.Log.w(TAG, "Mini temp & rain widget refresh notice: ${e.message}")
                updateAllWidgets(context)
            } finally {
                runCatching { pendingResult?.finish() }
            }
        }
    }

    companion object {
        private const val TAG = "BalasoreMiniTempRain"
        const val ACTION_MINI_REFRESH = "com.example.widget.ACTION_MINI_TEMP_RAIN_REFRESH"
        const val ACTION_MINI_TOGGLE_UNIT = "com.example.widget.ACTION_MINI_TEMP_RAIN_TOGGLE_UNIT"
        const val ACTION_MINI_CYCLE_STATION = "com.example.widget.ACTION_MINI_TEMP_RAIN_CYCLE_STATION"

        fun compactRainBadge(rainChancePct: Int): String = when {
            rainChancePct >= 70 -> "☔ ${rainChancePct}% • Umbrella"
            rainChancePct >= 40 -> "🌦️ ${rainChancePct}% • Showers"
            else -> "💧 ${rainChancePct}% • Dry"
        }

        fun compactNextSlotsSummary(
            slots: List<BalasoreQuickRainTempWidgetProvider.Companion.QuickForecastSlot>,
            isFahrenheit: Boolean
        ): String {
            val preview = slots.drop(1).take(2).ifEmpty { slots.take(2) }
            if (preview.isEmpty()) return "Live Balasore Forecast"
            return preview.joinToString(" • ") { slot ->
                val temp = BalasoreQuickRainTempWidgetProvider.formatTemp(
                    slot.tempC,
                    isFahrenheit,
                    includeUnit = false
                )
                "${slot.timeLabel} $temp (${slot.rainPct}%)"
            }
        }

        fun updateAllWidgets(context: Context) {
            try {
                val appWidgetManager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, BalasoreMiniTempRainWidgetProvider::class.java)
                val ids = appWidgetManager.getAppWidgetIds(component)
                for (id in ids) {
                    updateAppWidget(context, appWidgetManager, id)
                }
            } catch (e: Exception) {
                android.util.Log.w(TAG, "Failed to update mini temp/rain widgets: ${e.message}")
            }
        }

        fun triggerUpdate(context: Context) {
            context.sendBroadcast(
                Intent(context, BalasoreMiniTempRainWidgetProvider::class.java).apply {
                    action = ACTION_MINI_REFRESH
                }
            )
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_balasore_mini_temp_rain)
            val state = BalasoreQuickRainTempWidgetProvider.getCachedState(context)
            val station = BalasoreQuickRainTempWidgetProvider.STATIONS.getOrElse(state.stationIndex) {
                BalasoreQuickRainTempWidgetProvider.STATIONS.first()
            }

            views.setInt(
                R.id.widget_mini_root,
                "setBackgroundResource",
                BalasoreQuickRainTempWidgetProvider.resolveBackgroundDrawable(
                    state.condition,
                    state.rainChancePct
                )
            )
            views.setTextViewText(R.id.widget_mini_station_btn, "📍 ${station.label} ↻")
            views.setTextViewText(R.id.widget_mini_unit_btn, if (state.isFahrenheit) "°F" else "°C")
            views.setTextViewText(
                R.id.widget_mini_temp,
                BalasoreQuickRainTempWidgetProvider.formatTemp(state.tempC, state.isFahrenheit, includeUnit = true)
            )
            views.setTextViewText(R.id.widget_mini_rain_pill, compactRainBadge(state.rainChancePct))
            views.setTextViewText(
                R.id.widget_mini_next_slots,
                compactNextSlotsSummary(state.slots, state.isFahrenheit)
            )

            // 1. Tap widget body -> open Weather screen directly
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("navigate_to", "WEATHER_WIDGET")
                putExtra("widget_station_id", station.id)
            }
            val openPending = PendingIntent.getActivity(
                context,
                8501,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_mini_root, openPending)

            // 2. Tap station label -> cycle Balasore micro-stations
            val stationIntent = Intent(context, BalasoreMiniTempRainWidgetProvider::class.java).apply {
                action = ACTION_MINI_CYCLE_STATION
            }
            val stationPending = PendingIntent.getBroadcast(
                context,
                8502,
                stationIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_mini_station_btn, stationPending)

            // 3. Tap unit pill -> toggle °C / °F
            val unitIntent = Intent(context, BalasoreMiniTempRainWidgetProvider::class.java).apply {
                action = ACTION_MINI_TOGGLE_UNIT
            }
            val unitPending = PendingIntent.getBroadcast(
                context,
                8503,
                unitIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_mini_unit_btn, unitPending)

            // 4. Tap refresh -> live telemetry pull
            val refreshIntent = Intent(context, BalasoreMiniTempRainWidgetProvider::class.java).apply {
                action = ACTION_MINI_REFRESH
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                8504,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_mini_refresh_btn, refreshPending)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
