package com.example.data.notification

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.core.R
import com.example.data.local.HotspotEntity
import com.example.data.model.AppLanguage
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Snapshot of a Heritage-listed location evaluated against the user's current GPS coordinates.
 */
data class HeritageGeofenceMatch(
    val spot: HotspotEntity,
    val distanceMeters: Double,
    val insideRadius: Boolean
)

/**
 * Result produced whenever live GPS coordinates are checked against Balasore 'Heritage' 500m zones.
 */
data class HeritageGeofenceEvaluation(
    val heritageSpotsCount: Int,
    val insideMatches: List<HeritageGeofenceMatch>,
    val nearestMatch: HeritageGeofenceMatch?,
    val newlyTriggeredSpots: List<HeritageGeofenceMatch>
)

/**
 * Manages 500-meter geofences around all 'Heritage'-listed Balasore tourism locations.
 *
 * Uses native Android [LocationManager.addProximityAlert] (wired to [HeritageGeofenceReceiver])
 * plus foreground GPS [LocationListener] proximity tracking while exploring the Tourism Map,
 * dispatching high-priority push notifications when a user approaches within 500 meters.
 *
 * Strictly complies with Google Play location policies: requires only foreground
 * `ACCESS_FINE_LOCATION` (or `ACCESS_COARSE_LOCATION`) and `POST_NOTIFICATIONS` on Android 13+,
 * without requesting `ACCESS_BACKGROUND_LOCATION`.
 */
object HeritageGeofenceManager {

    private const val TAG = "HeritageGeofence"
    const val HERITAGE_GEOFENCE_RADIUS_METERS = 500f
    const val EXIT_HYSTERESIS_METERS = 650.0
    const val ACTION_HERITAGE_GEOFENCE_ENTER = "com.example.action.HERITAGE_GEOFENCE_ENTER"

    private const val PREFS_NAME = "balasore_heritage_geofence_prefs"
    private const val KEY_ENABLED = "heritage_geofence_enabled"
    private const val KEY_REGISTERED_IDS = "registered_heritage_ids"
    private const val KEY_LAST_TRIGGERED_PREFIX = "heritage_last_notified_"
    private const val COOLDOWN_MS = 30L * 60L * 1000L // 30 minutes per Heritage site

    const val CHANNEL_ID = "balasore_heritage_geofence_alerts"
    private const val NOTIFICATION_ID_BASE = 9500

    const val EXTRA_SPOT_ID = "extra_heritage_spot_id"
    const val EXTRA_SPOT_NAME = "extra_heritage_spot_name"
    const val EXTRA_SPOT_ODIA_NAME = "extra_heritage_spot_odia_name"
    const val EXTRA_SPOT_DESCRIPTION = "extra_heritage_spot_description"
    const val EXTRA_SPOT_ENTRY_FEE = "extra_heritage_spot_entry_fee"
    const val EXTRA_SPOT_TIMINGS = "extra_heritage_spot_timings"
    const val EXTRA_SPOT_LAT = "extra_heritage_spot_lat"
    const val EXTRA_SPOT_LNG = "extra_heritage_spot_lng"
    const val EXTRA_OPEN_TOURISM_SPOT_ID = "extra_open_tourism_map_spot_id"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    /**
     * Returns true strictly for locations categorized under 'Heritage'.
     */
    fun isHeritageLocation(category: String): Boolean {
        val norm = category.trim().lowercase()
        return norm == "heritage" || norm.contains("heritage")
    }

