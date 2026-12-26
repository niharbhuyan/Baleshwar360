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
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.core.R
import java.util.Locale

enum class AqiAlertThreshold(
    val aqiValue: Int,
    val shortLabel: String,
    val labelEn: String,
    val labelOr: String,
    val descriptionEn: String,
    val descriptionOr: String
) {
    MODERATE_101(
        aqiValue = 101,
        shortLabel = "101+",
        labelEn = "Moderate (101+)",
        labelOr = "ମଧ୍ୟମ (୧୦୧+)",
        descriptionEn = "Early alert for sensitive groups & children",
        descriptionOr = "ଶିଶୁ ଓ ସମ୍ବେଦନଶୀଳ ଲୋକଙ୍କ ପାଇଁ ଆଗୁଆ ସତର୍କତା"
    ),
    ELEVATED_151(
        aqiValue = 151,
        shortLabel = "151+",
        labelEn = "Elevated (151+)",
        labelOr = "ଅଧିକ (୧୫୧+)",
        descriptionEn = "Heads-up before air quality becomes poor",
        descriptionOr = "ବାୟୁ ଖରାପ ହେବା ପୂର୍ବରୁ ସତର୍କତା"
    ),
    POOR_201(
        aqiValue = 201,
        shortLabel = "201+",
        labelEn = "Poor (201+)",
        labelOr = "ଖରାପ (୨୦୧+)",
        descriptionEn = "India CPCB Poor air quality threshold",
        descriptionOr = "ଭାରତ CPCB ଖରାପ ବାୟୁ ସୀମା (ଡିଫଲ୍ଟ)"
    ),
    VERY_POOR_301(
        aqiValue = 301,
        shortLabel = "301+",
        labelEn = "Very Poor (301+)",
        labelOr = "ଅତି ଖରାପ (୩୦୧+)",
        descriptionEn = "Critical respiratory health hazard alert",
        descriptionOr = "ଗୁରୁତର ଶ୍ୱାସକ୍ରିୟା ବିପଦ ସତର୍କତା"
    );

    companion object {
        fun fromValue(aqiValue: Int): AqiAlertThreshold =
            entries.firstOrNull { it.aqiValue == aqiValue } ?: POOR_201
    }
}

enum class AqiThresholdStatus {
    SAFE,
    APPROACHING,
    BREACHED
}

/**
 * Pure, unit-testable evaluator for automated poor-AQI notification thresholds.
 */
object BalasoreAqiAlertEvaluator {
    const val DEFAULT_THRESHOLD_AQI = 201
    const val APPROACHING_WINDOW_POINTS = 25
    const val SPIKE_OVERRIDE_DELTA = 40
    const val DEFAULT_COOLDOWN_MS = 3L * 60L * 60L * 1000L // 3 hours

    fun evaluateStatus(currentAqi: Int, thresholdAqi: Int): AqiThresholdStatus {
        val safeThreshold = thresholdAqi.coerceAtLeast(1)
        return when {
            currentAqi >= safeThreshold -> AqiThresholdStatus.BREACHED
            currentAqi >= safeThreshold - APPROACHING_WINDOW_POINTS -> AqiThresholdStatus.APPROACHING
            else -> AqiThresholdStatus.SAFE
        }
    }

    /**
     * Positive value indicates how many AQI points above threshold;
     * negative value indicates safe headroom below threshold.
     */
    fun computeDeltaFromThreshold(currentAqi: Int, thresholdAqi: Int): Int =
        currentAqi - thresholdAqi

    fun shouldTriggerAlert(
        enabled: Boolean,
        currentAqi: Int,
        thresholdAqi: Int,
        lastNotifiedMs: Long,
        nowMs: Long,
        lastNotifiedAqi: Int,
        cooldownMs: Long = DEFAULT_COOLDOWN_MS
    ): Boolean {
        if (!enabled) return false
        if (currentAqi < thresholdAqi) return false
        if (lastNotifiedMs <= 0L) return true
        val elapsed = (nowMs - lastNotifiedMs).coerceAtLeast(0L)
        if (elapsed >= cooldownMs) return true
        // Re-alert immediately if air quality worsens sharply since the last notification
        return (currentAqi - lastNotifiedAqi) >= SPIKE_OVERRIDE_DELTA
    }
}

/**
 * Manages automated poor Air Quality Index (AQI) threshold preferences,
 * cooldown deduplication, notification channel creation, and dispatch.
 */
object BalasoreAqiAlertManager {

    private const val PREFS_NAME = "balasore_aqi_alert_prefs"
    private const val KEY_ALERTS_ENABLED = "key_aqi_alerts_enabled"
    private const val KEY_THRESHOLD_AQI = "key_aqi_threshold_value"
    private const val KEY_LAST_NOTIFIED_MS = "key_aqi_last_notified_ms"
    private const val KEY_LAST_NOTIFIED_AQI = "key_aqi_last_notified_aqi"

    const val CHANNEL_ID_AQI = "balasore_aqi_alerts_channel"
    const val CHANNEL_NAME_AQI = "Baleshwar Poor Air Quality Alerts"
    const val NOTIFICATION_ID_AQI_BREACH = 8301
    const val NOTIFICATION_ID_AQI_TEST = 8302

    private fun getPrefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isAlertsEnabled(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_ALERTS_ENABLED, true)

