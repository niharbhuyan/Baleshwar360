package com.example.data.sync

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
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.core.BuildConfig
import com.example.core.R
import com.example.data.local.AppDatabase
import com.example.data.local.HotspotEntity
import com.example.data.local.NewsArticleEntity
import com.example.data.local.SevereWeatherAlertEntity
import com.example.data.local.SmartHubSnapshotEntity
import com.example.data.notification.TideAndWeatherNotificationManager
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class BalasoreAnchorZone(
    val id: String,
    val name: String,
    val lat: Double,
    val lon: Double,
    val blocks: List<String>
)

data class OfficialWeatherAlertInput(
    val event: String,
    val description: String,
    val senderName: String,
    val startsAtMs: Long,
    val expiresAtMs: Long
)

data class DetectedZoneWeatherAlert(
    val id: String,
    val fingerprint: String,
    val zoneId: String,
    val zoneName: String,
    val eventType: String,
    val severity: String, // "ADVISORY", "WARNING", "EMERGENCY"
    val headline: String,
    val odiaHeadline: String,
    val description: String,
    val affectedZones: String,
    val issuingAuthority: String,
    val tempC: Double,
    val windKmh: Double,
    val rain3hMm: Double,
    val startsAtMs: Long,
    val expiresAtMs: Long
)

data class TourismDeltaBatch(
    val catalogVersionMs: Long,
    val activeSpots: List<HotspotEntity>,
    val deactivatedSpotIds: List<String>
)

data class DynamicBackendSyncState(
    val isSyncing: Boolean = false,
    val lastSyncedAtMs: Long = 0L,
    val tourismCatalogVersionMs: Long = 0L,
    val activeSpotsSynced: Int = 0,
    val prunedSpotsCount: Int = 0,
    val activeWeatherAlertsCount: Int = 0,
    val newsSyncedCount: Int = 0,
    val sourceSummary: String = "Auto-Sync Ready (OWM + Open-Meteo + Firestore/Node v1)",
    val lastError: String? = null
)

/**
 * WorkManager periodic worker running every 30 minutes to automatically delta-sync
 * Balasore news, multi-zone OpenWeatherMap/Open-Meteo alerts, and dynamic tourist spots.
 */
class BalasoreDynamicBackendSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            BalasoreDynamicBackendSyncEngine.syncNow(applicationContext, forceNetwork = true)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Dynamic backend sync retryable error: ${e.message}")
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME_PERIODIC = "BalasoreDynamicV1BackendPeriodicSync"
        const val WORK_NAME_IMMEDIATE = "BalasoreDynamicV1BackendImmediateSync"
        const val TAG = "balasore_v1_dynamic_backend_sync"
    }
}

/**
 * Automated Android sync client for the Balasore v1 News, OpenWeatherMap Alert Push,
 * and Dynamic Tourist Spots Delta-Sync architecture.
 *
 * Supports:
 * - Strong ETag (If-None-Match / 304 Not Modified) + ?updatedSince=<epochMs> delta sync
 *   against the optional Node.js /v1/ backend service.
 * - Cloud Firestore named database live sync for `/tourism_hotspots`.
 * - 3-zone OpenWeatherMap One Call 3.0 alert polling with automatic keyless Open-Meteo
 *   fallback and 2-hour SHA-256 cooldown deduplication before dispatching notifications.
 * - Zero-schema-bump persistence into existing Room DAOs (HotspotDao, SevereWeatherAlertDao,
 *   NewsDao, SmartHubSnapshotDao).
 */
object BalasoreDynamicBackendSyncEngine {

    private const val TAG = "BalasoreV1SyncEngine"
    private const val PREFS_NAME = "balasore_v1_dynamic_sync_prefs"
    private const val KEY_BACKEND_BASE_URL = "balasore_v1_backend_base_url"
    private const val KEY_TOURISM_VERSION_MS = "tourism_catalog_version_ms"
    private const val KEY_TOURISM_ETAG = "tourism_catalog_etag"
    private const val KEY_NEWS_ETAG = "news_v1_etag"
    private const val KEY_NOTIFIED_FINGERPRINTS = "alert_notified_fingerprints"
    private const val KEY_LAST_SYNC_MS = "last_v1_sync_ms"
    private const val COOLDOWN_WINDOW_MS = 2L * 3600_000L

    val BALASORE_ANCHOR_ZONES: List<BalasoreAnchorZone> = listOf(
        BalasoreAnchorZone(
            id = "balasore_town",
            name = "Balasore Town",
            lat = 21.4942,
            lon = 86.9336,
            blocks = listOf("Sadar", "Remuna")
        ),
        BalasoreAnchorZone(
            id = "chandipur_coast",
            name = "Chandipur & Balaramgadi Coast",
            lat = 21.4418,
            lon = 87.0185,
            blocks = listOf("Chandipur", "Balaramgadi", "Kasaphal")
        ),
        BalasoreAnchorZone(
            id = "rajghat_basin",
            name = "Rajghat & Subarnarekha Basin",
            lat = 21.7681,
            lon = 87.1753,
            blocks = listOf("Jaleswar", "Bhograi", "Baliapal", "Basta")
        )
    )

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val moshi: Moshi by lazy { Moshi.Builder().build() }
    private val mapAdapter by lazy {
        val type = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        moshi.adapter<Map<String, Any?>>(type)
    }

