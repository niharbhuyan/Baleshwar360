package com.example.data.notification

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.TidalLocalStorage
import com.example.data.model.TidalTimeframe
import com.example.data.repository.ScheduledTideAlertRepository
import com.example.data.service.ChandipurTideAlarmReceiver
import com.example.ui.components.LocalTideCalculationEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Type of upcoming tidal extremum detected from Chandipur Beach harmonic telemetry.
 */
enum class ChandipurTideType(
    val wireKey: String,
    val labelEn: String,
    val labelOr: String
) {
    HIGH_TIDE(
        wireKey = "HIGH_TIDE",
        labelEn = "High Tide",
        labelOr = "ଉଚ୍ଚ ଜୁଆର"
    ),
    LOW_TIDE(
        wireKey = "LOW_TIDE",
        labelEn = "Low Tide",
        labelOr = "ଭଟ୍ଟା (ନିମ୍ନ ଜୁଆର)"
    );

    companion object {
        fun fromWireKey(key: String?): ChandipurTideType {
            return entries.firstOrNull { it.wireKey.equals(key, ignoreCase = true) } ?: HIGH_TIDE
        }
    }
}

/**
 * An upcoming High or Low Tide event computed from Chandipur Beach tidal telemetry data.
 */
data class UpcomingTideEvent(
    val eventId: String,
    val tideType: ChandipurTideType,
    val peakEpochMs: Long,
    val predictedHeightMeters: Double,
    val estimatedRecessionKm: Double,
    val dayLabelEn: String,
    val dayLabelOr: String,
    val peakTimeLabel: String,
    val safetyGuidanceEn: String,
    val safetyGuidanceOr: String
) {
    fun computeTriggerEpochMs(leadMinutes: Int): Long {
        return peakEpochMs - (leadMinutes.coerceIn(5, 120) * 60_000L)
    }
}

/**
 * Persisted record of a user-scheduled local push notification for a specific Chandipur tide event.
 */
data class ScheduledTideNotification(
    val eventId: String,
    val tideType: ChandipurTideType,
    val peakEpochMs: Long,
    val triggerEpochMs: Long,
    val leadMinutes: Int,
    val predictedHeightMeters: Double,
    val estimatedRecessionKm: Double,
    val requestCode: Int
)

/**
 * Reactive UI state for upcoming Chandipur tides and active scheduled local push notifications.
 */
data class TideNotificationScheduleState(
    val upcomingEvents: List<UpcomingTideEvent> = emptyList(),
    val scheduledByEventId: Map<String, ScheduledTideNotification> = emptyMap(),
    val leadMinutes: Int = ChandipurTideNotificationScheduler.DEFAULT_LEAD_MINUTES,
    val telemetrySource: String = "Chandipur Harmonic Telemetry (M2/S2/N2/K1/O1)",
    val lastUpdatedEpochMs: Long = System.currentTimeMillis()
)

/**
 * Telemetry-driven local push notification scheduler for upcoming High & Low Tides at Chandipur Beach.
 *
 * Uses Chandipur's harmonic tidal constituents (`LocalTideCalculationEngine`) cross-referenced with
 * local storage (`TidalLocalStorage`) and Room (`ChandipurTideEntity`) to detect upcoming High/Low tide
 * peaks over the next 48 hours and schedules Play-policy compliant `AlarmManager` alarms paired with
 * Doze-safe `WorkManager` backups for each selected tide event.
 */
object ChandipurTideNotificationScheduler {

    private const val TAG = "ChandipurTideScheduler"
    private const val PREFS_NAME = "chandipur_scheduled_tide_notifs_prefs"
    private const val KEY_SCHEDULED_JSON = "scheduled_tide_notifications_json"
    private const val KEY_LEAD_MINUTES = "scheduled_tide_lead_minutes"

    const val DEFAULT_LEAD_MINUTES = 30
    val AVAILABLE_LEAD_MINUTES = listOf(15, 30, 45, 60)

