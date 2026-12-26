package com.example.data.notification

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.fcm.FcmManager
import com.example.data.fcm.FcmSevereWeatherHandler
import com.example.data.local.AppDatabase
import com.example.data.remote.OpenWeatherAlertDto
import com.example.data.remote.OpenWeatherCurrentResponse
import com.example.data.remote.OpenWeatherForecastItem
import com.example.data.repository.OpenWeatherRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * Detected severe weather condition for Balasore derived from OpenWeatherMap API payloads.
 */
data class SevereWeatherDetection(
    val alertLevel: String,
    val title: String,
    val message: String,
    val fingerprint: String
)

/**
 * Persisted telemetry summary of the most recent hourly OpenWeatherMap alert check.
 */
data class HourlyWeatherWorkerRunSummary(
    val lastCheckedEpochMs: Long = 0L,
    val severeAlertDetected: Boolean = false,
    val notificationDispatched: Boolean = false,
    val alertLevel: String = "NORMAL",
    val alertTitle: String = "",
    val statusReason: String = "NOT_RUN"
)

/**
 * Hourly background WorkManager task that queries the OpenWeatherMap API
 * (One Call official alerts, `/data/2.5/weather`, and `/data/2.5/forecast`)
 * for the Balasore region (21.4934° N, 86.9135° E), evaluates severe weather hazards
 * (official IMD/OWM alerts, cyclone/squall, thunderstorm, heavy rainfall mm/h, high winds,
 * extreme heatwave), updates Room weather cache, and sends a high-priority local push notification
 * whenever a severe alert is detected.
 */
class BalasoreSevereWeatherAlertWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val nowMs = System.currentTimeMillis()
        if (!FcmManager.isWeatherAlertsEnabled(applicationContext)) {
            Log.d(TAG, "Weather alerts disabled by user preference; skipping hourly OpenWeatherMap check.")
            recordRunSummary(
                context = applicationContext,
                summary = HourlyWeatherWorkerRunSummary(
                    lastCheckedEpochMs = nowMs,
                    severeAlertDetected = false,
                    notificationDispatched = false,
                    alertLevel = "DISABLED",
                    statusReason = "USER_OPT_OUT"
                )
            )
            return Result.success(
                workDataOf(
                    KEY_LAST_CHECK_MS to nowMs,
                    KEY_SEVERE_DETECTED to false,
                    KEY_NOTIFICATION_DISPATCHED to false,
                    KEY_STATUS_REASON to "USER_OPT_OUT"
                )
            )
        }

        val fcmMessageId = inputData.getString(KEY_FCM_MESSAGE_ID)
        val forceNotify = inputData.getBoolean(KEY_FORCE_NOTIFY, false)

        // Ensure Firebase Cloud Messaging topic subscription for Balasore severe weather stays active
        FcmSevereWeatherHandler.ensureFcmTopicSubscription(applicationContext)

        return try {
            val repo = OpenWeatherRepository(applicationContext)
            val officialAlerts = repo.fetchOfficialWeatherAlerts().getOrNull().orEmpty()
            val currentWeather = repo.fetchCurrentWeather().getOrNull()
            val forecastItems = repo.fetchFiveDayForecast().getOrNull()
                ?.firstOrNull()
                ?.hourlySlots
                .orEmpty()

            if (currentWeather == null && officialAlerts.isEmpty()) {
                Log.w(TAG, "OpenWeatherMap weather & alerts unavailable; will retry with exponential backoff.")
                return if (runAttemptCount < 3) Result.retry() else Result.failure(
                    workDataOf(
                        KEY_LAST_CHECK_MS to nowMs,
                        KEY_STATUS_REASON to "UPSTREAM_UNAVAILABLE"
                    )
                )
            }

            val severeWarning = evaluateSevereWeatherWarning(
                current = currentWeather,
                upcomingForecast = forecastItems,
                officialAlerts = officialAlerts
            )
            if (severeWarning != null) {
                if (currentWeather != null) {
                    updateLocalWeatherCache(currentWeather, severeWarning)
                }
                val matchingOfficialAlert = officialAlerts.firstOrNull {
                    FcmSevereWeatherHandler.isSevereAlert(it)
                }
                val validFromMs = matchingOfficialAlert?.start?.times(1000L)
                    ?.takeIf { it > 0L } ?: nowMs
                val validUntilMs = matchingOfficialAlert?.end?.times(1000L)
                    ?.takeIf { it > validFromMs } ?: (validFromMs + 6L * 60L * 60L * 1000L)

                val dispatchResult = FcmSevereWeatherHandler.handleOpenWeatherSevereAlert(
                    context = applicationContext,
                    detection = severeWarning,
                    senderName = matchingOfficialAlert?.senderName,
                    fcmMessageId = fcmMessageId,
                    validFromMillis = validFromMs,
                    validUntilMillis = validUntilMs,
                    forceNotify = forceNotify
                )
                recordRunSummary(
                    context = applicationContext,
                    summary = HourlyWeatherWorkerRunSummary(
                        lastCheckedEpochMs = nowMs,
                        severeAlertDetected = true,
                        notificationDispatched = dispatchResult.dispatched,
                        alertLevel = severeWarning.alertLevel,
                        alertTitle = severeWarning.title,
                        statusReason = dispatchResult.reason
                    )
                )
                Log.i(
                    TAG,
                    "Hourly Balasore OpenWeatherMap severe alert check finished (${dispatchResult.reason}): ${severeWarning.title}"
                )
                return Result.success(
                    workDataOf(
                        KEY_LAST_CHECK_MS to nowMs,
                        KEY_SEVERE_DETECTED to true,
                        KEY_NOTIFICATION_DISPATCHED to dispatchResult.dispatched,
                        KEY_ALERT_LEVEL to severeWarning.alertLevel,
                        KEY_ALERT_TITLE to severeWarning.title,
                        KEY_STATUS_REASON to dispatchResult.reason
                    )
                )
            } else {
                recordRunSummary(
                    context = applicationContext,
                    summary = HourlyWeatherWorkerRunSummary(
                        lastCheckedEpochMs = nowMs,
                        severeAlertDetected = false,
                        notificationDispatched = false,
                        alertLevel = "NORMAL",
                        alertTitle = "",
                        statusReason = "NO_SEVERE_ALERT"
                    )
                )
                Log.d(TAG, "Hourly Balasore OpenWeatherMap check completed: no severe weather alerts active.")
            }

            Result.success(
                workDataOf(
                    KEY_LAST_CHECK_MS to nowMs,
                    KEY_SEVERE_DETECTED to false,
                    KEY_NOTIFICATION_DISPATCHED to false,
                    KEY_STATUS_REASON to "NO_SEVERE_ALERT"
                )
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error running hourly OpenWeatherMap severe weather check", e)
            if (runAttemptCount < 3) Result.retry() else Result.failure(
                workDataOf(
                    KEY_LAST_CHECK_MS to nowMs,
                    KEY_STATUS_REASON to "ERROR:${e.message ?: "unknown"}"
                )
            )
        }
    }

    private suspend fun updateLocalWeatherCache(
        current: OpenWeatherCurrentResponse,
        warning: SevereWeatherDetection
    ) {
        try {
            val db = AppDatabase.getInstance(applicationContext)
            val existing = db.weatherDao().getWeatherCacheSync()
            if (existing != null) {
                val windKmh = (current.wind?.speed ?: 0.0) * 3.6
                val gustsKmh = (current.wind?.gust ?: current.wind?.speed ?: 0.0) * 3.6
                val updated = existing.copy(
                    temperature = current.main?.temp ?: existing.temperature,
                    apparentTemperature = current.main?.feelsLike ?: existing.apparentTemperature,
                    humidity = current.main?.humidity ?: existing.humidity,
                    windSpeed = if (windKmh > 0.0) windKmh else existing.windSpeed,
                    windGusts = if (gustsKmh > 0.0) gustsKmh else existing.windGusts,
                    weatherDescription = current.weather.firstOrNull()?.description
                        ?.replaceFirstChar { it.uppercase(Locale.US) }
                        ?: existing.weatherDescription,
                    alertLevel = warning.alertLevel,
                    alertTitle = warning.title,
                    alertMessage = warning.message,
                    lastUpdated = System.currentTimeMillis()
                )
                db.weatherDao().insertOrUpdateWeather(updated)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to update Room weather cache with severe alert: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "BalasoreWeatherWorker"
        const val PERIODIC_WORK_NAME = "balasore_owm_severe_weather_periodic"
        const val DAILY_WORK_NAME = "balasore_owm_severe_weather_daily"
        const val IMMEDIATE_WORK_NAME = "balasore_owm_severe_weather_immediate"
        const val DEFAULT_HOURLY_INTERVAL_MINUTES = 60L
        const val DEFAULT_DAILY_INTERVAL_HOURS = 24L
        const val KEY_FCM_MESSAGE_ID = "fcm_message_id"
        const val KEY_FORCE_NOTIFY = "force_notify"
        const val KEY_LAST_CHECK_MS = "last_check_ms"
        const val KEY_SEVERE_DETECTED = "severe_detected"
        const val KEY_NOTIFICATION_DISPATCHED = "notification_dispatched"
        const val KEY_ALERT_LEVEL = "alert_level"
        const val KEY_ALERT_TITLE = "alert_title"
        const val KEY_STATUS_REASON = "status_reason"

        private const val PREFS_NAME = "balasore_hourly_weather_worker_prefs"
        private const val PREF_LAST_CHECK_MS = "pref_last_check_ms"
        private const val PREF_SEVERE_DETECTED = "pref_severe_detected"
        private const val PREF_NOTIF_DISPATCHED = "pref_notif_dispatched"
        private const val PREF_ALERT_LEVEL = "pref_alert_level"
        private const val PREF_ALERT_TITLE = "pref_alert_title"
        private const val PREF_STATUS_REASON = "pref_status_reason"

        private fun recordRunSummary(context: Context, summary: HourlyWeatherWorkerRunSummary) {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(PREF_LAST_CHECK_MS, summary.lastCheckedEpochMs)
                .putBoolean(PREF_SEVERE_DETECTED, summary.severeAlertDetected)
                .putBoolean(PREF_NOTIF_DISPATCHED, summary.notificationDispatched)
                .putString(PREF_ALERT_LEVEL, summary.alertLevel)
                .putString(PREF_ALERT_TITLE, summary.alertTitle)
                .putString(PREF_STATUS_REASON, summary.statusReason)
                .apply()
        }

        fun getLastRunSummary(context: Context): HourlyWeatherWorkerRunSummary {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return HourlyWeatherWorkerRunSummary(
                lastCheckedEpochMs = prefs.getLong(PREF_LAST_CHECK_MS, 0L),
                severeAlertDetected = prefs.getBoolean(PREF_SEVERE_DETECTED, false),
                notificationDispatched = prefs.getBoolean(PREF_NOTIF_DISPATCHED, false),
                alertLevel = prefs.getString(PREF_ALERT_LEVEL, "NORMAL") ?: "NORMAL",
                alertTitle = prefs.getString(PREF_ALERT_TITLE, "") ?: "",
                statusReason = prefs.getString(PREF_STATUS_REASON, "NOT_RUN") ?: "NOT_RUN"
            )
        }

        /**
         * Pure evaluation engine that inspects OpenWeatherMap official alerts, current weather,
         * rainfall volumes (1h / 3h), and upcoming 3-hour forecast slots for Balasore, returning
         * a [SevereWeatherDetection] when a 'Severe' or hazardous condition is present.
         */
        fun evaluateSevereWeatherWarning(
            current: OpenWeatherCurrentResponse?,
            upcomingForecast: List<OpenWeatherForecastItem> = emptyList(),
            officialAlerts: List<OpenWeatherAlertDto> = emptyList()
        ): SevereWeatherDetection? {
            // 0. Official OpenWeatherMap 'Severe' / extreme weather alerts (One Call alerts array)
            val severeOfficialAlert = officialAlerts.firstOrNull { alert ->
                FcmSevereWeatherHandler.isSevereAlert(alert)
            }
            if (severeOfficialAlert != null) {
                val eventName = severeOfficialAlert.event?.trim()?.takeIf { it.isNotBlank() }
                    ?: "Severe Weather Alert"
                val sender = severeOfficialAlert.senderName?.trim()?.takeIf { it.isNotBlank() }
                    ?: "OpenWeatherMap / IMD"
                val detail = severeOfficialAlert.description?.trim()?.takeIf { it.isNotBlank() }
                    ?: "OpenWeatherMap issued a $eventName for Balasore. Move indoors and follow local safety advisories."
                val eventKey = eventName.uppercase(Locale.US).replace(Regex("[^A-Z0-9]+"), "_").take(32)
                return SevereWeatherDetection(
                    alertLevel = "SEVERE",
                    title = "$eventName — Balasore",
                    message = "$detail ($sender)",
                    fingerprint = "OWM_ALERT_${eventKey}_${severeOfficialAlert.start ?: 0L}"
                )
            }

            if (current == null) return null

            val currentCondition = current.weather.firstOrNull()
            val weatherId = currentCondition?.id ?: 800
            val mainText = currentCondition?.main.orEmpty()
            val desc = currentCondition?.description
                ?.replaceFirstChar { it.uppercase(Locale.US) }
                ?: mainText.takeIf { it.isNotBlank() }
                ?: "Severe Weather"
            val tempC = current.main?.temp ?: 30.0
            val feelsLikeC = current.main?.feelsLike ?: tempC
            val windKmh = (current.wind?.speed ?: 0.0) * 3.6
            val gustKmh = (current.wind?.gust ?: 0.0) * 3.6
            val peakWindKmh = maxOf(windKmh, gustKmh)
            val rain1hMm = current.rain?.oneHour ?: 0.0
            val rain3hMm = current.rain?.threeHours ?: 0.0

            // 0B. Explicit 'Severe' keyword returned in OpenWeatherMap condition text
            if (mainText.contains("severe", ignoreCase = true) ||
                desc.contains("severe", ignoreCase = true)
            ) {
                return SevereWeatherDetection(
                    alertLevel = "SEVERE",
                    title = "Severe Weather Alert — Balasore",
                    message = "OpenWeatherMap reports $desc over Balasore (${tempC.roundToInt()}°C, winds ${peakWindKmh.roundToInt()} km/h). Take immediate precautions.",
                    fingerprint = "SEVERE_COND_$weatherId"
                )
            }

            // 1. Cyclone / Tornado / Severe Squall (OWM 771, 781) or Extreme Gale Winds >= 60 km/h
            if (weatherId == 781 || weatherId == 771 || peakWindKmh >= 60.0) {
                return SevereWeatherDetection(
                    alertLevel = "CRITICAL",
                    title = "Severe Cyclone / Coastal Squall Warning — Balasore",
                    message = "$desc detected over Balasore (${peakWindKmh.roundToInt()} km/h winds). Move indoors, avoid Chandipur & Talasari shoreline, and follow OSDMA advisories.",
                    fingerprint = "CYCLONE_SQUALL_$weatherId"
                )
            }

            // 2. Active Thunderstorm (OWM 200..232)
            if (weatherId in 200..232) {
                return SevereWeatherDetection(
                    alertLevel = "URGENT",
                    title = "Thunderstorm & Lightning Warning — Balasore",
                    message = "$desc reported in Balasore with ${peakWindKmh.roundToInt()} km/h gusts. Seek shelter away from open fields, trees, and coastal beaches.",
                    fingerprint = "THUNDERSTORM_$weatherId"
                )
            }

            // 3. Heavy / Extreme Rainfall (OWM 502..504, 522 or rainfall rate >= 15 mm/h or >= 35 mm/3h)
            if (weatherId in 502..504 || weatherId == 522 || rain1hMm >= 15.0 || rain3hMm >= 35.0) {
                val rainDetail = when {
                    rain1hMm >= 15.0 -> "${String.format(Locale.US, "%.1f", rain1hMm)} mm/h rainfall"
                    rain3hMm >= 35.0 -> "${String.format(Locale.US, "%.1f", rain3hMm)} mm/3h rainfall"
                    else -> desc
                }
                return SevereWeatherDetection(
                    alertLevel = if (rain1hMm >= 35.0 || weatherId == 504) "CRITICAL" else "URGENT",
                    title = "Heavy Rainfall & Waterlogging Alert — Balasore",
                    message = "$rainDetail active in Balasore (${tempC.roundToInt()}°C). Expect localized waterlogging near Cinema Chhak, OT Road, and Subarnarekha low-lying pockets.",
                    fingerprint = "HEAVY_RAIN_${weatherId}_${rain1hMm.roundToInt()}"
                )
            }

            // 4. High Coastal Winds >= 45 km/h
            if (peakWindKmh >= 45.0) {
                return SevereWeatherDetection(
                    alertLevel = "WARNING",
                    title = "High Coastal Wind Warning — Balasore",
                    message = "Strong winds reaching ${peakWindKmh.roundToInt()} km/h near Balasore & Chandipur coast. Fishermen and commuters advised to exercise caution.",
                    fingerprint = "HIGH_WIND_${(peakWindKmh / 10).toInt()}"
                )
            }

            // 5. Severe Heatwave (>= 40°C ambient or >= 44°C heat index)
            if (tempC >= 40.0 || feelsLikeC >= 44.0) {
                return SevereWeatherDetection(
                    alertLevel = "URGENT",
                    title = "Extreme Heatwave Warning — Balasore",
                    message = "Temperature reached ${String.format(Locale.US, "%.1f", tempC)}°C (feels like ${String.format(Locale.US, "%.1f", feelsLikeC)}°C) in Balasore. Stay hydrated and avoid midday outdoor exposure.",
                    fingerprint = "HEATWAVE_${tempC.roundToInt()}"
                )
            }

            // 6. Inspect upcoming 3-hour forecast windows (next 12 hours) for approaching severe weather
            val severeUpcoming = upcomingForecast.take(4).firstOrNull { slot ->
                val slotId = slot.weather.firstOrNull()?.id ?: 800
                val slotWindKmh = maxOf(
                    (slot.wind?.speed ?: 0.0) * 3.6,
                    (slot.wind?.gust ?: 0.0) * 3.6
                )
                val slotRain3h = slot.rain?.threeHours ?: 0.0
                slotId in 200..232 || slotId in 502..504 || slotId == 771 || slotId == 781 || slotWindKmh >= 50.0 || slotRain3h >= 35.0
            }
            if (severeUpcoming != null) {
                val slotCond = severeUpcoming.weather.firstOrNull()?.description
                    ?.replaceFirstChar { it.uppercase(Locale.US) }
                    ?: "Severe Weather"
                val timeSlot = severeUpcoming.dtTxt?.substringAfter(" ")?.take(5) ?: "upcoming hours"
                return SevereWeatherDetection(
                    alertLevel = "WARNING",
                    title = "Incoming Severe Weather Advisory — Balasore",
                    message = "OpenWeatherMap forecasts $slotCond over Balasore around $timeSlot. Plan travel and Chandipur beach visits accordingly.",
                    fingerprint = "FORECAST_${severeUpcoming.weather.firstOrNull()?.id ?: 0}"
                )
            }

            return null
        }

        /**
         * Schedules an hourly WorkManager periodic check against OpenWeatherMap for Balasore severe weather alerts.
         */
        fun schedulePeriodicWeatherAlertCheck(
            context: Context,
            repeatIntervalMinutes: Long = DEFAULT_HOURLY_INTERVAL_MINUTES
        ) {
            val safeInterval = repeatIntervalMinutes.coerceAtLeast(15L)
            val flexInterval = if (safeInterval >= 60L) 15L else 5L
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<BalasoreSevereWeatherAlertWorker>(
                safeInterval,
                TimeUnit.MINUTES,
                flexInterval,
                TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
                .addTag(TAG)
                .build()

            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(
                    PERIODIC_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            Log.i(TAG, "Scheduled hourly OpenWeatherMap severe weather alert worker (${safeInterval}m interval)")
        }

        /**
         * Schedules a dedicated 24-hour daily WorkManager background check for Balasore severe weather
         * changes and dispatches automated push notifications when severe alerts are issued.
         */
        fun scheduleDailySevereWeatherCheck(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<BalasoreSevereWeatherAlertWorker>(
                DEFAULT_DAILY_INTERVAL_HOURS,
                TimeUnit.HOURS,
                1L,
                TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .addTag(TAG)
                .build()

            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(
                    DAILY_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            Log.i(TAG, "Scheduled daily (24h) Balasore severe weather alert push worker")
        }

        /**
         * Triggers an immediate one-time OpenWeatherMap severe weather check for Balasore,
         * optionally carrying Firebase Cloud Messaging metadata when triggered from FCM.
         */
        fun triggerImmediateWeatherAlertCheck(
            context: Context,
            fcmMessageId: String? = null,
            forceNotify: Boolean = false
        ) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val input = workDataOf(
                KEY_FCM_MESSAGE_ID to fcmMessageId,
                KEY_FORCE_NOTIFY to forceNotify
            )

            val request = OneTimeWorkRequestBuilder<BalasoreSevereWeatherAlertWorker>()
                .setConstraints(constraints)
                .setInputData(input)
                .addTag(TAG)
                .build()

            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(
                    IMMEDIATE_WORK_NAME,
                    ExistingWorkPolicy.REPLACE,
                    request
                )
        }

        fun cancelPeriodicWeatherAlertCheck(context: Context) {
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork(PERIODIC_WORK_NAME)
        }

        fun observePeriodicWorkInfo(context: Context): Flow<WorkInfo?> {
            return WorkManager.getInstance(context.applicationContext)
                .getWorkInfosForUniqueWorkFlow(PERIODIC_WORK_NAME)
                .map { list -> list.firstOrNull() }
        }
    }
}
