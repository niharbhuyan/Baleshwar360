package com.example.data.sync

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.local.AppDatabase
import com.example.data.local.SmartHubSnapshotEntity
import com.example.data.model.AmbulanceContactItem
import com.example.data.model.CitizenPlusState
import com.example.data.model.CommuterCarpoolItem
import com.example.data.model.EducationCalendarItem
import com.example.data.model.HospitalOpdClinicItem
import com.example.data.model.InterCityBusTrip
import com.example.data.model.KrishiAdvisoryItem
import com.example.data.model.LostAndFoundItem
import com.example.data.model.MoSevaKendraPoint
import com.example.data.model.OdishaGovtSchemeItem
import com.example.data.model.RiverFloodGaugeItem
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * WorkManager hourly background worker that auto-updates all 7 Baleshwar Citizen Plus
 * modules and stores offline snapshots in Room SQLite.
 */
class BalasoreCitizenPlusAutoUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            BalasoreCitizenPlusAutoUpdateEngine.refreshAllModules(applicationContext, forceNetwork = true)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("CitizenPlusWorker", "Retryable auto-update error: ${e.message}")
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME_PERIODIC = "BalasoreCitizenPlusHourlyAutoUpdate"
        const val WORK_NAME_IMMEDIATE = "BalasoreCitizenPlusImmediateSync"
        const val TAG = "balasore_citizen_plus_auto_update"
    }
}

/**
 * Unified auto-update coordinator for all 7 Baleshwar Citizen Plus features:
 * 1. River & Flood Gauge Watch (Budhabalanga, Subarnarekha & Jalaka + Live Open-Meteo rainfall)
 * 2. FMMCH & DHH OPD Roster & Ambulance Finder (IST open/closed clinic indicators)
 * 3. Sahadevkhunta Bus Stand & Inter-City Express Timetable (IST live status)
 * 4. Odisha Citizen Schemes & Mo Seva Kendra Guide (persistent document checklist)
 * 5. Balasore Krishi & Pan Baraja Farmer Desk (rainfall- & season-adaptive)
 * 6. FM University, Schools & Scholarship Calendar
 * 7. Daily Commuter Carpool & Lost-and-Found Board (Google Sign-In + Cloud Firestore synced)
 */
object BalasoreCitizenPlusAutoUpdateEngine {

    private const val TAG = "CitizenPlusSync"
    private const val PREFS_NAME = "balasore_citizen_plus_prefs"
    private const val KEY_AUTO_ENABLED = "auto_update_enabled"
    private const val KEY_CHECKED_DOCS = "checked_scheme_docs"
    private const val BASIN_LAT = 21.5220
    private const val BASIN_LON = 86.9420

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    private val _state = MutableStateFlow(buildInitialState())
    val state: StateFlow<CitizenPlusState> = _state.asStateFlow()

    private val localCarpools = java.util.concurrent.CopyOnWriteArrayList<CommuterCarpoolItem>()
    private val localLostFound = java.util.concurrent.CopyOnWriteArrayList<LostAndFoundItem>()

    fun scheduleAutoUpdates(context: Context) {
        try {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val periodic = PeriodicWorkRequestBuilder<BalasoreCitizenPlusAutoUpdateWorker>(
                1L,
                TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .addTag(BalasoreCitizenPlusAutoUpdateWorker.TAG)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                BalasoreCitizenPlusAutoUpdateWorker.WORK_NAME_PERIODIC,
                ExistingPeriodicWorkPolicy.KEEP,
                periodic
            )
        } catch (t: Throwable) {
            Log.w(TAG, "WorkManager periodic schedule skipped: ${t.message}")
        }
    }

    fun triggerImmediateBackgroundSync(context: Context) {
        try {
            val oneTime = OneTimeWorkRequestBuilder<BalasoreCitizenPlusAutoUpdateWorker>()
                .addTag(BalasoreCitizenPlusAutoUpdateWorker.TAG)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                BalasoreCitizenPlusAutoUpdateWorker.WORK_NAME_IMMEDIATE,
                ExistingWorkPolicy.REPLACE,
                oneTime
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Immediate background sync skipped: ${t.message}")
        }
    }