    private const val REQUEST_CODE_BASE = 9200
    private const val REQUEST_CODE_SPAN = 500
    private const val NOTIFICATION_ID_BASE = 9400
    private const val WORK_NAME_PREFIX = "ChandipurScheduledTide_"

    private val _scheduleState = MutableStateFlow(TideNotificationScheduleState())
    val scheduleState: StateFlow<TideNotificationScheduleState> = _scheduleState.asStateFlow()

    private val dbSyncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun triggerSqliteSyncAsync(context: Context) {
        val appContext = context.applicationContext
        dbSyncScope.launch {
            ScheduledTideAlertRepository.safeSync(appContext)
        }
    }

    private fun getPrefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Scans Chandipur's harmonic tidal telemetry model forward from [nowMillis] over [horizonHours]
     * to detect exact upcoming High Tide maxima and Low Tide minima.
     */
    fun computeUpcomingTideEvents(
        nowMillis: Long = System.currentTimeMillis(),
        horizonHours: Int = 48,
        maxEvents: Int = 8
    ): List<UpcomingTideEvent> {
        val stepMinutes = 5
        val totalMinutes = horizonHours.coerceIn(12, 72) * 60
        val events = mutableListOf<UpcomingTideEvent>()

        var prevTime = nowMillis
        var currTime = nowMillis + stepMinutes * 60_000L
        var prevH = LocalTideCalculationEngine.computeHarmonicWaterLevelAt(prevTime)
        var currH = LocalTideCalculationEngine.computeHarmonicWaterLevelAt(currTime)

        val timeFmt = SimpleDateFormat("hh:mm a", Locale.US)
        val idFmt = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)

        val todayStart = startOfDayEpochMs(nowMillis)
        val tomorrowStart = todayStart + 24L * 3600_000L
        val dayAfterStart = tomorrowStart + 24L * 3600_000L
        val shortDateFmt = SimpleDateFormat("EEE, MMM d", Locale.US)

