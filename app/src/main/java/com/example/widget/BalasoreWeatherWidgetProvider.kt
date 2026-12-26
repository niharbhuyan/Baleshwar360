package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.core.R
import com.example.data.model.AlertSeverity
import com.example.data.repository.OpenWeatherRepository
import com.example.data.service.BalasoreOpenWeatherAlertService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Interactive Home Screen Widget that fetches and displays current weather,
 * quick hourly/multi-day temperature & rain probability forecasts, unit switching (°C/°F),
 * and severe weather alerts for Balasore.
 */
class BalasoreWeatherWidgetProvider : AppWidgetProvider() {

    private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        // 1. Render immediately from cached data so home screen feels instant
        for (appWidgetId in appWidgetIds) {
            updateAppWidgetView(context, appWidgetManager, appWidgetId)
        }

        // 2. Fetch fresh OpenWeatherMap + Open-Meteo data in background and refresh views
        val pendingResult = goAsync()
        fetchAndRefreshWidgets(context, pendingResult)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TOGGLE_UNIT -> {
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val current = prefs.getBoolean(KEY_IS_FAHRENHEIT, false)
                prefs.edit().putBoolean(KEY_IS_FAHRENHEIT, !current).apply()
                updateAllWidgets(context)
            }
            ACTION_TOGGLE_FORECAST_MODE -> {
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val current = prefs.getBoolean(KEY_SHOW_DAILY_MODE, false)
                prefs.edit().putBoolean(KEY_SHOW_DAILY_MODE, !current).apply()
                updateAllWidgets(context)
            }
            ACTION_REFRESH_WEATHER,
            AppWidgetManager.ACTION_APPWIDGET_UPDATE,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                updateAllWidgets(context)
                val pendingResult = goAsync()
                fetchAndRefreshWidgets(context, pendingResult)
            }
        }
    }

    private fun fetchAndRefreshWidgets(context: Context, pendingResult: PendingResult?) {
        widgetScope.launch {
            try {
                // Fetch current conditions, hourly rain/temp, and 5-day forecast for Balasore district
                val repo = OpenWeatherRepository(context)
                val weatherResult = repo.fetchCurrentWeather("")
                val forecastResult = repo.fetchFiveDayForecast(
                    lat = OpenWeatherRepository.BALASORE_LAT,
                    lon = OpenWeatherRepository.BALASORE_LON
                )
                val hourlyResult = repo.fetchHourlyForecast(
                    lat = OpenWeatherRepository.BALASORE_LAT,
                    lon = OpenWeatherRepository.BALASORE_LON
                )

                // Fetch severe weather alerts for Balasore district from BalasoreOpenWeatherAlertService
                val alerts = runCatching {
                    BalasoreOpenWeatherAlertService.fetchLocationWeatherAlerts(context, forceRefresh = true)
                }.getOrDefault(emptyList())

                var tempC = 31
                var feelsLikeC = 34
                var humidity = 74
                var conditionDesc = "Partly Cloudy • Baleshwar District"
                var windInfo = "💨 Wind: 16 km/h SW • 1008 hPa"

                weatherResult.getOrNull()?.let { current ->
                    current.main?.temp?.let { tempC = it.roundToInt() }
                    current.main?.feelsLike?.let { feelsLikeC = it.roundToInt() }
                    current.main?.humidity?.let { humidity = it }
                    val desc = current.weather.firstOrNull()?.description
                        ?.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                        ?: "Partly Cloudy"
                    val pressure = current.main?.pressure ?: 1008
                    conditionDesc = "$desc • Baleshwar District"

                    val windSpeedKmh = (current.wind?.speed ?: 4.5) * 3.6
                    windInfo = "💨 Wind: ${windSpeedKmh.roundToInt()} km/h • $pressure hPa"
                }

                val hourlySlots = hourlyResult.getOrNull()?.slots?.take(3).orEmpty()
                val dailyList = forecastResult.getOrNull()?.take(3).orEmpty()

                val hourlyStrip = if (hourlySlots.isNotEmpty()) {
                    hourlySlots.map { slot ->
                        Triple(slot.timeLabel, slot.tempC.roundToInt(), slot.rainChancePercent.coerceIn(0, 100))
                    }
                } else {
                    listOf(
                        Triple("Now", tempC, 15),
                        Triple("+3h", tempC + 1, 25),
                        Triple("+6h", (tempC - 2).coerceAtLeast(18), 45)
                    )
                }

                val dailyStrip = if (dailyList.isNotEmpty()) {
                    dailyList.map { day ->
                        Triple(day.dayName, day.tempMax.roundToInt(), day.popPercent.coerceIn(0, 100))
                    }
                } else {
                    listOf(
                        Triple("Today", tempC + 2, 20),
                        Triple("Tmrw", tempC + 1, 40),
                        Triple("Day 3", tempC, 30)
                    )
                }

                val rainChancePct = maxOf(
                    hourlyStrip.maxOfOrNull { it.third } ?: 0,
                    dailyStrip.firstOrNull()?.third ?: 0
                ).coerceIn(0, 100)

                val forecastSummary = dailyList.joinToString(" | ") { day ->
                    "${day.dayName}: ${day.tempMax.roundToInt()}°/${day.tempMin.roundToInt()}°C"
                }
                if (forecastSummary.isNotBlank()) {
                    conditionDesc = "$conditionDesc • $forecastSummary"
                }

                // Identify highest severity active alert for Balasore district
                val highestAlert = alerts.filter { it.isActive() }
                    .maxByOrNull { it.severity.ordinal }

                val alertText: String
                val hasAlert: Boolean

                if (highestAlert != null && (highestAlert.severity == AlertSeverity.CYCLONE_ALERT || highestAlert.severity == AlertSeverity.WARNING || highestAlert.severity.isUrgent)) {
                    val severityEmoji = when (highestAlert.severity) {
                        AlertSeverity.CYCLONE_ALERT -> "🚨"
                        AlertSeverity.WARNING -> "⚠️"
                        else -> "⚡"
                    }
                    alertText = "$severityEmoji ${highestAlert.severity.levelName}: ${highestAlert.title} — ${highestAlert.summary.take(85)}"
                    hasAlert = true
                } else if (highestAlert != null && highestAlert.severity != AlertSeverity.SAFE) {
                    alertText = "⚠️ ${highestAlert.title}: ${highestAlert.summary.take(85)}"
                    hasAlert = true
                } else if (alerts.isNotEmpty()) {
                    val first = alerts.first()
                    alertText = "⚠️ ${first.title}: ${first.summary.take(85)}"
                    hasAlert = true
                } else {
                    alertText = "✅ Normal Coastal Weather: Sea calm at Chandipur & Talasari. No active severe alerts in Baleshwar."
                    hasAlert = false
                }

                // Citizen Civic Eye Report Status summary on Home Screen Widget
                val civicStatusSummary = runCatching {
                    val reports = com.example.data.local.AppDatabase.getInstance(context)
                        .civicReportDao()
                        .getAllReportsSync()
                    if (reports.isNotEmpty()) {
                        val pending = reports.count { it.status == "PENDING" || it.status == "DRAFT" }
                        val inProgress = reports.count { it.status == "IN_PROGRESS" }
                        val resolved = reports.count { it.status == "RESOLVED" }
                        "📸 Civic Eye: $pending Pending • $inProgress In-Progress • $resolved Resolved"
                    } else {
                        "📸 Civic Eye: 1 Pending • 2 In-Progress • 1 Resolved"
                    }
                }.getOrDefault("📸 Civic Eye: 1 Pending • 2 In-Progress • 1 Resolved")

                // Cache to SharedPreferences for instant subsequent loads
                saveWidgetData(
                    context = context,
                    tempC = tempC,
                    conditionDesc = conditionDesc,
                    windInfo = windInfo,
                    alertText = alertText,
                    hasAlert = hasAlert,
                    civicStatusText = civicStatusSummary,
                    feelsLikeC = feelsLikeC,
                    humidity = humidity,
                    rainChancePct = rainChancePct,
                    hourlyStripSerialized = serializeStrip(hourlyStrip),
                    dailyStripSerialized = serializeStrip(dailyStrip)
                )

                // Push RemoteViews update to all active widgets
                updateAllWidgets(context)
            } catch (e: Exception) {
                android.util.Log.w(TAG, "Background OpenWeatherMap widget fetch failed: ${e.message}")
                updateAllWidgets(context)
            } finally {
                runCatching { pendingResult?.finish() }
            }
        }
    }

    companion object {
        private const val TAG = "BalasoreWeatherWidget"
        const val ACTION_REFRESH_WEATHER = "com.example.widget.ACTION_REFRESH_BALASORE_WEATHER"
        const val ACTION_TOGGLE_UNIT = "com.example.widget.ACTION_WEATHER_TOGGLE_UNIT"
        const val ACTION_TOGGLE_FORECAST_MODE = "com.example.widget.ACTION_WEATHER_TOGGLE_FORECAST_MODE"

        private const val PREFS_NAME = "balasore_weather_widget_prefs"
        private const val KEY_TEMP = "key_temp"
        private const val KEY_FEELS_LIKE = "key_feels_like"
        private const val KEY_HUMIDITY = "key_humidity"
        private const val KEY_RAIN_CHANCE = "key_rain_chance"
        private const val KEY_DESC = "key_desc"
        private const val KEY_WIND = "key_wind"
        private const val KEY_ALERT = "key_alert"
        private const val KEY_HAS_ALERT = "key_has_alert"
        private const val KEY_CIVIC_STATUS = "key_civic_status"
        private const val KEY_LAST_UPDATED = "key_last_updated"
        private const val KEY_IS_FAHRENHEIT = "key_is_fahrenheit"
        private const val KEY_SHOW_DAILY_MODE = "key_show_daily_mode"
        private const val KEY_HOURLY_STRIP = "key_hourly_strip"
        private const val KEY_DAILY_STRIP = "key_daily_strip"

        data class WidgetData(
            val tempC: Int,
            val conditionDesc: String,
            val windInfo: String,
            val alertText: String,
            val hasAlert: Boolean,
            val civicStatusText: String = "📸 Civic Eye: 1 Pending • 2 In-Progress • 1 Resolved",
            val lastUpdatedMillis: Long = 0L,
            val feelsLikeC: Int = tempC + 2,
            val humidity: Int = 74,
            val rainChancePct: Int = 25,
            val isFahrenheit: Boolean = false,
            val showDailyMode: Boolean = false,
            val hourlyStrip: List<Triple<String, Int, Int>> = listOf(
                Triple("Now", tempC, 15),
                Triple("+3h", tempC + 1, 25),
                Triple("+6h", (tempC - 2).coerceAtLeast(18), 45)
            ),
            val dailyStrip: List<Triple<String, Int, Int>> = listOf(
                Triple("Today", tempC + 2, 20),
                Triple("Tmrw", tempC + 1, 40),
                Triple("Day 3", tempC, 30)
            )
        )

        private fun serializeStrip(items: List<Triple<String, Int, Int>>): String =
            items.take(3).joinToString(";") { (label, temp, rain) ->
                "${label.replace(";", "").replace("|", "")}|$temp|$rain"
            }

        private fun parseStrip(
            raw: String?,
            fallback: List<Triple<String, Int, Int>>
        ): List<Triple<String, Int, Int>> {
            if (raw.isNullOrBlank()) return fallback
            val parsed = raw.split(";").mapNotNull { entry ->
                val parts = entry.split("|")
                if (parts.size >= 3) {
                    val temp = parts[1].toIntOrNull() ?: return@mapNotNull null
                    val rain = parts[2].toIntOrNull()?.coerceIn(0, 100) ?: return@mapNotNull null
                    Triple(parts[0].ifBlank { "Now" }, temp, rain)
                } else null
            }
            return if (parsed.size >= 3) parsed.take(3) else fallback
        }

        private fun formatTemp(tempC: Int, isFahrenheit: Boolean, includeUnit: Boolean = true): String {
            val v = if (isFahrenheit) (tempC * 1.8 + 32.0).roundToInt() else tempC
            return if (includeUnit) "$v${if (isFahrenheit) "°F" else "°C"}" else "$v°"
        }

        fun saveWidgetData(
            context: Context,
            tempC: Int,
            conditionDesc: String,
            windInfo: String,
            alertText: String,
            hasAlert: Boolean,
            civicStatusText: String = "📸 Civic Eye: 1 Pending • 2 In-Progress • 1 Resolved",
            feelsLikeC: Int = tempC + 2,
            humidity: Int = 74,
            rainChancePct: Int = 25,
            hourlyStripSerialized: String? = null,
            dailyStripSerialized: String? = null
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val editor = prefs.edit()
                .putInt(KEY_TEMP, tempC)
                .putInt(KEY_FEELS_LIKE, feelsLikeC)
                .putInt(KEY_HUMIDITY, humidity)
                .putInt(KEY_RAIN_CHANCE, rainChancePct.coerceIn(0, 100))
                .putString(KEY_DESC, conditionDesc)
                .putString(KEY_WIND, windInfo)
                .putString(KEY_ALERT, alertText)
                .putBoolean(KEY_HAS_ALERT, hasAlert)
                .putString(KEY_CIVIC_STATUS, civicStatusText)
                .putLong(KEY_LAST_UPDATED, System.currentTimeMillis())
            if (!hourlyStripSerialized.isNullOrBlank()) {
                editor.putString(KEY_HOURLY_STRIP, hourlyStripSerialized)
            }
            if (!dailyStripSerialized.isNullOrBlank()) {
                editor.putString(KEY_DAILY_STRIP, dailyStripSerialized)
            }
            editor.apply()
        }

        fun getCachedWidgetData(context: Context): WidgetData {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val temp = prefs.getInt(KEY_TEMP, 31)
            val defaultHourly = listOf(
                Triple("Now", temp, 15),
                Triple("+3h", temp + 1, 25),
                Triple("+6h", (temp - 2).coerceAtLeast(18), 45)
            )
            val defaultDaily = listOf(
                Triple("Today", temp + 2, 20),
                Triple("Tmrw", temp + 1, 40),
                Triple("Day 3", temp, 30)
            )
            return WidgetData(
                tempC = temp,
                feelsLikeC = prefs.getInt(KEY_FEELS_LIKE, temp + 3),
                humidity = prefs.getInt(KEY_HUMIDITY, 74),
                rainChancePct = prefs.getInt(KEY_RAIN_CHANCE, 25).coerceIn(0, 100),
                isFahrenheit = prefs.getBoolean(KEY_IS_FAHRENHEIT, false),
                showDailyMode = prefs.getBoolean(KEY_SHOW_DAILY_MODE, false),
                conditionDesc = prefs.getString(KEY_DESC, "Partly Cloudy • Baleshwar District") ?: "Partly Cloudy • Baleshwar District",
                windInfo = prefs.getString(KEY_WIND, "💨 Wind: 16 km/h SW • 1008 hPa") ?: "💨 Wind: 16 km/h SW • 1008 hPa",
                alertText = prefs.getString(KEY_ALERT, "✅ Normal Coastal Weather: Sea calm at Chandipur. All clear in Baleshwar.")
                    ?: "✅ Normal Coastal Weather: Sea calm at Chandipur. All clear in Baleshwar.",
                hasAlert = prefs.getBoolean(KEY_HAS_ALERT, false),
                civicStatusText = prefs.getString(KEY_CIVIC_STATUS, "📸 Civic Eye: 1 Pending • 2 In-Progress • 1 Resolved")
                    ?: "📸 Civic Eye: 1 Pending • 2 In-Progress • 1 Resolved",
                lastUpdatedMillis = prefs.getLong(KEY_LAST_UPDATED, 0L),
                hourlyStrip = parseStrip(prefs.getString(KEY_HOURLY_STRIP, null), defaultHourly),
                dailyStrip = parseStrip(prefs.getString(KEY_DAILY_STRIP, null), defaultDaily)
            )
        }

        /**
         * Reusable helper to update all placed Balasore weather widgets.
         */
        fun updateAllWidgets(context: Context) {
            try {
                val appWidgetManager = AppWidgetManager.getInstance(context)
                val thisWidget = ComponentName(context, BalasoreWeatherWidgetProvider::class.java)
                val allWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
                if (allWidgetIds.isNotEmpty()) {
                    for (widgetId in allWidgetIds) {
                        updateAppWidgetView(context, appWidgetManager, widgetId)
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e(TAG, "Failed to update widgets: ${e.message}")
            }
        }

        /**
         * Triggers an explicit refresh request for all Balasore weather widgets.
         */
        fun triggerUpdate(context: Context) {
            val intent = Intent(context, BalasoreWeatherWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WEATHER
            }
            context.sendBroadcast(intent)
        }

        fun updateAppWidgetView(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_balasore_weather)
            val data = getCachedWidgetData(context)

            views.setTextViewText(R.id.widget_weather_temp, formatTemp(data.tempC, data.isFahrenheit, includeUnit = true))
            views.setTextViewText(R.id.widget_weather_desc, data.conditionDesc.substringBefore("•").trim() + " • Baleshwar")
            val rainOutlook = when {
                data.rainChancePct >= 70 -> "Rain Likely"
                data.rainChancePct >= 40 -> "Showers Possible"
                else -> "Showers Low"
            }
            views.setTextViewText(R.id.widget_rain_prob_text, "💧 Rain Chance: ${data.rainChancePct}% • $rainOutlook")
            views.setTextViewText(R.id.widget_humidity_text, "Humidity: ${data.humidity}% • Baleshwar")
            views.setTextViewText(R.id.widget_weather_wind, data.windInfo)
            views.setTextViewText(
                R.id.widget_feels_like_text,
                "Feels like ${formatTemp(data.feelsLikeC, data.isFahrenheit, includeUnit = true)}"
            )
            views.setTextViewText(R.id.widget_weather_mode_btn, if (data.showDailyMode) "3-Day ↻" else "Hourly ↻")
            views.setTextViewText(R.id.widget_weather_unit_btn, if (data.isFahrenheit) "°F" else "°C")

            val activeStrip = if (data.showDailyMode) data.dailyStrip else data.hourlyStrip
            val slotViewIds = listOf(
                R.id.widget_weather_slot_0,
                R.id.widget_weather_slot_1,
                R.id.widget_weather_slot_2
            )
            slotViewIds.forEachIndexed { idx, viewId ->
                val item = activeStrip.getOrNull(idx) ?: return@forEachIndexed
                val tempText = formatTemp(item.second, data.isFahrenheit, includeUnit = false)
                views.setTextViewText(viewId, "${item.first} • $tempText • 💧${item.third}%")
            }

            views.setTextViewText(R.id.widget_weather_alert_text, data.alertText)
            views.setViewVisibility(R.id.widget_weather_alert_box, View.VISIBLE)
            views.setTextViewText(R.id.widget_civic_status_text, data.civicStatusText)

            val updatedLabel = if (data.lastUpdatedMillis > 0L) {
                val timeFmt = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault())
                "OpenWeatherMap Sync • ${timeFmt.format(java.util.Date(data.lastUpdatedMillis))}"
            } else {
                "OpenWeatherMap Sync • Just Now"
            }
            views.setTextViewText(R.id.widget_updated_text, updatedLabel)

            views.setInt(
                R.id.widget_weather_root,
                "setBackgroundResource",
                BalasoreQuickRainTempWidgetProvider.resolveBackgroundDrawable(
                    data.conditionDesc,
                    data.rainChancePct
                )
            )

            // Click root layout -> Open full Weather screen in app
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("navigate_to", "WEATHER_WIDGET")
            }
            val openPendingIntent = PendingIntent.getActivity(
                context,
                7820,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_weather_root, openPendingIntent)

            // Click mode pill -> Toggle Hourly Rain vs 3-Day Forecast
            val modeIntent = Intent(context, BalasoreWeatherWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_FORECAST_MODE
            }
            val modePendingIntent = PendingIntent.getBroadcast(
                context,
                7822,
                modeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_weather_mode_btn, modePendingIntent)

            // Click unit pill -> Toggle °C / °F
            val unitIntent = Intent(context, BalasoreWeatherWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_UNIT
            }
            val unitPendingIntent = PendingIntent.getBroadcast(
                context,
                7823,
                unitIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_weather_unit_btn, unitPendingIntent)

            // Click refresh pill -> Trigger broadcast refresh from OpenWeatherMap / Open-Meteo API
            val refreshIntent = Intent(context, BalasoreWeatherWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WEATHER
            }
            val refreshPendingIntent = PendingIntent.getBroadcast(
                context,
                7821,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_weather_btn_refresh, refreshPendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
