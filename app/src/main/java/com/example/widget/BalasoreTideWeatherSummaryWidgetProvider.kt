package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.core.R
import com.example.data.model.AlertSeverity
import com.example.data.repository.OpenWeatherRepository
import com.example.data.service.BalasoreOpenWeatherAlertService
import com.example.data.service.ChandipurSafeWalkService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt

/**
 * Combined Glanceable Home-Screen Widget:
 * Shows live Chandipur tide height (m), next safe seabed-walk countdown,
 * current Balasore temperature (°C), and severe weather alert badge.
 */
class BalasoreTideWeatherSummaryWidgetProvider : AppWidgetProvider() {

    private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
        refreshLiveWeatherInBackground(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action
        if (action == ACTION_REFRESH_TIDE_WEATHER ||
            action == AppWidgetManager.ACTION_APPWIDGET_UPDATE ||
            action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            updateAllWidgets(context)
            refreshLiveWeatherInBackground(context)
        }
    }

    private fun refreshLiveWeatherInBackground(context: Context) {
        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                val repo = OpenWeatherRepository(context)
                val weatherResult = repo.fetchCurrentWeather("")
                val alerts = runCatching {
                    BalasoreOpenWeatherAlertService.fetchLocationWeatherAlerts(context, forceRefresh = false)
                }.getOrDefault(emptyList())

                val existing = BalasoreWeatherWidgetProvider.getCachedWidgetData(context)
                var tempC = existing.tempC
                var feelsLike = existing.feelsLikeC
                var humidity = existing.humidity
                var desc = existing.conditionDesc
                var windInfo = existing.windInfo

                weatherResult.getOrNull()?.let { current ->
                    current.main?.temp?.let { tempC = it.roundToInt() }
                    current.main?.feelsLike?.let { feelsLike = it.roundToInt() }
                    current.main?.humidity?.let { humidity = it }
                    val weatherText = current.weather.firstOrNull()?.description
                        ?.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                        ?: "Clear Sky"
                    desc = "$weatherText • Balasore"
                    val windKmh = ((current.wind?.speed ?: 4.0) * 3.6).roundToInt()
                    windInfo = "Wind $windKmh km/h • Hum $humidity%"
                }

                val highest = alerts.filter { it.isActive() }.maxByOrNull { it.severity.ordinal }
                val hasAlert = highest != null && highest.severity != AlertSeverity.SAFE
                val alertText = if (highest != null && hasAlert) {
                    "${highest.severity.levelName}: ${highest.title}"
                } else {
                    "Normal Coastal Weather • Chandipur & Balasore"
                }

                BalasoreWeatherWidgetProvider.saveWidgetData(
                    context = context,
                    tempC = tempC,
                    conditionDesc = desc,
                    windInfo = windInfo,
                    alertText = alertText,
                    hasAlert = hasAlert,
                    civicStatusText = existing.civicStatusText,
                    feelsLikeC = feelsLike,
                    humidity = humidity
                )
                updateAllWidgets(context)
            } catch (e: Exception) {
                Log.w(TAG, "Background tide+weather widget refresh fallback: ${e.message}")
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }

    companion object {
        private const val TAG = "TideWeatherSummaryWidget"
        const val ACTION_REFRESH_TIDE_WEATHER = "com.example.widget.ACTION_REFRESH_TIDE_WEATHER_SUMMARY"
        const val ACTION_OPEN_TIDE_WEATHER_HUB = "com.example.action.OPEN_TIDE_WEATHER_WIDGET_HUB"

        fun computeLiveChandipurTideHeightMeters(window: ChandipurSafeWalkService.UpcomingWalkWindow?): Double {
            if (window == null) return 1.5
            val now = System.currentTimeMillis()
            val semiDiurnalMs = 12.42 * 3600 * 1000.0
            val lowMidMs = (window.windowOpenEpochMs + window.windowCloseEpochMs) / 2.0
            val phase = ((now - lowMidMs) / semiDiurnalMs) * 2.0 * PI
            // Chandipur spring/neap tidal envelope ~0.4m (low) to ~3.4m (high)
            val amplitude = if (window.isSpringTide) 1.6 else 1.25
            val meanSeaLevel = 1.9
            val height = meanSeaLevel - amplitude * cos(phase)
            return ((height * 10.0).roundToInt() / 10.0).coerceIn(0.3, 3.8)
        }

        fun updateAllWidgets(context: Context) {
            try {
                val appWidgetManager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, BalasoreTideWeatherSummaryWidgetProvider::class.java)
                val ids = appWidgetManager.getAppWidgetIds(component)
                for (id in ids) {
                    updateAppWidget(context, appWidgetManager, id)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to update summary widgets: ${e.message}")
            }
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_tide_weather_summary)
            val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())

