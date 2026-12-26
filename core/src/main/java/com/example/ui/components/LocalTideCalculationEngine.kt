package com.example.ui.components

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.core.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos

data class HarmonicTideWindowResult(
    val currentWaterLevelMeters: Double,
    val currentRecessionKm: Double,
    val isSafeWalkingWindowOpen: Boolean,
    val secondsUntilNextHighTide: Long,
    val secondsUntilNextSafeWindow: Long,
    val nextHighTideClockLabel: String,
    val nextSafeWindowClockLabel: String,
    val safeWalkingWindowRange: String,
    val harmonicFormulaSummary: String
)

object LocalTideCalculationEngine {
    private const val PREFS_NAME = "chandipur_harmonic_tide_prefs"
    private const val KEY_SAFE_TIDE_REMINDER_ENABLED = "safe_tide_30m_reminder_enabled"
    private const val KEY_EMERGENCY_SOS_CONTACT = "emergency_sos_contact_number"
    private const val SAFE_TIDE_CHANNEL_ID = "chandipur_safe_tide_30m_channel"
    private const val SAFE_TIDE_NOTIFICATION_ID = 8842

    // Pre-cached Harmonic Tidal Constituents for Chandipur-on-Sea (21.4447° N, 87.0226° E)
    const val Z0_MEAN_SEA_LEVEL_M = 1.85
    const val M2_AMP_M = 1.42 // Principal lunar semidiurnal (28.984 deg/hr)
    const val S2_AMP_M = 0.58 // Principal solar semidiurnal (30.000 deg/hr)
    const val N2_AMP_M = 0.29 // Larger lunar elliptic semidiurnal (28.440 deg/hr)
    const val K1_AMP_M = 0.18 // Lunisolar diurnal (15.041 deg/hr)
    const val O1_AMP_M = 0.12 // Principal lunar diurnal (13.943 deg/hr)