    fun filterHeritageHotspots(hotspots: List<HotspotEntity>): List<HotspotEntity> =
        hotspots.filter { isHeritageLocation(it.category) }

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadiusMeters = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2.0).pow(2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2.0).pow(2.0)
        return 2.0 * earthRadiusMeters * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.heritage_geofence_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.heritage_geofence_channel_desc)
                enableVibration(true)
                enableLights(true)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildProximityPendingIntent(
        context: Context,
        spot: HotspotEntity
    ): PendingIntent {
        val intent = Intent(context.applicationContext, HeritageGeofenceReceiver::class.java).apply {
            action = ACTION_HERITAGE_GEOFENCE_ENTER
            putExtra(EXTRA_SPOT_ID, spot.id)
            putExtra(EXTRA_SPOT_NAME, spot.name)
            putExtra(EXTRA_SPOT_ODIA_NAME, spot.odiaName)
            putExtra(EXTRA_SPOT_DESCRIPTION, spot.shortDescription.ifBlank { spot.fullDescription })
            putExtra(EXTRA_SPOT_ENTRY_FEE, spot.entryFee.ifBlank { "Free Entry" })
            putExtra(EXTRA_SPOT_TIMINGS, spot.timings.ifBlank { "6:00 AM - 6:00 PM" })
            putExtra(EXTRA_SPOT_LAT, spot.latitude)
            putExtra(EXTRA_SPOT_LNG, spot.longitude)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getBroadcast(
            context.applicationContext,
            spot.id.hashCode(),
            intent,
            flags
        )
    }

    /**
     * Registers 500-meter hardware proximity geofences with Android [LocationManager] for all
     * 'Heritage'-listed locations in [hotspots].
     */
    @SuppressLint("MissingPermission")
    fun registerHeritageGeofences(
        context: Context,
        hotspots: List<HotspotEntity>
    ): Int {
        if (!hasLocationPermission(context)) return 0
        createNotificationChannel(context)
        val locationManager = context.applicationContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return 0

        val heritageSpots = filterHeritageHotspots(hotspots)
        var registeredCount = 0
        val registeredIds = mutableSetOf<String>()

        heritageSpots.forEach { spot ->
            runCatching {
                val pendingIntent = buildProximityPendingIntent(context, spot)
                locationManager.addProximityAlert(
                    spot.latitude,
                    spot.longitude,
                    HERITAGE_GEOFENCE_RADIUS_METERS,
                    -1L,
                    pendingIntent
                )
                registeredIds.add(spot.id)
                registeredCount++
            }.onFailure { err ->
                Log.w(TAG, "Unable to register proximity geofence for ${spot.id}: ${err.message}")
            }
        }

        prefs(context).edit()
            .putBoolean(KEY_ENABLED, true)
            .putStringSet(KEY_REGISTERED_IDS, registeredIds)
            .apply()

        return registeredCount
    }

    /**
     * Unregisters all active 500-meter Heritage proximity geofences.
     */
    fun unregisterHeritageGeofences(
        context: Context,
        hotspots: List<HotspotEntity>
    ) {
        val locationManager = context.applicationContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val registeredIds = prefs(context).getStringSet(KEY_REGISTERED_IDS, emptySet()).orEmpty()
        val idsToClear = (registeredIds + filterHeritageHotspots(hotspots).map { it.id }).toSet()

        idsToClear.forEach { id ->
            runCatching {
                val intent = Intent(context.applicationContext, HeritageGeofenceReceiver::class.java).apply {
                    action = ACTION_HERITAGE_GEOFENCE_ENTER
                }
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_MUTABLE
                } else {
                    PendingIntent.FLAG_NO_CREATE
                }
                val existing = PendingIntent.getBroadcast(
                    context.applicationContext,
                    id.hashCode(),
                    intent,
                    flags
                )
                if (existing != null) {
                    locationManager?.removeProximityAlert(existing)
                    existing.cancel()
                }
            }
        }

        prefs(context).edit()
            .putBoolean(KEY_ENABLED, false)
            .remove(KEY_REGISTERED_IDS)
            .apply()
    }

    /**
     * Retrieves the best recent real GPS / Network location from [LocationManager] when permission is granted.
     */
    @SuppressLint("MissingPermission")
    fun getLastKnownRealLocation(context: Context): Location? {
        if (!hasLocationPermission(context)) return null
        val lm = context.applicationContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        return providers.mapNotNull { provider ->
            runCatching {
                if (lm.isProviderEnabled(provider)) lm.getLastKnownLocation(provider) else null
            }.getOrNull()
        }.minByOrNull { it.accuracy }
    }

    /**
     * Starts real-time foreground location updates from [LocationManager] while the Tourism Map is open.
     * Returns the registered [LocationListener] so the caller can unregister it in `onDispose`.
     */
    @SuppressLint("MissingPermission")
    fun startForegroundLocationUpdates(
        context: Context,
        onLocationUpdate: (Location) -> Unit
    ): LocationListener? {
        if (!hasLocationPermission(context)) return null
        val lm = context.applicationContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null

        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                onLocationUpdate(location)
            }

            @Deprecated("Deprecated in API 29")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
        }

        var attached = false
        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).forEach { provider ->
            runCatching {
                if (lm.isProviderEnabled(provider)) {
                    lm.requestLocationUpdates(
                        provider,
                        5000L, // 5 seconds
                        15f,   // 15 meters movement threshold
                        listener,
                        Looper.getMainLooper()
                    )
                    attached = true
                }
            }
        }

        getLastKnownRealLocation(context)?.let(onLocationUpdate)
        return if (attached) listener else null
    }

    fun stopForegroundLocationUpdates(context: Context, listener: LocationListener?) {
        if (listener == null) return
        val lm = context.applicationContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return
        runCatching { lm.removeUpdates(listener) }
    }

    /**
     * Evaluates a real GPS coordinate against all 'Heritage' locations within a 500-meter radius,
     * applying cooldown & exit hysteresis, and dispatches a push notification for newly entered zones.
     */
    fun evaluateLocationAgainstHeritageGeofences(
        context: Context,
        userLat: Double,
        userLng: Double,
        hotspots: List<HotspotEntity>,
        language: AppLanguage = AppLanguage.ENGLISH
    ): HeritageGeofenceEvaluation {
        val heritageSpots = filterHeritageHotspots(hotspots)
        val now = System.currentTimeMillis()
        val p = prefs(context)

        val matches = heritageSpots.map { spot ->
            val dist = distanceMeters(userLat, userLng, spot.latitude, spot.longitude)
            HeritageGeofenceMatch(
                spot = spot,
                distanceMeters = dist,
                insideRadius = dist <= HERITAGE_GEOFENCE_RADIUS_METERS.toDouble()
            )
        }.sortedBy { it.distanceMeters }

        val newlyTriggered = mutableListOf<HeritageGeofenceMatch>()
        val editor = p.edit()

        matches.forEach { match ->
            val key = KEY_LAST_TRIGGERED_PREFIX + match.spot.id
            if (match.distanceMeters > EXIT_HYSTERESIS_METERS) {
                // User exited the Heritage geofence buffer; re-arm for next visit
                if (p.contains(key)) {
                    editor.remove(key)
                }
            } else if (match.insideRadius) {
                val lastSent = p.getLong(key, 0L)
                if (now - lastSent >= COOLDOWN_MS) {
                    editor.putLong(key, now)
                    newlyTriggered.add(match)
                    dispatchHeritagePushNotification(
                        context = context,
                        spotId = match.spot.id,
                        spotName = if (language == AppLanguage.ODIA && match.spot.odiaName.isNotBlank()) {
                            match.spot.odiaName
                        } else {
                            match.spot.name
                        },
                        description = match.spot.shortDescription.ifBlank { match.spot.fullDescription },
                        entryFee = match.spot.entryFee.ifBlank { "Free Entry" },
                        timings = match.spot.timings.ifBlank { "6:00 AM - 6:00 PM" },
                        distanceMeters = match.distanceMeters.roundToInt(),
                        isOdia = language == AppLanguage.ODIA
                    )
                }
            }
        }
        editor.apply()

        return HeritageGeofenceEvaluation(
            heritageSpotsCount = heritageSpots.size,
            insideMatches = matches.filter { it.insideRadius },
            nearestMatch = matches.firstOrNull(),
            newlyTriggeredSpots = newlyTriggered
        )
    }

    /**
     * Dispatches a high-priority local push notification when approaching a 'Heritage' location within 500m.
     */
    @SuppressLint("MissingPermission")
    fun dispatchHeritagePushNotification(
        context: Context,
        spotId: String,
        spotName: String,
        description: String,
        entryFee: String,
        timings: String,
        distanceMeters: Int? = null,
        isOdia: Boolean = false
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        createNotificationChannel(context)

        val openIntent = Intent().setClassName(context.applicationContext, "com.example.MainActivity").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TOURISM_SPOT_ID, spotId)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context.applicationContext,
            spotId.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val distPrefix = distanceMeters?.let { "${it}m away • " } ?: "Within 500m • "
        val title = if (isOdia) {
            "ଐତିହ୍ୟ ସ୍ଥଳୀ ନିକଟରେ: $spotName"
        } else {
            "Approaching Heritage Site: $spotName"
        }
        val shortBody = "${distPrefix}Entry: $entryFee • Timings: $timings"
        val bigBody = buildString {
            append(distPrefix)
            if (description.isNotBlank()) {
                append(description.trim())
                append("\n")
            }
            append("Entry Fee: $entryFee • Timings: $timings")
        }

        val notification = NotificationCompat.Builder(context.applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_tourism)
            .setContentTitle(title)
            .setContentText(shortBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigBody))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        val notificationId = NOTIFICATION_ID_BASE + (spotId.hashCode() and 0x3FF)
        return runCatching {
            NotificationManagerCompat.from(context.applicationContext)
                .notify(notificationId, notification)
            true
        }.getOrDefault(false)
    }
}

