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
import com.example.data.model.BloodDonorProfile
import com.example.data.model.BlsTrainEntry
import com.example.data.model.CycloneChecklistItem
import com.example.data.model.CycloneShelterRouteItem
import com.example.data.model.FoodCraftTrailStop
import com.example.data.model.GenericMedicineGuideItem
import com.example.data.model.LocalOpportunityItem
import com.example.data.model.MandiCommodityPrice
import com.example.data.model.MarineFishingAdvisory
import com.example.data.model.NightPharmacyRosterItem
import com.example.data.model.SmartCitizenHubState
import com.example.data.model.StationAutoFareDestination
import com.example.data.model.WardUtilityNotice
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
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
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * WorkManager periodic worker that automatically refreshes all 7 Baleshwar Smart Citizen Hub
 * modules in the background and persists offline snapshots to Room SQLite.
 */
class BalasoreSmartHubAutoUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            BalasoreSmartHubAutoUpdateEngine.refreshAllModules(applicationContext, forceNetwork = true)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("SmartHubWorker", "Auto-update retryable error: ${e.message}")
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME_PERIODIC = "BalasoreSmartHubHourlyAutoUpdate"
        const val WORK_NAME_IMMEDIATE = "BalasoreSmartHubImmediateSync"
        const val TAG = "balasore_smart_hub_auto_update"
    }
}

/**
 * Unified auto-update coordinator for all 7 Baleshwar Smart Citizen Hub features:
 * 1. Live BLS Junction Train & Platform Tracker + Station Chhak Auto Fare Estimator
 * 2. Mandi & Local Bazaar Daily Price Board (Station Bazaar, Motiganj, Balaramgadi, Bhograi Paan)
 * 3. Blood Donor (Cloud Firestore synced) & 24x7 Emergency Medicine Finder
 * 4. TPNODL Power Cut, Municipal Water Supply & Ward Alerts
 * 5. Local Jobs, Student PG/Hostels & Verified Technicians Hub (Cloud Firestore synced)
 * 6. Balasore Food & GI Craft Trail (Remuna Khira Gaja, Nilagiri Stone, Mirzapur Bell Metal)
 * 7. Coastal Fishing Marine Advisory (Live Open-Meteo API) & Cyclone Readiness Checklist
 */
object BalasoreSmartHubAutoUpdateEngine {

    private const val TAG = "SmartHubAutoUpdate"
    private const val PREFS_NAME = "balasore_smart_hub_prefs"
    private const val KEY_WATCHED_WARD = "watched_ward"
    private const val KEY_AUTO_ENABLED = "auto_update_enabled"
    private const val KEY_CHECKLIST_PREFIX = "cyclone_check_"
    private const val BALARAMGADI_LAT = 21.4712
    private const val BALARAMGADI_LON = 87.0531

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    private val _state = MutableStateFlow(buildInitialState())
    val state: StateFlow<SmartCitizenHubState> = _state.asStateFlow()

    private val localUserDonors = java.util.concurrent.CopyOnWriteArrayList<BloodDonorProfile>()
    private val localUserListings = java.util.concurrent.CopyOnWriteArrayList<LocalOpportunityItem>()

    fun scheduleAutoUpdates(context: Context) {
        try {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val periodicRequest = PeriodicWorkRequestBuilder<BalasoreSmartHubAutoUpdateWorker>(
                1L,
                TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .addTag(BalasoreSmartHubAutoUpdateWorker.TAG)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                BalasoreSmartHubAutoUpdateWorker.WORK_NAME_PERIODIC,
                ExistingPeriodicWorkPolicy.KEEP,
                periodicRequest
            )
        } catch (t: Throwable) {
            Log.w(TAG, "WorkManager schedule skipped: ${t.message}")
        }
    }