    fun setAlertsEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_ALERTS_ENABLED, enabled).apply()
    }

    fun getThresholdAqi(context: Context): Int =
        getPrefs(context).getInt(KEY_THRESHOLD_AQI, BalasoreAqiAlertEvaluator.DEFAULT_THRESHOLD_AQI)

    fun setThresholdAqi(context: Context, thresholdAqi: Int) {
        getPrefs(context).edit().putInt(KEY_THRESHOLD_AQI, thresholdAqi).apply()
    }

    fun getLastNotifiedMs(context: Context): Long =
        getPrefs(context).getLong(KEY_LAST_NOTIFIED_MS, 0L)

    fun getLastNotifiedAqi(context: Context): Int =
        getPrefs(context).getInt(KEY_LAST_NOTIFIED_AQI, 0)

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channel = NotificationChannel(
                CHANNEL_ID_AQI,
                CHANNEL_NAME_AQI,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Automated alerts when Baleshwar Air Quality Index crosses your selected poor-air threshold."
                enableLights(true)
                lightColor = Color.rgb(239, 68, 68)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 350, 150, 350)
            }
            manager.createNotificationChannel(channel)
        }
    }

    /**
     * Checks live AQI against the user's configured threshold and dispatches a local
     * high-priority notification when breached (respecting cooldown & spike override).
     * Returns true if a notification was dispatched.
     */
    fun evaluateAndNotifyIfNeeded(
        context: Context,
        currentAqi: Int,
        pm25: Double,
        pm10: Double,
        isOdia: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val enabled = isAlertsEnabled(context)
        val thresholdAqi = getThresholdAqi(context)
        val shouldFire = BalasoreAqiAlertEvaluator.shouldTriggerAlert(
            enabled = enabled,
            currentAqi = currentAqi,
            thresholdAqi = thresholdAqi,
            lastNotifiedMs = getLastNotifiedMs(context),
            nowMs = nowMs,
            lastNotifiedAqi = getLastNotifiedAqi(context)
        )
        if (!shouldFire) return false

        val dispatched = dispatchAqiNotification(
            context = context,
            notificationId = NOTIFICATION_ID_AQI_BREACH,
            currentAqi = currentAqi,
            thresholdAqi = thresholdAqi,
            pm25 = pm25,
            pm10 = pm10,
            isOdia = isOdia,
            isTest = false
        )
        if (dispatched) {
            getPrefs(context).edit()
                .putLong(KEY_LAST_NOTIFIED_MS, nowMs)
                .putInt(KEY_LAST_NOTIFIED_AQI, currentAqi)
                .apply()
        }
        return dispatched
    }

    fun sendTestAlert(
        context: Context,
        currentAqi: Int,
        thresholdAqi: Int,
        pm25: Double,
        pm10: Double,
        isOdia: Boolean = false
    ): Boolean {
        return dispatchAqiNotification(
            context = context,
            notificationId = NOTIFICATION_ID_AQI_TEST,
            currentAqi = currentAqi,
            thresholdAqi = thresholdAqi,
            pm25 = pm25,
            pm10 = pm10,
            isOdia = isOdia,
            isTest = true
        )
    }

    private fun dispatchAqiNotification(
        context: Context,
        notificationId: Int,
        currentAqi: Int,
        thresholdAqi: Int,
        pm25: Double,
        pm10: Double,
        isOdia: Boolean,
        isTest: Boolean
    ): Boolean {
        createNotificationChannel(context)
        if (!hasNotificationPermission(context)) return false

        val pm25Text = String.format(Locale.US, "%.1f", pm25)
        val pm10Text = String.format(Locale.US, "%.1f", pm10)

        val title = if (isTest) {
            if (isOdia) "ବାୟୁ ମାନ ସତର୍କତା ପରୀକ୍ଷା (ସୀମା $thresholdAqi+)" else "AQI Alert Test (Threshold $thresholdAqi+)"
        } else {
            if (isOdia) "⚠️ ବାଲେଶ୍ୱର ଖରାପ ବାୟୁ ସତର୍କତା: AQI $currentAqi" else "⚠️ Baleshwar Poor Air Alert: AQI $currentAqi"
        }

        val body = if (isTest) {
            if (isOdia) {
                "ବର୍ତ୍ତମାନ AQI $currentAqi (PM2.5: $pm25Text, PM10: $pm10Text µg/m³)। ବାୟୁ $thresholdAqi+ ହେଲେ ସ୍ୱୟଂଚାଳିତ ସୂଚନା ମିଳିବ।"
            } else {
                "Current AQI is $currentAqi (PM2.5: $pm25Text, PM10: $pm10Text µg/m³). You will be notified automatically whenever AQI reaches $thresholdAqi+."
            }
        } else {
            if (isOdia) {
                "ବାୟୁ ଗୁଣବତ୍ତା ଆପଣଙ୍କ ସୀମା ($thresholdAqi+) ଅତିକ୍ରମ କରିଛି। PM2.5: $pm25Text µg/m³ • PM10: $pm10Text µg/m³। ବାହାରେ ମାସ୍କ ବ୍ୟବହାର କରନ୍ତୁ।"
            } else {
                "Air quality crossed your $thresholdAqi+ alert threshold. PM2.5: $pm25Text µg/m³ • PM10: $pm10Text µg/m³. Limit heavy outdoor exertion and consider a mask."
            }
        }

        val intent = Intent().setClassName(context, "com.example.MainActivity").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("target_tab", "WEATHER")
            putExtra("aqi_alert", true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_AQI)
            .setSmallIcon(R.drawable.ic_notification_weather)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