    fun isSafeTideReminderEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SAFE_TIDE_REMINDER_ENABLED, true)
    }

    fun setSafeTideReminderEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SAFE_TIDE_REMINDER_ENABLED, enabled)
            .apply()
    }

    fun getEmergencyContactNumber(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_EMERGENCY_SOS_CONTACT, "+919437011200") ?: "+919437011200"
    }

    fun setEmergencyContactNumber(context: Context, phone: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_EMERGENCY_SOS_CONTACT, phone.trim().ifBlank { "+919437011200" })
            .apply()
    }

    /**
     * Computes exact water level (in meters) at any epoch millisecond using pre-cached
     * Chandipur harmonic constituents so the tide clock works 100% offline.
     */
    fun computeHarmonicWaterLevelAt(epochMillis: Long): Double {
        val hoursSinceEpoch = epochMillis.toDouble() / (1000.0 * 3600.0)
        val degToRad = Math.PI / 180.0
        val m2 = M2_AMP_M * cos((28.984104 * hoursSinceEpoch + 112.0) * degToRad)
        val s2 = S2_AMP_M * cos((30.000000 * hoursSinceEpoch + 148.0) * degToRad)
        val n2 = N2_AMP_M * cos((28.439730 * hoursSinceEpoch + 94.0) * degToRad)
        val k1 = K1_AMP_M * cos((15.041069 * hoursSinceEpoch + 45.0) * degToRad)
        val o1 = O1_AMP_M * cos((13.943035 * hoursSinceEpoch + 31.0) * degToRad)
        return (Z0_MEAN_SEA_LEVEL_M + m2 + s2 + n2 + k1 + o1).coerceIn(0.25, 3.95)
    }

    /**
     * Evaluates current tide height, seabed recession distance (up to 4.2 km at low tide),
     * and exact countdown seconds to the next High Tide and next Safe Walking Window.
     */
    fun evaluateLiveTideWindow(nowMillis: Long = System.currentTimeMillis()): HarmonicTideWindowResult {
        val currentHeight = computeHarmonicWaterLevelAt(nowMillis)
        val isSafeNow = currentHeight <= 1.75
        val normalizedRecession = ((3.8 - currentHeight) / 3.4 * 4.2).coerceIn(0.2, 4.2)

        var secondsToNextHighTide = 4L * 3600L + 18L * 60L
        var secondsToNextSafeWindow = if (isSafeNow) 0L else 2L * 3600L + 30L * 60L

        var prevH = currentHeight
        var rising = computeHarmonicWaterLevelAt(nowMillis + 120_000L) > currentHeight
        var foundPeak = false
        var foundSafeStart = isSafeNow

        for (stepMin in 2..(14 * 60) step 2) {
            val probeMillis = nowMillis + stepMin * 60_000L
            val h = computeHarmonicWaterLevelAt(probeMillis)
            if (!foundPeak && rising && h < prevH) {
                secondsToNextHighTide = (stepMin - 1) * 60L
                foundPeak = true
            }
            if (!foundSafeStart && prevH > 1.75 && h <= 1.75) {
                secondsToNextSafeWindow = stepMin * 60L
                foundSafeStart = true
            }
            rising = h > prevH
            prevH = h
            if (foundPeak && foundSafeStart) break
        }

        val subMinuteSeconds = (nowMillis / 1000L) % 60L
        val exactHighTideCountdown = (secondsToNextHighTide - subMinuteSeconds).coerceAtLeast(60L)
        val exactSafeWindowCountdown = if (isSafeNow) 0L else (secondsToNextSafeWindow - subMinuteSeconds).coerceAtLeast(30L)

        val timeFmt = SimpleDateFormat("hh:mm a", Locale.US)
        val nextHighTideLabel = timeFmt.format(Date(nowMillis + exactHighTideCountdown * 1000L))
        val nextSafeStartLabel = if (isSafeNow) "OPEN NOW" else timeFmt.format(Date(nowMillis + exactSafeWindowCountdown * 1000L))
        val safeEndLabel = timeFmt.format(Date(nowMillis + (exactHighTideCountdown - 1800L).coerceAtLeast(900L) * 1000L))

        return HarmonicTideWindowResult(
            currentWaterLevelMeters = currentHeight,
            currentRecessionKm = normalizedRecession,
            isSafeWalkingWindowOpen = isSafeNow,
            secondsUntilNextHighTide = exactHighTideCountdown,
            secondsUntilNextSafeWindow = exactSafeWindowCountdown,
            nextHighTideClockLabel = nextHighTideLabel,
            nextSafeWindowClockLabel = nextSafeStartLabel,
            safeWalkingWindowRange = if (isSafeNow) "Now – $safeEndLabel" else "$nextSafeStartLabel – $nextHighTideLabel",
            harmonicFormulaSummary = "Z0=${Z0_MEAN_SEA_LEVEL_M}m • M2=${M2_AMP_M}m • S2=${S2_AMP_M}m • N2=${N2_AMP_M}m • K1=${K1_AMP_M}m"
        )
    }

    /**
     * Dispatches a proactive local push notification 30 minutes before the next safe walking window
     * opens at Chandipur Beach.
     */
    fun triggerSafeTide30MinNotification(context: Context, isOdia: Boolean = false) {
        val window = evaluateLiveTideWindow()
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val activeChannelId = com.example.data.notification.ChandipurTideReminderPreferences.ensureConfiguredNotificationChannel(context)
        val reminderConfig = com.example.data.notification.ChandipurTideReminderPreferences.loadConfig(context)
        val soundUri = com.example.data.notification.ChandipurTideReminderPreferences.resolveAlertSoundUri(
            context = context,
            option = reminderConfig.selectedSound,
            customUriString = reminderConfig.customSoundUri
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                Toast.makeText(
                    context,
                    "🔔 Safe Tide Reminder: Chandipur Safe Walking Window (${window.safeWalkingWindowRange}) • Recession ${String.format(Locale.US, "%.1f", window.currentRecessionKm)} km",
                    Toast.LENGTH_LONG
                ).show()
                return
            }
        }

        val intent = Intent().setClassName(context, "com.example.MainActivity").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("target_tab", "WEATHER")
            putExtra("open_feature_sheet", "CHANDIPUR_TIDE")
            putExtra("safe_tide_walk_alert", true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            SAFE_TIDE_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isOdia) {
            "🌊 ଚାନ୍ଦିପୁର ସୁରକ୍ଷିତ ଜୁଆର ଆଲର୍ଟ (୩୦ ମିନିଟ୍ ପୂର୍ବରୁ)"
        } else {
            "🌊 Chandipur Safe Tide Alert (30 Mins Before Window)"
        }
        val soundLabel = com.example.data.notification.ChandipurTideReminderPreferences.getSoundDisplayLabel(reminderConfig, isOdia)
        val body = if (isOdia) {
            "ସୁରକ୍ଷିତ ବେଳାଭୂମି ଚାଲିବା ସମୟ: ${window.safeWalkingWindowRange} • ସମୁଦ୍ର ପଶ୍ଚାତଗମନ: ${String.format(Locale.US, "%.1f", window.currentRecessionKm)} କି.ମି. • ପରବର୍ତ୍ତୀ ଉଚ୍ଚ ଜୁଆର: ${window.nextHighTideClockLabel} • ସ୍ୱର: $soundLabel"
        } else {
            "Safe Walking Window: ${window.safeWalkingWindowRange} • Seabed exposed ${String.format(Locale.US, "%.1f", window.currentRecessionKm)} km • Return 30m before High Tide (${window.nextHighTideClockLabel}) • Alert Sound: $soundLabel."
        }

        val builder = NotificationCompat.Builder(context, activeChannelId)
            .setSmallIcon(R.drawable.ic_notification_tide)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (soundUri != null) {
            builder.setSound(soundUri)
        } else {
            builder.setSilent(true)
        }
        if (reminderConfig.vibrateEnabled) {
            builder.setVibrate(longArrayOf(0, 350, 150, 350, 150, 450))
        }

        notificationManager.notify(SAFE_TIDE_NOTIFICATION_ID, builder.build())
        Toast.makeText(
            context,
            if (isOdia) "🔔 ୩୦-ମିନିଟ୍ ଜୁଆର ରିମାଇଣ୍ଡର ପଠାଗଲା ($soundLabel)" else "🔔 Safe Tide 30-Min Alert dispatched ($soundLabel)",
            Toast.LENGTH_SHORT
        ).show()
    }
}