        var minuteOffset = stepMinutes * 2
        while (minuteOffset <= totalMinutes && events.size < maxEvents) {
            val nextTime = nowMillis + minuteOffset * 60_000L
            val nextH = LocalTideCalculationEngine.computeHarmonicWaterLevelAt(nextTime)

            val isLocalMax = currH >= prevH && currH > nextH
            val isLocalMin = currH <= prevH && currH < nextH

            if (isLocalMax || isLocalMin) {
                val tideType = if (isLocalMax) ChandipurTideType.HIGH_TIDE else ChandipurTideType.LOW_TIDE
                // Refine peak/trough to 1-minute precision inside [prevTime, nextTime]
                var bestEpoch = currTime
                var bestHeight = currH
                var probe = prevTime
                while (probe <= nextTime) {
                    val h = LocalTideCalculationEngine.computeHarmonicWaterLevelAt(probe)
                    if ((tideType == ChandipurTideType.HIGH_TIDE && h > bestHeight) ||
                        (tideType == ChandipurTideType.LOW_TIDE && h < bestHeight)
                    ) {
                        bestHeight = h
                        bestEpoch = probe
                    }
                    probe += 60_000L
                }

                // Deduplicate extrema closer than 3 hours apart
                val lastPeak = events.lastOrNull()?.peakEpochMs ?: 0L
                if (bestEpoch > nowMillis + 5 * 60_000L && (bestEpoch - lastPeak) >= 3L * 3600_000L) {
                    val recessionKm = ((3.8 - bestHeight) / 3.4 * 4.2).coerceIn(0.2, 4.2)
                    val roundedHeight = (bestHeight * 100.0).toInt() / 100.0
                    val roundedRecession = (recessionKm * 10.0).toInt() / 10.0

                    val (dayEn, dayOr) = when {
                        bestEpoch < tomorrowStart -> "Today" to "ଆଜି"
                        bestEpoch < dayAfterStart -> "Tomorrow" to "ଆସନ୍ତାକାଲି"
                        else -> shortDateFmt.format(Date(bestEpoch)) to shortDateFmt.format(Date(bestEpoch))
                    }

                    val peakClock = timeFmt.format(Date(bestEpoch))
                    // Quantize eventId to 15-minute buckets so minor clock drift preserves scheduled state
                    val bucketEpoch = (bestEpoch / (15 * 60_000L)) * (15 * 60_000L)
                    val eventId = "${tideType.wireKey}_${idFmt.format(Date(bucketEpoch))}"

                    val guidanceEn = if (tideType == ChandipurTideType.LOW_TIDE) {
                        "Sea recedes ~${String.format(Locale.US, "%.1f", roundedRecession)} km — prime window for Chandipur seabed walk."
                    } else {
                        "Peak high water (~${String.format(Locale.US, "%.2f", roundedHeight)} m) — return to the shore promenade before surge."
                    }
                    val guidanceOr = if (tideType == ChandipurTideType.LOW_TIDE) {
                        "ସମୁଦ୍ର ~${String.format(Locale.US, "%.1f", roundedRecession)} କିମି ପଛକୁ ଯିବ — ସୁରକ୍ଷିତ ବାଲିପଠା ଚାଲିବା ସମୟ।"
                    } else {
                        "ଉଚ୍ଚ ଜୁଆର (~${String.format(Locale.US, "%.2f", roundedHeight)} ମି) — ସମୟ ପୂର୍ବରୁ ତଟକୁ ଫେରିଆସନ୍ତୁ।"
                    }

                    events.add(
                        UpcomingTideEvent(
                            eventId = eventId,
                            tideType = tideType,
                            peakEpochMs = bestEpoch,
                            predictedHeightMeters = roundedHeight,
                            estimatedRecessionKm = roundedRecession,
                            dayLabelEn = dayEn,
                            dayLabelOr = dayOr,
                            peakTimeLabel = peakClock,
                            safetyGuidanceEn = guidanceEn,
                            safetyGuidanceOr = guidanceOr
                        )
                    )
                }
            }

            prevTime = currTime
            prevH = currH
            currTime = nextTime
            currH = nextH
            minuteOffset += stepMinutes
        }

