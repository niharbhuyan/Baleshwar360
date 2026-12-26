package com.example.data.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.core.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.example.data.model.BalasoreWeatherAlert
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Central Manager for the local notification system in Balasore 360.
 * Handles:
 * 1. Chandipur Beach High Tide warnings and sea surge alerts.
 * 2. Real-time Balasore weather updates and severe meteorological alerts.
 * 3. WorkManager background periodic polling and execution triggers.
 */
object TideAndWeatherNotificationManager {

    private const val TAG = "TideWeatherNotify"
    private const val PREFS_NAME = "tide_weather_notification_prefs"

    // Notification Channel IDs
    const val CHANNEL_ID_TIDE = "chandipur_high_tide_channel"
    const val CHANNEL_NAME_TIDE = "Chandipur Beach High Tide Warnings"

    const val CHANNEL_ID_WALK_WINDOW = "chandipur_vanishing_sea_walk_channel"
    const val CHANNEL_NAME_WALK_WINDOW = "Chandipur Vanishing Sea Walk Alerts"

    const val CHANNEL_ID_WEATHER = "balasore_weather_updates_channel"
    const val CHANNEL_NAME_WEATHER = "Baleshwar Weather Alerts & Updates"

    // Base Notification IDs
    const val NOTIFICATION_ID_HIGH_TIDE = 8101
    const val NOTIFICATION_ID_WALK_WINDOW_OPEN = 8110
    const val NOTIFICATION_ID_DEEP_RECESSION_WALK = 8115
    const val NOTIFICATION_ID_WALK_WINDOW_CLOSE = 8120
    const val NOTIFICATION_ID_WEATHER = 8201
    const val NOTIFICATION_ID_LOCATION_WEATHER_ALERT = 8250

    const val LOW_TIDE_WALK_RECESSION_THRESHOLD_KM = 3.5

    // Preference Keys
    private const val KEY_TIDE_ALERTS_ENABLED = "key_tide_alerts_enabled"
    private const val KEY_WALK_ALERTS_ENABLED = "key_walk_alerts_enabled"
    private const val KEY_WALK_ADVANCE_MINUTES = "key_walk_advance_minutes"
    private const val KEY_ADVANCE_WARNING_MINUTES = "key_advance_warning_minutes"
    private const val KEY_WEATHER_ALERTS_ENABLED = "key_weather_alerts_enabled"
    private const val KEY_LAST_TIDE_NOTIFY_TIME = "key_last_tide_notify_time"
    private const val KEY_LAST_WALK_NOTIFY_TIME = "key_last_walk_notify_time"
    private const val KEY_LAST_DEEP_RECESSION_CYCLE = "key_last_deep_recession_cycle"
    private const val KEY_LAST_DEEP_RECESSION_NOTIFY_MS = "key_last_deep_recession_notify_ms"
    private const val KEY_LAST_WEATHER_NOTIFY_TIME = "key_last_weather_notify_time"
    private const val KEY_LAST_WEATHER_ALERT_ID = "key_last_weather_alert_id"
    private const val KEY_LAST_TIDE_STATE_NOTIFIED = "key_last_tide_state_notified"
    private const val KEY_LAST_WALK_STATE_NOTIFIED = "key_last_walk_state_notified"

    private fun getPrefs(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    // === User Preferences ===

    fun isWalkWindowAlertsEnabled(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_WALK_ALERTS_ENABLED, true)
    }