/**
 * BroadcastReceiver invoked by Android [LocationManager.addProximityAlert] when the device enters
 * the 500-meter geofence radius of any 'Heritage'-listed Balasore location.
 */
class HeritageGeofenceReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != HeritageGeofenceManager.ACTION_HERITAGE_GEOFENCE_ENTER) return
        val entering = intent.getBooleanExtra(LocationManager.KEY_PROXIMITY_ENTERING, false)
        if (!entering) return

        val spotId = intent.getStringExtra(HeritageGeofenceManager.EXTRA_SPOT_ID).orEmpty()
        val spotName = intent.getStringExtra(HeritageGeofenceManager.EXTRA_SPOT_NAME).orEmpty()
        if (spotId.isBlank() || spotName.isBlank()) return

        val description = intent.getStringExtra(HeritageGeofenceManager.EXTRA_SPOT_DESCRIPTION).orEmpty()
        val entryFee = intent.getStringExtra(HeritageGeofenceManager.EXTRA_SPOT_ENTRY_FEE).orEmpty()
            .ifBlank { "Free Entry" }
        val timings = intent.getStringExtra(HeritageGeofenceManager.EXTRA_SPOT_TIMINGS).orEmpty()
            .ifBlank { "6:00 AM - 6:00 PM" }

        HeritageGeofenceManager.dispatchHeritagePushNotification(
            context = context,
            spotId = spotId,
            spotName = spotName,
            description = description,
            entryFee = entryFee,
            timings = timings
        )
    }
}
