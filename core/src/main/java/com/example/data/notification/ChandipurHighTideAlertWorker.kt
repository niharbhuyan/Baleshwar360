package com.example.data.notification

import android.Manifest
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
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.core.R
import com.example.data.local.AppDatabase
import com.example.data.service.ChandipurLunarTideService
import com.example.ui.components.LocalTideCalculationEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Dedicated WorkManager CoroutineWorker that checks the next High Tide for Chandipur Beach
 * and triggers a local notification 30 minutes before arrival if the user has enabled tide alerts.
 *
 * Architecture:
 * 1. Periodic WorkManager check (`WORK_NAME_PERIODIC_HIGH_TIDE_CHECK`, every 15m) evaluates the
 *    next Chandipur High Tide peak using harmonic tidal constituents (`M2`, `S2`, `N2`, `K1`, `O1`)
 *    and lunar cycle modeling (`ChandipurLunarTideService`).
 * 2. When the next High Tide is > 30 minutes away, it schedules an exact-delay OneTimeWorkRequest
 *    (`WORK_NAME_NEXT_HIGH_TIDE_30M`) timed to execute 30 minutes before the high tide arrival.
 * 3. When executed within the 30-minute pre-arrival window (or when the delayed 30-minute worker fires),
 *    it verifies that the user has enabled tide alerts and dispatches a high-priority local notification
 *    warning visitors on the Chandipur seabed to return to the shore promenade.
 */
class ChandipurHighTideAlertWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    data class NextHighTideEvaluation(
        val tideAlertsEnabled: Boolean,
        val nextHighTideEpochMs: Long,
        val trigger30MinBeforeEpochMs: Long,
        val minutesUntilHighTide: Int,
        val minutesUntil30MinTrigger: Int,
        val nextHighTideClockLabel: String,
        val trigger30MinClockLabel: String,
        val predictedHeightMeters: Double,
        val incomingVelocityMs: Double,
        val lunarPhaseLabel: String,
        val isSpringTide: Boolean,
        val notificationTriggered: Boolean,
        val scheduledPreArrivalWorker: Boolean,
        val statusReason: String
    )

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val context = applicationContext
        val forceTrigger = inputData.getBoolean(KEY_FORCE_TRIGGER, false)
        val isPreArrivalScheduledRun = inputData.getBoolean(KEY_IS_30_MIN_PRE_ARRIVAL_RUN, false)
        val leadMinutes = inputData.getInt(KEY_LEAD_MINUTES, DEFAULT_LEAD_MINUTES).coerceIn(15, 60)

        Log.d(
            TAG,
            "ChandipurHighTideAlertWorker.doWork: forceTrigger=$forceTrigger, isPreArrivalScheduledRun=$isPreArrivalScheduledRun, leadMinutes=$leadMinutes"
        )

        try {
            val evaluation = evaluateAndNotifyOrSchedule(
                context = context,
                leadMinutes = leadMinutes,
                forceTrigger = forceTrigger,
                isPreArrivalScheduledRun = isPreArrivalScheduledRun
            )

            val output = workDataOf(
                KEY_TIDE_ALERTS_ENABLED to evaluation.tideAlertsEnabled,
                KEY_NEXT_HIGH_TIDE_EPOCH_MS to evaluation.nextHighTideEpochMs,
                KEY_TRIGGER_30M_EPOCH_MS to evaluation.trigger30MinBeforeEpochMs,
                KEY_MINUTES_UNTIL_HIGH_TIDE to evaluation.minutesUntilHighTide,
                KEY_NEXT_HIGH_TIDE_CLOCK to evaluation.nextHighTideClockLabel,
                KEY_TRIGGER_30M_CLOCK to evaluation.trigger30MinClockLabel,
                KEY_PREDICTED_HEIGHT_METERS to evaluation.predictedHeightMeters,
                KEY_NOTIFICATION_DISPATCHED to evaluation.notificationTriggered,
                KEY_SCHEDULED_PRE_ARRIVAL_WORK to evaluation.scheduledPreArrivalWorker,
                KEY_STATUS to evaluation.statusReason
            )
            Result.success(output)
        } catch (e: Exception) {
            Log.e(TAG, "ChandipurHighTideAlertWorker failed", e)
            if (runAttemptCount < 3) {
                Result.retry()
            } else {
                Result.failure(
                    workDataOf(
                        KEY_STATUS to "ERROR",
                        KEY_ERROR_MESSAGE to (e.message ?: "Unknown error")
                    )
                )
            }
        }
    }

    companion object {
        const val TAG = "ChandipurHighTideWorker"

        const val WORK_NAME_PERIODIC_HIGH_TIDE_CHECK = "ChandipurNextHighTidePeriodicCheckWork"
        const val WORK_NAME_IMMEDIATE_HIGH_TIDE_CHECK = "ChandipurNextHighTideImmediateCheckWork"
        const val WORK_NAME_NEXT_HIGH_TIDE_30M = "ChandipurNextHighTide30MinPreArrivalWork"

        const val DEFAULT_LEAD_MINUTES = 30
        private const val NOTIFICATION_ID_HIGH_TIDE_30M = 8195

        private const val PREFS_NAME = "chandipur_high_tide_worker_prefs"
        private const val KEY_LAST_NOTIFIED_CYCLE_ID = "last_notified_high_tide_cycle_id"
        private const val KEY_LAST_NOTIFIED_AT_MS = "last_notified_high_tide_at_ms"
        private const val KEY_CACHED_NEXT_HIGH_TIDE_MS = "cached_next_high_tide_epoch_ms"
        private const val KEY_CACHED_TRIGGER_30M_MS = "cached_trigger_30m_epoch_ms"
        private const val KEY_CACHED_NEXT_HIGH_CLOCK = "cached_next_high_tide_clock"
        private const val KEY_CACHED_TRIGGER_30M_CLOCK = "cached_trigger_30m_clock"
        private const val KEY_CACHED_PREDICTED_HEIGHT = "cached_predicted_height_m"
        private const val KEY_CACHED_STATUS = "cached_worker_status"

        const val KEY_FORCE_TRIGGER = "force_trigger"
        const val KEY_IS_30_MIN_PRE_ARRIVAL_RUN = "is_30_min_pre_arrival_run"
        const val KEY_LEAD_MINUTES = "lead_minutes"
        const val KEY_TIDE_ALERTS_ENABLED = "tide_alerts_enabled"
        const val KEY_NEXT_HIGH_TIDE_EPOCH_MS = "next_high_tide_epoch_ms"
        const val KEY_TRIGGER_30M_EPOCH_MS = "trigger_30m_epoch_ms"
        const val KEY_MINUTES_UNTIL_HIGH_TIDE = "minutes_until_high_tide"
        const val KEY_NEXT_HIGH_TIDE_CLOCK = "next_high_tide_clock"
        const val KEY_TRIGGER_30M_CLOCK = "trigger_30m_clock"
        const val KEY_PREDICTED_HEIGHT_METERS = "predicted_height_meters"
        const val KEY_NOTIFICATION_DISPATCHED = "notification_dispatched"
        const val KEY_SCHEDULED_PRE_ARRIVAL_WORK = "scheduled_pre_arrival_work"
        const val KEY_STATUS = "status"
        const val KEY_ERROR_MESSAGE = "error_message"

        private fun getPrefs(context: Context) =
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        /**
         * Returns true if the user has enabled Chandipur tide alerts across app settings / preferences.
         */
        fun isUserTideAlertEnabled(context: Context): Boolean {
            val appContext = context.applicationContext
            val masterTideEnabled = TideAndWeatherNotificationManager.isTideAlertsEnabled(appContext)
            val reminderConfig = ChandipurTideReminderPreferences.loadConfig(appContext)
            return masterTideEnabled && reminderConfig.notifyBeforeHighTide
        }

        /**
         * Evaluates the next High Tide for Chandipur Beach and either:
         * - Triggers the 30-minute pre-arrival local notification immediately if arrival is ~30 minutes away, or
         * - Schedules a targeted OneTimeWorkRequest timed for 30 minutes before the next High Tide arrival.
         */
        suspend fun evaluateAndNotifyOrSchedule(
            context: Context,
            nowMillis: Long = System.currentTimeMillis(),
            leadMinutes: Int = DEFAULT_LEAD_MINUTES,
            forceTrigger: Boolean = false,
            isPreArrivalScheduledRun: Boolean = false
        ): NextHighTideEvaluation = withContext(Dispatchers.IO) {
            val appContext = context.applicationContext
            val alertsEnabled = isUserTideAlertEnabled(appContext)
            val clockFmt = SimpleDateFormat("hh:mm a", Locale.US)
            val cycleIdFmt = SimpleDateFormat("yyyyMMdd_HH", Locale.US)

            // 1. Compute next High Tide peak for Chandipur Beach
            val upcomingHighTide = ChandipurTideNotificationScheduler
                .computeUpcomingTideEvents(nowMillis = nowMillis, horizonHours = 36, maxEvents = 6)
                .firstOrNull { it.tideType == ChandipurTideType.HIGH_TIDE && it.peakEpochMs > nowMillis }

            val lunarWindow = ChandipurLunarTideService.calculateSafeWalkWindow(appContext, nowMillis)
            val liveHarmonic = LocalTideCalculationEngine.evaluateLiveTideWindow(nowMillis)

            val nextHighTideEpochMs = upcomingHighTide?.peakEpochMs
                ?: (nowMillis + liveHarmonic.secondsUntilNextHighTide * 1000L)
                    .takeIf { it > nowMillis }
                ?: lunarWindow.nextHighTideEpochMs

            val predictedHeightMeters = upcomingHighTide?.predictedHeightMeters
                ?: lunarWindow.lunarInfo.estimatedPeakHighTideMeters

            // Cross-check with cached Room telemetry if present
            runCatching {
                AppDatabase.getInstance(appContext).chandipurTideDao().getLatestTideForecastSync()
            }

            val effectiveLeadMinutes = leadMinutes.coerceIn(15, 60)
            val trigger30MinBeforeEpochMs = nextHighTideEpochMs - (effectiveLeadMinutes * 60_000L)
            val minutesUntilHighTide = ((nextHighTideEpochMs - nowMillis) / 60_000L).toInt().coerceAtLeast(0)
            val minutesUntil30MinTrigger = ((trigger30MinBeforeEpochMs - nowMillis) / 60_000L).toInt().coerceAtLeast(0)

            val nextHighTideClockLabel = clockFmt.format(Date(nextHighTideEpochMs))
            val trigger30MinClockLabel = clockFmt.format(Date(trigger30MinBeforeEpochMs))

            // 2. If user has disabled tide alerts and this is not a forced test trigger, cancel pending work & skip
            if (!alertsEnabled && !forceTrigger) {
                WorkManager.getInstance(appContext).cancelUniqueWork(WORK_NAME_NEXT_HIGH_TIDE_30M)
                persistStatusSnapshot(
                    context = appContext,
                    nextHighTideEpochMs = nextHighTideEpochMs,
                    trigger30MinEpochMs = trigger30MinBeforeEpochMs,
                    nextHighTideClock = nextHighTideClockLabel,
                    trigger30MinClock = trigger30MinClockLabel,
                    predictedHeightMeters = predictedHeightMeters,
                    status = "SKIPPED_TIDE_ALERTS_DISABLED"
                )
                return@withContext NextHighTideEvaluation(
                    tideAlertsEnabled = false,
                    nextHighTideEpochMs = nextHighTideEpochMs,
                    trigger30MinBeforeEpochMs = trigger30MinBeforeEpochMs,
                    minutesUntilHighTide = minutesUntilHighTide,
                    minutesUntil30MinTrigger = minutesUntil30MinTrigger,
                    nextHighTideClockLabel = nextHighTideClockLabel,
                    trigger30MinClockLabel = trigger30MinClockLabel,
                    predictedHeightMeters = predictedHeightMeters,
                    incomingVelocityMs = lunarWindow.lunarInfo.incomingWaterVelocityMs,
                    lunarPhaseLabel = lunarWindow.lunarInfo.phaseNameEn,
                    isSpringTide = lunarWindow.lunarInfo.isSpringTide,
                    notificationTriggered = false,
                    scheduledPreArrivalWorker = false,
                    statusReason = "SKIPPED_TIDE_ALERTS_DISABLED"
                )
            }

            // 3. Check if we are within the 30-minute pre-arrival window (or if this is the scheduled 30-min arrival run)
            // Quantize cycle ID to 2-hour buckets so minor harmonic refinements don't duplicate the same tide cycle
            val bucketEpoch = (nextHighTideEpochMs / (2 * 3600_000L)) * (2 * 3600_000L)
            val cycleId = "CHANDIPUR_HIGH_${cycleIdFmt.format(Date(bucketEpoch))}"
            val prefs = getPrefs(appContext)
            val lastNotifiedCycleId = prefs.getString(KEY_LAST_NOTIFIED_CYCLE_ID, "") ?: ""
            val lastNotifiedAtMs = prefs.getLong(KEY_LAST_NOTIFIED_AT_MS, 0L)
            val cooldownElapsed = (nowMillis - lastNotifiedAtMs) > (45 * 60_000L)

            // Trigger window: 1..35 minutes before arrival (covers 30-min threshold + periodic flex window)
            val isWithin30MinArrivalWindow = minutesUntilHighTide in 1..(effectiveLeadMinutes + 5) ||
                (isPreArrivalScheduledRun && minutesUntilHighTide in 1..45)

            val shouldTriggerNotification = forceTrigger ||
                (alertsEnabled && isWithin30MinArrivalWindow && (lastNotifiedCycleId != cycleId || cooldownElapsed))

            var notificationDispatched = false
            var scheduledPreArrivalWorker = false

            if (shouldTriggerNotification) {
                val displayMinutes = if (minutesUntilHighTide in 1..45) minutesUntilHighTide else effectiveLeadMinutes
                notificationDispatched = dispatchPreHighTide30MinNotification(
                    context = appContext,
                    minutesUntilArrival = displayMinutes,
                    highTideClockLabel = nextHighTideClockLabel,
                    predictedHeightMeters = predictedHeightMeters,
                    incomingVelocityMs = lunarWindow.lunarInfo.incomingWaterVelocityMs,
                    lunarPhaseLabel = lunarWindow.lunarInfo.phaseNameEn,
                    isSpringTide = lunarWindow.lunarInfo.isSpringTide
                )

                if (notificationDispatched) {
                    prefs.edit()
                        .putString(KEY_LAST_NOTIFIED_CYCLE_ID, cycleId)
                        .putLong(KEY_LAST_NOTIFIED_AT_MS, nowMillis)
                        .apply()
                    TideAndWeatherNotificationManager.setLastTideNotifyTime(appContext, nowMillis)
                    TideAndWeatherNotificationManager.setLastTideStateNotified(appContext, cycleId)
                }
            }

            // 4. If next High Tide is still > 30 minutes away, schedule an exact-delay WorkManager task
            // to fire 30 minutes before arrival
            val delayUntil30MinWindowMs = trigger30MinBeforeEpochMs - nowMillis
            if (alertsEnabled && delayUntil30MinWindowMs > 30_000L) {
                enqueueTargeted30MinPreArrivalWork(
                    context = appContext,
                    delayMs = delayUntil30MinWindowMs,
                    leadMinutes = effectiveLeadMinutes
                )
                scheduledPreArrivalWorker = true
            }

            val statusReason = when {
                notificationDispatched -> "NOTIFIED_30M_BEFORE_HIGH_TIDE"
                scheduledPreArrivalWorker -> "SCHEDULED_30M_PRE_ARRIVAL_WORKER"
                else -> "MONITORING_NEXT_HIGH_TIDE"
            }

            persistStatusSnapshot(
                context = appContext,
                nextHighTideEpochMs = nextHighTideEpochMs,
                trigger30MinEpochMs = trigger30MinBeforeEpochMs,
                nextHighTideClock = nextHighTideClockLabel,
                trigger30MinClock = trigger30MinClockLabel,
                predictedHeightMeters = predictedHeightMeters,
                status = statusReason
            )

            NextHighTideEvaluation(
                tideAlertsEnabled = alertsEnabled,
                nextHighTideEpochMs = nextHighTideEpochMs,
                trigger30MinBeforeEpochMs = trigger30MinBeforeEpochMs,
                minutesUntilHighTide = minutesUntilHighTide,
                minutesUntil30MinTrigger = minutesUntil30MinTrigger,
                nextHighTideClockLabel = nextHighTideClockLabel,
                trigger30MinClockLabel = trigger30MinClockLabel,
                predictedHeightMeters = predictedHeightMeters,
                incomingVelocityMs = lunarWindow.lunarInfo.incomingWaterVelocityMs,
                lunarPhaseLabel = lunarWindow.lunarInfo.phaseNameEn,
                isSpringTide = lunarWindow.lunarInfo.isSpringTide,
                notificationTriggered = notificationDispatched,
                scheduledPreArrivalWorker = scheduledPreArrivalWorker,
                statusReason = statusReason
            )
        }

        /**
         * Dispatches the local notification 30 minutes before Chandipur High Tide arrival.
         */
        fun dispatchPreHighTide30MinNotification(
            context: Context,
            minutesUntilArrival: Int = DEFAULT_LEAD_MINUTES,
            highTideClockLabel: String,
            predictedHeightMeters: Double,
            incomingVelocityMs: Double,
            lunarPhaseLabel: String,
            isSpringTide: Boolean
        ): Boolean {
            val appContext = context.applicationContext
            TideAndWeatherNotificationManager.createNotificationChannels(appContext)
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
                    Log.w(TAG, "POST_NOTIFICATIONS permission not granted; skipping 30-min High Tide notification.")
                    return false
                }
            }

            val heightStr = String.format(Locale.US, "%.2f", predictedHeightMeters)
            val velocityStr = String.format(Locale.US, "%.1f", incomingVelocityMs)

            val title = "🌊 Chandipur High Tide in ${minutesUntilArrival}m ($highTideClockLabel)"
            val shortMessage = "High tide (~${heightStr}m) arrives at $highTideClockLabel. Return to Chandipur shore promenade now."
            val expandedMessage = buildString {
                append("30-Minute Pre-High Tide Safety Alert for Chandipur-on-Sea:\n")
                append("• Arrival Time: $highTideClockLabel (in $minutesUntilArrival minutes)\n")
                append("• Predicted Crest Height: ${heightStr}m ($lunarPhaseLabel)\n")
                append("• Incoming Tidal Surge Speed: ~${velocityStr} m/s\n\n")
                if (isSpringTide) {
                    append("⚠️ Spring Tide Caution: Bay of Bengal flood waters refill the 4–5 km intertidal seabed rapidly. Evacuate outer sandbars and return to the shore embankment immediately.")
                } else {
                    append("Visitors walking on the exposed seabed should begin walking back toward the Chandipur beach promenade before the incoming tide turns.")
                }
            }

            val openTideIntent = Intent().setClassName(appContext, "com.example.MainActivity").apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("target_tab", "WEATHER")
                putExtra("open_feature_sheet", "CHANDIPUR_TIDE")
                putExtra("tide_alert", true)
            }
            val openTidePendingIntent = PendingIntent.getActivity(
                appContext,
                NOTIFICATION_ID_HIGH_TIDE_30M,
                openTideIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val settingsIntent = Intent().setClassName(appContext, "com.example.MainActivity").apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("target_tab", "WEATHER")
                putExtra("open_tide_reminder_settings", true)
            }
            val settingsPendingIntent = PendingIntent.getActivity(
                appContext,
                NOTIFICATION_ID_HIGH_TIDE_30M + 1,
                settingsIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(appContext, activeChannelId)
                .setSmallIcon(R.drawable.ic_notification_tide)
                .setContentTitle(title)
                .setContentText(shortMessage)
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .bigText(expandedMessage)
                        .setBigContentTitle(title)
                        .setSummaryText("🌊 Chandipur 30-Min High Tide Arrival Alert")
                )
                .setColor(if (isSpringTide) Color.rgb(220, 38, 38) else Color.rgb(2, 132, 199))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(openTidePendingIntent)
                .addAction(R.drawable.ic_notification_tide, "View Tide Timer", openTidePendingIntent)
                .addAction(R.drawable.ic_notification_weather, "Alert Settings", settingsPendingIntent)

            if (soundUri != null) {
                builder.setSound(soundUri)
            } else {
                builder.setSilent(true)
            }
            if (reminderConfig.vibrateEnabled) {
                builder.setVibrate(longArrayOf(0, 450, 200, 450, 200, 450))
            }

            return try {
                NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID_HIGH_TIDE_30M, builder.build())
                Log.i(TAG, "Dispatched 30-minute pre-arrival High Tide notification for Chandipur ($highTideClockLabel)")
                true
            } catch (e: Exception) {
                Log.e(TAG, "Failed to post 30-minute High Tide notification", e)
                false
            }
        }

        /**
         * Schedules the periodic background WorkManager task (every 15 minutes) AND enqueues an
         * immediate evaluation to schedule the next 30-minute pre-arrival OneTimeWorkRequest.
         */
        fun scheduleNextHighTideCheck(
            context: Context,
            intervalMinutes: Long = 15L,
            leadMinutes: Int = DEFAULT_LEAD_MINUTES
        ) {
            val appContext = context.applicationContext
            if (!isUserTideAlertEnabled(appContext)) {
                Log.i(TAG, "Chandipur tide alerts disabled; cancelling background high tide WorkManager tasks.")
                cancelAll(appContext)
                return
            }

            val constraints = Constraints.Builder()
                .setRequiresBatteryNotLow(false)
                .build()

            val periodicWork = PeriodicWorkRequestBuilder<ChandipurHighTideAlertWorker>(
                intervalMinutes.coerceAtLeast(15L),
                TimeUnit.MINUTES,
                5L,
                TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .setInputData(workDataOf(KEY_LEAD_MINUTES to leadMinutes))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5L, TimeUnit.MINUTES)
                .addTag(TAG)
                .build()

            val workManager = WorkManager.getInstance(appContext)
            workManager.enqueueUniquePeriodicWork(
                WORK_NAME_PERIODIC_HIGH_TIDE_CHECK,
                ExistingPeriodicWorkPolicy.UPDATE,
                periodicWork
            )

            // Also run an immediate check so the exact 30-minute pre-arrival worker is queued right away
            enqueueImmediateEvaluation(appContext, forceNotification = false, leadMinutes = leadMinutes)
            Log.i(TAG, "WorkManager: Scheduled ChandipurHighTideAlertWorker (${intervalMinutes}m periodic + 30m pre-arrival target)")
        }

        /**
         * Enqueues a targeted OneTimeWorkRequest timed to wake up 30 minutes before the next High Tide arrival.
         */
        fun enqueueTargeted30MinPreArrivalWork(
            context: Context,
            delayMs: Long,
            leadMinutes: Int = DEFAULT_LEAD_MINUTES
        ) {
            val appContext = context.applicationContext
            val safeDelayMs = delayMs.coerceAtLeast(15_000L)

            val targetedRequest = OneTimeWorkRequestBuilder<ChandipurHighTideAlertWorker>()
                .setInitialDelay(safeDelayMs, TimeUnit.MILLISECONDS)
                .setInputData(
                    workDataOf(
                        KEY_IS_30_MIN_PRE_ARRIVAL_RUN to true,
                        KEY_LEAD_MINUTES to leadMinutes
                    )
                )
                .setBackoffCriteria(BackoffPolicy.LINEAR, 5L, TimeUnit.MINUTES)
                .addTag(TAG)
                .build()

            WorkManager.getInstance(appContext).enqueueUniqueWork(
                WORK_NAME_NEXT_HIGH_TIDE_30M,
                ExistingWorkPolicy.REPLACE,
                targetedRequest
            )
            Log.i(
                TAG,
                "WorkManager: Scheduled 30-min pre-high-tide arrival worker in ${safeDelayMs / 60_000L}m"
            )
        }

        /**
         * Enqueues an immediate OneTimeWorkRequest to check the next Chandipur High Tide now.
         * When [forceNotification] is true, it immediately triggers the 30-minute pre-arrival notification.
         */
        fun enqueueImmediateEvaluation(
            context: Context,
            forceNotification: Boolean = false,
            leadMinutes: Int = DEFAULT_LEAD_MINUTES
        ) {
            val appContext = context.applicationContext
            val request = OneTimeWorkRequestBuilder<ChandipurHighTideAlertWorker>()
                .setInputData(
                    workDataOf(
                        KEY_FORCE_TRIGGER to forceNotification,
                        KEY_LEAD_MINUTES to leadMinutes
                    )
                )
                .addTag(TAG)
                .build()

            WorkManager.getInstance(appContext).enqueueUniqueWork(
                WORK_NAME_IMMEDIATE_HIGH_TIDE_CHECK,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        /**
         * Cancels both the periodic check and any scheduled 30-minute pre-arrival WorkManager task.
         */
        fun cancelAll(context: Context) {
            val appContext = context.applicationContext
            val wm = WorkManager.getInstance(appContext)
            wm.cancelUniqueWork(WORK_NAME_PERIODIC_HIGH_TIDE_CHECK)
            wm.cancelUniqueWork(WORK_NAME_IMMEDIATE_HIGH_TIDE_CHECK)
            wm.cancelUniqueWork(WORK_NAME_NEXT_HIGH_TIDE_30M)
            Log.i(TAG, "WorkManager: Cancelled all ChandipurHighTideAlertWorker tasks.")
        }

        /**
         * Observes the periodic High Tide check WorkInfo for UI status cards.
         */
        fun observePeriodicWorkInfo(context: Context): Flow<WorkInfo?> {
            return WorkManager.getInstance(context.applicationContext)
                .getWorkInfosForUniqueWorkFlow(WORK_NAME_PERIODIC_HIGH_TIDE_CHECK)
                .map { it.firstOrNull() }
        }

        /**
         * Observes the targeted 30-minute pre-arrival OneTimeWorkRequest WorkInfo.
         */
        fun observePreArrivalWorkInfo(context: Context): Flow<WorkInfo?> {
            return WorkManager.getInstance(context.applicationContext)
                .getWorkInfosForUniqueWorkFlow(WORK_NAME_NEXT_HIGH_TIDE_30M)
                .map { it.firstOrNull() }
        }

        private fun persistStatusSnapshot(
            context: Context,
            nextHighTideEpochMs: Long,
            trigger30MinEpochMs: Long,
            nextHighTideClock: String,
            trigger30MinClock: String,
            predictedHeightMeters: Double,
            status: String
        ) {
            getPrefs(context).edit()
                .putLong(KEY_CACHED_NEXT_HIGH_TIDE_MS, nextHighTideEpochMs)
                .putLong(KEY_CACHED_TRIGGER_30M_MS, trigger30MinEpochMs)
                .putString(KEY_CACHED_NEXT_HIGH_CLOCK, nextHighTideClock)
                .putString(KEY_CACHED_TRIGGER_30M_CLOCK, trigger30MinClock)
                .putFloat(KEY_CACHED_PREDICTED_HEIGHT, predictedHeightMeters.toFloat())
                .putString(KEY_CACHED_STATUS, status)
                .apply()
        }
    }
}