        return events
    }

    /**
     * Loads persisted schedules, prunes expired entries, computes upcoming telemetry tides,
     * and publishes the fresh [TideNotificationScheduleState] into [scheduleState].
     */
    fun refreshState(
        context: Context,
        nowMillis: Long = System.currentTimeMillis()
    ): TideNotificationScheduleState {
        val appContext = context.applicationContext
        val leadMinutes = getLeadMinutes(appContext)
        val persisted = loadScheduledNotifications(appContext)
            .filter { it.peakEpochMs > nowMillis }
        saveScheduledNotifications(appContext, persisted)

        val upcoming = computeUpcomingTideEvents(nowMillis = nowMillis, horizonHours = 48, maxEvents = 8)
        val telemetrySource = resolveTelemetrySourceLabel(appContext)

        val state = TideNotificationScheduleState(
            upcomingEvents = upcoming,
            scheduledByEventId = persisted.associateBy { it.eventId },
            leadMinutes = leadMinutes,
            telemetrySource = telemetrySource,
            lastUpdatedEpochMs = nowMillis
        )
        _scheduleState.value = state
        return state
    }

    fun getLeadMinutes(context: Context): Int {
        return getPrefs(context).getInt(KEY_LEAD_MINUTES, DEFAULT_LEAD_MINUTES).coerceIn(5, 120)
    }

    /**
     * Updates the preferred advance lead time (e.g., 15/30/45/60 min before tide) and
     * re-schedules all currently active tide notifications to match the new lead time.
     */
    fun setLeadMinutes(context: Context, leadMinutes: Int): TideNotificationScheduleState {
        val appContext = context.applicationContext
        val clamped = leadMinutes.coerceIn(5, 120)
        getPrefs(appContext).edit().putInt(KEY_LEAD_MINUTES, clamped).apply()

        val active = loadScheduledNotifications(appContext)
        val now = System.currentTimeMillis()
        val updated = active.mapNotNull { existing ->
            if (existing.peakEpochMs <= now) {
                cancelPlatformAlarms(appContext, existing.eventId, existing.requestCode)
                null
            } else {
                val triggerMs = (existing.peakEpochMs - clamped * 60_000L).coerceAtLeast(now + 15_000L)
                val nextRecord = existing.copy(triggerEpochMs = triggerMs, leadMinutes = clamped)
                schedulePlatformAlarmAndWorker(appContext, nextRecord)
                nextRecord
            }
        }
        saveScheduledNotifications(appContext, updated)
        val refreshed = refreshState(appContext, now)
        triggerSqliteSyncAsync(appContext)
        return refreshed
    }

    /**
     * Schedules a local push notification for a specific upcoming High or Low Tide event.
     */
    fun scheduleNotificationForEvent(
        context: Context,
        event: UpcomingTideEvent,
        leadMinutes: Int = getLeadMinutes(context),
        nowMillis: Long = System.currentTimeMillis()
    ): ScheduledTideNotification {
        val appContext = context.applicationContext
        val clampedLead = leadMinutes.coerceIn(5, 120)
        TideAndWeatherNotificationManager.createNotificationChannels(appContext)
        ChandipurTideReminderPreferences.ensureConfiguredNotificationChannel(appContext)

        val rawTriggerMs = event.computeTriggerEpochMs(clampedLead)
        val effectiveTriggerMs = rawTriggerMs.coerceAtLeast(nowMillis + 15_000L)
        val requestCode = computeRequestCode(event.eventId)

        val record = ScheduledTideNotification(
            eventId = event.eventId,
            tideType = event.tideType,
            peakEpochMs = event.peakEpochMs,
            triggerEpochMs = effectiveTriggerMs,
            leadMinutes = clampedLead,
            predictedHeightMeters = event.predictedHeightMeters,
            estimatedRecessionKm = event.estimatedRecessionKm,
            requestCode = requestCode
        )

        schedulePlatformAlarmAndWorker(appContext, record)

        val current = loadScheduledNotifications(appContext)
            .filter { it.eventId != event.eventId && it.peakEpochMs > nowMillis }
            .toMutableList()
        current.add(record)
        saveScheduledNotifications(appContext, current)
        refreshState(appContext, nowMillis)
        triggerSqliteSyncAsync(appContext)

        Log.i(
            TAG,
            "Scheduled local push notification for ${event.tideType.labelEn} (${event.peakTimeLabel}) " +
                "triggering ${clampedLead}m prior at ${Date(effectiveTriggerMs)}"
        )
        return record
    }

    /**
     * Cancels a scheduled local push notification for a specific upcoming tide event.
     */
    fun cancelNotificationForEvent(context: Context, eventId: String): TideNotificationScheduleState {
        val appContext = context.applicationContext
        val current = loadScheduledNotifications(appContext)
        val target = current.firstOrNull { it.eventId == eventId }
        val requestCode = target?.requestCode ?: computeRequestCode(eventId)
        cancelPlatformAlarms(appContext, eventId, requestCode)

        val remaining = current.filterNot { it.eventId == eventId }
        saveScheduledNotifications(appContext, remaining)
        Log.i(TAG, "Cancelled scheduled tide notification for eventId=$eventId")
        val refreshed = refreshState(appContext)
        triggerSqliteSyncAsync(appContext)
        return refreshed
    }

    /**
     * Toggles a scheduled notification on/off for a given upcoming tide event.
     * Returns true if now scheduled, false if cancelled.
     */
    fun toggleNotificationForEvent(
        context: Context,
        event: UpcomingTideEvent,
        leadMinutes: Int = getLeadMinutes(context)
    ): Boolean {
        val existing = loadScheduledNotifications(context).any { it.eventId == event.eventId }
        return if (existing) {
            cancelNotificationForEvent(context, event.eventId)
            false
        } else {
            scheduleNotificationForEvent(context, event, leadMinutes)
            true
        }
    }

    /**
     * Bulk schedules local push notifications for all upcoming High and/or Low Tides in the next 48 hours.
     */
    fun scheduleAllUpcomingTides(
        context: Context,
        leadMinutes: Int = getLeadMinutes(context),
        includeHighTide: Boolean = true,
        includeLowTide: Boolean = true,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ScheduledTideNotification> {
        val appContext = context.applicationContext
        val clampedLead = leadMinutes.coerceIn(5, 120)
        getPrefs(appContext).edit().putInt(KEY_LEAD_MINUTES, clampedLead).apply()

        TideAndWeatherNotificationManager.createNotificationChannels(appContext)
        ChandipurTideReminderPreferences.ensureConfiguredNotificationChannel(appContext)

        val upcoming = computeUpcomingTideEvents(nowMillis = nowMillis, horizonHours = 48, maxEvents = 8)
            .filter { event ->
                (includeHighTide && event.tideType == ChandipurTideType.HIGH_TIDE) ||
                    (includeLowTide && event.tideType == ChandipurTideType.LOW_TIDE)
            }

        val scheduledRecords = upcoming.map { event ->
            val triggerMs = event.computeTriggerEpochMs(clampedLead).coerceAtLeast(nowMillis + 15_000L)
            val record = ScheduledTideNotification(
                eventId = event.eventId,
                tideType = event.tideType,
                peakEpochMs = event.peakEpochMs,
                triggerEpochMs = triggerMs,
                leadMinutes = clampedLead,
                predictedHeightMeters = event.predictedHeightMeters,
                estimatedRecessionKm = event.estimatedRecessionKm,
                requestCode = computeRequestCode(event.eventId)
            )
            schedulePlatformAlarmAndWorker(appContext, record)
            record
        }

        saveScheduledNotifications(appContext, scheduledRecords)
        refreshState(appContext, nowMillis)
        triggerSqliteSyncAsync(appContext)
        Log.i(TAG, "Scheduled ${scheduledRecords.size} upcoming Chandipur tide push notifications (${clampedLead}m lead).")
        return scheduledRecords
    }

    /**
     * Cancels all individually scheduled upcoming tide push notifications.
     */
    fun cancelAllScheduledTides(context: Context): TideNotificationScheduleState {
        val appContext = context.applicationContext
        val current = loadScheduledNotifications(appContext)
        current.forEach { record ->
            cancelPlatformAlarms(appContext, record.eventId, record.requestCode)
        }
        saveScheduledNotifications(appContext, emptyList())
        Log.i(TAG, "Cancelled all ${current.size} scheduled Chandipur tide notifications.")
        val refreshed = refreshState(appContext)
        triggerSqliteSyncAsync(appContext)
        return refreshed
    }

    /**
     * Restores scheduled tide alarms from local Room SQLite records into AlarmManager/WorkManager
     * and scheduler preferences.
     */
    fun restoreFromDatabaseRecords(
        context: Context,
        records: List<ScheduledTideNotification>,
        nowMillis: Long = System.currentTimeMillis()
    ): Int {
        val appContext = context.applicationContext
        val future = records.filter { it.peakEpochMs > nowMillis }
        future.forEach { record ->
            val adjusted = if (record.triggerEpochMs <= nowMillis) {
                record.copy(triggerEpochMs = nowMillis + 15_000L)
            } else {
                record
            }
            schedulePlatformAlarmAndWorker(appContext, adjusted)
        }
        saveScheduledNotifications(appContext, future)
        refreshState(appContext, nowMillis)
        return future.size
    }

    /**
     * Re-registers persisted future tide alarms after device reboot, package update, or timezone change.
     */
    fun reschedulePersistedNotifications(
        context: Context,
        nowMillis: Long = System.currentTimeMillis()
    ): Int {
        val appContext = context.applicationContext
        val future = loadScheduledNotifications(appContext).filter { it.peakEpochMs > nowMillis }
        future.forEach { record ->
            val adjusted = if (record.triggerEpochMs <= nowMillis) {
                record.copy(triggerEpochMs = nowMillis + 15_000L)
            } else {
                record
            }
            schedulePlatformAlarmAndWorker(appContext, adjusted)
        }
        saveScheduledNotifications(appContext, future)
        refreshState(appContext, nowMillis)
        triggerSqliteSyncAsync(appContext)
        Log.i(TAG, "Restored ${future.size} persisted Chandipur tide notifications.")
        return future.size
    }

    /**
     * Dispatches the local push notification when a scheduled tide event triggers (or when testing).
     */
    fun dispatchScheduledTideNotification(
        context: Context,
        eventId: String,
        tideType: ChandipurTideType,
        peakEpochMs: Long,
        leadMinutes: Int,
        predictedHeightMeters: Double,
        estimatedRecessionKm: Double
    ): Boolean {
        val appContext = context.applicationContext
        val activeChannelId = ChandipurTideReminderPreferences.ensureConfiguredNotificationChannel(appContext)
        val reminderConfig = ChandipurTideReminderPreferences.loadConfig(appContext)
        val soundUri = ChandipurTideReminderPreferences.resolveAlertSoundUri(
            context = appContext,
            option = reminderConfig.selectedSound,
            customUriString = reminderConfig.customSoundUri
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                Log.w(TAG, "POST_NOTIFICATIONS not granted; skipping scheduled tide notification for $eventId")
                return false
            }
        }

        val clockLabel = SimpleDateFormat("hh:mm a", Locale.US).format(Date(peakEpochMs))
        val isHigh = tideType == ChandipurTideType.HIGH_TIDE

        val title = if (isHigh) {
            "⚠️ Chandipur High Tide in ${leadMinutes}m ($clockLabel)"
        } else {
            "🌊 Chandipur Low Tide Safe Walk in ${leadMinutes}m ($clockLabel)"
        }

        val shortBody = if (isHigh) {
            "Peak High Tide (~${String.format(Locale.US, "%.2f", predictedHeightMeters)}m) at $clockLabel. Return toward shore promenade."
        } else {
            "Sea receding ~${String.format(Locale.US, "%.1f", estimatedRecessionKm)} km (${String.format(Locale.US, "%.2f", predictedHeightMeters)}m) — ideal seabed walk window."
        }

        val bigBody = if (isHigh) {
            "Chandipur Tidal Telemetry Alert:\n" +
                "• Peak High Tide at $clockLabel (~${String.format(Locale.US, "%.2f", predictedHeightMeters)}m)\n" +
                "• Scheduled ${leadMinutes}-minute advance warning\n\n" +
                "Begin walking back to the Chandipur embankment immediately before incoming waters reclaim the seabed."
        } else {
            "Chandipur Tidal Telemetry Alert:\n" +
                "• Peak Low Tide at $clockLabel (~${String.format(Locale.US, "%.2f", predictedHeightMeters)}m)\n" +
                "• Estimated Seabed Recession: ~${String.format(Locale.US, "%.1f", estimatedRecessionKm)} km\n" +
                "• Scheduled ${leadMinutes}-minute advance reminder\n\n" +
                "Great time to explore Chandipur's vanishing sea floor and coastal mudflats safely."
        }

        val tapIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("target_tab", "WEATHER")
            putExtra("open_feature_sheet", "CHANDIPUR_TIDE")
            putExtra("scheduled_tide_event_id", eventId)
        }
        val notificationId = NOTIFICATION_ID_BASE + (abs(eventId.hashCode()) % 400)
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(appContext, activeChannelId)
            .setSmallIcon(R.drawable.ic_notification_tide)
            .setContentTitle(title)
            .setContentText(shortBody)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(bigBody)
                    .setBigContentTitle(title)
                    .setSummaryText("Chandipur Beach • Tidal Telemetry Alert")
            )
            .setColor(if (isHigh) Color.rgb(217, 93, 57) else Color.rgb(0, 107, 143))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(if (isHigh) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (soundUri != null) {
            builder.setSound(soundUri)
        } else {
            builder.setSilent(true)
        }
        if (reminderConfig.vibrateEnabled) {
            builder.setVibrate(longArrayOf(0, 300, 150, 300))
        }

        return try {
            NotificationManagerCompat.from(appContext).notify(notificationId, builder.build())
            // Remove fired event from persisted upcoming queue and mark triggered in SQLite
            val remaining = loadScheduledNotifications(appContext).filterNot { it.eventId == eventId }
            saveScheduledNotifications(appContext, remaining)
            refreshState(appContext)
            dbSyncScope.launch {
                runCatching {
                    ScheduledTideAlertRepository.create(appContext).markTriggered(eventId)
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to post scheduled tide notification: ${e.message}", e)
            false
        }
    }

    fun loadScheduledNotifications(context: Context): List<ScheduledTideNotification> {
        val raw = getPrefs(context).getString(KEY_SCHEDULED_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ScheduledTideNotification(
                            eventId = obj.getString("eventId"),
                            tideType = ChandipurTideType.fromWireKey(obj.optString("tideType")),
                            peakEpochMs = obj.getLong("peakEpochMs"),
                            triggerEpochMs = obj.getLong("triggerEpochMs"),
                            leadMinutes = obj.optInt("leadMinutes", DEFAULT_LEAD_MINUTES),
                            predictedHeightMeters = obj.optDouble("predictedHeightMeters", 2.0),
                            estimatedRecessionKm = obj.optDouble("estimatedRecessionKm", 2.5),
                            requestCode = obj.optInt("requestCode", computeRequestCode(obj.getString("eventId")))
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveScheduledNotifications(context: Context, list: List<ScheduledTideNotification>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("eventId", item.eventId)
                    put("tideType", item.tideType.wireKey)
                    put("peakEpochMs", item.peakEpochMs)
                    put("triggerEpochMs", item.triggerEpochMs)
                    put("leadMinutes", item.leadMinutes)
                    put("predictedHeightMeters", item.predictedHeightMeters)
                    put("estimatedRecessionKm", item.estimatedRecessionKm)
                    put("requestCode", item.requestCode)
                }
            )
        }
        getPrefs(context).edit().putString(KEY_SCHEDULED_JSON, arr.toString()).apply()
    }

    private fun schedulePlatformAlarmAndWorker(
        context: Context,
        record: ScheduledTideNotification
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        if (alarmManager != null) {
            val intent = buildAlarmIntent(context, record)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                record.requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            scheduleAlarmPlayCompliant(alarmManager, record.triggerEpochMs, pendingIntent)
        }

        // Pair with Doze-safe WorkManager one-time backup job
        runCatching {
            val delayMs = (record.triggerEpochMs - System.currentTimeMillis()).coerceAtLeast(15_000L)
            val req = OneTimeWorkRequestBuilder<ChandipurTidalTelemetryWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(
                    workDataOf(
                        ChandipurTidalTelemetryWorker.KEY_FORCE_TRIGGER to true,
                        ChandipurTidalTelemetryWorker.KEY_TARGET_TIDE_TYPE to record.tideType.wireKey
                    )
                )
                .addTag(ChandipurTidalTelemetryWorker.TAG)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                "$WORK_NAME_PREFIX${record.eventId}",
                ExistingWorkPolicy.REPLACE,
                req
            )
        }.onFailure { err ->
            Log.w(TAG, "WorkManager backup notice for ${record.eventId}: ${err.message}")
        }
    }

    private fun cancelPlatformAlarms(context: Context, eventId: String, requestCode: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        if (alarmManager != null) {
            val intent = Intent(context, ChandipurTideAlarmReceiver::class.java).apply {
                action = ChandipurTideAlarmReceiver.ACTION_TRIGGER_SCHEDULED_TIDE_EVENT
                putExtra(ChandipurTideAlarmReceiver.EXTRA_TIDE_EVENT_ID, eventId)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pendingIntent)
        }
        runCatching {
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork("$WORK_NAME_PREFIX$eventId")
        }
    }

    private fun buildAlarmIntent(context: Context, record: ScheduledTideNotification): Intent {
        return Intent(context, ChandipurTideAlarmReceiver::class.java).apply {
            action = ChandipurTideAlarmReceiver.ACTION_TRIGGER_SCHEDULED_TIDE_EVENT
            putExtra(ChandipurTideAlarmReceiver.EXTRA_TIDE_EVENT_ID, record.eventId)
            putExtra(ChandipurTideAlarmReceiver.EXTRA_TIDE_TYPE, record.tideType.wireKey)
            putExtra(ChandipurTideAlarmReceiver.EXTRA_TIDE_PEAK_EPOCH_MS, record.peakEpochMs)
            putExtra(ChandipurTideAlarmReceiver.EXTRA_TIDE_LEAD_MINUTES, record.leadMinutes)
            putExtra(ChandipurTideAlarmReceiver.EXTRA_TIDE_HEIGHT, record.predictedHeightMeters)
            putExtra(ChandipurTideAlarmReceiver.EXTRA_RECEDED_KM, record.estimatedRecessionKm)
        }
    }

    /**
     * Play-policy compliant alarm scheduling:
     * Uses setAndAllowWhileIdle on Android 13+ (API 33+) where SCHEDULE_EXACT_ALARM is not declared,
     * and setExactAndAllowWhileIdle on API 23-32 where SCHEDULE_EXACT_ALARM is scoped via maxSdkVersion="32".
     */
    private fun scheduleAlarmPlayCompliant(
        alarmManager: AlarmManager,
        triggerEpochMs: Long,
        pendingIntent: PendingIntent
    ) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerEpochMs,
                    pendingIntent
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerEpochMs,
                    pendingIntent
                )
            } else {
                alarmManager.setExact(
                    AlarmManager.RTC_WAKEUP,
                    triggerEpochMs,
                    pendingIntent
                )
            }
        } catch (e: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerEpochMs,
                    pendingIntent
                )
            } else {
                alarmManager.set(
                    AlarmManager.RTC_WAKEUP,
                    triggerEpochMs,
                    pendingIntent
                )
            }
            Log.w(TAG, "Exact alarm restricted; using Doze-safe setAndAllowWhileIdle: ${e.message}")
        }
    }

    private fun resolveTelemetrySourceLabel(context: Context): String {
        val roomAvailable = runCatching {
            runBlocking(Dispatchers.IO) {
                AppDatabase.getInstance(context).chandipurTideDao().getLatestTideForecastSync() != null
            }
        }.getOrDefault(false)
        val localCount = runCatching {
            TidalLocalStorage.getInstance(context).getTidalData(TidalTimeframe.HOURLY_24H).size
        }.getOrDefault(0)
        return when {
            roomAvailable && localCount > 0 -> "Room Telemetry + Harmonic M2/S2 ($localCount pts)"
            localCount > 0 -> "Local Tidal Telemetry ($localCount pts) + Harmonic Engine"
            else -> "Chandipur Harmonic Telemetry (M2/S2/N2/K1/O1)"
        }
    }

    private fun computeRequestCode(eventId: String): Int {
        return REQUEST_CODE_BASE + (abs(eventId.hashCode()) % REQUEST_CODE_SPAN)
    }

    private fun startOfDayEpochMs(epochMs: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = epochMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