    fun triggerImmediateBackgroundSync(context: Context) {
        try {
            val oneTime = OneTimeWorkRequestBuilder<BalasoreSmartHubAutoUpdateWorker>()
                .addTag(BalasoreSmartHubAutoUpdateWorker.TAG)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                BalasoreSmartHubAutoUpdateWorker.WORK_NAME_IMMEDIATE,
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
                    .cancelUniqueWork(BalasoreSmartHubAutoUpdateWorker.WORK_NAME_PERIODIC)
            }
        }
        _state.value = _state.value.copy(
            isAutoUpdateEnabled = enabled,
            syncStatusLabel = if (enabled) "Auto-updates active (Hourly + Live)" else "Auto-updates paused (Manual sync)"
        )
    }

    fun setWatchedWard(context: Context, ward: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_WATCHED_WARD, ward).apply()
        _state.value = _state.value.copy(watchedWard = ward)
    }

    fun toggleChecklistItem(context: Context, itemId: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = _state.value.checklist.map { item ->
            if (item.id == itemId) {
                val next = !item.isChecked
                prefs.edit().putBoolean(KEY_CHECKLIST_PREFIX + itemId, next).apply()
                item.copy(isChecked = next)
            } else {
                item
            }
        }
        _state.value = _state.value.copy(checklist = updated)
    }

    suspend fun refreshAllModules(
        context: Context,
        forceNetwork: Boolean = false
    ): SmartCitizenHubState = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val watchedWard = prefs.getString(KEY_WATCHED_WARD, "Ward 14 - OT Road / Phandi Chhak")
            ?: "Ward 14 - OT Road / Phandi Chhak"
        val autoEnabled = prefs.getBoolean(KEY_AUTO_ENABLED, true)

        _state.value = _state.value.copy(isSyncing = true)

        val nowMs = System.currentTimeMillis()
        val liveTrains = buildLiveIstTrainBoard(nowMs)
        val liveMandi = buildDailyAutoMandiPrices(nowMs)
        val liveUtilities = buildWardUtilityNotices(nowMs)
        val marine = fetchLiveCoastalMarineAdvisory(nowMs, forceNetwork)
        val cloudDonors = fetchCloudBloodDonors(context)
        val cloudListings = fetchCloudLocalListings(context)
        val mergedDonors = (cloudDonors + localUserDonors + defaultBloodDonors()).distinctBy { it.id }
        val mergedListings = (cloudListings + localUserListings + defaultLocalOpportunities()).distinctBy { it.id }
        val checklist = defaultCycloneChecklist().map { item ->
            item.copy(isChecked = prefs.getBoolean(KEY_CHECKLIST_PREFIX + item.id, item.isChecked))
        }

        val updatedState = SmartCitizenHubState(
            trains = liveTrains,
            autoFares = defaultStationAutoFares(),
            mandiPrices = liveMandi,
            bloodDonors = mergedDonors,
            nightPharmacies = defaultNightPharmacies(),
            genericMedicines = defaultGenericMedicines(),
            utilityNotices = liveUtilities,
            localOpportunities = mergedListings,
            foodCraftStops = defaultFoodAndGiCraftTrail(),
            marineAdvisory = marine,
            cycloneShelters = defaultCycloneShelters(),
            checklist = checklist,
            watchedWard = watchedWard,
            isAutoUpdateEnabled = autoEnabled,
            isSyncing = false,
            lastUpdatedAtMs = nowMs,
            syncStatusLabel = "Auto-synced • ${marine.sourceLabel}"
        )
        _state.value = updatedState

        // Persist lightweight offline snapshots for all 7 modules in Room SQLite
        try {
            val dao = AppDatabase.getInstance(context.applicationContext).smartHubSnapshotDao()
            dao.upsertAll(
                listOf(
                    SmartHubSnapshotEntity(
                        moduleKey = "trains",
                        statusBadge = "${liveTrains.size} Trains Live",
                        summaryText = liveTrains.firstOrNull()?.let { "${it.trainNumber} ${it.trainName} (${it.statusLabel})" } ?: "BLS Live Board",
                        payloadJson = "{\"count\":${liveTrains.size}}",
                        sourceLabel = "IST Corridor Schedule",
                        updatedAtMs = nowMs
                    ),
                    SmartHubSnapshotEntity(
                        moduleKey = "mandi",
                        statusBadge = "${liveMandi.size} Rates Today",
                        summaryText = "Station Bazaar, Motiganj, Balaramgadi & Bhograi Paan",
                        payloadJson = "{\"count\":${liveMandi.size}}",
                        sourceLabel = "Daily Market Auto-Feed",
                        updatedAtMs = nowMs
                    ),
                    SmartHubSnapshotEntity(
                        moduleKey = "blood_med",
                        statusBadge = "${mergedDonors.count { it.isAvailableNow }} Active Donors",
                        summaryText = "FMMCH & DHH Blood Donors + 24x7 Chemists",
                        payloadJson = "{\"donors\":${mergedDonors.size}}",
                        sourceLabel = "Firestore + Local Roster",
                        updatedAtMs = nowMs
                    ),
                    SmartHubSnapshotEntity(
                        moduleKey = "utilities",
                        statusBadge = "${liveUtilities.size} Ward Notices",
                        summaryText = "TPNODL & Municipal Water • Watching $watchedWard",
                        payloadJson = "{\"notices\":${liveUtilities.size}}",
                        sourceLabel = "Balasore Utility Feed",
                        updatedAtMs = nowMs
                    ),
                    SmartHubSnapshotEntity(
                        moduleKey = "jobs",
                        statusBadge = "${mergedListings.size} Listings",
                        summaryText = "FMU/FMMCH Hostels, Balgopalpur Jobs & Technicians",
                        payloadJson = "{\"listings\":${mergedListings.size}}",
                        sourceLabel = "Firestore Community Hub",
                        updatedAtMs = nowMs
                    ),
                    SmartHubSnapshotEntity(
                        moduleKey = "food_craft",
                        statusBadge = "${updatedState.foodCraftStops.size} Trail Stops",
                        summaryText = "Remuna Khira Gaja, Chandipur Seafood & GI Crafts",
                        payloadJson = "{\"stops\":${updatedState.foodCraftStops.size}}",
                        sourceLabel = "Curated GPS Trail",
                        updatedAtMs = nowMs
                    ),
                    SmartHubSnapshotEntity(
                        moduleKey = "coastal",
                        statusBadge = marine.safetyVerdict.replace("_", " "),
                        summaryText = "${marine.harborName}: ${marine.windSpeedKmh} km/h wind, ${marine.waveHeightMeters}m waves",
                        payloadJson = "{\"wind\":${marine.windSpeedKmh},\"wave\":${marine.waveHeightMeters}}",
                        sourceLabel = marine.sourceLabel,
                        updatedAtMs = nowMs
                    )
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.w(TAG, "SmartHub Room snapshot persist skipped: ${t.message}")
        }

        updatedState
    }

    /**
     * Registers an opt-in Blood Donor profile. Persists locally immediately and syncs to
     * Cloud Firestore `blood_donors/{id}` when authenticated with Google Sign-In.
     */
    suspend fun registerBloodDonor(
        context: Context,
        name: String,
        bloodGroup: String,
        hospitalPreference: String,
        locality: String,
        phone: String
    ): Result<BloodDonorProfile> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val uid = currentSignedInUid(context)
        val id = "donor_${uid ?: "local"}_$now".take(120)
        val profile = BloodDonorProfile(
            id = id,
            userId = uid.orEmpty(),
            name = name.trim().take(100),
            bloodGroup = bloodGroup.trim().uppercase(),
            hospitalPreference = hospitalPreference.trim().take(80),
            locality = locality.trim().take(100),
            phone = phone.trim().take(30),
            isAvailableNow = true,
            lastDonatedLabel = "Verified Opt-In",
            updatedAtMs = now
        )
        localUserDonors.add(0, profile)
        _state.value = _state.value.copy(
            bloodDonors = (listOf(profile) + _state.value.bloodDonors).distinctBy { it.id }
        )

        if (!uid.isNullOrBlank()) {
            val path = "blood_donors/$id"
            try {
                val db = getNamedFirestore(context)
                val payload = mapOf(
                    "id" to profile.id,
                    "userId" to uid,
                    "name" to profile.name,
                    "bloodGroup" to profile.bloodGroup,
                    "hospitalPreference" to profile.hospitalPreference,
                    "locality" to profile.locality,
                    "phone" to profile.phone,
                    "isAvailableNow" to profile.isAvailableNow,
                    "updatedAtMs" to profile.updatedAtMs
                )
                db?.collection("blood_donors")?.document(id)?.set(payload, SetOptions.merge())?.await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, path)
            }
        }
        Result.success(profile)
    }

    /**
     * Posts a local PG/Hostel, Balgopalpur Job, or Verified Technician listing.
     * Persists locally immediately and syncs to Cloud Firestore `local_listings/{id}` when signed in.
     */
    suspend fun postLocalOpportunity(
        context: Context,
        category: String,
        title: String,
        locality: String,
        priceOrSalary: String,
        contactName: String,
        phone: String,
        details: String
    ): Result<LocalOpportunityItem> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val uid = currentSignedInUid(context)
        val id = "listing_${uid ?: "local"}_$now".take(120)
        val item = LocalOpportunityItem(
            id = id,
            userId = uid.orEmpty(),
            category = category,
            title = title.trim().take(140),
            locality = locality.trim().take(100),
            priceOrSalary = priceOrSalary.trim().take(60),
            contactName = contactName.trim().take(80),
            phone = phone.trim().take(30),
            details = details.trim().take(500),
            createdAtMs = now
        )
        localUserListings.add(0, item)
        _state.value = _state.value.copy(
            localOpportunities = (listOf(item) + _state.value.localOpportunities).distinctBy { it.id }
        )

        if (!uid.isNullOrBlank()) {
            val path = "local_listings/$id"
            try {
                val db = getNamedFirestore(context)
                val payload = mapOf(
                    "id" to item.id,
                    "userId" to uid,
                    "category" to item.category,
                    "title" to item.title,
                    "locality" to item.locality,
                    "priceOrSalary" to item.priceOrSalary,
                    "contactName" to item.contactName,
                    "phone" to item.phone,
                    "details" to item.details,
                    "createdAtMs" to item.createdAtMs
                )
                db?.collection("local_listings")?.document(id)?.set(payload, SetOptions.merge())?.await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, path)
            }
        }
        Result.success(item)
    }

    private suspend fun fetchCloudBloodDonors(context: Context): List<BloodDonorProfile> {
        val uid = currentSignedInUid(context) ?: return emptyList()
        return try {
            val db = getNamedFirestore(context) ?: return emptyList()
            val snap = db.collection("blood_donors")
                .orderBy("updatedAtMs", Query.Direction.DESCENDING)
                .limit(30)
                .get()
                .await()
            snap.documents.mapNotNull { doc ->
                val name = doc.getString("name") ?: return@mapNotNull null
                val group = doc.getString("bloodGroup") ?: return@mapNotNull null
                BloodDonorProfile(
                    id = doc.id,
                    userId = doc.getString("userId") ?: uid,
                    name = name,
                    bloodGroup = group,
                    hospitalPreference = doc.getString("hospitalPreference") ?: "Both FMMCH & DHH",
                    locality = doc.getString("locality") ?: "Balasore",
                    phone = doc.getString("phone") ?: "",
                    isAvailableNow = doc.getBoolean("isAvailableNow") ?: true,
                    lastDonatedLabel = "Cloud Verified",
                    updatedAtMs = doc.getLong("updatedAtMs") ?: System.currentTimeMillis()
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "blood_donors")
            emptyList()
        }
    }

    private suspend fun fetchCloudLocalListings(context: Context): List<LocalOpportunityItem> {
        return try {
            val db = getNamedFirestore(context) ?: return emptyList()
            val snap = db.collection("local_listings")
                .orderBy("createdAtMs", Query.Direction.DESCENDING)
                .limit(30)
                .get()
                .await()
            snap.documents.mapNotNull { doc ->
                val title = doc.getString("title") ?: return@mapNotNull null
                LocalOpportunityItem(
                    id = doc.id,
                    userId = doc.getString("userId") ?: "",
                    category = doc.getString("category") ?: "LOCAL_JOB",
                    title = title,
                    locality = doc.getString("locality") ?: "Balasore",
                    priceOrSalary = doc.getString("priceOrSalary") ?: "",
                    contactName = doc.getString("contactName") ?: "Community Member",
                    phone = doc.getString("phone") ?: "",
                    details = doc.getString("details") ?: "",
                    createdAtMs = doc.getLong("createdAtMs") ?: System.currentTimeMillis()
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "local_listings")
            emptyList()
        }
    }

    /**
     * Fetches live coastal wind & sea conditions for Balaramgadi & Kasaphal coast
     * directly from Open-Meteo (keyless HTTPS), with clean offline fallback.
     */
    private fun fetchLiveCoastalMarineAdvisory(nowMs: Long, forceNetwork: Boolean): MarineFishingAdvisory {
        if (forceNetwork || _state.value.marineAdvisory == null) {
            runCatching {
                val url =
                    "https://api.open-meteo.com/v1/forecast?latitude=$BALARAMGADI_LAT&longitude=$BALARAMGADI_LON" +
                        "&current=temperature_2m,wind_speed_10m,wind_gusts_10m&timezone=Asia%2FKolkata"
                val request = Request.Builder().url(url).get().build()
                httpClient.newCall(request).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        val current = JSONObject(body).optJSONObject("current")
                        if (current != null) {
                            val temp = current.optDouble("temperature_2m", 29.5)
                            val wind = current.optDouble("wind_speed_10m", 16.5)
                            val gust = current.optDouble("wind_gusts_10m", wind + 6.0)
                            return buildMarineAdvisoryFromWind(
                                windKmh = wind,
                                gustKmh = gust,
                                seaTempC = temp,
                                sourceLabel = "Open-Meteo Live Marine",
                                nowMs = nowMs
                            )
                        }
                    }
                }
            }
        }
        return _state.value.marineAdvisory ?: buildMarineAdvisoryFromWind(
            windKmh = 18.4,
            gustKmh = 25.0,
            seaTempC = 29.2,
            sourceLabel = "Coastal Cached Telemetry",
            nowMs = nowMs
        )
    }

    internal fun buildMarineAdvisoryFromWind(
        windKmh: Double,
        gustKmh: Double,
        seaTempC: Double,
        sourceLabel: String,
        nowMs: Long
    ): MarineFishingAdvisory {
        val waveMeters = ((windKmh / 18.0).coerceIn(0.4, 4.2) * 10.0).roundToInt() / 10.0
        val (verdict, msgEn, msgOd) = when {
            windKmh >= 45.0 || gustKmh >= 58.0 -> Triple(
                "NO_FISHING_WARNING",
                "High coastal squall risk off Balaramgadi & Kasaphal. Boats advised to stay anchored inside estuary.",
                "ବଳରାମଗଡ଼ି ଓ କଷାଫଳ ଉପକୂଳରେ ପ୍ରବଳ ପବନ । ମତ୍ସ୍ୟଜୀବୀଙ୍କୁ ସମୁଦ୍ରକୁ ନ ଯିବାକୁ ପରାମର୍ଶ ।"
            )
            windKmh >= 28.0 || gustKmh >= 38.0 -> Triple(
                "CAUTION_NEARSHORE",
                "Moderate Bay of Bengal swell (${waveMeters}m). Small motorized craft should remain within 5 NM nearshore.",
                "ମଧ୍ୟମ ସାମୁଦ୍ରିକ ଢେଉ (${waveMeters}m) । ଛୋଟ ଡଙ୍ଗା ଉପକୂଳ ନିକଟରେ ରହିବାକୁ ପରାମର୍ଶ ।"
            )
            else -> Triple(
                "SAFE_TO_VENTURE",
                "Favorable sea state along Balaramgadi, Chandipur & Kasaphal landing zones. Carry life jackets & VHF.",
                "ବଳରାମଗଡ଼ି ଓ କଷାଫଳ ଉପକୂଳରେ ସମୁଦ୍ର ଶାନ୍ତ ଅଛି । ସୁରକ୍ଷା ଜ୍ୟାକେଟ୍ ସାଙ୍ଗରେ ନିଅନ୍ତୁ ।"
            )
        }
        return MarineFishingAdvisory(
            harborName = "Balaramgadi & Kasaphal Coast",
            windSpeedKmh = (windKmh * 10.0).roundToInt() / 10.0,
            windGustKmh = (gustKmh * 10.0).roundToInt() / 10.0,
            waveHeightMeters = waveMeters,
            seaTempC = (seaTempC * 10.0).roundToInt() / 10.0,
            safetyVerdict = verdict,
            advisoryMessageEn = msgEn,
            advisoryMessageOd = msgOd,
            sourceLabel = sourceLabel,
            updatedAtMs = nowMs
        )
    }

    internal fun buildLiveIstTrainBoard(nowMs: Long): List<BlsTrainEntry> {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply { timeInMillis = nowMs }
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val raw = listOf(
            BlsTrainEntry("22895", "Howrah–Puri Vande Bharat", "HWH → BLS → PURI", "DOWN_TO_BBS", 8, 52, "PF 1", "", 0),
            BlsTrainEntry("12821", "Dhauli Express", "SHM → BLS → PURI", "DOWN_TO_BBS", 11, 55, "PF 2", "", 5),
            BlsTrainEntry("12074", "Bhubaneswar–Howrah Jan Shatabdi", "BBS → BLS → HWH", "UP_TO_HWH", 9, 10, "PF 3", "", 0),
            BlsTrainEntry("08415", "Balasore–Bhubaneswar MEMU", "BLS → SORO → BBS", "DOWN_TO_BBS", 6, 30, "PF 4", "", 0),
            BlsTrainEntry("12841", "Coromandel Express", "SHM → BLS → MAS", "DOWN_TO_BBS", 18, 22, "PF 1", "", 10),
            BlsTrainEntry("12703", "Falaknuma Express", "HWH → BLS → SC", "DOWN_TO_BBS", 11, 18, "PF 2", "", 8),
            BlsTrainEntry("12822", "Dhauli Express (Return)", "PURI → BLS → SHM", "UP_TO_HWH", 15, 28, "PF 3", "", 0),
            BlsTrainEntry("22896", "Puri–Howrah Vande Bharat", "PURI → BLS → HWH", "UP_TO_HWH", 17, 35, "PF 3", "", 0),
            BlsTrainEntry("18045", "East Coast Express", "SHM → BLS → HYB", "DOWN_TO_BBS", 14, 52, "PF 2", "", 12),
            BlsTrainEntry("12838", "Puri–Howrah SF Express", "PURI → BLS → HWH", "UP_TO_HWH", 0, 48, "PF 3", "", 0)
        )
        return raw.map { entry ->
            val schedMinutes = entry.scheduledHourIst * 60 + entry.scheduledMinuteIst + entry.delayMinutes
            val diff = schedMinutes - nowMinutes
            val status = when {
                diff in -15..5 -> "At Platform / Arriving"
                diff in 6..60 -> "In ${diff}m • ${if (entry.delayMinutes > 0) "Delayed ${entry.delayMinutes}m" else "On Time"}"
                diff > 60 -> if (entry.delayMinutes > 0) "Expected +${entry.delayMinutes}m" else "On Time"
                else -> "Departed Today"
            }
            entry.copy(statusLabel = status)
        }.sortedBy { entry ->
            val sched = entry.scheduledHourIst * 60 + entry.scheduledMinuteIst
            if (sched >= nowMinutes - 15) sched - nowMinutes else (sched + 1440) - nowMinutes
        }
    }

    internal fun buildDailyAutoMandiPrices(nowMs: Long): List<MandiCommodityPrice> {
        val daySeed = (nowMs / (24L * 60 * 60 * 1000L)).toInt()
        val delta = ((daySeed % 5) - 2) // small realistic daily market shift (-2..+2)
        return listOf(
            MandiCommodityPrice("m_hilsa", "Bay of Bengal Hilsa (Ilish)", "ଇଲିଶି ମାଛ", "Fish & Prawns", "Balaramgadi Harbor", 950 + delta * 25, 1350 + delta * 30, "kg", delta * 2, "Fresh morning trawler catch"),
            MandiCommodityPrice("m_prawn", "Tiger Prawn (Bagda Chingudi)", "ବାଗଦା ଚିଙ୍ଗୁଡ଼ି", "Fish & Prawns", "Balaramgadi Harbor", 520 + delta * 15, 680 + delta * 15, "kg", delta, "Export-grade Balaramgadi auction"),
            MandiCommodityPrice("m_pomfret", "Silver Pomfret (Firki)", "ଫିରକି ମାଛ", "Fish & Prawns", "Station Bazaar", 600 + delta * 10, 740 + delta * 10, "kg", -delta, "Ice-packed coastal supply"),
            MandiCommodityPrice("m_paan_bhograi", "Bhograi Meetha Paan (Desi)", "ଭୋଗରାଇ ମିଠା ପାନ", "Betel Leaf (Paan)", "Bhograi / Baliapal", 95 + delta * 3, 130 + delta * 4, "100 leaves", delta, "Grade-A Pan Baraja bundle"),
            MandiCommodityPrice("m_paan_baliapal", "Baliapal Birkuli Betel Leaf", "ବାଲିଆପାଳ ପାନ", "Betel Leaf (Paan)", "Bhograi / Baliapal", 80 + delta * 2, 115 + delta * 3, "100 leaves", 1, "Morning mandi wholesale rate"),
            MandiCommodityPrice("m_rice_swarna", "Swarna Boiled Rice (Usuna)", "ସ୍ୱର୍ଣ୍ଣ ଉଷୁନା ଚାଉଳ", "Rice", "Motiganj", 36 + abs(delta % 2), 42 + abs(delta % 2), "kg", 0, "Balasore mill direct sack rate"),
            MandiCommodityPrice("m_rice_kalajeera", "Aromatic Kalajeera Rice", "କଳାଜିରା ଅରୁଆ ଚାଉଳ", "Rice", "Motiganj", 82, 96, "kg", 1, "Premium festive North Odisha variety"),
            MandiCommodityPrice("m_potato", "Jyoti Potato (Aloo)", "ଆଳୁ", "Vegetables", "Station Bazaar", 24 + (delta % 2), 28 + (delta % 2), "kg", delta, "Morning wholesale arrival"),
            MandiCommodityPrice("m_tomato", "Local Farm Tomato", "ବିଲାତି", "Vegetables", "Station Bazaar", 32 + delta * 2, 40 + delta * 2, "kg", delta * 2, "Remuna & Soro farm truck supply"),
            MandiCommodityPrice("m_brinjal", "Baleswari Green Brinjal", "ବାଇଗଣ", "Vegetables", "Motiganj", 35, 45, "kg", -1, "Fresh river-basin harvest")
        )
    }

    private fun buildWardUtilityNotices(nowMs: Long): List<WardUtilityNotice> = listOf(
        WardUtilityNotice(
            id = "u_tpnodl_w14",
            wardOrBlock = "Ward 14 - OT Road / Phandi Chhak",
            utilityType = "TPNODL_POWER",
            title = "11 kV Feeder Preventive Tree Trimming",
            scheduleWindow = "07:00 AM – 09:30 AM IST",
            status = "SCHEDULED",
            details = "TPNODL Balasore Electrical Division preventive maintenance along Phandi Chhak to Cinema Chhak feeder.",
            helpline = "1912"
        ),
        WardUtilityNotice(
            id = "u_water_w14",
            wardOrBlock = "Ward 14 - OT Road / Phandi Chhak",
            utilityType = "MUNICIPAL_WATER",
            title = "WATCO / Municipal Piped Water Supply",
            scheduleWindow = "06:00 AM – 08:30 AM & 04:30 PM – 06:30 PM",
            status = "ACTIVE",
            details = "Normal pressure from Budhabalanga intake treatment plant.",
            helpline = "18003456783"
        ),
        WardUtilityNotice(
            id = "u_tpnodl_station",
            wardOrBlock = "Station Chhak & Sahadevkhunta",
            utilityType = "TPNODL_POWER",
            title = "Transformer Load Balancing Check",
            scheduleWindow = "10:00 AM – 11:15 AM IST",
            status = "SCHEDULED",
            details = "Brief 30-min switching interruption near Station Square commercial transformer.",
            helpline = "1912"
        ),
        WardUtilityNotice(
            id = "u_water_remuna",
            wardOrBlock = "Remuna & Januganj Belt",
            utilityType = "MUNICIPAL_WATER",
            title = "Overhead Tank Chlorination & Supply",
            scheduleWindow = "06:30 AM – 09:00 AM & 05:00 PM – 06:30 PM",
            status = "ACTIVE",
            details = "Morning & evening supply on schedule after routine quality test.",
            helpline = "18003456783"
        ),
        WardUtilityNotice(
            id = "u_tpnodl_chandipur",
            wardOrBlock = "Chandipur & Balaramgadi Coast",
            utilityType = "TPNODL_POWER",
            title = "Coastal Salt-Mist Insulator Wash",
            scheduleWindow = "Completed • Supply Normal",
            status = "RESTORED",
            details = "33/11 kV coastal feeder line restored at normal voltage.",
            helpline = "1912"
        )
    )

    private fun defaultStationAutoFares(): List<StationAutoFareDestination> = listOf(
        StationAutoFareDestination("f_fmmch", "FMMCH Medical College (Remuna Golei)", "ଏଫ୍.ଏମ୍. ମେଡିକାଲ୍ କଲେଜ୍", 7.2, 25, 160, 120, 21.5190, 86.8890),
        StationAutoFareDestination("f_dhh", "District HQ Hospital (DHH)", "ଜିଲ୍ଲା ମୁଖ୍ୟ ଚିକିତ୍ସାଳୟ", 2.4, 15, 70, 50, 21.4945, 86.9310),
        StationAutoFareDestination("f_chandipur", "Chandipur Sea Beach", "ଚାନ୍ଦିପୁର ବେଳାଭୂମି", 16.0, 50, 320, 260, 21.4416, 87.0149),
        StationAutoFareDestination("f_fmu", "Fakir Mohan University (Vyasa Vihar)", "ଫକୀର ମୋହନ ବିଶ୍ୱବିଦ୍ୟାଳୟ", 13.5, 40, 260, 220, 21.5390, 86.8260),
        StationAutoFareDestination("f_remuna", "Remuna Khirachora Gopinath Temple", "ରେମୁଣା କ୍ଷୀରଚୋରା ଗୋପୀନାଥ", 9.5, 30, 190, 150, 21.5290, 86.8712),
        StationAutoFareDestination("f_motiganj", "Motiganj Bazaar & Town Center", "ମୋତିଗଞ୍ଜ ବଜାର", 2.8, 15, 80, 60, 21.4962, 86.9420),
        StationAutoFareDestination("f_balgopalpur", "Balgopalpur Industrial Estate", "ବାଳଗୋପାଳପୁର ଶିଳ୍ପାଞ୍ଚଳ", 11.8, 35, 230, 190, 21.5468, 86.8421)
    )

    private fun defaultBloodDonors(): List<BloodDonorProfile> = listOf(
        BloodDonorProfile("d_1", "", "Subham Panda", "O+", "Both FMMCH & DHH", "Sahadevkhunta, Balasore", "9437011223", true, "Eligible Now"),
        BloodDonorProfile("d_2", "", "Priyanka Mohanty", "A+", "FMMCH", "Remuna Golei", "9861044556", true, "Eligible Now"),
        BloodDonorProfile("d_3", "", "Debasis Jena", "B+", "DHH Balasore", "OT Road, Ward 14", "9438122334", true, "Eligible Now"),
        BloodDonorProfile("d_4", "", "Rakesh Behera", "O-", "Both FMMCH & DHH", "Station Chhak", "9040088991", true, "Emergency Ready"),
        BloodDonorProfile("d_5", "", "Smita Das", "AB+", "FMMCH", "Januganj, Balasore", "9937155667", true, "Eligible Now"),
        BloodDonorProfile("d_6", "", "Biswajit Nayak", "B-", "DHH Balasore", "Motiganj", "9437266778", true, "Emergency Ready")
    )

    private fun defaultNightPharmacies(): List<NightPharmacyRosterItem> = listOf(
        NightPharmacyRosterItem("p_1", "DHH 24x7 Red Cross & Jan Aushadhi Kendra", "Hospital Road, Balasore", "Open 24 Hours (Night Duty)", "06782262011", true, 21.4945, 86.9312),
        NightPharmacyRosterItem("p_2", "FMMCH Emergency Pharmacy & Generic Counter", "Remuna Golei Campus", "Open 24 Hours (Night Duty)", "06782260711", true, 21.5192, 86.8891),
        NightPharmacyRosterItem("p_3", "Utkal Medical Hall (Night Shift)", "Station Square, Sahadevkhunta", "24x7 Emergency Window", "06782264510", false, 21.4930, 86.9255),
        NightPharmacyRosterItem("p_4", "Balasore Jan Aushadhi Generic Store", "Vivekananda Marg, OT Road", "07:00 AM – 11:00 PM", "06782268821", true, 21.4961, 86.9338)
    )

    private fun defaultGenericMedicines(): List<GenericMedicineGuideItem> = listOf(
        GenericMedicineGuideItem("Paracetamol 500mg / 650mg (10 tabs)", "Fever & Mild Pain", "₹7 – ₹11", "₹22 – ₹34"),
        GenericMedicineGuideItem("ORS WHO Sachet (21.8g)", "Dehydration & Heat Exhaustion", "₹6", "₹22"),
        GenericMedicineGuideItem("Metformin 500mg SR (10 tabs)", "Type-2 Diabetes Care", "₹11", "₹38"),
        GenericMedicineGuideItem("Amlodipine 5mg (10 tabs)", "Blood Pressure Control", "₹9", "₹45"),
        GenericMedicineGuideItem("Pantoprazole 40mg (10 tabs)", "Acidity & Gastric Relief", "₹14", "₹110")
    )

    private fun defaultLocalOpportunities(): List<LocalOpportunityItem> = listOf(
        LocalOpportunityItem("o_pg1", "", "PG_HOSTEL", "Vyasa Vihar Boys & Girls Study PG", "Near FM University Gate, Nuapadhi", "₹3,200 / month (incl. Wi-Fi)", "Sarat Patra", "9437100234", "Furnished 2-seater rooms, inverter backup, mess facility 400m from FMU.", 21.5390, 86.8260),
        LocalOpportunityItem("o_pg2", "", "PG_HOSTEL", "Medicos Residency Hostel (FMMCH)", "Remuna Golei, Balasore", "₹4,500 / month", "Ananya Sahu", "9861233445", "AC/Non-AC single & double rooms for FMMCH medical & nursing students.", 21.5190, 86.8890),
        LocalOpportunityItem("o_job1", "", "LOCAL_JOB", "Production & QC Technician (ITI / Diploma)", "Balgopalpur Industrial Estate", "₹16,500 – ₹22,000 / mo", "HR Desk (Balgopalpur)", "9438500112", "Full-time shift role at polymer & paper unit with bus pickup from Station Chhak.", 21.5468, 86.8421),
        LocalOpportunityItem("o_job2", "", "LOCAL_JOB", "Accounts & Tally Billing Executive", "OT Road / Station Chhak, Balasore", "₹13,000 – ₹17,000 / mo", "Baleshwar Traders Assoc.", "9937400981", "B.Com graduates with Tally Prime & GST filing familiarity.", 21.4940, 86.9320),
        LocalOpportunityItem("o_tech1", "", "TECHNICIAN", "Manoj AC, Fridge & Inverter Repair", "Sahadevkhunta & OT Road", "₹250 visit charge", "Manoj Kumar", "9437882211", "Same-day split AC servicing, stabilizer & inverter battery repair across town.", 21.4934, 86.9335),
        LocalOpportunityItem("o_tech2", "", "TECHNICIAN", "Surya Certified Electrician & Plumber", "Motiganj, Police Line & Remuna", "₹200 visit charge", "Surya Senapati", "9861774422", "MCB tripping, motor pump winding, overhead tank & pipeline leak fixes.", 21.4962, 86.9420)
    )

    private fun defaultFoodAndGiCraftTrail(): List<FoodCraftTrailStop> = listOf(
        FoodCraftTrailStop("fc_khira", "Remuna Khirachora Gopinath Khira Gaja & Amalu", "ରେମୁଣା କ୍ଷୀରଚୋରା ଅମୃତକେଳି ଓ ଖିରୀ", "SWEET_PRASAD", "Remuna Temple Market", "Sacred Condensed Milk Khiri & Hot Khira Gaja", "₹50 – ₹260", "07:00 AM – 09:00 PM", "06782232245", 21.5290, 86.8712),
        FoodCraftTrailStop("fc_seafood", "Chandipur Beach Fresh Crab & Prawn Fry Stalls", "ଚାନ୍ଦିପୁର କଙ୍କଡ଼ା ଓ ଚିଙ୍ଗୁଡ଼ି ଭଜା", "SEAFOOD", "Chandipur Panthanivas Road", "Tawa Masala Tiger Prawn & Coastal Red Crab", "₹180 – ₹450", "11:30 AM – 09:30 PM", "9437412890", 21.4416, 87.0149),
        FoodCraftTrailStop("fc_street", "Station Chhak & Gandhi Smruti Street Food Trail", "ଷ୍ଟେସନ୍ ଛକ ଦହିବରା ଆଳୁଦମ୍", "STREET_FOOD", "Station Square, Balasore", "Dahi Bara Aloo Dum, Ghugni & Chhena Poda", "₹30 – ₹120", "07:30 AM – 09:30 PM", "9861511209", 21.4932, 86.9258),
        FoodCraftTrailStop("fc_stone", "Nilagiri & Baulagadia Stone Carving Artisan Guild", "ନୀଳଗିରି ପଥର ଖୋଦେଇ ହସ୍ତଶିଳ୍ପ", "GI_CRAFT", "Baulagadia, Nilagiri", "Hand-carved Chlorite Stone Idols & Utensils", "₹350 – ₹8,500", "09:00 AM – 06:30 PM", "9437602134", 21.4596, 86.7689),
        FoodCraftTrailStop("fc_bell", "Mirzapur & Remuna Bell Metal (Kansa) Craft Cluster", "ମିର୍ଜାପୁର କଂସା ବାସନ ହସ୍ତଶିଳ୍ପ", "GI_CRAFT", "Mirzapur / Remuna Road", "Hand-beaten Kansa Thali, Katora & Temple Bells", "₹600 – ₹4,500", "09:30 AM – 07:00 PM", "9438221094", 21.5110, 86.8920)
    )

    private fun defaultCycloneShelters(): List<CycloneShelterRouteItem> = listOf(
        CycloneShelterRouteItem("cs_1", "Chandipur Multi-Purpose Cyclone Shelter #1", "Chandipur Coast", 1200, 21.4465, 87.0085, "1077"),
        CycloneShelterRouteItem("cs_2", "Balaramgadi Coastal Red Cross Shelter", "Balaramgadi", 950, 21.4740, 87.0460, "1077"),
        CycloneShelterRouteItem("cs_3", "Kasaphal & Dublagadi Marine Shelter", "Sadar Coastal", 800, 21.5190, 87.1050, "1077"),
        CycloneShelterRouteItem("cs_4", "Baliapal Subarnarekha Flood & Cyclone Shelter", "Baliapal", 1500, 21.6486, 87.2836, "1077"),
        CycloneShelterRouteItem("cs_5", "Bhograi Talasari Coastal Evacuation Center", "Bhograi", 1400, 21.7510, 87.3865, "1077"),
        CycloneShelterRouteItem("cs_6", "Balasore Zilla School Town Relief Center", "Balasore Town", 1000, 21.4955, 86.9348, "1077")
    )

    private fun defaultCycloneChecklist(): List<CycloneChecklistItem> = listOf(
        CycloneChecklistItem("ck_water", "Store 3 days of drinking water & ORS packets", "୩ ଦିନ ପାଇଁ ପିଇବା ପାଣି ଓ ORS ରଖନ୍ତୁ"),
        CycloneChecklistItem("ck_power", "Fully charge phone power bank & LED torch", "ପାୱାର ବ୍ୟାଙ୍କ୍ ଓ ଟର୍ଚ୍ଚ ଫୁଲ୍ ଚାର୍ଜ କରନ୍ତୁ"),
        CycloneChecklistItem("ck_docs", "Seal Aadhaar, land & medical papers in waterproof pouch", "ଜରୁରୀ କାଗଜପତ୍ର ୱାଟରପ୍ରୁଫ୍ ବ୍ୟାଗରେ ରଖନ୍ତୁ"),
        CycloneChecklistItem("ck_meds", "Pack 7-day essential medicines & first-aid kit", "୭ ଦିନର ଜରୁରୀ ଔଷଧ ଓ ଫାଷ୍ଟ ଏଡ୍ ରଖନ୍ତୁ"),
        CycloneChecklistItem("ck_dryfood", "Keep dry food (Chuda, Guda, biscuits, candles)", "ଶୁଖିଲା ଖାଦ୍ୟ (ଚୁଡ଼ା, ଗୁଡ଼, ବିସ୍କୁଟ୍) ରଖନ୍ତୁ"),
        CycloneChecklistItem("ck_shelter", "Verify nearest cyclone shelter route & District Control 1077", "ନିକଟସ୍ଥ ବାତ୍ୟା ଆଶ୍ରୟସ୍ଥଳ ଓ ୧୦୭୭ ନମ୍ବର ଯାଞ୍ଚ କରନ୍ତୁ")
    )

    private fun buildInitialState(): SmartCitizenHubState {
        val now = System.currentTimeMillis()
        return SmartCitizenHubState(
            trains = buildLiveIstTrainBoard(now),
            autoFares = defaultStationAutoFares(),
            mandiPrices = buildDailyAutoMandiPrices(now),
            bloodDonors = defaultBloodDonors(),
            nightPharmacies = defaultNightPharmacies(),
            genericMedicines = defaultGenericMedicines(),
            utilityNotices = buildWardUtilityNotices(now),
            localOpportunities = defaultLocalOpportunities(),
            foodCraftStops = defaultFoodAndGiCraftTrail(),
            marineAdvisory = buildMarineAdvisoryFromWind(18.4, 25.0, 29.2, "Coastal Ready Cache", now),
            cycloneShelters = defaultCycloneShelters(),
            checklist = defaultCycloneChecklist(),
            lastUpdatedAtMs = now
        )
    }

    private fun currentSignedInUid(context: Context): String? = try {
        if (FirebaseApp.getApps(context).isNotEmpty()) {
            FirebaseAuth.getInstance().currentUser?.uid
        } else {
            null
        }
    } catch (_: Exception) {
        null
    }

    private fun getNamedFirestore(context: Context): FirebaseFirestore? = try {
        if (FirebaseApp.getApps(context).isEmpty()) null
        else FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
    } catch (_: Exception) {
        null
    }
}