            val window = runCatching {
                ChandipurSafeWalkService.calculateNextSafeWalkWindow(context)
            }.getOrNull()

            val tideHeight = computeLiveChandipurTideHeightMeters(window)
            val weather = BalasoreWeatherWidgetProvider.getCachedWidgetData(context)

            views.setTextViewText(R.id.widget_tw_tide_height, String.format(Locale.US, "%.1fm", tideHeight))
            views.setTextViewText(R.id.widget_tw_temp, "${weather.tempC}°C • BLS")

            if (weather.hasAlert) {
                views.setTextViewText(R.id.widget_tw_alert_badge, "⚠ ALERT")
            } else {
                views.setTextViewText(R.id.widget_tw_alert_badge, "CLEAR")
            }

            if (window != null) {
                val recKm = String.format(Locale.US, "%.1f", window.estimatedRecessionKm)
                if (window.isCurrentlyInWindow) {
                    val statusHeader = if (window.isEndingSoon) {
                        "⚠ TIDE RISING • RETURN TO SHORE"
                    } else {
                        "🟢 SAFE SEABED WALK OPEN (~$recKm km)"
                    }
                    views.setTextViewText(R.id.widget_tw_walk_status, statusHeader)
                    views.setTextViewText(
                        R.id.widget_tw_walk_countdown,
                        "${window.minutesRemainingInWindow}m left until ${timeFmt.format(Date(window.windowCloseEpochMs))}"
                    )
                } else {
                    val minsUntilOpen = ((window.windowOpenEpochMs - System.currentTimeMillis()) / 60_000L)
                        .coerceAtLeast(0L)
                    val hrs = minsUntilOpen / 60
                    val mins = minsUntilOpen % 60
                    val countdownStr = if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
                    views.setTextViewText(R.id.widget_tw_walk_status, "⏳ NEXT SAFE WALK IN $countdownStr")
                    views.setTextViewText(
                        R.id.widget_tw_walk_countdown,
                        "Window: ${timeFmt.format(Date(window.windowOpenEpochMs))} – ${timeFmt.format(Date(window.windowCloseEpochMs))}"
                    )
                }
            } else {
                views.setTextViewText(R.id.widget_tw_walk_status, "🌊 CHANDIPUR TIDAL TELEMETRY")
                views.setTextViewText(R.id.widget_tw_walk_countdown, "Tap to load live tide schedule")
            }

            val cleanCondition = weather.conditionDesc.substringBefore("•").trim()
            views.setTextViewText(
                R.id.widget_tw_weather_summary,
                "$cleanCondition • Feels ${weather.feelsLikeC}°C • Hum ${weather.humidity}%"
            )

            val footerText = if (weather.hasAlert) {
                weather.alertText
            } else {
                "Synced ${timeFmt.format(Date())} • Tap for Tide & Weather Hub"
            }
            views.setTextViewText(R.id.widget_tw_footer, footerText)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_OPEN_TIDE_WEATHER_HUB
                putExtra("open_feature_sheet", "TIDE_WEATHER_GLANCE_WIDGET_HUB")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                appWidgetId * 10 + 31,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_tw_root, openPending)

            val refreshIntent = Intent(context, BalasoreTideWeatherSummaryWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_TIDE_WEATHER
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                appWidgetId * 10 + 32,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_tw_btn_refresh, refreshPending)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
