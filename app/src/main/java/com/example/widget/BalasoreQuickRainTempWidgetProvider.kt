package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.core.R
import com.example.data.repository.OpenWeatherRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Interactive Android Home Screen Widget (4×2 resizable) dedicated to quick temperature & rain
 * forecasts across Balasore district stations (Balasore Town, Chandipur Beach, Remuna, Soro).
 *
 * Interactive actions directly on the launcher home screen:
 * 1. Station switcher pill (`ACTION_CYCLE_STATION`) -> cycles micro-stations & refreshes live data.
 * 2. Forecast mode pill (`ACTION_TOGGLE_FORECAST_MODE`) -> switches between 12h Hourly Rain & 4-Day.
 * 3. Unit toggle pill (`ACTION_TOGGLE_TEMP_UNIT`) -> switches between °C and °F instantaneously.
 * 4. Tappable forecast slot cards (`ACTION_SELECT_SLOT_0..3`) -> highlights the tapped slot & displays
 *    that slot's detailed temperature, rain probability, and umbrella/coastal advisory.
 * 5. Refresh icon (`ACTION_REFRESH_QUICK_RAIN_TEMP`) -> fetches fresh hourly + daily forecast.
 * 6. Card header/body -> deep-links straight to the Weather screen in [MainActivity].
 */