    fun setWalkWindowAlertsEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_WALK_ALERTS_ENABLED, enabled).apply()
    }

    fun getWalkWindowAdvanceMinutes(context: Context): Int {
        return getPrefs(context).getInt(KEY_WALK_ADVANCE_MINUTES, 30)
    }

    fun setWalkWindowAdvanceMinutes(context: Context, minutes: Int) {
        getPrefs(context).edit().putInt(KEY_WALK_ADVANCE_MINUTES, minutes).apply()
    }

    fun getLastWalkNotifyTime(context: Context): Long {
        return getPrefs(context).getLong(KEY_LAST_WALK_NOTIFY_TIME, 0L)
    }

    fun setLastWalkNotifyTime(context: Context, time: Long) {
        getPrefs(context).edit().putLong(KEY_LAST_WALK_NOTIFY_TIME, time).apply()
    }

    fun getLastWalkStateNotified(context: Context): String {
        return getPrefs(context).getString(KEY_LAST_WALK_STATE_NOTIFIED, "") ?: ""
    }

    fun setLastWalkStateNotified(context: Context, state: String) {
        getPrefs(context).edit().putString(KEY_LAST_WALK_STATE_NOTIFIED, state).apply()
    }

    fun isTideAlertsEnabled(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_TIDE_ALERTS_ENABLED, true)
    }

    fun setTideAlertsEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_TIDE_ALERTS_ENABLED, enabled).apply()
        runCatching {
            if (enabled) {
                ChandipurHighTideAlertWorker.scheduleNextHighTideCheck(context)
            } else {
                ChandipurHighTideAlertWorker.cancelAll(context)
            }
        }.onFailure { e ->
            Log.w(TAG, "ChandipurHighTideAlertWorker toggle notice: ${e.message}")
        }
    }

    fun getAdvanceWarningMinutes(context: Context): Int {
        return getPrefs(context).getInt(KEY_ADVANCE_WARNING_MINUTES, 30)
    }

    fun setAdvanceWarningMinutes(context: Context, minutes: Int) {
        getPrefs(context).edit().putInt(KEY_ADVANCE_WARNING_MINUTES, minutes).apply()
    }

    fun isWeatherAlertsEnabled(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_WEATHER_ALERTS_ENABLED, true)
    }

    fun setWeatherAlertsEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_WEATHER_ALERTS_ENABLED, enabled).apply()
    }

    fun getLastTideNotifyTime(context: Context): Long {
        return getPrefs(context).getLong(KEY_LAST_TIDE_NOTIFY_TIME, 0L)
    }

    fun setLastTideNotifyTime(context: Context, time: Long) {
        getPrefs(context).edit().putLong(KEY_LAST_TIDE_NOTIFY_TIME, time).apply()
    }

    fun getLastWeatherNotifyTime(context: Context): Long {
        return getPrefs(context).getLong(KEY_LAST_WEATHER_NOTIFY_TIME, 0L)
    }

    fun setLastWeatherNotifyTime(context: Context, time: Long) {
        getPrefs(context).edit().putLong(KEY_LAST_WEATHER_NOTIFY_TIME, time).apply()
    }

    fun getLastWeatherAlertIdNotified(context: Context): String {
        return getPrefs(context).getString(KEY_LAST_WEATHER_ALERT_ID, "") ?: ""
    }

    fun setLastWeatherAlertIdNotified(context: Context, alertId: String) {
        getPrefs(context).edit().putString(KEY_LAST_WEATHER_ALERT_ID, alertId).apply()
    }

    fun getLastTideStateNotified(context: Context): String {
        return getPrefs(context).getString(KEY_LAST_TIDE_STATE_NOTIFIED, "") ?: ""
    }

    fun setLastTideStateNotified(context: Context, state: String) {
        getPrefs(context).edit().putString(KEY_LAST_TIDE_STATE_NOTIFIED, state).apply()
    }

    // === Notification Channels Setup ===

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

            // 1. Chandipur High Tide Warning Channel
            val tideChannel = NotificationChannel(
                CHANNEL_ID_TIDE,
                CHANNEL_NAME_TIDE,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Critical alerts when the Bay of Bengal sea returns to Chandipur beach. Warns visitors to return to shore before high tide."
                enableLights(true)
                lightColor = Color.rgb(2, 132, 199) // Ocean Blue
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 450, 200, 450, 200, 450)
            }

            // 2. Chandipur Vanishing Sea Walk Window Channel (Opening & Closing alerts)
            val walkChannel = NotificationChannel(
                CHANNEL_ID_WALK_WINDOW,
                CHANNEL_NAME_WALK_WINDOW,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Proactive push alerts when the Chandipur 'vanishing sea' walk window opens as sea recedes, and countdown return sirens before it closes."
                enableLights(true)
                lightColor = Color.rgb(16, 185, 129) // Emerald Sea Green
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 250, 500, 250, 500)
            }

            // 3. Weather Updates Channel
            val weatherChannel = NotificationChannel(
                CHANNEL_ID_WEATHER,
                CHANNEL_NAME_WEATHER,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Real-time updates on Baleshwar weather, Kalbaisakhi squalls, rain forecasts, and cyclone warnings."
                enableLights(true)
                lightColor = Color.rgb(249, 115, 22) // Amber Orange
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 300, 150, 300)
            }

            // 4. Chandipur Safe Tide 30-Minute Advance Alert Channel
            val safeTide30mChannel = NotificationChannel(
                ChandipurTidalTelemetryWorker.CHANNEL_ID_SAFE_TIDE_30M,
                ChandipurTidalTelemetryWorker.CHANNEL_NAME_SAFE_TIDE_30M,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Proactive 30-minute notifications before safe seabed walking windows occur at Chandipur Beach"
                enableLights(true)
                lightColor = Color.rgb(2, 132, 199)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 350, 150, 350, 150, 450)
            }

            notificationManager.createNotificationChannel(tideChannel)
            notificationManager.createNotificationChannel(walkChannel)
            notificationManager.createNotificationChannel(weatherChannel)
            notificationManager.createNotificationChannel(safeTide30mChannel)
        }
    }

    private fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    // === Notification Dispatch Methods ===

    /**
     * Dispatches an imminent High Tide Warning alert for Chandipur Beach.
     * Triggered when high tide is arriving within the advance warning threshold.
     */
    fun showHighTideWarning(
        context: Context,
        minutesRemaining: Int,
        tideHeightMeters: Double,
        isUrgent: Boolean = false,
        customTitle: String? = null,
        customMessage: String? = null
    ) {
        if (!isTideAlertsEnabled(context)) return
        createNotificationChannels(context)
        if (!hasNotificationPermission(context)) return

        val title = customTitle ?: if (isUrgent) {
            "🚨 URGENT: Chandipur High Tide Returning in ${minutesRemaining}m"
        } else {
            "⚠️ Chandipur High Tide Warning (${minutesRemaining}m Remaining)"
        }

        val message = customMessage ?: if (isUrgent) {
            "The sea is surging back rapidly across the 5 km intertidal mudflats. Safe walk window is CLOSED. Evacuate mudflats to Chandipur promenade immediately!"
        } else {
            "Bay of Bengal sea has commenced its return cycle. Expected high tide height: %.2fm. Visitors walking on the seabed should turn back toward the shore.".format(tideHeightMeters)
        }

        val intent = Intent().setClassName(context, "com.example.MainActivity").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("target_tab", "WEATHER")
            putExtra("open_feature_sheet", "CHANDIPUR_TIDE")
            putExtra("tide_alert", true)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_HIGH_TIDE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action intent to open the Offline Map of Cyclone Shelters & Coast
        val mapIntent = Intent().setClassName(context, "com.example.MainActivity").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("target_tab", "ESSENTIALS")
            putExtra("open_feature_sheet", "BALASORE_MAP_EXPLORER")
        }
        val mapPendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_HIGH_TIDE + 1,
            mapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_TIDE)
            .setSmallIcon(R.drawable.ic_notification_tide)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(message)
                    .setBigContentTitle(title)
                    .setSummaryText("🌊 Chandipur Tidal Warning • Safe Return Notice")
            )
            .setColor(if (isUrgent) Color.rgb(220, 38, 38) else Color.rgb(2, 132, 199))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setSound(soundUri)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(R.drawable.ic_notification_tide, "View Tide Radar", pendingIntent)
            .addAction(R.drawable.ic_notification_weather, "Coast & Shelter Map", mapPendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_HIGH_TIDE, notification)
            setLastTideNotifyTime(context, System.currentTimeMillis())
            Log.d(TAG, "Dispatched Chandipur High Tide Warning notification: $title")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to display High Tide notification", e)
        }
    }

    /**
     * Dispatches a lunar-cycle calibrated alert before high tide at Chandipur Beach.
     * Informs users of the incoming tide rush speed, moon phase (Spring vs Neap), and safe return notice.
     */
    fun showLunarHighTideApproachingAlert(
        context: Context,
        minutesUntilHighTide: Int,
        lunarInfo: com.example.data.service.ChandipurLunarTideService.LunarTideInfo,
        estimatedHeight: Double = lunarInfo.estimatedPeakHighTideMeters
    ) {
        if (!isTideAlertsEnabled(context)) return
        createNotificationChannels(context)
        if (!hasNotificationPermission(context)) return

        val isUrgent = minutesUntilHighTide <= 25 || lunarInfo.isSpringTide
        val title = if (lunarInfo.isSpringTide) {
            "🚨 Chandipur High Tide in ${minutesUntilHighTide}m (${lunarInfo.emoji} ${lunarInfo.phaseNameEn})"
        } else {
            "⚠️ Chandipur High Tide Approaching in ${minutesUntilHighTide}m (${lunarInfo.emoji})"
        }

        val velocityStr = String.format(Locale.US, "%.1f", lunarInfo.incomingWaterVelocityMs)
        val heightStr = String.format(Locale.US, "%.2f", estimatedHeight)
        val message = if (lunarInfo.isSpringTide) {
            "Spring Tide Warning: Incoming Bay of Bengal flood waters are rushing back across the flat seabed at ~${velocityStr} m/s (Crest: ${heightStr}m)! Safe walking window is CLOSED. Return to the beach promenade immediately."
        } else {
            "High tide approaches in ${minutesUntilHighTide} mins (Crest: ${heightStr}m, Neap Tide). Sea is refilling the intertidal sandbars at ~${velocityStr} m/s. Return to shore."
        }

        showHighTideWarning(
            context = context,
            minutesRemaining = minutesUntilHighTide,
            tideHeightMeters = estimatedHeight,
            isUrgent = isUrgent,
            customTitle = title,
            customMessage = message
        )
    }

    /**
     * Dispatches a Peak High Tide notice when the sea has fully reached the promenade.
     */
    fun showPeakHighTideAlert(
        context: Context,
        tideHeightMeters: Double,
        message: String = "Peak high tide active (%.2fm). Waves breaking along Chandipur sea embankment. Seabed access prohibited.".format(tideHeightMeters)
    ) {
        if (!isTideAlertsEnabled(context)) return
        createNotificationChannels(context)
        if (!hasNotificationPermission(context)) return

        val title = "🌊 Chandipur Peak High Tide Active (%.2fm)".format(tideHeightMeters)

        val intent = Intent().setClassName(context, "com.example.MainActivity").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("target_tab", "WEATHER")
            putExtra("open_feature_sheet", "CHANDIPUR_TIDE")
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_HIGH_TIDE + 2,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_TIDE)
            .setSmallIcon(R.drawable.ic_notification_tide)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(message)
                    .setSummaryText("🌊 Chandipur Hydrographic Watch")
            )
            .setColor(Color.rgb(14, 116, 144))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(R.drawable.ic_notification_tide, "Open Tide Tracker", pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_HIGH_TIDE, notification)
            setLastTideNotifyTime(context, System.currentTimeMillis())
        } catch (e: Exception) {
            Log.e(TAG, "Failed to display peak high tide notification", e)
        }
    }

    /**
     * Proactively alerts users when the Chandipur 'vanishing sea' walk window is ABOUT TO OPEN.
     * Sent in advance (e.g. 15 to 30 mins) as the Bay of Bengal waters recede toward the low tide mark.
     */
    fun showWalkWindowAboutToOpen(
        context: Context,
        minutesUntilOpen: Int,
        distanceRecededKm: Double = 2.8,
        windowDurationHours: Double = 3.5
    ) {
        if (!isWalkWindowAlertsEnabled(context)) return
        createNotificationChannels(context)
        if (!hasNotificationPermission(context)) return

        val title = "🌊 Chandipur Vanishing Sea: Walk Window Opening in ${minutesUntilOpen}m"
        val message = "Bay of Bengal water has receded %.1f km! Safe seabed walk window opens in %d mins (~%.1fh duration). Ideal time to view living fossil horseshoe crabs & red ghost crab dunes.".format(
            distanceRecededKm,
            minutesUntilOpen,
            windowDurationHours
        )

        val intent = Intent().setClassName(context, "com.example.MainActivity").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("target_tab", "WEATHER")
            putExtra("open_feature_sheet", "CHANDIPUR_TIDE")
            putExtra("walk_window_alert", "OPENING_SOON")
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_WALK_WINDOW_OPEN,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val mapIntent = Intent().setClassName(context, "com.example.MainActivity").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("target_tab", "HOTSPOTS")
            putExtra("open_feature_sheet", "TOURISM_HOTSPOTS")
        }
        val mapPendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_WALK_WINDOW_OPEN + 1,
            mapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val activeChannelId = ChandipurTideReminderPreferences.ensureConfiguredNotificationChannel(context)
        val reminderConfig = ChandipurTideReminderPreferences.loadConfig(context)
        val soundUri = ChandipurTideReminderPreferences.resolveAlertSoundUri(
            context = context,
            option = reminderConfig.selectedSound,
            customUriString = reminderConfig.customSoundUri
        )

        val builder = NotificationCompat.Builder(context, activeChannelId)
            .setSmallIcon(R.drawable.ic_notification_tide)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(message)
                    .setBigContentTitle(title)
                    .setSummaryText("🦀 Chandipur Vanishing Sea • Opening Window")
            )
            .setColor(Color.rgb(16, 185, 129)) // Emerald Green
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(
                if (reminderConfig.selectedSound.usesAlarmUsage) NotificationCompat.CATEGORY_ALARM
                else NotificationCompat.CATEGORY_EVENT
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(R.drawable.ic_notification_tide, "Open Tide Radar", pendingIntent)
            .addAction(R.drawable.ic_notification_weather, "View Coast Map", mapPendingIntent)

        if (soundUri != null) {
            builder.setSound(soundUri)
        } else {
            builder.setSilent(true)
        }
        if (reminderConfig.vibrateEnabled) {
            builder.setVibrate(longArrayOf(0, 350, 150, 350, 150, 450))
        }

        val notification = builder.build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_WALK_WINDOW_OPEN, notification)
            setLastWalkNotifyTime(context, System.currentTimeMillis())
            Log.d(TAG, "Dispatched Walk Window About To Open notification: $title")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to display walk window opening notification", e)
        }
    }

    /**
     * Dispatches notification when sea recedes and safe walk window opens.
     */
    fun showWalkWindowOpened(
        context: Context,
        recededDistanceKm: Double,
        safeMinutesRemaining: Int
    ) {
        if (!isWalkWindowAlertsEnabled(context)) return
        createNotificationChannels(context)
        if (!hasNotificationPermission(context)) return

        val title = "🦀 Chandipur Vanishing Sea: Walk Window NOW OPEN!"
        val hours = safeMinutesRemaining / 60
        val mins = safeMinutesRemaining % 60
        val timeStr = if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
        val message = "Sea has receded %.1f km into the Bay of Bengal! Safe walk window is now active for next $timeStr. Stay within safety flags (2.5 km perimeter).".format(recededDistanceKm)

        val intent = Intent().setClassName(context, "com.example.MainActivity").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("target_tab", "WEATHER")
            putExtra("open_feature_sheet", "CHANDIPUR_TIDE")
            putExtra("walk_window_alert", "OPEN_NOW")
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_WALK_WINDOW_OPEN + 2,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_WALK_WINDOW)
            .setSmallIcon(R.drawable.ic_notification_tide)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(message)
                    .setBigContentTitle(title)
                    .setSummaryText("🟢 Safe Seabed Stroll Active")
            )
            .setColor(Color.rgb(16, 185, 129)) // Emerald Green
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(R.drawable.ic_notification_tide, "Explore Mudflats", pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_WALK_WINDOW_OPEN, notification)
            setLastWalkNotifyTime(context, System.currentTimeMillis())
        } catch (e: Exception) {
            Log.e(TAG, "Failed to display safe walk notification", e)
        }
    }

    /**
     * Backward-compatible alias for showWalkWindowOpened.
     */
    fun showSafeWalkWindowOpen(
        context: Context,
        recededDistanceKm: Double,
        safeMinutesRemaining: Int
    ) {
        showWalkWindowOpened(context, recededDistanceKm, safeMinutesRemaining)
    }

    /**
     * Pure threshold check: returns true when the Bay of Bengal at Chandipur has receded
     * strictly beyond [LOW_TIDE_WALK_RECESSION_THRESHOLD_KM] (3.5 km).
     */
    fun shouldTriggerWalkWindowRecessionPush(recededDistanceKm: Double): Boolean {
        return recededDistanceKm.isFinite() && recededDistanceKm > LOW_TIDE_WALK_RECESSION_THRESHOLD_KM
    }

    /**
     * Evaluates Chandipur low-tide seabed walk window eligibility based on exposed seabed recession
     * and dispatches a push notification when recession exceeds 3.5 km (with per-cycle cooldown).
     */
    fun evaluateAndTriggerWalkWindowByRecession(
        context: Context,
        recededDistanceKm: Double,
        safeMinutesRemaining: Int = 120,
        lowTideClockLabel: String = "",
        tideHeightMeters: Double = 0.85,
        forceNotify: Boolean = false
    ): Boolean {
        if (!shouldTriggerWalkWindowRecessionPush(recededDistanceKm)) return false
        if (!forceNotify && !isWalkWindowAlertsEnabled(context)) return false
        createNotificationChannels(context)
        if (!hasNotificationPermission(context)) return false

        val now = System.currentTimeMillis()
        val cycleBucket = now / (3L * 60L * 60L * 1000L)
        val cycleKey = "DEEP_RECESSION_3_5KM_$cycleBucket"
        val prefs = getPrefs(context)
        val lastCycle = prefs.getString(KEY_LAST_DEEP_RECESSION_CYCLE, "") ?: ""
        val lastNotifyMs = prefs.getLong(KEY_LAST_DEEP_RECESSION_NOTIFY_MS, 0L)
        val cooldownMs = 45L * 60L * 1000L

        if (!forceNotify && lastCycle == cycleKey && (now - lastNotifyMs) < cooldownMs) {
            return false
        }

        val dispatched = showDeepRecessionWalkWindowNotification(
            context = context,
            recededDistanceKm = recededDistanceKm,
            safeMinutesRemaining = safeMinutesRemaining,
            lowTideClockLabel = lowTideClockLabel,
            tideHeightMeters = tideHeightMeters
        )
        if (dispatched) {
            prefs.edit()
                .putString(KEY_LAST_DEEP_RECESSION_CYCLE, cycleKey)
                .putLong(KEY_LAST_DEEP_RECESSION_NOTIFY_MS, now)
                .apply()
            setLastWalkNotifyTime(context, now)
            setLastWalkStateNotified(context, cycleKey)
        }
        return dispatched
    }

    /**
     * Dispatches a high-priority local push notification when Chandipur sea recession exceeds 3.5 km,
     * highlighting the prime low-tide seabed walk window and safe return timeline.
     */
    fun showDeepRecessionWalkWindowNotification(
        context: Context,
        recededDistanceKm: Double,
        safeMinutesRemaining: Int,
        lowTideClockLabel: String = "",
        tideHeightMeters: Double = 0.85
    ): Boolean {
        createNotificationChannels(context)
        if (!hasNotificationPermission(context)) return false

        val formattedKm = String.format(Locale.US, "%.1f", recededDistanceKm)
        val formattedHeight = String.format(Locale.US, "%.2f", tideHeightMeters)
        val safeMins = safeMinutesRemaining.coerceAtLeast(15)
        val hours = safeMins / 60
        val mins = safeMins % 60
        val durationStr = if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
        val clockDetail = if (lowTideClockLabel.isNotBlank()) " (Low Tide: $lowTideClockLabel)" else ""

        val title = "🌊 Chandipur Seabed Walk Open: $formattedKm km Receded (>3.5 km)"
        val shortMessage = "Sea has receded $formattedKm km ($formattedHeight m)! Prime low-tide seabed walk window open for ~$durationStr$clockDetail."
        val expandedMessage = buildString {
            append("Chandipur Vanishing Sea Milestone (>3.5 km Recession Trigger):\n")
            append("• Exposed Seabed Distance: $formattedKm km offshore\n")
            append("• Current Water Level: $formattedHeight m$clockDetail\n")
            append("• Safe Walking Window: ~$durationStr remaining\n\n")
            append("Ideal conditions to explore the exposed intertidal sandbars. Stay inside coastal safety markers and return toward shore 30 mins before high tide.")
        }

        val intent = Intent().setClassName(context, "com.example.MainActivity").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("target_tab", "WEATHER")
            putExtra("open_feature_sheet", "CHANDIPUR_TIDE")
            putExtra("walk_window_alert", "DEEP_RECESSION_3_5KM")
            putExtra("recession_km", recededDistanceKm)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_DEEP_RECESSION_WALK,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val activeChannelId = ChandipurTideReminderPreferences.ensureConfiguredNotificationChannel(context)
        val reminderConfig = ChandipurTideReminderPreferences.loadConfig(context)
        val soundUri = ChandipurTideReminderPreferences.resolveAlertSoundUri(
            context = context,
            option = reminderConfig.selectedSound,
            customUriString = reminderConfig.customSoundUri
        )

        val builder = NotificationCompat.Builder(context, activeChannelId)
            .setSmallIcon(R.drawable.ic_notification_tide)
            .setContentTitle(title)
            .setContentText(shortMessage)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(expandedMessage)
                    .setBigContentTitle(title)
                    .setSummaryText("🦀 Chandipur >3.5 km Low-Tide Seabed Walk")
            )
            .setColor(Color.rgb(16, 185, 129))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(R.drawable.ic_notification_tide, "View Tide Timeline", pendingIntent)

        if (soundUri != null) {
            builder.setSound(soundUri)
        } else {
            builder.setSilent(true)
        }
        if (reminderConfig.vibrateEnabled) {
            builder.setVibrate(longArrayOf(0, 350, 150, 400))
        }

        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_DEEP_RECESSION_WALK, builder.build())
            Log.i(TAG, "Dispatched Chandipur >3.5km seabed walk push notification: $formattedKm km")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to display >3.5km seabed walk notification", e)
            false
        }
    }

    /**
     * Proactively alerts users when the Chandipur 'vanishing sea' walk window is ABOUT TO CLOSE.
     * Can trigger an advance caution (e.g. 30m prior) or an urgent return evacuation siren (e.g. 15m prior).
     */
    fun showWalkWindowAboutToClose(
        context: Context,
        minutesRemaining: Int,
        isUrgent: Boolean = false
    ) {
        if (!isWalkWindowAlertsEnabled(context)) return
        createNotificationChannels(context)
        if (!hasNotificationPermission(context)) return

        val title = if (isUrgent) {
            "🚨 URGENT: Chandipur Walk Window CLOSING in ${minutesRemaining}m!"
        } else {
            "⚠️ Chandipur Walk Window Closing in ${minutesRemaining}m: Return to Shore"
        }

        val message = if (isUrgent) {
            "Incoming high tide is rushing back rapidly across the flat seabed at ~0.8 m/s! Safe walk window closes in ${minutesRemaining} mins. Evacuate intertidal zone to the Chandipur promenade immediately!"
        } else {
            "Tidal reversal has begun in the Bay of Bengal. Water will commence filling seaward depressions. Begin walking back toward shore now (${minutesRemaining} mins safe buffer remaining)."
        }

        val intent = Intent().setClassName(context, "com.example.MainActivity").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("target_tab", "WEATHER")
            putExtra("open_feature_sheet", "CHANDIPUR_TIDE")
            putExtra("walk_window_alert", "CLOSING_SOON")
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_WALK_WINDOW_CLOSE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val activeChannelId = ChandipurTideReminderPreferences.ensureConfiguredNotificationChannel(context)
        val reminderConfig = ChandipurTideReminderPreferences.loadConfig(context)
        if (!reminderConfig.closingReturnReminderEnabled && !isUrgent) return
        val soundUri = ChandipurTideReminderPreferences.resolveAlertSoundUri(
            context = context,
            option = reminderConfig.selectedSound,
            customUriString = reminderConfig.customSoundUri
        )

        val builder = NotificationCompat.Builder(context, activeChannelId)
            .setSmallIcon(R.drawable.ic_notification_tide)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(message)
                    .setBigContentTitle(title)
                    .setSummaryText(if (isUrgent) "🚨 Urgent Shore Evacuation Alarm" else "⚠️ Safe Return Advisory")
            )
            .setColor(if (isUrgent) Color.rgb(220, 38, 38) else Color.rgb(249, 115, 22))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(R.drawable.ic_notification_tide, "View Return Timer", pendingIntent)

        if (soundUri != null) {
            builder.setSound(soundUri)
        } else {
            builder.setSilent(true)
        }
        if (reminderConfig.vibrateEnabled) {
            builder.setVibrate(longArrayOf(0, 500, 200, 500, 200, 500))
        }

        val notification = builder.build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_WALK_WINDOW_CLOSE, notification)
            setLastWalkNotifyTime(context, System.currentTimeMillis())
            Log.d(TAG, "Dispatched Walk Window About To Close notification: $title")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to display walk window closing notification", e)
        }
    }

    /**
     * Dispatches notification when the walk window has officially CLOSED and high tide has reached the shoreline.
     */
    fun showWalkWindowClosed(
        context: Context,
        tideHeightMeters: Double = 4.1
    ) {
        if (!isWalkWindowAlertsEnabled(context)) return
        createNotificationChannels(context)
        if (!hasNotificationPermission(context)) return

        val title = "⛔ Chandipur Walk Window CLOSED (High Tide %.2fm)".format(tideHeightMeters)
        val message = "Bay of Bengal has fully reclaimed the 5 km intertidal mudflats. Seabed access is now prohibited until the next receding tide cycle."

        val intent = Intent().setClassName(context, "com.example.MainActivity").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("target_tab", "WEATHER")
            putExtra("open_feature_sheet", "CHANDIPUR_TIDE")
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_WALK_WINDOW_CLOSE + 1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_WALK_WINDOW)
            .setSmallIcon(R.drawable.ic_notification_tide)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(message)
                    .setBigContentTitle(title)
                    .setSummaryText("⛔ Walk Window Inactive • High Tide")
            )
            .setColor(Color.rgb(185, 28, 28))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(R.drawable.ic_notification_tide, "View Next Low Tide", pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_WALK_WINDOW_CLOSE, notification)
            setLastWalkNotifyTime(context, System.currentTimeMillis())
        } catch (e: Exception) {
            Log.e(TAG, "Failed to display walk window closed notification", e)
        }
    }

    /**
     * Dispatches a Balasore Weather update or severe advisory notification.
     */
    fun showWeatherUpdateNotification(
        context: Context,
        title: String,
        message: String,
        tempCelsius: Int,
        windSpeedKmh: String = "18 km/h",
        alertLevel: String = "INFO"
    ) {
        if (!isWeatherAlertsEnabled(context)) return
        createNotificationChannels(context)
        if (!hasNotificationPermission(context)) return

        val intent = Intent().setClassName(context, "com.example.MainActivity").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("target_tab", "WEATHER")
            putExtra("weather_update", true)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_WEATHER,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val isSevere = alertLevel == "WARNING" || alertLevel == "URGENT" || alertLevel == "CRITICAL"
        val prefix = if (isSevere) "⚠️" else "🌦️"

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_WEATHER)
            .setSmallIcon(R.drawable.ic_notification_weather)
            .setContentTitle("$prefix $title")
            .setContentText(message)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(message)
                    .setSummaryText("Baleshwar Weather • ${tempCelsius}°C • $windSpeedKmh")
            )
            .setColor(if (isSevere) Color.rgb(234, 88, 12) else Color.rgb(2, 132, 199))
            .setPriority(if (isSevere) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(R.drawable.ic_notification_weather, "Open Weather Radar", pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_WEATHER, notification)
            setLastWeatherNotifyTime(context, System.currentTimeMillis())
            Log.d(TAG, "Dispatched Weather notification: $title")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to display weather notification", e)
        }
    }

    /**
     * Dispatches a structured location-based weather alert notification for the Balasore region
     * derived from OpenWeatherMap telemetry and meteorological nowcasting.
     */
    fun showLocationWeatherAlertNotification(
        context: Context,
        alert: BalasoreWeatherAlert
    ) {
        if (!isWeatherAlertsEnabled(context)) return
        createNotificationChannels(context)
        if (!hasNotificationPermission(context)) return

        val intent = Intent().setClassName(context, "com.example.MainActivity").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("target_tab", "WEATHER")
            putExtra("open_feature_sheet", "OPEN_WEATHER")
            putExtra("open_weather_alert_id", alert.id)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_LOCATION_WEATHER_ALERT,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val severityEmoji = when (alert.severity) {
            com.example.data.model.AlertSeverity.CYCLONE_ALERT -> "🌀"
            com.example.data.model.AlertSeverity.WARNING -> "⚠️"
            com.example.data.model.AlertSeverity.ADVISORY -> "⚡"
            com.example.data.model.AlertSeverity.HIGH_TIDE -> "🌊"
            com.example.data.model.AlertSeverity.SAFE -> "☀️"
        }

        val primaryZoneName = alert.affectedZones.firstOrNull()?.zoneName ?: "Baleshwar District"
        val titleText = "$severityEmoji [${alert.severity.levelName}] ${alert.title}"
        val expandedBody = buildString {
            append(alert.summary)
            if (alert.affectedZones.isNotEmpty()) {
                append("\n\n📍 Affected: ")
                append(alert.affectedZones.joinToString { it.zoneName })
            }
            if (alert.actionableInstructions.isNotEmpty()) {
                append("\n\n🛡️ Safety Guidance:\n• ")
                append(alert.actionableInstructions.take(2).joinToString("\n• "))
            }
            append("\n\n⏳ ")
            append(alert.getFormattedTimeRemaining())
            append(" • Source: OpenWeatherMap / IMD")
        }

        val colorInt = when (alert.severity) {
            com.example.data.model.AlertSeverity.CYCLONE_ALERT -> Color.rgb(220, 38, 38) // Red
            com.example.data.model.AlertSeverity.WARNING -> Color.rgb(234, 88, 12)       // Orange
            com.example.data.model.AlertSeverity.ADVISORY -> Color.rgb(217, 119, 6)      // Amber
            com.example.data.model.AlertSeverity.HIGH_TIDE -> Color.rgb(14, 116, 144)    // Blue
            com.example.data.model.AlertSeverity.SAFE -> Color.rgb(16, 185, 129)        // Emerald
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_WEATHER)
            .setSmallIcon(R.drawable.ic_notification_weather)
            .setContentTitle(titleText)
            .setContentText(alert.summary)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(expandedBody)
                    .setBigContentTitle(titleText)
                    .setSummaryText("Baleshwar Weather Watch • $primaryZoneName")
            )
            .setColor(colorInt)
            .setPriority(if (alert.severity.isUrgent) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(R.drawable.ic_notification_weather, "View Baleshwar Weather", pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_LOCATION_WEATHER_ALERT, notification)
            setLastWeatherNotifyTime(context, System.currentTimeMillis())
            setLastWeatherAlertIdNotified(context, alert.id)
            Log.d(TAG, "Dispatched Location Weather Alert Notification: ${alert.title}")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to display location weather alert notification", e)
        }
    }

    // === WorkManager Management ===

    /**
     * Schedules periodic background monitoring for Chandipur High Tide warnings
     * and weather changes using WorkManager.
     */
    fun schedulePeriodicTideAndWeatherChecks(context: Context, intervalMinutes: Long = 15) {
        val constraintsBuilder = Constraints.Builder()
        if (com.example.data.sync.SyncManager.isSmartSyncEnabled(context)) {
            constraintsBuilder.setRequiresBatteryNotLow(true)
        }
        val constraints = constraintsBuilder.build()

        val periodicWork = PeriodicWorkRequestBuilder<ChandipurTideAndWeatherWorker>(
            repeatInterval = intervalMinutes.coerceAtLeast(15),
            repeatIntervalTimeUnit = TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .setBackoffCriteria(
                BackoffPolicy.LINEAR,
                5,
                TimeUnit.MINUTES
            )
            .addTag(ChandipurTideAndWeatherWorker.TAG)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            ChandipurTideAndWeatherWorker.WORK_NAME_PERIODIC,
            ExistingPeriodicWorkPolicy.UPDATE,
            periodicWork
        )
        if (isTideAlertsEnabled(context)) {
            ChandipurHighTideAlertWorker.scheduleNextHighTideCheck(
                context = context,
                intervalMinutes = intervalMinutes,
                leadMinutes = getAdvanceWarningMinutes(context).coerceIn(15, 60)
            )
        }
        Log.i(TAG, "WorkManager: Scheduled periodic Chandipur Tide & Weather Worker ($intervalMinutes mins interval)")
    }

    /**
     * Enqueues an immediate one-time WorkManager task to evaluate tides and weather.
     */
    fun triggerImmediateTideAndWeatherCheck(context: Context) {
        val oneTimeWork = OneTimeWorkRequestBuilder<ChandipurTideAndWeatherWorker>()
            .addTag(ChandipurTideAndWeatherWorker.TAG)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            ChandipurTideAndWeatherWorker.WORK_NAME_ONE_TIME,
            ExistingWorkPolicy.REPLACE,
            oneTimeWork
        )
        if (isTideAlertsEnabled(context)) {
            ChandipurHighTideAlertWorker.enqueueImmediateEvaluation(
                context = context,
                forceNotification = false,
                leadMinutes = getAdvanceWarningMinutes(context).coerceIn(15, 60)
            )
        }
        Log.i(TAG, "WorkManager: Enqueued immediate Chandipur Tide & Weather Worker")
    }

    /**
     * Observes the WorkManager execution status for UI reflection.
     */
    fun observeWorkInfo(context: Context): Flow<WorkInfo?> {
        return WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow(ChandipurTideAndWeatherWorker.WORK_NAME_PERIODIC)
            .map { it.firstOrNull() }
    }

    // === Interactive Test Triggers for Verification ===

    fun testTriggerWalkWindowOpening(context: Context) {
        showWalkWindowAboutToOpen(
            context = context,
            minutesUntilOpen = 25,
            distanceRecededKm = 3.6,
            windowDurationHours = 3.5
        )
    }

    fun testTriggerWalkWindowClosing(context: Context) {
        showWalkWindowAboutToClose(
            context = context,
            minutesRemaining = 15,
            isUrgent = true
        )
    }

    fun testTriggerHighTideWarning(context: Context) {
        showHighTideWarning(
            context = context,
            minutesRemaining = 25,
            tideHeightMeters = 4.25,
            isUrgent = true,
            customTitle = "⚠️ TEST: Chandipur High Tide Warning (Incoming in 25m)",
            customMessage = "Test Alert: Bay of Bengal sea is rushing back across Chandipur mudflats. Safe walk window closing. Evacuate outer seabed immediately!"
        )
    }

    fun testTriggerWeatherUpdate(context: Context) {
        showWeatherUpdateNotification(
            context = context,
            title = "Baleshwar Afternoon Weather Update",
            message = "Current: 32°C, Humidity 78%. Nor'wester squall line forming over Nilagiri hills. Wind gusts up to 55 km/h expected by evening.",
            tempCelsius = 32,
            windSpeedKmh = "24 km/h",
            alertLevel = "WARNING"
        )
    }

    fun testTriggerLocationWeatherAlert(
        context: Context,
        alert: BalasoreWeatherAlert? = null
    ) {
        val sampleAlert = alert ?: BalasoreWeatherAlert(
            id = "test_alert_${System.currentTimeMillis()}",
            title = "OpenWeather Alert: Nor'wester (କାଳବୈଶାଖୀ) Squall Line",
            odiaTitle = "କାଳବୈଶାଖୀ ଓ ଘୂର୍ଣ୍ଣିବାତ୍ୟା ସତର୍କତା (ବାଲେଶ୍ୱର ଓ ଚାନ୍ଦିପୁର)",
            hindiTitle = "कालवैशाखी एवं आंधी चेतावनी (बालेश्वर एवं चांदीपुर)",
            summary = "OpenWeatherMap Doppler Radar confirms active thunderstorm squall line approaching Baleshwar & Chandipur with wind gusts up to 52 km/h.",
            detailedDescription = "Convective cloud cluster detected with heavy cloud cover and lightning frequency over coastal Baleshwar and Remuna blocks. Fishermen advised not to venture past Chandipur harbor.",
            category = com.example.data.model.WeatherAlertCategory.THUNDERSTORM,
            severity = com.example.data.model.AlertSeverity.WARNING,
            affectedZones = listOf(
                com.example.data.model.BalasoreZone.BALASORE_TOWN,
                com.example.data.model.BalasoreZone.COASTAL_CHANDIPUR
            ),
            issuingAuthority = "OpenWeatherMap Realtime Telemetry & IMD",
            validFromMillis = System.currentTimeMillis(),
            validUntilMillis = System.currentTimeMillis() + (3 * 3600_000L),
            actionableInstructions = listOf(
                "Seek indoor shelter away from loose tin roofs and tall casuarina trees.",
                "Halt two-wheeler travel on NH-16 and OT Road during squall onset.",
                "Secure fishing trawlers and country boats at Balaramgadi estuary."
            ),
            emergencyContact = "Baleshwar Emergency Control: 06782-262244"
        )
        showLocationWeatherAlertNotification(context, sampleAlert)
    }
}