    private fun parseJsonObjectMap(jsonText: String): Map<String, Any?> {
        if (jsonText.isBlank()) return emptyMap()
        return runCatching { mapAdapter.fromJson(jsonText) }.getOrNull() ?: emptyMap()
    }

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.obj(key: String): Map<String, Any?>? = this[key] as? Map<String, Any?>

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.list(key: String): List<Any?> = (this[key] as? List<Any?>) ?: emptyList()

    private fun Map<String, Any?>.str(key: String, default: String = ""): String =
        (this[key] as? String)?.trim() ?: default

    private fun Map<String, Any?>.dbl(key: String, default: Double = 0.0): Double =
        (this[key] as? Number)?.toDouble() ?: default

    private fun Map<String, Any?>.lng(key: String, default: Long = 0L): Long =
        (this[key] as? Number)?.toLong() ?: default

    private fun Map<String, Any?>.intVal(key: String, default: Int = 0): Int =
        (this[key] as? Number)?.toInt() ?: default

    private fun Map<String, Any?>.bool(key: String, default: Boolean = false): Boolean =
        (this[key] as? Boolean) ?: default

    private val _state = MutableStateFlow(DynamicBackendSyncState())
    val state: StateFlow<DynamicBackendSyncState> = _state.asStateFlow()

    fun setOptionalBackendBaseUrl(context: Context, baseUrl: String?) {
        val cleaned = baseUrl?.trim()?.trimEnd('/').orEmpty()
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BACKEND_BASE_URL, cleaned)
            .apply()
    }

    fun getOptionalBackendBaseUrl(context: Context): String {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_BACKEND_BASE_URL, "")
            ?.trim()
            .orEmpty()
    }

    fun scheduleAutoUpdates(context: Context) {
        try {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val periodicWork = PeriodicWorkRequestBuilder<BalasoreDynamicBackendSyncWorker>(
                30L,
                TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5L, TimeUnit.MINUTES)
                .addTag(BalasoreDynamicBackendSyncWorker.TAG)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                BalasoreDynamicBackendSyncWorker.WORK_NAME_PERIODIC,
                ExistingPeriodicWorkPolicy.KEEP,
                periodicWork
            )

            val immediateWork = OneTimeWorkRequestBuilder<BalasoreDynamicBackendSyncWorker>()
                .setConstraints(constraints)
                .addTag(BalasoreDynamicBackendSyncWorker.TAG)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                BalasoreDynamicBackendSyncWorker.WORK_NAME_IMMEDIATE,
                ExistingWorkPolicy.KEEP,
                immediateWork
            )
        } catch (e: Exception) {
            Log.w(TAG, "Unable to schedule BalasoreDynamicBackendSyncWorker: ${e.message}")
        }
    }

    suspend fun syncNow(context: Context, forceNetwork: Boolean = false): DynamicBackendSyncState =
        withContext(Dispatchers.IO) {
            val appCtx = context.applicationContext
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val nowMs = System.currentTimeMillis()
            val lastSync = prefs.getLong(KEY_LAST_SYNC_MS, 0L)
            if (!forceNetwork && nowMs - lastSync < 10L * 60_000L && _state.value.lastSyncedAtMs > 0L) {
                return@withContext _state.value
            }

            _state.value = _state.value.copy(isSyncing = true, lastError = null)

            val db = AppDatabase.getInstance(appCtx)
            var activeSpotsSynced = 0
            var prunedSpotsCount = 0
            var tourismVersionMs = prefs.getLong(KEY_TOURISM_VERSION_MS, 0L)
            var newsSyncedCount = 0
            val activeSources = mutableListOf<String>()

            // 1. Optional Node.js /v1/* backend delta sync (Tourism Spots + News with ETag 304)
            val backendBaseUrl = getOptionalBackendBaseUrl(appCtx)
            if (backendBaseUrl.startsWith("http://") || backendBaseUrl.startsWith("https://")) {
                try {
                    val tourismResult = syncTourismFromNodeBackend(
                        baseUrl = backendBaseUrl,
                        updatedSinceMs = if (forceNetwork) 0L else tourismVersionMs,
                        previousEtag = if (forceNetwork) null else prefs.getString(KEY_TOURISM_ETAG, null),
                        db = db
                    )
                    if (tourismResult != null) {
                        activeSpotsSynced += tourismResult.first.activeSpots.size
                        prunedSpotsCount += tourismResult.first.deactivatedSpotIds.size
                        if (tourismResult.first.catalogVersionMs > tourismVersionMs) {
                            tourismVersionMs = tourismResult.first.catalogVersionMs
                            prefs.edit().putLong(KEY_TOURISM_VERSION_MS, tourismVersionMs).apply()
                        }
                        tourismResult.second?.let { newEtag ->
                            prefs.edit().putString(KEY_TOURISM_ETAG, newEtag).apply()
                        }
                        activeSources.add("Node /v1 Tourism Delta")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Node /v1 tourism delta sync skipped: ${e.message}")
                }

                try {
                    val newsResult = syncNewsFromNodeBackend(
                        baseUrl = backendBaseUrl,
                        previousEtag = if (forceNetwork) null else prefs.getString(KEY_NEWS_ETAG, null),
                        db = db
                    )
                    if (newsResult != null) {
                        newsSyncedCount += newsResult.first
                        newsResult.second?.let { newEtag ->
                            prefs.edit().putString(KEY_NEWS_ETAG, newEtag).apply()
                        }
                        activeSources.add("Node /v1 News")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Node /v1 news sync skipped: ${e.message}")
                }
            }

            // 2. Cloud Firestore dynamic tourist spots sync (named DB)
            try {
                val (fsUpserts, fsPruned) = syncTourismFromFirestore(appCtx, db)
                if (fsUpserts > 0 || fsPruned > 0) {
                    activeSpotsSynced += fsUpserts
                    prunedSpotsCount += fsPruned
                    activeSources.add("Firestore Tourism")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Firestore tourism delta sync notice: ${e.message}")
            }

            // 3. Multi-zone OpenWeatherMap One Call 3.0 + automatic Open-Meteo fallback alert check
            val detectedAlerts = mutableListOf<DetectedZoneWeatherAlert>()
            val owmKey = BuildConfig.OPENWEATHERMAP_API_KEY.trim()
            var usedOwm = false
            var usedOpenMeteo = false

            for (zone in BALASORE_ANCHOR_ZONES) {
                try {
                    val zoneAlerts = fetchZoneAlerts(zone, owmKey, nowMs)
                    if (zoneAlerts.second == "OWM") usedOwm = true
                    if (zoneAlerts.second == "OPEN_METEO") usedOpenMeteo = true
                    detectedAlerts.addAll(zoneAlerts.first)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Alert poll failed for ${zone.id}: ${e.message}")
                }
            }
            if (usedOwm) activeSources.add("OpenWeatherMap 3.0")
            if (usedOpenMeteo) activeSources.add("Open-Meteo Fallback")

            // Persist detected alerts into Room & notify only newly deduplicated WARNING/EMERGENCY alerts
            if (detectedAlerts.isNotEmpty()) {
                val alertEntities = detectedAlerts.map { al ->
                    SevereWeatherAlertEntity(
                        id = al.id,
                        title = al.headline,
                        odiaTitle = al.odiaHeadline,
                        summary = al.description,
                        severity = al.severity,
                        affectedZones = al.affectedZones,
                        issuingAuthority = al.issuingAuthority,
                        validFromMillis = al.startsAtMs,
                        validUntilMillis = al.expiresAtMs,
                        receivedAtMillis = nowMs
                    )
                }
                db.severeWeatherAlertDao().insertAlerts(alertEntities)

                val notifiedSet = (prefs.getStringSet(KEY_NOTIFIED_FINGERPRINTS, emptySet()) ?: emptySet())
                    .toMutableSet()
                var updatedSet = false
                for (al in detectedAlerts) {
                    val shouldNotify = (al.severity == "EMERGENCY" || al.severity == "WARNING") &&
                        !notifiedSet.contains(al.fingerprint)
                    if (shouldNotify) {
                        TideAndWeatherNotificationManager.showWeatherUpdateNotification(
                            context = appCtx,
                            title = al.headline,
                            message = al.description,
                            tempCelsius = al.tempC.roundToInt(),
                            windSpeedKmh = "${al.windKmh.roundToInt()} km/h",
                            alertLevel = if (al.severity == "EMERGENCY") "CRITICAL" else "WARNING"
                        )
                        notifiedSet.add(al.fingerprint)
                        updatedSet = true
                    }
                }
                if (updatedSet) {
                    // Keep bounded history of last 48 cooldown fingerprints
                    val trimmed = notifiedSet.toList().takeLast(48).toSet()
                    prefs.edit().putStringSet(KEY_NOTIFIED_FINGERPRINTS, trimmed).apply()
                }
            }

            // 4. Record audit snapshot into Room SmartHubSnapshotDao
            val summaryText = "Spots: +$activeSpotsSynced/-$prunedSpotsCount • Alerts: ${detectedAlerts.size} • News: +$newsSyncedCount"
            val sourceLabel = activeSources.ifEmpty { listOf("Offline Room Cache") }.joinToString(" + ")
            val snapshotJson = mapAdapter.toJson(
                mapOf(
                    "syncedAtMs" to nowMs,
                    "tourismCatalogVersionMs" to tourismVersionMs,
                    "activeSpotsSynced" to activeSpotsSynced,
                    "prunedSpotsCount" to prunedSpotsCount,
                    "activeWeatherAlertsCount" to detectedAlerts.size,
                    "newsSyncedCount" to newsSyncedCount,
                    "sources" to sourceLabel
                )
            )

            runCatching {
                db.smartHubSnapshotDao().upsertSnapshot(
                    SmartHubSnapshotEntity(
                        moduleKey = "v1_dynamic_backend_sync",
                        statusBadge = if (detectedAlerts.any { it.severity == "EMERGENCY" }) "ALERT" else "SYNCED",
                        summaryText = summaryText,
                        payloadJson = snapshotJson,
                        sourceLabel = sourceLabel,
                        updatedAtMs = nowMs
                    )
                )
            }

            prefs.edit().putLong(KEY_LAST_SYNC_MS, nowMs).apply()

            val nextState = DynamicBackendSyncState(
                isSyncing = false,
                lastSyncedAtMs = nowMs,
                tourismCatalogVersionMs = tourismVersionMs,
                activeSpotsSynced = activeSpotsSynced,
                prunedSpotsCount = prunedSpotsCount,
                activeWeatherAlertsCount = detectedAlerts.size,
                newsSyncedCount = newsSyncedCount,
                sourceSummary = sourceLabel,
                lastError = null
            )
            _state.value = nextState
            nextState
        }

    private suspend fun syncTourismFromNodeBackend(
        baseUrl: String,
        updatedSinceMs: Long,
        previousEtag: String?,
        db: AppDatabase
    ): Pair<TourismDeltaBatch, String?>? {
        val url = if (updatedSinceMs > 0L) {
            "$baseUrl/v1/tourism/spots?updatedSince=$updatedSinceMs"
        } else {
            "$baseUrl/v1/tourism/spots"
        }
        val reqBuilder = Request.Builder().url(url).get()
        if (!previousEtag.isNullOrBlank()) {
            reqBuilder.header("If-None-Match", previousEtag)
        }
        httpClient.newCall(reqBuilder.build()).execute().use { response ->
            if (response.code == 304) return null
            if (!response.isSuccessful) return null
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return null

            val batch = parseTourismDeltaJson(body)
            val dao = db.hotspotDao()
            if (batch.activeSpots.isNotEmpty()) {
                val merged = batch.activeSpots.map { incoming ->
                    val existing = dao.getHotspotByIdSync(incoming.id)
                    if (existing != null) incoming.copy(isFavorite = existing.isFavorite) else incoming
                }
                dao.insertHotspots(merged)
            }
            for (deactivatedId in batch.deactivatedSpotIds) {
                dao.deleteHotspotById(deactivatedId)
            }
            return batch to response.header("ETag")
        }
    }

    private suspend fun syncNewsFromNodeBackend(
        baseUrl: String,
        previousEtag: String?,
        db: AppDatabase
    ): Pair<Int, String?>? {
        val reqBuilder = Request.Builder().url("$baseUrl/v1/news?limit=20").get()
        if (!previousEtag.isNullOrBlank()) {
            reqBuilder.header("If-None-Match", previousEtag)
        }
        httpClient.newCall(reqBuilder.build()).execute().use { response ->
            if (response.code == 304) return null
            if (!response.isSuccessful) return null
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return null

            val root = parseJsonObjectMap(body)
            val arr = root.list("articles")
            if (arr.isEmpty()) return 0 to response.header("ETag")
            val newsDao = db.newsDao()
            val existingTitles = newsDao.getAllArticlesSync()
                .map { it.title.trim().lowercase(Locale.US) }
                .toHashSet()
            val istFormat = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("Asia/Kolkata")
            }

            val toInsert = mutableListOf<NewsArticleEntity>()
            for (item in arr) {
                @Suppress("UNCHECKED_CAST")
                val obj = item as? Map<String, Any?> ?: continue
                val title = obj.str("titleEn")
                if (title.isBlank() || existingTitles.contains(title.lowercase(Locale.US))) continue
                val pubMs = obj.lng("publishedAtMs", System.currentTimeMillis())
                val summary = obj.str("summaryEn").ifBlank { title }
                toInsert.add(
                    NewsArticleEntity(
                        title = title,
                        summary = summary,
                        content = summary,
                        category = obj.str("category").ifBlank { "Local" },
                        source = obj.str("sourceName").ifBlank { "Balasore v1 Feed" },
                        publishedAt = istFormat.format(Date(pubMs)),
                        timestamp = pubMs,
                        isBreaking = obj.bool("isBreaking", false),
                        imageUrl = obj.str("imageUrl").takeIf { it.isNotBlank() }
                    )
                )
                existingTitles.add(title.lowercase(Locale.US))
            }
            if (toInsert.isNotEmpty()) {
                newsDao.insertArticles(toInsert)
            }
            return toInsert.size to response.header("ETag")
        }
    }

    private suspend fun syncTourismFromFirestore(
        context: Context,
        db: AppDatabase
    ): Pair<Int, Int> {
        if (FirebaseApp.getApps(context).isEmpty()) return 0 to 0
        val databaseId = runCatching { com.example.data.firebase.getFirestoreDatabaseId(context) }.getOrNull().orEmpty()
        if (databaseId.isBlank()) return 0 to 0
        val firestore = FirebaseFirestore.getInstance(databaseId)
        val snapshot = firestore.collection("tourism_hotspots").limit(50).get().await()
        if (snapshot.isEmpty) return 0 to 0

        val dao = db.hotspotDao()
        var upserted = 0
        var pruned = 0
        val toUpsert = mutableListOf<HotspotEntity>()

        for (doc in snapshot.documents) {
            val spotId = doc.getString("spotId")?.takeIf { it.isNotBlank() } ?: doc.id
            val isActive = doc.getBoolean("isActive") ?: true
            if (!isActive) {
                if (dao.deleteHotspotById(spotId) > 0) pruned += 1
                continue
            }
            val nameEn = doc.getString("nameEn") ?: doc.getString("name") ?: continue
            val existing = dao.getHotspotByIdSync(spotId)
            val status = doc.getString("status") ?: "OPEN"
            val statusNote = doc.getString("statusNoteEn").orEmpty()
            val entryFeeInr = (doc.getLong("entryFeeInr") ?: 0L).toInt()
            val feeLabel = if (entryFeeInr <= 0) "Free Entry" else "₹$entryFeeInr"
            val tipsList = (doc.get("safetyTips") as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
            val tipText = listOfNotNull(
                statusNote.takeIf { it.isNotBlank() },
                tipsList.firstOrNull()?.takeIf { it.isNotBlank() }
            ).joinToString(" • ").ifBlank { existing?.localTip ?: "Check local weather before visiting." }

            toUpsert.add(
                HotspotEntity(
                    id = spotId,
                    name = nameEn,
                    odiaName = doc.getString("nameOr") ?: existing?.odiaName ?: nameEn,
                    hindiName = doc.getString("nameHi") ?: existing?.hindiName ?: "",
                    category = mapBackendCategoryToAppCategory(doc.getString("category") ?: existing?.category ?: "Heritage"),
                    shortDescription = doc.getString("shortDescEn") ?: existing?.shortDescription ?: nameEn,
                    fullDescription = doc.getString("fullDescEn") ?: doc.getString("shortDescEn") ?: existing?.fullDescription ?: nameEn,
                    highlights = (doc.get("amenities") as? List<*>)?.mapNotNull { it?.toString() }?.joinToString(", ")
                        ?.ifBlank { existing?.highlights ?: status } ?: existing?.highlights ?: status,
                    distanceKmFromBls = (doc.getDouble("distanceFromBlsKm")?.roundToInt()) ?: existing?.distanceKmFromBls ?: 0,
                    bestTimeToVisit = doc.getString("bestSeason") ?: existing?.bestTimeToVisit ?: "Oct – Mar",
                    timings = doc.getString("visitingHours") ?: existing?.timings ?: "06:00 AM – 06:00 PM",
                    entryFee = feeLabel,
                    specialty = if (status != "OPEN") "$status • ${doc.getString("blockName") ?: "Balasore"}" else (existing?.specialty ?: doc.getString("blockName") ?: "Balasore"),
                    localTip = tipText,
                    latitude = doc.getDouble("latitude") ?: existing?.latitude ?: 21.4934,
                    longitude = doc.getDouble("longitude") ?: existing?.longitude ?: 86.9325,
                    imageUrl = doc.getString("heroImageUrl")?.takeIf { it.isNotBlank() } ?: existing?.imageUrl ?: "",
                    galleryImageUrls = (doc.get("galleryUrls") as? List<*>)?.mapNotNull { it?.toString() }?.joinToString("|")
                        ?.ifBlank { existing?.galleryImageUrls ?: "" } ?: existing?.galleryImageUrls ?: "",
                    isFavorite = existing?.isFavorite ?: false,
                    timestamp = doc.getLong("updatedAtMs") ?: System.currentTimeMillis()
                )
            )
            upserted += 1
        }
        if (toUpsert.isNotEmpty()) {
            dao.insertHotspots(toUpsert)
        }
        return upserted to pruned
    }

    private fun fetchZoneAlerts(
        zone: BalasoreAnchorZone,
        owmApiKey: String,
        nowMs: Long
    ): Pair<List<DetectedZoneWeatherAlert>, String> {
        if (owmApiKey.isNotBlank()) {
            val owmUrl = "https://api.openweathermap.org/data/3.0/onecall?lat=${zone.lat}&lon=${zone.lon}&units=metric&exclude=minutely&appid=$owmApiKey"
            val req = Request.Builder().url(owmUrl).get().build()
            runCatching {
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        if (body.isNotBlank()) {
                            return parseOwmOneCallAlertsJson(zone, body, nowMs) to "OWM"
                        }
                    }
                }
            }
        }

        // Keyless Open-Meteo fallback so alerts stay live even without an OWM key
        val omUrl = "https://api.open-meteo.com/v1/forecast?latitude=${zone.lat}&longitude=${zone.lon}&current=temperature_2m,apparent_temperature,wind_speed_10m,wind_gusts_10m,precipitation&hourly=precipitation&forecast_days=1&timezone=Asia%2FKolkata"
        val omReq = Request.Builder().url(omUrl).get().build()
        httpClient.newCall(omReq).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList<DetectedZoneWeatherAlert>() to "NONE"
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) return emptyList<DetectedZoneWeatherAlert>() to "NONE"
            return parseOpenMeteoZoneAlertsJson(zone, body, nowMs) to "OPEN_METEO"
        }
    }

    // === Pure, Unit-Testable Parsers & Evaluators ===

    fun mapBackendCategoryToAppCategory(rawCategory: String): String {
        return when (rawCategory.trim().uppercase(Locale.US)) {
            "BEACH" -> "Beach"
            "TEMPLE", "HILL_SHRINE" -> "Temple"
            "WILDLIFE", "WATERFALL" -> "Wildlife"
            "ESTUARY", "PORT" -> "Port"
            else -> "Heritage"
        }
    }

    fun parseTourismDeltaJson(jsonText: String): TourismDeltaBatch {
        val root = parseJsonObjectMap(jsonText)
        val catalogVersionMs = root.lng("catalogVersionMs", 0L)
        val spotsArr = root.list("spots")
        val activeSpots = mutableListOf<HotspotEntity>()
        val deactivatedIds = mutableListOf<String>()

        for (item in spotsArr) {
            @Suppress("UNCHECKED_CAST")
            val obj = item as? Map<String, Any?> ?: continue
            val spotId = obj.str("spotId")
            if (spotId.isBlank()) continue
            val isActive = obj.bool("isActive", true)
            if (!isActive) {
                deactivatedIds.add(spotId)
                continue
            }

            val nameEn = obj.str("nameEn").ifBlank { spotId }
            val nameOr = obj.str("nameOr").ifBlank { nameEn }
            val status = obj.str("status", "OPEN").ifBlank { "OPEN" }
            val statusNote = obj.str("statusNoteEn")
            val entryFeeInr = obj.intVal("entryFeeInr", 0)
            val firstTip = obj.list("safetyTips").firstOrNull()?.toString()?.trim().orEmpty()
            val amenitiesText = obj.list("amenities")
                .mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }
                .joinToString(", ")
            val galleryPipe = obj.list("galleryUrls")
                .mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }
                .joinToString("|")

            val combinedTip = listOf(statusNote, firstTip)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
                .ifBlank { "Verified Balasore Tourism Listing" }

            val shortDesc = obj.str("shortDescEn").ifBlank { nameEn }
            val blockName = obj.str("blockName", "Balasore").ifBlank { "Balasore" }

            activeSpots.add(
                HotspotEntity(
                    id = spotId,
                    name = nameEn,
                    odiaName = nameOr,
                    category = mapBackendCategoryToAppCategory(obj.str("category", "HERITAGE")),
                    shortDescription = shortDesc,
                    fullDescription = obj.str("fullDescEn").ifBlank { shortDesc },
                    highlights = amenitiesText.ifBlank { status },
                    distanceKmFromBls = obj.dbl("distanceFromBlsKm", 0.0).roundToInt(),
                    bestTimeToVisit = obj.str("bestSeason", "Oct – Mar").ifBlank { "Oct – Mar" },
                    timings = obj.str("visitingHours", "06:00 AM – 06:00 PM").ifBlank { "06:00 AM – 06:00 PM" },
                    entryFee = if (entryFeeInr <= 0) "Free Entry" else "₹$entryFeeInr",
                    specialty = if (status != "OPEN") "$status • $blockName" else blockName,
                    localTip = combinedTip,
                    latitude = obj.dbl("latitude", 21.4934),
                    longitude = obj.dbl("longitude", 86.9325),
                    imageUrl = obj.str("heroImageUrl"),
                    galleryImageUrls = galleryPipe,
                    isFavorite = false,
                    timestamp = obj.lng("updatedAtMs", System.currentTimeMillis())
                )
            )
        }
        return TourismDeltaBatch(
            catalogVersionMs = catalogVersionMs,
            activeSpots = activeSpots,
            deactivatedSpotIds = deactivatedIds
        )
    }

    fun parseOwmOneCallAlertsJson(
        zone: BalasoreAnchorZone,
        jsonText: String,
        nowMs: Long = System.currentTimeMillis()
    ): List<DetectedZoneWeatherAlert> {
        val root = parseJsonObjectMap(jsonText)
        val current = root.obj("current") ?: emptyMap()
        val tempC = current.dbl("temp", 30.0)
        val feelsLikeC = current.dbl("feels_like", tempC)
        val windSpeedMs = current.dbl("wind_speed", 0.0)
        val windKmh = windSpeedMs * 3.6
        val gustKmh = current.dbl("wind_gust", windSpeedMs) * 3.6
        var rain3hMm = current.obj("rain")?.dbl("1h", 0.0) ?: 0.0
        for (hItem in root.list("hourly").take(3)) {
            @Suppress("UNCHECKED_CAST")
            val h = hItem as? Map<String, Any?>
            rain3hMm += h?.obj("rain")?.dbl("1h", 0.0) ?: 0.0
        }
        val officialInputs = mutableListOf<OfficialWeatherAlertInput>()
        for (aItem in root.list("alerts")) {
            @Suppress("UNCHECKED_CAST")
            val a = aItem as? Map<String, Any?> ?: continue
            officialInputs.add(
                OfficialWeatherAlertInput(
                    event = a.str("event", "Weather Advisory").ifBlank { "Weather Advisory" },
                    description = a.str("description", "Official alert issued for Balasore.").ifBlank { "Official alert issued for Balasore." },
                    senderName = a.str("sender_name", "OpenWeatherMap / IMD").ifBlank { "OpenWeatherMap / IMD" },
                    startsAtMs = a.lng("start", nowMs / 1000L) * 1000L,
                    expiresAtMs = a.lng("end", (nowMs + 6L * 3600_000L) / 1000L) * 1000L
                )
            )
        }
        return detectZoneWeatherAlerts(
            zone = zone,
            tempC = tempC,
            feelsLikeC = feelsLikeC,
            windKmh = windKmh,
            gustKmh = gustKmh,
            rain3hMm = rain3hMm,
            officialAlerts = officialInputs,
            nowMs = nowMs
        )
    }

    fun parseOpenMeteoZoneAlertsJson(
        zone: BalasoreAnchorZone,
        jsonText: String,
        nowMs: Long = System.currentTimeMillis()
    ): List<DetectedZoneWeatherAlert> {
        val root = parseJsonObjectMap(jsonText)
        val current = root.obj("current") ?: emptyMap()
        val tempC = current.dbl("temperature_2m", 30.0)
        val feelsLikeC = current.dbl("apparent_temperature", tempC)
        val windKmh = current.dbl("wind_speed_10m", 0.0)
        val gustKmh = current.dbl("wind_gusts_10m", windKmh)
        var rain3hMm = current.dbl("precipitation", 0.0)
        val hourlyPrecip = root.obj("hourly")?.list("precipitation").orEmpty()
        for (pItem in hourlyPrecip.take(3)) {
            rain3hMm += (pItem as? Number)?.toDouble() ?: 0.0
        }
        return detectZoneWeatherAlerts(
            zone = zone,
            tempC = tempC,
            feelsLikeC = feelsLikeC,
            windKmh = windKmh,
            gustKmh = gustKmh,
            rain3hMm = rain3hMm,
            officialAlerts = emptyList(),
            nowMs = nowMs
        )
    }

    fun computeAlertCooldownFingerprint(
        zoneId: String,
        eventType: String,
        severity: String,
        nowMs: Long
    ): String {
        val twoHourBucket = nowMs / COOLDOWN_WINDOW_MS
        val raw = "$zoneId|$eventType|$severity|$twoHourBucket"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun detectZoneWeatherAlerts(
        zone: BalasoreAnchorZone,
        tempC: Double,
        feelsLikeC: Double,
        windKmh: Double,
        gustKmh: Double,
        rain3hMm: Double,
        officialAlerts: List<OfficialWeatherAlertInput> = emptyList(),
        nowMs: Long = System.currentTimeMillis()
    ): List<DetectedZoneWeatherAlert> {
        val results = mutableListOf<DetectedZoneWeatherAlert>()
        val zonesStr = zone.blocks.joinToString(", ")

        // 1. Official IMD / OWM warnings
        for (official in officialAlerts) {
            val severity = if (Regex("cyclone|red|extreme|severe|flood", RegexOption.IGNORE_CASE).containsMatchIn(official.event)) {
                "EMERGENCY"
            } else {
                "WARNING"
            }
            val fp = computeAlertCooldownFingerprint(zone.id, "OFFICIAL_OWM_ALERT", severity, nowMs)
            results.add(
                DetectedZoneWeatherAlert(
                    id = "al_${fp.take(16)}",
                    fingerprint = fp,
                    zoneId = zone.id,
                    zoneName = zone.name,
                    eventType = "OFFICIAL_OWM_ALERT",
                    severity = severity,
                    headline = "${official.event} — ${zone.name}",
                    odiaHeadline = "ବାଲେଶ୍ୱର ସରକାରୀ ପାଣିପାଗ ସତର୍କତା (${zone.name})",
                    description = official.description.take(800),
                    affectedZones = zonesStr,
                    issuingAuthority = official.senderName,
                    tempC = tempC,
                    windKmh = windKmh,
                    rain3hMm = rain3hMm,
                    startsAtMs = official.startsAtMs,
                    expiresAtMs = official.expiresAtMs
                )
            )
        }

        // 2. Coastal Wind / Cyclone Squall Threshold
        if (windKmh >= 45.0 || gustKmh >= 60.0) {
            val severity = if (windKmh >= 62.0 || gustKmh >= 80.0) "EMERGENCY" else "WARNING"
            val fp = computeAlertCooldownFingerprint(zone.id, "COASTAL_WIND_CYCLONE", severity, nowMs)
            results.add(
                DetectedZoneWeatherAlert(
                    id = "al_${fp.take(16)}",
                    fingerprint = fp,
                    zoneId = zone.id,
                    zoneName = zone.name,
                    eventType = "COASTAL_WIND_CYCLONE",
                    severity = severity,
                    headline = "Coastal Wind Warning (${windKmh.roundToInt()} km/h, gusts ${gustKmh.roundToInt()} km/h) — ${zone.name}",
                    odiaHeadline = "ଉପକୂଳ ଝଡ଼ ଓ ପବନ ସତର୍କତା (${windKmh.roundToInt()} କି.ମି./ଘଣ୍ଟା)",
                    description = "Strong Bay of Bengal gusts across $zonesStr. Avoid Chandipur & Balaramgadi seabed walks and secure loose tin roofs.",
                    affectedZones = zonesStr,
                    issuingAuthority = "Baleshwar 360 Weather Threshold Engine",
                    tempC = tempC,
                    windKmh = windKmh,
                    rain3hMm = rain3hMm,
                    startsAtMs = nowMs,
                    expiresAtMs = nowMs + 4L * 3600_000L
                )
            )
        }

        // 3. Heavy Rain / River Basin Flood Watch
        if (rain3hMm >= 35.0) {
            val severity = if (rain3hMm >= 65.0) "EMERGENCY" else "WARNING"
            val fp = computeAlertCooldownFingerprint(zone.id, "HEAVY_RAIN_FLOOD", severity, nowMs)
            results.add(
                DetectedZoneWeatherAlert(
                    id = "al_${fp.take(16)}",
                    fingerprint = fp,
                    zoneId = zone.id,
                    zoneName = zone.name,
                    eventType = "HEAVY_RAIN_FLOOD",
                    severity = severity,
                    headline = "Heavy Rain & Flood Watch (${String.format(Locale.US, "%.1f", rain3hMm)} mm / 3h) — ${zone.name}",
                    odiaHeadline = "ପ୍ରବଳ ବର୍ଷା ଓ ବନ୍ୟା ସତର୍କତା (${zone.name})",
                    description = "Intense rainfall detected across $zonesStr. Monitor Budhabalanga, Subarnarekha & Jalaka river water levels.",
                    affectedZones = zonesStr,
                    issuingAuthority = "Baleshwar 360 Weather Threshold Engine",
                    tempC = tempC,
                    windKmh = windKmh,
                    rain3hMm = rain3hMm,
                    startsAtMs = nowMs,
                    expiresAtMs = nowMs + 6L * 3600_000L
                )
            )
        }

        // 4. Heatwave Advisory
        if (tempC >= 40.0 || feelsLikeC >= 44.0) {
            val fp = computeAlertCooldownFingerprint(zone.id, "HEATWAVE", "ADVISORY", nowMs)
            results.add(
                DetectedZoneWeatherAlert(
                    id = "al_${fp.take(16)}",
                    fingerprint = fp,
                    zoneId = zone.id,
                    zoneName = zone.name,
                    eventType = "HEATWAVE",
                    severity = "ADVISORY",
                    headline = "Heatwave Advisory (${tempC.roundToInt()}°C, feels ${feelsLikeC.roundToInt()}°C) — ${zone.name}",
                    odiaHeadline = "ଗ୍ରୀଷ୍ମ ପ୍ରବାହ ସତର୍କତା (${tempC.roundToInt()}°C)",
                    description = "High afternoon heat stress across $zonesStr. Stay hydrated and avoid outdoor sun exposure from 11:00 AM to 03:30 PM IST.",
                    affectedZones = zonesStr,
                    issuingAuthority = "Baleshwar 360 Weather Threshold Engine",
                    tempC = tempC,
                    windKmh = windKmh,
                    rain3hMm = rain3hMm,
                    startsAtMs = nowMs,
                    expiresAtMs = nowMs + 5L * 3600_000L
                )
            )
        }

        return results
    }
}