class BalasoreQuickRainTempWidgetProvider : AppWidgetProvider() {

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
        fetchAndRefreshAsync(context, pendingResult)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateAppWidget(context, appWidgetManager, appWidgetId)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TOGGLE_TEMP_UNIT -> {
                val state = getCachedState(context)
                saveUnitPreference(context, !state.isFahrenheit)
                syncAllWeatherQuickWidgets(context)
            }
            ACTION_TOGGLE_FORECAST_MODE -> {
                val state = getCachedState(context)
                saveDailyModePreference(context, !state.showDailyMode)
                saveSelectedSlotIndex(context, 0)
                syncAllWeatherQuickWidgets(context)
            }
            ACTION_SELECT_SLOT_0 -> {
                saveSelectedSlotIndex(context, 0)
                updateAllWidgets(context)
            }
            ACTION_SELECT_SLOT_1 -> {
                saveSelectedSlotIndex(context, 1)
                updateAllWidgets(context)
            }
            ACTION_SELECT_SLOT_2 -> {
                saveSelectedSlotIndex(context, 2)
                updateAllWidgets(context)
            }
            ACTION_SELECT_SLOT_3 -> {
                saveSelectedSlotIndex(context, 3)
                updateAllWidgets(context)
            }
            ACTION_CYCLE_STATION -> {
                val state = getCachedState(context)
                val nextIndex = (state.stationIndex + 1) % STATIONS.size
                saveStationPreference(context, nextIndex)
                saveSelectedSlotIndex(context, 0)
                syncAllWeatherQuickWidgets(context)
                val pendingResult = goAsync()
                fetchAndRefreshAsync(context, pendingResult)
            }
            ACTION_REFRESH_QUICK_RAIN_TEMP,
            AppWidgetManager.ACTION_APPWIDGET_UPDATE,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                syncAllWeatherQuickWidgets(context)
                val pendingResult = goAsync()
                fetchAndRefreshAsync(context, pendingResult)
            }
        }
    }

    private fun fetchAndRefreshAsync(context: Context, pendingResult: PendingResult?) {
        widgetScope.launch {
            try {
                refreshTelemetrySuspend(context)
            } catch (e: Exception) {
                android.util.Log.w(TAG, "Quick rain/temp widget refresh notice: ${e.message}")
                syncAllWeatherQuickWidgets(context)
            } finally {
                runCatching { pendingResult?.finish() }
            }
        }
    }

    companion object {
        private const val TAG = "BalasoreQuickRainTemp"
        const val ACTION_REFRESH_QUICK_RAIN_TEMP = "com.example.widget.ACTION_REFRESH_QUICK_RAIN_TEMP"
        const val ACTION_TOGGLE_TEMP_UNIT = "com.example.widget.ACTION_QUICK_RAIN_TOGGLE_UNIT"
        const val ACTION_CYCLE_STATION = "com.example.widget.ACTION_QUICK_RAIN_CYCLE_STATION"
        const val ACTION_TOGGLE_FORECAST_MODE = "com.example.widget.ACTION_QUICK_RAIN_TOGGLE_MODE"
        const val ACTION_SELECT_SLOT_0 = "com.example.widget.ACTION_QUICK_RAIN_SELECT_SLOT_0"
        const val ACTION_SELECT_SLOT_1 = "com.example.widget.ACTION_QUICK_RAIN_SELECT_SLOT_1"
        const val ACTION_SELECT_SLOT_2 = "com.example.widget.ACTION_QUICK_RAIN_SELECT_SLOT_2"
        const val ACTION_SELECT_SLOT_3 = "com.example.widget.ACTION_QUICK_RAIN_SELECT_SLOT_3"

        private const val PREFS_NAME = "balasore_quick_rain_temp_widget_prefs"
        private const val KEY_STATION_IDX = "station_idx"
        private const val KEY_IS_FAHRENHEIT = "is_fahrenheit"
        private const val KEY_SHOW_DAILY_MODE = "show_daily_mode"
        private const val KEY_SELECTED_SLOT_IDX = "selected_slot_idx"
        private const val KEY_TEMP_C = "temp_c"
        private const val KEY_FEELS_C = "feels_c"
        private const val KEY_HUMIDITY = "humidity"
        private const val KEY_RAIN_PCT = "rain_pct"
        private const val KEY_CONDITION = "condition"
        private const val KEY_SLOTS_SERIALIZED = "slots_serialized"
        private const val KEY_DAILY_SLOTS_SERIALIZED = "daily_slots_serialized"
        private const val KEY_UPDATED_MS = "updated_ms"

        data class BalasoreStation(
            val id: String,
            val label: String,
            val lat: Double,
            val lon: Double
        )

        data class QuickForecastSlot(
            val timeLabel: String,
            val tempC: Int,
            val rainPct: Int,
            val emoji: String
        )

        data class QuickWidgetState(
            val stationIndex: Int = 0,
            val isFahrenheit: Boolean = false,
            val showDailyMode: Boolean = false,
            val selectedSlotIndex: Int = 0,
            val tempC: Int = 31,
            val feelsLikeC: Int = 34,
            val humidityPct: Int = 74,
            val rainChancePct: Int = 25,
            val condition: String = "Partly Cloudy",
            val slots: List<QuickForecastSlot> = defaultSlots(31),
            val dailySlots: List<QuickForecastSlot> = defaultDailySlots(31),
            val updatedAtMs: Long = 0L
        ) {
            fun activeSlots(): List<QuickForecastSlot> = if (showDailyMode) dailySlots else slots
        }

        val STATIONS = listOf(
            BalasoreStation("balasore", "Balasore Town", OpenWeatherRepository.BALASORE_LAT, OpenWeatherRepository.BALASORE_LON),
            BalasoreStation("chandipur", "Chandipur Beach", 21.4646, 87.0243),
            BalasoreStation("remuna", "Remuna", 21.5315, 86.8833),
            BalasoreStation("soro", "Soro", 21.2882, 86.6889)
        )

        fun defaultSlots(baseTempC: Int): List<QuickForecastSlot> = listOf(
            QuickForecastSlot("Now", baseTempC, 15, "⛅"),
            QuickForecastSlot("+3h", baseTempC + 1, 25, "⛅"),
            QuickForecastSlot("+6h", (baseTempC - 2).coerceAtLeast(18), 55, "🌧️"),
            QuickForecastSlot("+9h", (baseTempC - 4).coerceAtLeast(17), 30, "🌙")
        )

        fun defaultDailySlots(baseTempC: Int): List<QuickForecastSlot> = listOf(
            QuickForecastSlot("Today", baseTempC + 1, 20, "⛅"),
            QuickForecastSlot("Tmrw", baseTempC, 45, "🌦️"),
            QuickForecastSlot("Day 3", (baseTempC - 1).coerceAtLeast(20), 65, "🌧️"),
            QuickForecastSlot("Day 4", baseTempC + 2, 15, "☀️")
        )

        fun formatTemp(tempC: Int, isFahrenheit: Boolean, includeUnit: Boolean = true): String {
            val value = if (isFahrenheit) (tempC * 1.8 + 32.0).roundToInt() else tempC
            return if (includeUnit) {
                "$value${if (isFahrenheit) "°F" else "°C"}"
            } else {
                "$value°"
            }
        }

        fun conditionToEmoji(condition: String, rainPct: Int): String {
            val lower = condition.lowercase(Locale.ROOT)
            return when {
                "thunder" in lower || "storm" in lower -> "⛈️"
                rainPct >= 50 || "rain" in lower || "shower" in lower || "drizzle" in lower -> "🌧️"
                "cloud" in lower || "mist" in lower || "fog" in lower -> "⛅"
                else -> "☀️"
            }
        }

        fun rainOutlookSummary(rainChancePct: Int, humidityPct: Int): String {
            val outlook = when {
                rainChancePct >= 70 -> "Rain Likely ($rainChancePct%) • Carry Umbrella"
                rainChancePct >= 40 -> "Showers Possible ($rainChancePct%)"
                else -> "Dry & Pleasant ($rainChancePct%)"
            }
            return "Hum $humidityPct% • $outlook"
        }

        fun slotAdvisorySummary(
            slot: QuickForecastSlot,
            isFahrenheit: Boolean,
            humidityPct: Int
        ): String {
            val advice = when {
                slot.rainPct >= 70 -> "Carry Umbrella"
                slot.rainPct >= 40 -> "Showers Possible"
                else -> "Clear & Breezy"
            }
            val tempLabel = formatTemp(slot.tempC, isFahrenheit, includeUnit = true)
            return "${slot.timeLabel}: $tempLabel • 💧${slot.rainPct}% $advice • Hum $humidityPct%"
        }

        fun resolveBackgroundDrawable(condition: String, rainChancePct: Int): Int {
            val lower = condition.lowercase(Locale.ROOT)
            return when {
                "thunder" in lower || "storm" in lower || "cyclone" in lower || rainChancePct >= 80 ->
                    R.drawable.bg_widget_weather_storm
                rainChancePct >= 45 || "rain" in lower || "shower" in lower || "drizzle" in lower ->
                    R.drawable.bg_widget_weather_rain
                else -> R.drawable.bg_widget_weather_clear
            }
        }

        fun saveUnitPreference(context: Context, isFahrenheit: Boolean) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_IS_FAHRENHEIT, isFahrenheit)
                .apply()
        }

        fun saveDailyModePreference(context: Context, showDailyMode: Boolean) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_SHOW_DAILY_MODE, showDailyMode)
                .apply()
        }

        fun saveSelectedSlotIndex(context: Context, slotIndex: Int) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_SELECTED_SLOT_IDX, slotIndex.coerceIn(0, 3))
                .apply()
        }

        fun saveStationPreference(context: Context, stationIndex: Int) {
            val safeIdx = ((stationIndex % STATIONS.size) + STATIONS.size) % STATIONS.size
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_STATION_IDX, safeIdx)
                .apply()
        }

        fun serializeSlots(slots: List<QuickForecastSlot>): String =
            slots.take(4).joinToString(";") { slot ->
                "${slot.timeLabel.replace(";", "").replace("|", "")}|${slot.tempC}|${slot.rainPct}|${slot.emoji}"
            }

        fun saveCachedTelemetry(
            context: Context,
            tempC: Int,
            feelsLikeC: Int,
            humidityPct: Int,
            rainChancePct: Int,
            condition: String,
            slots: List<QuickForecastSlot>,
            dailySlots: List<QuickForecastSlot>? = null
        ) {
            val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_TEMP_C, tempC)
                .putInt(KEY_FEELS_C, feelsLikeC)
                .putInt(KEY_HUMIDITY, humidityPct.coerceIn(0, 100))
                .putInt(KEY_RAIN_PCT, rainChancePct.coerceIn(0, 100))
                .putString(KEY_CONDITION, condition)
                .putString(KEY_SLOTS_SERIALIZED, serializeSlots(slots))
                .putLong(KEY_UPDATED_MS, System.currentTimeMillis())
            if (!dailySlots.isNullOrEmpty()) {
                editor.putString(KEY_DAILY_SLOTS_SERIALIZED, serializeSlots(dailySlots))
            }
            editor.apply()
        }

        fun getCachedState(context: Context): QuickWidgetState {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val tempC = prefs.getInt(KEY_TEMP_C, 31)
            val rawSlots = prefs.getString(KEY_SLOTS_SERIALIZED, null)
            val rawDaily = prefs.getString(KEY_DAILY_SLOTS_SERIALIZED, null)
            val parsedSlots = parseSlots(rawSlots, tempC)
            val parsedDaily = parseDailySlots(rawDaily, tempC)
            val stationIdx = prefs.getInt(KEY_STATION_IDX, 0).coerceIn(0, STATIONS.lastIndex)
            return QuickWidgetState(
                stationIndex = stationIdx,
                isFahrenheit = prefs.getBoolean(KEY_IS_FAHRENHEIT, false),
                showDailyMode = prefs.getBoolean(KEY_SHOW_DAILY_MODE, false),
                selectedSlotIndex = prefs.getInt(KEY_SELECTED_SLOT_IDX, 0).coerceIn(0, 3),
                tempC = tempC,
                feelsLikeC = prefs.getInt(KEY_FEELS_C, tempC + 3),
                humidityPct = prefs.getInt(KEY_HUMIDITY, 74).coerceIn(0, 100),
                rainChancePct = prefs.getInt(KEY_RAIN_PCT, 25).coerceIn(0, 100),
                condition = prefs.getString(KEY_CONDITION, "Partly Cloudy") ?: "Partly Cloudy",
                slots = parsedSlots,
                dailySlots = parsedDaily,
                updatedAtMs = prefs.getLong(KEY_UPDATED_MS, 0L)
            )
        }

        internal fun parseSlots(raw: String?, fallbackTempC: Int): List<QuickForecastSlot> {
            return parseSlotsWithFallback(raw, defaultSlots(fallbackTempC))
        }

        internal fun parseDailySlots(raw: String?, fallbackTempC: Int): List<QuickForecastSlot> {
            return parseSlotsWithFallback(raw, defaultDailySlots(fallbackTempC))
        }

        private fun parseSlotsWithFallback(
            raw: String?,
            fallback: List<QuickForecastSlot>
        ): List<QuickForecastSlot> {
            if (raw.isNullOrBlank()) return fallback
            val parsed = raw.split(";").mapNotNull { entry ->
                val parts = entry.split("|")
                if (parts.size >= 4) {
                    val t = parts[1].toIntOrNull() ?: return@mapNotNull null
                    val r = parts[2].toIntOrNull()?.coerceIn(0, 100) ?: return@mapNotNull null
                    QuickForecastSlot(
                        timeLabel = parts[0].ifBlank { "Now" },
                        tempC = t,
                        rainPct = r,
                        emoji = parts[3].ifBlank { "⛅" }
                    )
                } else null
            }
            return if (parsed.size >= 4) parsed.take(4) else fallback
        }

        /**
         * Fetches live Balasore station current weather, hourly rain slots, and 4-day forecast,
         * persists them, and refreshes both the 4×2 Quick Temp & Rain widget and 2×1 Mini widget.
         */
        suspend fun refreshTelemetrySuspend(context: Context) {
            val state = getCachedState(context)
            val station = STATIONS.getOrElse(state.stationIndex) { STATIONS.first() }
            val repo = OpenWeatherRepository(context)
            val currentRes = repo.fetchCurrentWeatherForNode(
                lat = station.lat,
                lon = station.lon,
                nodeName = station.label
            )
            val hourlyRes = repo.fetchHourlyForecast(lat = station.lat, lon = station.lon)
            val dailyRes = repo.fetchFiveDayForecast(lat = station.lat, lon = station.lon)

            var tempC = state.tempC
            var feelsLikeC = state.feelsLikeC
            var humidity = state.humidityPct
            var condition = state.condition

            currentRes.getOrNull()?.let { current ->
                current.main?.temp?.let { tempC = it.roundToInt() }
                current.main?.feelsLike?.let { feelsLikeC = it.roundToInt() }
                current.main?.humidity?.let { humidity = it.coerceIn(0, 100) }
                current.weather.firstOrNull()?.description?.let { raw ->
                    if (raw.isNotBlank()) {
                        condition = raw.replaceFirstChar { ch ->
                            if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
                        }
                    }
                }
            }

            val slots = hourlyRes.getOrNull()?.slots?.take(4).orEmpty()
            val slotPreviews = if (slots.size >= 4) {
                slots.map { slot ->
                    QuickForecastSlot(
                        timeLabel = slot.timeLabel,
                        tempC = slot.tempC.roundToInt(),
                        rainPct = slot.rainChancePercent.coerceIn(0, 100),
                        emoji = conditionToEmoji(slot.conditionMain, slot.rainChancePercent)
                    )
                }
            } else {
                defaultSlots(tempC)
            }

            val dailyItems = dailyRes.getOrNull()?.take(4).orEmpty()
            val dailyPreviews = if (dailyItems.size >= 4) {
                dailyItems.mapIndexed { idx, day ->
                    val shortDay = when {
                        idx == 0 -> "Today"
                        day.dayName.equals("Tomorrow", ignoreCase = true) -> "Tmrw"
                        else -> day.dayName.take(3).ifBlank { "D+${idx + 1}" }
                    }
                    QuickForecastSlot(
                        timeLabel = shortDay,
                        tempC = day.tempMax.roundToInt(),
                        rainPct = day.popPercent.coerceIn(0, 100),
                        emoji = conditionToEmoji(day.conditionDesc.ifBlank { day.conditionMain }, day.popPercent)
                    )
                }
            } else {
                defaultDailySlots(tempC)
            }

            val peakRainPct = maxOf(
                slotPreviews.maxOfOrNull { it.rainPct } ?: 0,
                dailyPreviews.firstOrNull()?.rainPct ?: 0
            ).coerceIn(0, 100)

            saveCachedTelemetry(
                context = context,
                tempC = tempC,
                feelsLikeC = feelsLikeC,
                humidityPct = humidity,
                rainChancePct = peakRainPct,
                condition = condition,
                slots = slotPreviews,
                dailySlots = dailyPreviews
            )
            syncAllWeatherQuickWidgets(context)
        }

        fun syncAllWeatherQuickWidgets(context: Context) {
            updateAllWidgets(context)
            BalasoreMiniTempRainWidgetProvider.updateAllWidgets(context)
        }

        fun updateAllWidgets(context: Context) {
            try {
                val appWidgetManager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, BalasoreQuickRainTempWidgetProvider::class.java)
                val ids = appWidgetManager.getAppWidgetIds(component)
                for (id in ids) {
                    updateAppWidget(context, appWidgetManager, id)
                }
            } catch (e: Exception) {
                android.util.Log.w(TAG, "Failed to update quick rain/temp widgets: ${e.message}")
            }
        }

        fun triggerUpdate(context: Context) {
            context.sendBroadcast(
                Intent(context, BalasoreQuickRainTempWidgetProvider::class.java).apply {
                    action = ACTION_REFRESH_QUICK_RAIN_TEMP
                }
            )
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_balasore_rain_temp_quick)
            val state = getCachedState(context)
            val station = STATIONS.getOrElse(state.stationIndex) { STATIONS.first() }
            val activeSlots = state.activeSlots()
            val safeSelectedIdx = state.selectedSlotIndex.coerceIn(0, (activeSlots.size - 1).coerceAtLeast(0))
            val selectedSlot = activeSlots.getOrNull(safeSelectedIdx)
            val heroEmoji = conditionToEmoji(state.condition, state.rainChancePct)

            // Apply weather-reactive coastal/monsoon/storm background
            views.setInt(
                R.id.widget_qrt_root,
                "setBackgroundResource",
                resolveBackgroundDrawable(state.condition, state.rainChancePct)
            )

            views.setTextViewText(R.id.widget_qrt_station_btn, "📍 ${station.label} ↻")
            views.setTextViewText(R.id.widget_qrt_mode_btn, if (state.showDailyMode) "4-Day ↻" else "12h ↻")
            views.setTextViewText(R.id.widget_qrt_unit_btn, if (state.isFahrenheit) "°F" else "°C")
            views.setTextViewText(R.id.widget_qrt_rain_badge, "💧 ${state.rainChancePct}%")
            views.setTextViewText(
                R.id.widget_qrt_temp,
                formatTemp(state.tempC, state.isFahrenheit, includeUnit = true)
            )
            views.setTextViewText(
                R.id.widget_qrt_condition,
                "$heroEmoji ${state.condition} • Feels ${formatTemp(state.feelsLikeC, state.isFahrenheit, includeUnit = true)}"
            )
            val outlookText = if (selectedSlot != null && safeSelectedIdx > 0) {
                slotAdvisorySummary(selectedSlot, state.isFahrenheit, state.humidityPct)
            } else {
                rainOutlookSummary(state.rainChancePct, state.humidityPct)
            }
            views.setTextViewText(R.id.widget_qrt_rain_outlook, outlookText)

            val slotContainers = listOf(
                R.id.widget_qrt_slot_0 to ACTION_SELECT_SLOT_0,
                R.id.widget_qrt_slot_1 to ACTION_SELECT_SLOT_1,
                R.id.widget_qrt_slot_2 to ACTION_SELECT_SLOT_2,
                R.id.widget_qrt_slot_3 to ACTION_SELECT_SLOT_3
            )
            val slotTextIds = listOf(
                Triple(R.id.widget_qrt_slot_0_time, R.id.widget_qrt_slot_0_temp, R.id.widget_qrt_slot_0_rain),
                Triple(R.id.widget_qrt_slot_1_time, R.id.widget_qrt_slot_1_temp, R.id.widget_qrt_slot_1_rain),
                Triple(R.id.widget_qrt_slot_2_time, R.id.widget_qrt_slot_2_temp, R.id.widget_qrt_slot_2_rain),
                Triple(R.id.widget_qrt_slot_3_time, R.id.widget_qrt_slot_3_temp, R.id.widget_qrt_slot_3_rain)
            )

            slotTextIds.forEachIndexed { idx, (timeId, tempId, rainId) ->
                val slot = activeSlots.getOrNull(idx) ?: return@forEachIndexed
                val (containerId, slotAction) = slotContainers[idx]
                val isSelected = idx == safeSelectedIdx
                views.setInt(
                    containerId,
                    "setBackgroundResource",
                    if (isSelected) R.drawable.bg_widget_slot_selected else R.drawable.bg_widget_slot_default
                )
                views.setTextViewText(timeId, slot.timeLabel)
                views.setTextViewText(
                    tempId,
                    "${slot.emoji} ${formatTemp(slot.tempC, state.isFahrenheit, includeUnit = false)}"
                )
                views.setTextViewText(rainId, "💧 ${slot.rainPct}%")

                val selectSlotIntent = Intent(context, BalasoreQuickRainTempWidgetProvider::class.java).apply {
                    action = slotAction
                }
                val selectSlotPending = PendingIntent.getBroadcast(
                    context,
                    8410 + idx,
                    selectSlotIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(containerId, selectSlotPending)
            }

            // Adaptive vertical density based on launcher widget resize height
            val options = runCatching { appWidgetManager.getAppWidgetOptions(appWidgetId) }.getOrNull()
            val minHeightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120) ?: 120
            views.setViewVisibility(
                R.id.widget_qrt_updated,
                if (minHeightDp < 95) View.GONE else View.VISIBLE
            )

            val updatedLabel = if (state.updatedAtMs > 0L) {
                val fmt = SimpleDateFormat("hh:mm a", Locale.getDefault())
                "Synced ${fmt.format(Date(state.updatedAtMs))} • Tap slot for rain advice"
            } else {
                "Tap any slot for rain outlook • Tap city or 12h/4-Day"
            }
            views.setTextViewText(R.id.widget_qrt_updated, updatedLabel)

            // 1. Tap card body -> Open Weather screen directly in MainActivity
            val openWeatherIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("navigate_to", "WEATHER_WIDGET")
                putExtra("widget_station_id", station.id)
            }
            val openWeatherPending = PendingIntent.getActivity(
                context,
                8401,
                openWeatherIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_qrt_root, openWeatherPending)

            // 2. Tap Station pill -> Cycle Balasore micro-stations
            val cycleStationIntent = Intent(context, BalasoreQuickRainTempWidgetProvider::class.java).apply {
                action = ACTION_CYCLE_STATION
            }
            val cycleStationPending = PendingIntent.getBroadcast(
                context,
                8402,
                cycleStationIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_qrt_station_btn, cycleStationPending)

            // 3. Tap Mode pill -> Toggle 12h Hourly Rain vs 4-Day Forecast
            val toggleModeIntent = Intent(context, BalasoreQuickRainTempWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_FORECAST_MODE
            }
            val toggleModePending = PendingIntent.getBroadcast(
                context,
                8405,
                toggleModeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_qrt_mode_btn, toggleModePending)

            // 4. Tap Unit pill -> Toggle °C / °F
            val toggleUnitIntent = Intent(context, BalasoreQuickRainTempWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_TEMP_UNIT
            }
            val toggleUnitPending = PendingIntent.getBroadcast(
                context,
                8403,
                toggleUnitIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_qrt_unit_btn, toggleUnitPending)

            // 5. Tap Refresh icon -> Fetch live hourly + 4-day rain & temp
            val refreshIntent = Intent(context, BalasoreQuickRainTempWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_QUICK_RAIN_TEMP
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                8404,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_qrt_refresh_btn, refreshPending)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