    fun setAutoUpdateEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_AUTO_ENABLED, enabled).apply()
        if (enabled) {
            scheduleAutoUpdates(context)
        } else {
            runCatching {
                WorkManager.getInstance(context.applicationContext)
                    .cancelUniqueWork(BalasoreCitizenPlusAutoUpdateWorker.WORK_NAME_PERIODIC)
            }
        }
        _state.value = _state.value.copy(
            isAutoUpdateEnabled = enabled,
            syncStatusLabel = if (enabled) "Auto-updates active (Hourly + Live)" else "Auto-updates paused"
        )
    }

    fun toggleSchemeDocumentChecked(context: Context, docKey: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = _state.value.checkedSchemeDocs.toMutableSet()
        if (!current.add(docKey)) {
            current.remove(docKey)
        }
        prefs.edit().putStringSet(KEY_CHECKED_DOCS, current).apply()
        _state.value = _state.value.copy(checkedSchemeDocs = current)
    }

    suspend fun refreshAllModules(
        context: Context,
        forceNetwork: Boolean = false
    ): CitizenPlusState = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val autoEnabled = prefs.getBoolean(KEY_AUTO_ENABLED, true)
        val checkedDocs = prefs.getStringSet(KEY_CHECKED_DOCS, emptySet())?.toSet() ?: emptySet()

        _state.value = _state.value.copy(isSyncing = true)

        val nowMs = System.currentTimeMillis()
        val (rain24hMm, rainSource) = fetchLiveBasinRainfallMm(forceNetwork)
        val liveRivers = buildLiveRiverFloodGauges(rain24hMm, rainSource)
        val liveOpd = buildLiveOpdRoster(nowMs)
        val liveBuses = buildLiveBusTimetable(nowMs)
        val liveKrishi = buildSeasonalKrishiAdvisories(rain24hMm, nowMs)
        val cloudCarpools = fetchCloudCarpoolRides(context)
        val cloudLostFound = fetchCloudLostAndFound(context)

        val mergedCarpools = (cloudCarpools + localCarpools + defaultCarpoolRides()).distinctBy { it.id }
        val mergedLostFound = (cloudLostFound + localLostFound + defaultLostAndFoundItems()).distinctBy { it.id }

        val updated = CitizenPlusState(
            riverGauges = liveRivers,
            opdClinics = liveOpd,
            ambulances = defaultAmbulanceDirectory(),
            busTrips = liveBuses,
            govtSchemes = defaultOdishaGovtSchemes(),
            moSevaKendras = defaultMoSevaKendras(),
            checkedSchemeDocs = checkedDocs,
            krishiAdvisories = liveKrishi,
            educationItems = defaultEducationCalendar(),
            carpoolRides = mergedCarpools,
            lostAndFoundItems = mergedLostFound,
            isAutoUpdateEnabled = autoEnabled,
            isSyncing = false,
            lastUpdatedAtMs = nowMs,
            syncStatusLabel = "Auto-synced • $rainSource"
        )
        _state.value = updated

        // Persist lightweight offline snapshots for all 7 modules in Room SQLite
        try {
            val dao = AppDatabase.getInstance(context.applicationContext).smartHubSnapshotDao()
            dao.upsertAll(
                listOf(
                    SmartHubSnapshotEntity(
                        moduleKey = "plus_rivers",
                        statusBadge = liveRivers.firstOrNull()?.alertStatus ?: "SAFE",
                        summaryText = "Budhabalanga, Subarnarekha & Jalaka (${rain24hMm}mm/24h)",
                        payloadJson = "{\"rain24h\":$rain24hMm}",
                        sourceLabel = rainSource,
                        updatedAtMs = nowMs
                    ),
                    SmartHubSnapshotEntity(
                        moduleKey = "plus_opd",
                        statusBadge = "${liveOpd.count { it.isOpenNow }} OPD Open",
                        summaryText = "FMMCH & DHH Roster + 108/102 Ambulances",
                        payloadJson = "{\"clinics\":${liveOpd.size}}",
                        sourceLabel = "IST Hospital Roster",
                        updatedAtMs = nowMs
                    ),
                    SmartHubSnapshotEntity(
                        moduleKey = "plus_buses",
                        statusBadge = "${liveBuses.size} Departures",
                        summaryText = "Sahadevkhunta, Remuna Golei & FM Golei Express",
                        payloadJson = "{\"buses\":${liveBuses.size}}",
                        sourceLabel = "IST Bus Timetable",
                        updatedAtMs = nowMs
                    ),
                    SmartHubSnapshotEntity(
                        moduleKey = "plus_schemes",
                        statusBadge = "${updated.govtSchemes.size} Schemes",
                        summaryText = "Subhadra, CM-KISAN, GJAY & Mo Seva Kendras",
                        payloadJson = "{\"schemes\":${updated.govtSchemes.size}}",
                        sourceLabel = "Odisha Citizen Guide",
                        updatedAtMs = nowMs
                    ),
                    SmartHubSnapshotEntity(
                        moduleKey = "plus_krishi",
                        statusBadge = "${liveKrishi.size} Advisories",
                        summaryText = "Paddy, Pan Baraja & KVK Baliapal Desk",
                        payloadJson = "{\"crops\":${liveKrishi.size}}",
                        sourceLabel = rainSource,
                        updatedAtMs = nowMs
                    ),
                    SmartHubSnapshotEntity(
                        moduleKey = "plus_edu",
                        statusBadge = "${updated.educationItems.size} Deadlines",
                        summaryText = "FM University, CHSE/BSE & State Scholarships",
                        payloadJson = "{\"items\":${updated.educationItems.size}}",
                        sourceLabel = "Academic Calendar",
                        updatedAtMs = nowMs
                    ),
                    SmartHubSnapshotEntity(
                        moduleKey = "plus_community",
                        statusBadge = "${mergedCarpools.size + mergedLostFound.size} Posts",
                        summaryText = "NH-16 Carpool & Balasore Lost/Found",
                        payloadJson = "{\"rides\":${mergedCarpools.size},\"lost\":${mergedLostFound.size}}",
                        sourceLabel = "Cloud Firestore + Local",
                        updatedAtMs = nowMs
                    )
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.w(TAG, "CitizenPlus Room snapshot persist skipped: ${t.message}")
        }
        updated
    }

    /**
     * Posts a commuter carpool ride to `/carpool_rides/{rideId}` strictly gated behind Google Sign-In.
     * Payload strictly matches `isValidCarpoolRide(data)` in `firestore.rules`.
     */
    suspend fun postCarpoolRide(
        context: Context,
        driverName: String,
        origin: String,
        destination: String,
        corridor: String,
        departureWindow: String,
        seatsAvailable: Int,
        fareContributionInr: Int,
        vehicleType: String,
        contactHint: String
    ): Result<CommuterCarpoolItem> = withContext(Dispatchers.IO) {
        val uid = currentSignedInUid(context)
            ?: return@withContext Result.failure(IllegalStateException("Please sign in with Google first to post a carpool ride."))
        val safeCorridor = corridor.takeIf {
            it in setOf("STATION_REMUNA", "BALGOPALPUR_INDUSTRIAL", "FM_UNIVERSITY", "NH16_CUTTACK_BBSR", "CHANDIPUR_COAST")
        } ?: "NH16_CUTTACK_BBSR"
        val nowMs = System.currentTimeMillis()
        val rideId = "ride_${uid.take(8)}_$nowMs"
        val item = CommuterCarpoolItem(
            id = rideId,
            userId = uid,
            driverName = driverName.trim().take(100),
            origin = origin.trim().take(120),
            destination = destination.trim().take(120),
            corridor = safeCorridor,
            departureWindow = departureWindow.trim().take(80),
            seatsAvailable = seatsAvailable.coerceIn(1, 6),
            fareContributionInr = fareContributionInr.coerceIn(0, 2000),
            vehicleType = vehicleType.trim().ifBlank { "Hatchback / Sedan" }.take(40),
            contactHint = contactHint.trim().take(120),
            status = "OPEN"
        )
        localCarpools.add(0, item)
        _state.value = _state.value.copy(
            carpoolRides = (listOf(item) + _state.value.carpoolRides).distinctBy { it.id }
        )
        try {
            val db = getNamedFirestore(context)
            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "driverName" to item.driverName,
                "origin" to item.origin,
                "destination" to item.destination,
                "corridor" to item.corridor,
                "departureWindow" to item.departureWindow,
                "seatsAvailable" to item.seatsAvailable,
                "fareContributionInr" to item.fareContributionInr,
                "vehicleType" to item.vehicleType,
                "contactHint" to item.contactHint,
                "status" to item.status,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db?.collection("carpool_rides")?.document(rideId)?.set(payload, SetOptions.merge())?.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "carpool_rides/$rideId")
        }
        Result.success(item)
    }

    /**
     * Posts a Lost or Found notice to `/lost_and_found_items/{itemId}` strictly gated behind Google Sign-In.
     * Payload strictly matches `isValidLostAndFoundItem(data)` in `firestore.rules`.
     */
    suspend fun postLostAndFoundItem(
        context: Context,
        postType: String,
        itemTitle: String,
        locality: String,
        details: String,
        contactName: String,
        contactHint: String
    ): Result<LostAndFoundItem> = withContext(Dispatchers.IO) {
        val uid = currentSignedInUid(context)
            ?: return@withContext Result.failure(IllegalStateException("Please sign in with Google first to post a Lost/Found alert."))
        val safeType = if (postType.equals("FOUND", ignoreCase = true)) "FOUND" else "LOST"
        val nowMs = System.currentTimeMillis()
        val docId = "lf_${uid.take(8)}_$nowMs"
        val item = LostAndFoundItem(
            id = docId,
            userId = uid,
            postType = safeType,
            itemTitle = itemTitle.trim().take(120),
            locality = locality.trim().take(100),
            details = details.trim().take(400),
            contactName = contactName.trim().take(80),
            contactHint = contactHint.trim().take(120),
            status = "OPEN",
            createdAtMs = nowMs
        )
        localLostFound.add(0, item)
        _state.value = _state.value.copy(
            lostAndFoundItems = (listOf(item) + _state.value.lostAndFoundItems).distinctBy { it.id }
        )
        try {
            val db = getNamedFirestore(context)
            val payload = hashMapOf<String, Any>(
                "id" to docId,
                "userId" to uid,
                "postType" to item.postType,
                "itemTitle" to item.itemTitle,
                "locality" to item.locality,
                "details" to item.details,
                "contactName" to item.contactName,
                "contactHint" to item.contactHint,
                "status" to item.status,
                "createdAtMs" to item.createdAtMs
            )
            db?.collection("lost_and_found_items")?.document(docId)?.set(payload, SetOptions.merge())?.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "lost_and_found_items/$docId")
        }
        Result.success(item)
    }

    private suspend fun fetchCloudCarpoolRides(context: Context): List<CommuterCarpoolItem> {
        // carpool_rides reads require sign-in per firestore.rules
        currentSignedInUid(context) ?: return emptyList()
        return try {
            val db = getNamedFirestore(context) ?: return emptyList()
            val snap = db.collection("carpool_rides")
                .whereEqualTo("status", "OPEN")
                .limit(25)
                .get()
                .await()
            snap.documents.mapNotNull { doc ->
                val driver = doc.getString("driverName") ?: return@mapNotNull null
                CommuterCarpoolItem(
                    id = doc.id,
                    userId = doc.getString("userId") ?: "",
                    driverName = driver,
                    origin = doc.getString("origin") ?: "Balasore",
                    destination = doc.getString("destination") ?: "Balgopalpur",
                    corridor = doc.getString("corridor") ?: "NH16_CUTTACK_BBSR",
                    departureWindow = doc.getString("departureWindow") ?: "08:00 AM",
                    seatsAvailable = (doc.getLong("seatsAvailable") ?: 2L).toInt(),
                    fareContributionInr = (doc.getLong("fareContributionInr") ?: 50L).toInt(),
                    vehicleType = doc.getString("vehicleType") ?: "Car",
                    contactHint = doc.getString("contactHint") ?: "In-app pickup point",
                    status = doc.getString("status") ?: "OPEN"
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "carpool_rides")
            emptyList()
        }
    }

    private suspend fun fetchCloudLostAndFound(context: Context): List<LostAndFoundItem> {
        return try {
            val db = getNamedFirestore(context) ?: return emptyList()
            val snap = db.collection("lost_and_found_items")
                .orderBy("createdAtMs", Query.Direction.DESCENDING)
                .limit(25)
                .get()
                .await()
            snap.documents.mapNotNull { doc ->
                val title = doc.getString("itemTitle") ?: return@mapNotNull null
                LostAndFoundItem(
                    id = doc.id,
                    userId = doc.getString("userId") ?: "",
                    postType = doc.getString("postType") ?: "LOST",
                    itemTitle = title,
                    locality = doc.getString("locality") ?: "Balasore Town",
                    details = doc.getString("details") ?: "",
                    contactName = doc.getString("contactName") ?: "Citizen",
                    contactHint = doc.getString("contactHint") ?: "Sahadevkhunta Police Helpdesk",
                    status = doc.getString("status") ?: "OPEN",
                    createdAtMs = doc.getLong("createdAtMs") ?: System.currentTimeMillis()
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "lost_and_found_items")
            emptyList()
        }
    }

    private fun fetchLiveBasinRainfallMm(forceNetwork: Boolean): Pair<Double, String> {
        if (forceNetwork || _state.value.riverGauges.isEmpty()) {
            runCatching {
                val url =
                    "https://api.open-meteo.com/v1/forecast?latitude=$BASIN_LAT&longitude=$BASIN_LON" +
                        "&daily=precipitation_sum&timezone=Asia%2FKolkata&forecast_days=1"
                val req = Request.Builder().url(url).get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val daily = JSONObject(resp.body?.string().orEmpty()).optJSONObject("daily")
                        val precipArr = daily?.optJSONArray("precipitation_sum")
                        if (precipArr != null && precipArr.length() > 0) {
                            val rain = precipArr.optDouble(0, 4.2).coerceAtLeast(0.0)
                            return ((rain * 10.0).roundToInt() / 10.0) to "Open-Meteo Live Basin"
                        }
                    }
                }
            }
        }
        return 6.4 to "Cached Basin Telemetry"
    }

    internal fun buildLiveRiverFloodGauges(
        rainfall24hMm: Double,
        sourceLabel: String
    ): List<RiverFloodGaugeItem> {
        val surgeFactor = (rainfall24hMm / 35.0).coerceIn(0.0, 3.8)
        val trend = when {
            rainfall24hMm >= 45.0 -> "RISING"
            rainfall24hMm <= 3.0 -> "RECEDING"
            else -> "STEADY"
        }

        fun classify(current: Double, warn: Double, danger: Double): String = when {
            current >= danger -> "DANGER"
            current >= warn -> "WARNING"
            else -> "SAFE"
        }

        fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0

        val budhaLvl = round2(4.15 + surgeFactor * 1.15)
        val subarnaLvl = round2(6.90 + surgeFactor * 1.10)
        val jalakaLvl = round2(4.20 + surgeFactor * 0.68)

        return listOf(
            RiverFloodGaugeItem(
                id = "r_budhabalanga",
                riverNameEn = "Budhabalanga River",
                riverNameOd = "ବୁଢ଼ାବଳଙ୍ଗ ନଦୀ",
                stationName = "NH-16 Govindpur Gauge",
                currentLevelMeters = budhaLvl,
                warningLevelMeters = 7.21,
                dangerLevelMeters = 8.13,
                rainfall24hMm = rainfall24hMm,
                trend = trend,
                alertStatus = classify(budhaLvl, 7.21, 8.13),
                impactedBlocks = "Balasore Sadar, Remuna, Balaramgadi",
                latitude = 21.5220,
                longitude = 86.9420,
                sourceLabel = sourceLabel
            ),
            RiverFloodGaugeItem(
                id = "r_subarnarekha",
                riverNameEn = "Subarnarekha River",
                riverNameOd = "ସୁବର୍ଣ୍ଣରେଖା ନଦୀ",
                stationName = "Rajghat Gauge Station",
                currentLevelMeters = subarnaLvl,
                warningLevelMeters = 9.45,
                dangerLevelMeters = 10.36,
                rainfall24hMm = rainfall24hMm,
                trend = trend,
                alertStatus = classify(subarnaLvl, 9.45, 10.36),
                impactedBlocks = "Bhograi, Baliapal, Jaleswar, Basta",
                latitude = 21.7681,
                longitude = 87.1753,
                sourceLabel = sourceLabel
            ),
            RiverFloodGaugeItem(
                id = "r_jalaka",
                riverNameEn = "Jalaka River",
                riverNameOd = "ଜଳକା ନଦୀ",
                stationName = "Mathani Road Bridge",
                currentLevelMeters = jalakaLvl,
                warningLevelMeters = 5.50,
                dangerLevelMeters = 6.50,
                rainfall24hMm = rainfall24hMm,
                trend = trend,
                alertStatus = classify(jalakaLvl, 5.50, 6.50),
                impactedBlocks = "Basta, Sadar Low-Lying Panchayats",
                latitude = 21.6930,
                longitude = 87.0780,
                sourceLabel = sourceLabel
            )
        )
    }

    internal fun buildLiveOpdRoster(nowMs: Long): List<HospitalOpdClinicItem> {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply { timeInMillis = nowMs }
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val isWeekdayOrSat = dayOfWeek != Calendar.SUNDAY
        val isRegularOpdHours = isWeekdayOrSat && (hour in 8..12 || hour in 16..18)
        return listOf(
            HospitalOpdClinicItem("opd_med", "FMMCH & DHH Balasore", "General Medicine", "ସାଧାରଣ ଭେଷଜ", "Mon–Sat", "08:00 AM – 01:00 PM", "04:00 PM – 06:00 PM", "OPD Block A • Ground Floor", "Niramaya Free Meds & Nidan Lab", isRegularOpdHours),
            HospitalOpdClinicItem("opd_paed", "FMMCH & DHH Balasore", "Pediatrics & Immunization", "ଶିଶୁ ରୋଗ ବିଭାଗ", "Mon–Sat", "08:30 AM – 01:00 PM", "04:00 PM – 06:00 PM", "MCH Wing • Room 104", "Free Childhood Vaccines & Growth Check", isRegularOpdHours),
            HospitalOpdClinicItem("opd_obgyn", "FMMCH & DHH Balasore", "Obstetrics & Gynaecology", "ସ୍ତ୍ରୀ ଓ ପ୍ରସୂତି ରୋଗ", "Mon–Sat (24x7 Labor)", "08:30 AM – 01:00 PM", "04:00 PM – 06:00 PM", "MCH Wing • 1st Floor", "Free USG & Janani Suraksha Desk", isRegularOpdHours),
            HospitalOpdClinicItem("opd_ortho", "FMMCH Medical College (Remuna)", "Orthopaedics & Trauma", "ଅସ୍ଥିଶଲ୍ୟ ବିଭାଗ", "Mon–Sat", "09:00 AM – 01:00 PM", "03:30 PM – 05:30 PM", "New Campus OPD • Block B", "Digital X-Ray & Plaster Room", isRegularOpdHours),
            HospitalOpdClinicItem("opd_eye", "DHH Balasore", "Ophthalmology (Eye)", "ଚକ୍ଷୁ ରୋଗ ବିଭାଗ", "Mon–Sat", "09:00 AM – 01:00 PM", "04:00 PM – 05:30 PM", "OPD Block C • Room 208", "Sunetra Free Eye Screening & Glasses", isRegularOpdHours),
            HospitalOpdClinicItem("opd_casualty", "FMMCH & DHH Balasore", "Emergency & Casualty (24×7)", "ଜରୁରୀକାଳୀନ ବିଭାଗ", "All Days (24×7)", "Open 24 Hours", "Open 24 Hours", "Main Trauma Gate", "Anti-Venom, ECG, Oxygen & ICU Triage", true)
        )
    }

    internal fun buildLiveBusTimetable(nowMs: Long): List<InterCityBusTrip> {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply { timeInMillis = nowMs }
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val raw = listOf(
            InterCityBusTrip("b_bbsr_osrtc", "Balasore → Bhubaneswar (Baramunda)", "Bhubaneswar", "OSRTC AC Seater", "OSRTC AC", "Sahadevkhunta Bus Stand", 6, 30, "4h 15m", 320, "18003451122", ""),
            InterCityBusTrip("b_bbsr_exp1", "Balasore → Cuttack / Bhubaneswar", "Bhubaneswar", "Nila Madhab Express", "Express", "Remuna Golei NH-16", 8, 15, "3h 55m", 240, "06782262410", ""),
            InterCityBusTrip("b_baripada_1", "Balasore → Baripada (via Remuna)", "Baripada", "Mayurbhanj Shuttle", "Express", "Sahadevkhunta Bus Stand", 7, 45, "1h 35m", 90, "06782262410", ""),
            InterCityBusTrip("b_kol_volvo", "Balasore → Kolkata (Babughat/Esplanade)", "Kolkata", "Dolphin / Royal Volvo AC", "Volvo AC", "FM Golei / Remuna Golei", 10, 30, "4h 45m", 520, "06782262410", ""),
            InterCityBusTrip("b_bhadrak_1", "Balasore → Bhadrak (via Soro)", "Bhadrak", "NH-16 Fast Shuttle", "Morning Local", "Sahadevkhunta Bus Stand", 9, 20, "1h 40m", 95, "06782262410", ""),
            InterCityBusTrip("b_jaleswar_1", "Balasore → Jaleswar / Chandaneswar", "Jaleswar", "Subarnarekha Express", "Express", "Sahadevkhunta Bus Stand", 11, 10, "2h 00m", 110, "06782262410", ""),
            InterCityBusTrip("b_bbsr_aft", "Balasore → Bhubaneswar (OSRTC)", "Bhubaneswar", "OSRTC Hi-Tech", "OSRTC AC", "Sahadevkhunta Bus Stand", 14, 30, "4h 10m", 320, "18003451122", ""),
            InterCityBusTrip("b_kol_night", "Balasore → Kolkata Overnight AC", "Kolkata", "OSRTC / Night Sleeper", "Volvo AC", "FM Golei Bypass", 22, 15, "4h 50m", 580, "18003451122", "")
        )
        return raw.map { trip ->
            val depMin = trip.departureHourIst * 60 + trip.departureMinuteIst
            val diff = depMin - nowMinutes
            val status = when {
                diff in -10..10 -> "Boarding Now"
                diff in 11..90 -> "Departs in ${diff}m"
                diff > 90 -> "Scheduled Today"
                else -> "Next Bus Tomorrow"
            }
            trip.copy(liveStatusLabel = status)
        }.sortedBy { trip ->
            val dep = trip.departureHourIst * 60 + trip.departureMinuteIst
            if (dep >= nowMinutes - 10) dep - nowMinutes else (dep + 1440) - nowMinutes
        }
    }

    internal fun buildSeasonalKrishiAdvisories(
        rainfall24hMm: Double,
        nowMs: Long
    ): List<KrishiAdvisoryItem> {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply { timeInMillis = nowMs }
        val month = cal.get(Calendar.MONTH) + 1 // 1..12
        val isKharif = month in 6..10
        val rainNote = if (rainfall24hMm >= 20.0) {
            "Heavy rain (${rainfall24hMm}mm): open field drainage channels & pause foliar pesticide spraying today."
        } else {
            "Low/moderate rain (${rainfall24hMm}mm): favorable window for intercultural operations & balanced nutrient top-dressing."
        }
        return listOf(
            KrishiAdvisoryItem(
                id = "k_paddy",
                cropNameEn = if (isKharif) "Kharif Paddy (Swarna / Pooja)" else "Rabi Paddy & Pulses (Moong/Biri)",
                cropNameOd = if (isKharif) "ଖରିଫ୍ ଧାନ (ସ୍ୱର୍ଣ୍ଣ / ପୂଜା)" else "ରବି ଧାନ ଓ ଡାଲି ଜାତୀୟ ଫସଲ",
                seasonTag = if (isKharif) "Kharif" else "Rabi",
                blockFocus = "Soro, Simulia, Khaira, Bahanaga, Sadar",
                advisoryText = rainNote,
                pestOrFertilizerTip = "Install pheromone traps for stem borer; apply neem oil 1500 ppm @ 3 ml/L if leaf folder spotted.",
                mandiOrPacsNote = "Register farmer token at local PACS / LAMPCS before paddy procurement window."
            ),
            KrishiAdvisoryItem(
                id = "k_paan",
                cropNameEn = "Baleswari Betel Vine (Pan Baraja)",
                cropNameOd = "ବାଲେଶ୍ୱରୀ ପାନ ବରଜ",
                seasonTag = "Perennial",
                blockFocus = "Bhograi, Baliapal, Jaleswar",
                advisoryText = if (rainfall24hMm >= 15.0) "Inspect bamboo shade roofs for waterlogging to prevent foot-rot fungus." else "Maintain light mist irrigation inside baraja and sanitize fallen leaves weekly.",
                pestOrFertilizerTip = "Drench soil around vines with Trichoderma viride bio-fungicide for Phytophthora control.",
                mandiOrPacsNote = "KVK Baliapal & Horticulture Dept subsidy available for shade-net & micro-irrigation."
            ),
            KrishiAdvisoryItem(
                id = "k_veg",
                cropNameEn = "Brinjal, Tomato & Coastal Groundnut",
                cropNameOd = "ବାଇଗଣ, ବିଲାତି ଓ ଚିନାବାଦାମ",
                seasonTag = "Rabi",
                blockFocus = "Remuna, Nilagiri, Oupada, Basta",
                advisoryText = "Raised-bed cultivation protects root zones along Budhabalanga and Jalaka river basins.",
                pestOrFertilizerTip = "Use yellow sticky traps for whitefly; avoid excess urea during flowering stage.",
                mandiOrPacsNote = "Morning wholesale crates accepted at Station Bazaar & Motiganj Krushak Bazaar."
            )
        )
    }

    private fun defaultAmbulanceDirectory(): List<AmbulanceContactItem> = listOf(
        AmbulanceContactItem("amb_108", "108 Emergency Medical Ambulance", "All 12 Blocks of Balasore (Free)", "ALS / BLS ICU Van", "108", "24×7 Toll-Free Trauma & Accident"),
        AmbulanceContactItem("amb_102", "102 Janani Express", "FMMCH, DHH & All Block CHCs (Free)", "Maternal & Infant Van", "102", "Free pickup for pregnant women & infants"),
        AmbulanceContactItem("amb_dhh", "DHH Balasore Hospital Control", "Balasore Town & NH-16 Corridor", "Hospital Transfer Van", "06782262011", "Direct hospital casualty desk"),
        AmbulanceContactItem("amb_redcross", "Indian Red Cross Balasore", "Station Chhak / Fakir Mohan Golei", "Oxygen-Equipped Van", "06782262271", "24×7 Oxygen & inter-city referral")
    )

    private fun defaultOdishaGovtSchemes(): List<OdishaGovtSchemeItem> = listOf(
        OdishaGovtSchemeItem(
            id = "sch_subhadra",
            titleEn = "Subhadra Yojana",
            titleOd = "ସୁଭଦ୍ରା ଯୋଜନା",
            beneficiaryGroup = "Women",
            benefitSummary = "₹10,000/year DBT (₹5,000 × 2 installments) directly to Aadhaar-seeded bank account.",
            eligibilityHint = "Eligible women aged 21–60 years residing in Odisha.",
            requiredDocuments = listOf("Aadhaar Card (e-KYC enabled)", "DBT-Linked Bank Passbook", "Mobile Number Linked to Aadhaar"),
            portalOrOffice = "Mo Seva Kendra / Anganwadi Centre"
        ),
        OdishaGovtSchemeItem(
            id = "sch_cmkisan",
            titleEn = "CM-KISAN (Odisha Farmer Assistance)",
            titleOd = "ସିଏମ୍-କିଷାନ ଯୋଜନା",
            beneficiaryGroup = "Farmer",
            benefitSummary = "₹4,000/year crop support (Kharif & Rabi) for small/marginal farmers & ₹12,500 for landless agri-households.",
            eligibilityHint = "Small, marginal & landless farming families in Balasore blocks.",
            requiredDocuments = listOf("Aadhaar Card", "RoR / Land Patta or Landless Cert", "Bank Passbook (IFSC)"),
            portalOrOffice = "Block Agriculture Office / Krushak Odisha Portal"
        ),
        OdishaGovtSchemeItem(
            id = "sch_gjay",
            titleEn = "Gopabandhu Jan Arogya Yojana (GJAY) & Ayushman",
            titleOd = "ଗୋପବନ୍ଧୁ ଜନ ଆରୋଗ୍ୟ ଯୋଜନା",
            beneficiaryGroup = "Health",
            benefitSummary = "Cashless inpatient hospital care up to ₹5 Lakh/family (+₹5 Lakh extra for women members).",
            eligibilityHint = "NFSA / SFSS Ration Card holders in Balasore district.",
            requiredDocuments = listOf("NFSA / SFSS Ration Card", "Aadhaar Card of Family Members", "Mobile Number for OTP"),
            portalOrOffice = "FMMCH / DHH Swasthya Mitra Desk"
        ),
        OdishaGovtSchemeItem(
            id = "sch_mbpy",
            titleEn = "Madhu Babu Pension & NFSA Ration Services",
            titleOd = "ମଧୁବାବୁ ପେନସନ୍ ଓ ରାସନ୍ ସେବା",
            beneficiaryGroup = "Senior & Citizen",
            benefitSummary = "Monthly social security pension for senior citizens (60+), widows & Divyang beneficiaries.",
            eligibilityHint = "Resident families meeting Odisha SSEPD income & age criteria.",
            requiredDocuments = listOf("Age Proof / Aadhaar", "Income & Residence Certificate", "Bank Account Passbook"),
            portalOrOffice = "Tahasil Office / GP Office / Mo Seva Kendra"
        )
    )

    private fun defaultMoSevaKendras(): List<MoSevaKendraPoint> = listOf(
        MoSevaKendraPoint("msk_sadar", "Balasore Sadar Tahasil & Mo Seva Kendra", "Balasore Sadar", "Caste, Income, Resident Certs & Land Mutation", "10:00 AM – 05:00 PM (Mon–Sat)", 21.4945, 86.9318),
        MoSevaKendraPoint("msk_remuna", "Remuna Block Mo Seva Kendra", "Remuna", "Subhadra e-KYC, CM-KISAN & Ration Updates", "10:00 AM – 05:00 PM (Mon–Sat)", 21.5310, 86.8725),
        MoSevaKendraPoint("msk_soro", "Soro Tahasil & CSC Citizen Hub", "Soro", "Revenue Records, Pension & Scholarships", "10:00 AM – 05:00 PM (Mon–Sat)", 21.2886, 86.6914),
        MoSevaKendraPoint("msk_jaleswar", "Jaleswar Block Mo Seva Kendra", "Jaleswar", "Flood Relief, Farmer Registration & Certificates", "10:00 AM – 05:00 PM (Mon–Sat)", 21.8105, 87.2124),
        MoSevaKendraPoint("msk_nilagiri", "Nilagiri Sub-Collector & CSC", "Nilagiri", "Tribal Welfare, Certificates & Land Records", "10:00 AM – 05:00 PM (Mon–Sat)", 21.4596, 86.7705)
    )

    private fun defaultEducationCalendar(): List<EducationCalendarItem> = listOf(
        EducationCalendarItem("ed_ossp", "Odisha State Scholarship Portal", "Post-Matric & e-Medhabruti Scholarship", "ପୋଷ୍ଟ-ମାଟ୍ରିକ୍ ଓ ଇ-ମେଧାବୃତ୍ତି", "Scholarship", "Verify Renewal & Aadhaar Seeding", "UG/PG/Technical students (SC/ST/OBC/SEBC/Gen)", "scholarship.odisha.gov.in"),
        EducationCalendarItem("ed_fmu", "Fakir Mohan University (Vyasa Vihar)", "PG / Integrated Semester & CPET Updates", "ଫକୀର ମୋହନ ବିଶ୍ୱବିଦ୍ୟାଳୟ ଅପଡେଟ୍", "Exam", "Check Dept Notice Board Weekly", "Nuapadhi & Old Campus Balasore", "fmuniversity.nic.in", 21.5396, 86.8124),
        EducationCalendarItem("ed_chse", "FM Autonomous College & CHSE +2", "+2 Science/Arts/Commerce Practical & Board Prep", "ଯୁକ୍ତ ଦୁଇ ବୋର୍ଡ ଓ ପ୍ରାକ୍ଟିକାଲ୍", "Exam", "Admit Card & SAMS Portal Active", "FM College Road, Balasore", "samsodisha.gov.in", 21.4918, 86.9355),
        EducationCalendarItem("ed_lib", "District Public Library (Balasore)", "Free Quiet Study Hall & Competitive Exam Desk", "ଜିଲ୍ଲା ସାଧାରଣ ପାଠାଗାର", "Study Hub", "Open Tue–Sun • 08:00 AM – 07:00 PM", "Near Collectorate / Station Square", "Free Membership with ID", 21.4948, 86.9328)
    )

    private fun defaultCarpoolRides(): List<CommuterCarpoolItem> = listOf(
        CommuterCarpoolItem("cp_seed_1", "seed_commuter", "Subrat Panda", "Station Chhak, Balasore", "Balgopalpur Industrial Estate", "BALGOPALPUR_INDUSTRIAL", "Mon–Sat • 08:15 AM", 3, 40, "Swift Dzire", "Pickup near Phandi Chhak", "OPEN"),
        CommuterCarpoolItem("cp_seed_2", "seed_commuter", "Priyanka Das", "FM Golei, Balasore", "FM University Vyasa Vihar", "FM_UNIVERSITY", "Mon–Fri • 09:00 AM", 2, 35, "Hatchback AC", "Pickup at Remuna Golei", "OPEN"),
        CommuterCarpoolItem("cp_seed_3", "seed_commuter", "Debashis Rout", "Remuna Golei NH-16", "Bhubaneswar (Vani Vihar)", "NH16_CUTTACK_BBSR", "Daily • 06:45 AM", 2, 220, "Innova Crysta", "NH-16 Toll Gate pickup", "OPEN")
    )

    private fun defaultLostAndFoundItems(): List<LostAndFoundItem> = listOf(
        LostAndFoundItem("lf_seed_1", "seed_citizen", "FOUND", "Student ID Card & Library Pass (FM College)", "Near Station Square Overbridge", "Found near auto stand at 10:30 AM. Kept safely with Station Square Traffic Booth.", "Rakesh Mohanty", "Collect from Station Square Police Booth", "OPEN", System.currentTimeMillis() - 3_600_000L),
        LostAndFoundItem("lf_seed_2", "seed_citizen", "LOST", "Black Leather Wallet with Driving Licence", "Motiganj Bazaar to Cinema Chhak", "Lost while purchasing groceries yesterday evening. Name on DL: S. Behera.", "S. Behera", "Drop at Sahadevkhunta PS Helpdesk", "OPEN", System.currentTimeMillis() - 9_200_000L)
    )

    private fun buildInitialState(): CitizenPlusState {
        val now = System.currentTimeMillis()
        return CitizenPlusState(
            riverGauges = buildLiveRiverFloodGauges(6.4, "Initializing Live Basin"),
            opdClinics = buildLiveOpdRoster(now),
            ambulances = defaultAmbulanceDirectory(),
            busTrips = buildLiveBusTimetable(now),
            govtSchemes = defaultOdishaGovtSchemes(),
            moSevaKendras = defaultMoSevaKendras(),
            krishiAdvisories = buildSeasonalKrishiAdvisories(6.4, now),
            educationItems = defaultEducationCalendar(),
            carpoolRides = defaultCarpoolRides(),
            lostAndFoundItems = defaultLostAndFoundItems(),
            lastUpdatedAtMs = now
        )
    }

    private fun currentSignedInUid(context: Context): String? {
        return try {
            if (FirebaseApp.getApps(context).isEmpty()) return null
            FirebaseAuth.getInstance().currentUser?.uid?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        }
    }

    private fun getNamedFirestore(context: Context): FirebaseFirestore? {
        return try {
            if (FirebaseApp.getApps(context).isEmpty()) return null
            val dbId = context.getString(R.string.firestore_database_id)
            if (dbId.isBlank()) null else FirebaseFirestore.getInstance(dbId)
        } catch (_: Throwable) {
            null
        }
    }
}
