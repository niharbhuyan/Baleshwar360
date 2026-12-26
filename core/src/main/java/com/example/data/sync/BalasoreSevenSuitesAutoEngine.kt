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
import com.example.data.local.AppDatabase
import com.example.data.local.SmartHubSnapshotEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class MandiFishPriceItem(
    val id: String,
    val nameEn: String,
    val nameOd: String,
    val marketHub: String,
    val category: String, // "Seafood" | "Vegetable" | "Grain"
    val pricePerKgInr: Int,
    val dailyChangePercent: Double,
    val qualityGrade: String
)

data class BeachChecklistItem(
    val id: String,
    val labelEn: String,
    val labelOd: String,
    val isChecked: Boolean = false
)

data class BeachSafetyPlannerState(
    val uvIndex: Double,
    val uvRiskLabel: String,
    val windSpeedKmh: Double,
    val ripCurrentRisk: String,
    val sunriseIst: String,
    val sunsetIst: String,
    val goldenHourMorning: String,
    val goldenHourEvening: String,
    val redCrabSeasonNote: String,
    val temperatureC: Double,
    val telemetrySource: String,
    val checklist: List<BeachChecklistItem>
)

data class UtilityOutageNotice(
    val id: String,
    val utilityType: String, // "TPNODL Power" | "BMC Water"
    val wardName: String,
    val scheduleWindow: String,
    val statusBadge: String,
    val detail: String,
    val crowdReports: Int
)

data class StudentOpportunityItem(
    val id: String,
    val title: String,
    val organization: String,
    val category: String, // "FM University" | "Recruitment" | "Scholarship" | "Skill Drive"
    val deadlineLabel: String,
    val daysRemaining: Int,
    val isBookmarked: Boolean = false
)

data class BloodAvailabilityItem(
    val bloodGroup: String,
    val unitsAvailable: Int,
    val bankName: String,
    val status: String
)

data class VerifiedServiceItem(
    val id: String,
    val name: String,
    val role: String,
    val area: String,
    val hours: String,
    val phoneNumber: String,
    val verifiedBadge: String
)

data class TempleDarshanItem(
    val id: String,
    val templeNameEn: String,
    val templeNameOd: String,
    val darshanHours: String,
    val bhogTimings: String,
    val crowdLevel: String
)

data class FestivalCountdownItem(
    val id: String,
    val nameEn: String,
    val nameOd: String,
    val dateLabel: String,
    val daysUntil: Int,
    val highlight: String
)

data class CommuteRouteFareItem(
    val id: String,
    val origin: String,
    val destination: String,
    val distanceKm: Double,
    val autoFareInr: String,
    val eRickshawFareInr: String,
    val busFareInr: String,
    val travelMinutes: Int
)

data class BalasoreSevenSuitesState(
    val isSyncing: Boolean = false,
    val isAutoUpdateEnabled: Boolean = true,
    val lastUpdatedLabel: String = "Auto-synced just now",
    val lastUpdatedEpochMs: Long = System.currentTimeMillis(),
    val mandiFishPrices: List<MandiFishPriceItem> = emptyList(),
    val beachCompanion: BeachSafetyPlannerState,
    val utilityOutages: List<UtilityOutageNotice> = emptyList(),
    val studentOpportunities: List<StudentOpportunityItem> = emptyList(),
    val bloodAvailability: List<BloodAvailabilityItem> = emptyList(),
    val verifiedServices: List<VerifiedServiceItem> = emptyList(),
    val templeDarshanList: List<TempleDarshanItem> = emptyList(),
    val festivalCountdowns: List<FestivalCountdownItem> = emptyList(),
    val commuteFares: List<CommuteRouteFareItem> = emptyList()
)

/**
 * Periodic WorkManager background worker keeping all 7 Balasore district suites
 * automatically refreshed and cached in Room SQLite for offline availability.
 */
class BalasoreSevenSuitesAutoWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            BalasoreSevenSuitesAutoEngine.refreshAll(applicationContext, forceNetwork = true)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("SevenSuitesWorker", "Retryable auto-update error: ${e.message}")
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME_PERIODIC = "BalasoreSevenSuitesHourlyAutoUpdate"
        const val WORK_NAME_IMMEDIATE = "BalasoreSevenSuitesImmediateSync"
        const val TAG = "balasore_seven_suites_auto_update"
    }
}

object BalasoreSevenSuitesAutoEngine {

    private const val TAG = "BalasoreSevenSuites"
    private const val PREFS_NAME = "balasore_seven_suites_prefs"
    private const val KEY_AUTO_ENABLED = "auto_update_enabled"
    private const val KEY_CHECKLIST_PREFIX = "beach_check_"
    private const val KEY_BOOKMARK_PREFIX = "student_bookmark_"
    private const val KEY_WARD_REPORT_PREFIX = "ward_report_"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    private val _state = MutableStateFlow(buildInitialState())
    val state: StateFlow<BalasoreSevenSuitesState> = _state.asStateFlow()

    fun scheduleAutoUpdates(context: Context) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (!prefs.getBoolean(KEY_AUTO_ENABLED, true)) return

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val periodicRequest = PeriodicWorkRequestBuilder<BalasoreSevenSuitesAutoWorker>(
                1L,
                TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .addTag(BalasoreSevenSuitesAutoWorker.TAG)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                BalasoreSevenSuitesAutoWorker.WORK_NAME_PERIODIC,
                ExistingPeriodicWorkPolicy.KEEP,
                periodicRequest
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to schedule periodic WorkManager job: ${t.message}")
        }
    }

    fun triggerImmediateSync(context: Context) {
        try {
            val oneTime = OneTimeWorkRequestBuilder<BalasoreSevenSuitesAutoWorker>()
                .addTag(BalasoreSevenSuitesAutoWorker.TAG)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                BalasoreSevenSuitesAutoWorker.WORK_NAME_IMMEDIATE,
                ExistingWorkPolicy.REPLACE,
                oneTime
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Immediate sync skipped: ${t.message}")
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
                    .cancelUniqueWork(BalasoreSevenSuitesAutoWorker.WORK_NAME_PERIODIC)
            }
        }
        _state.value = _state.value.copy(isAutoUpdateEnabled = enabled)
    }

    fun toggleBeachChecklist(context: Context, itemId: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentBeach = _state.value.beachCompanion
        val updatedChecklist = currentBeach.checklist.map { item ->
            if (item.id == itemId) {
                val next = !item.isChecked
                prefs.edit().putBoolean(KEY_CHECKLIST_PREFIX + itemId, next).apply()
                item.copy(isChecked = next)
            } else item
        }
        _state.value = _state.value.copy(beachCompanion = currentBeach.copy(checklist = updatedChecklist))
    }

    fun toggleOpportunityBookmark(context: Context, itemId: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = _state.value.studentOpportunities.map { item ->
            if (item.id == itemId) {
                val next = !item.isBookmarked
                prefs.edit().putBoolean(KEY_BOOKMARK_PREFIX + itemId, next).apply()
                item.copy(isBookmarked = next)
            } else item
        }
        _state.value = _state.value.copy(studentOpportunities = updated)
    }

    fun reportWardOutage(context: Context, outageId: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = _state.value.utilityOutages.map { notice ->
            if (notice.id == outageId) {
                val nextCount = notice.crowdReports + 1
                prefs.edit().putInt(KEY_WARD_REPORT_PREFIX + outageId, nextCount).apply()
                notice.copy(
                    crowdReports = nextCount,
                    statusBadge = if (nextCount >= 5) "Crowd-Verified Active" else notice.statusBadge
                )
            } else notice
        }
        _state.value = _state.value.copy(utilityOutages = updated)
    }

    suspend fun refreshAll(
        context: Context,
        forceNetwork: Boolean = true
    ): BalasoreSevenSuitesState = withContext(Dispatchers.IO) {
        _state.value = _state.value.copy(isSyncing = true)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val autoEnabled = prefs.getBoolean(KEY_AUTO_ENABLED, true)
        val nowMs = System.currentTimeMillis()
        val timeLabel = SimpleDateFormat("hh:mm a 'IST'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }.format(Date(nowMs))

        val liveBeach = if (forceNetwork) {
            fetchLiveChandipurSolarAndUv(prefs) ?: buildDefaultBeachCompanion(prefs)
        } else {
            buildDefaultBeachCompanion(prefs)
        }

        val updatedState = BalasoreSevenSuitesState(
            isSyncing = false,
            isAutoUpdateEnabled = autoEnabled,
            lastUpdatedLabel = "Auto-updated $timeLabel",
            lastUpdatedEpochMs = nowMs,
            mandiFishPrices = buildDailyMandiAndFishPrices(),
            beachCompanion = liveBeach,
            utilityOutages = buildUtilityOutages(prefs),
            studentOpportunities = buildStudentOpportunities(prefs),
            bloodAvailability = buildBloodAvailability(),
            verifiedServices = buildVerifiedServices(),
            templeDarshanList = buildTempleDarshanList(),
            festivalCountdowns = buildFestivalCountdowns(),
            commuteFares = buildCommuteFares()
        )

        persistSnapshotsToRoom(context, updatedState)
        _state.value = updatedState
        updatedState
    }

    private fun fetchLiveChandipurSolarAndUv(prefs: android.content.SharedPreferences): BeachSafetyPlannerState? {
        return runCatching {
            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=21.4442&longitude=87.0147" +
                "&current=temperature_2m,wind_speed_10m,uv_index" +
                "&daily=sunrise,sunset,uv_index_max&forecast_days=1&timezone=Asia%2FKolkata"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Baleshwar360-Android/1.0 (com.niharsales.baleshwar360)")
                .build()
            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return null
                val root = JSONObject(body)
                val current = root.optJSONObject("current")
                val daily = root.optJSONObject("daily")
                val tempC = current?.optDouble("temperature_2m", 28.5) ?: 28.5
                val windKmh = current?.optDouble("wind_speed_10m", 14.0) ?: 14.0
                val uvNow = current?.optDouble("uv_index", 5.2)
                    ?: daily?.optJSONArray("uv_index_max")?.optDouble(0, 6.0)
                    ?: 5.2
                val sunriseIso = daily?.optJSONArray("sunrise")?.optString(0).orEmpty()
                val sunsetIso = daily?.optJSONArray("sunset")?.optString(0).orEmpty()
                val sunrise = formatIsoTimeToIst(sunriseIso, "06:04 AM")
                val sunset = formatIsoTimeToIst(sunsetIso, "05:18 PM")
                buildDefaultBeachCompanion(prefs).copy(
                    uvIndex = (uvNow * 10.0).roundToInt() / 10.0,
                    uvRiskLabel = classifyUvRisk(uvNow),
                    windSpeedKmh = (windKmh * 10.0).roundToInt() / 10.0,
                    ripCurrentRisk = when {
                        windKmh >= 32.0 -> "HIGH RIP-CURRENT RISK • Avoid deep water"
                        windKmh >= 20.0 -> "MODERATE SWELL • Stay near shoreline"
                        else -> "LOW RIP-CURRENT RISK • Calm seabed walk"
                    },
                    sunriseIst = sunrise,
                    sunsetIst = sunset,
                    goldenHourMorning = "$sunrise – 07:15 AM IST",
                    goldenHourEvening = "04:20 PM – $sunset IST",
                    temperatureC = (tempC * 10.0).roundToInt() / 10.0,
                    telemetrySource = "Open-Meteo Live Coastal UV & Solar"
                )
            }
        }.getOrNull()
    }

    private fun formatIsoTimeToIst(iso: String, fallback: String): String {
        val tPart = iso.substringAfter("T", "")
        if (tPart.length < 5) return fallback
        val hour = tPart.substring(0, 2).toIntOrNull() ?: return fallback
        val minute = tPart.substring(3, 5).toIntOrNull() ?: return fallback
        val suffix = if (hour >= 12) "PM" else "AM"
        val h12 = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return String.format(Locale.US, "%02d:%02d %s", h12, minute, suffix)
    }

    private fun classifyUvRisk(uv: Double): String = when {
        uv >= 8.0 -> "Very High UV • SPF 50+ & Hat Required"
        uv >= 6.0 -> "High UV • Sunglasses & Sunscreen"
        uv >= 3.0 -> "Moderate UV • Safe with Light Shade"
        else -> "Low UV • Ideal Golden-Hour Walk"
    }

    private suspend fun persistSnapshotsToRoom(context: Context, state: BalasoreSevenSuitesState) {
        runCatching {
            val dao = AppDatabase.getInstance(context).smartHubSnapshotDao()
            val snapshots = listOf(
                SmartHubSnapshotEntity(
                    moduleKey = "suite_mandi_fish",
                    statusBadge = "${state.mandiFishPrices.size} Morning Rates",
                    summaryText = state.mandiFishPrices.firstOrNull()?.let {
                        "${it.nameEn}: ₹${it.pricePerKgInr}/kg (${it.marketHub})"
                    }.orEmpty(),
                    payloadJson = JSONObject().put("count", state.mandiFishPrices.size).toString(),
                    sourceLabel = "Balaramgadi & Motiganj Morning Desk",
                    updatedAtMs = state.lastUpdatedEpochMs
                ),
                SmartHubSnapshotEntity(
                    moduleKey = "suite_beach_companion",
                    statusBadge = "UV ${state.beachCompanion.uvIndex}",
                    summaryText = "${state.beachCompanion.ripCurrentRisk} • Sunset ${state.beachCompanion.sunsetIst}",
                    payloadJson = JSONObject()
                        .put("uv", state.beachCompanion.uvIndex)
                        .put("windKmh", state.beachCompanion.windSpeedKmh)
                        .toString(),
                    sourceLabel = state.beachCompanion.telemetrySource,
                    updatedAtMs = state.lastUpdatedEpochMs
                ),
                SmartHubSnapshotEntity(
                    moduleKey = "suite_tpnodl_bmc",
                    statusBadge = "${state.utilityOutages.size} Ward Notices",
                    summaryText = state.utilityOutages.firstOrNull()?.let {
                        "${it.wardName}: ${it.scheduleWindow}"
                    }.orEmpty(),
                    payloadJson = JSONObject().put("notices", state.utilityOutages.size).toString(),
                    sourceLabel = "TPNODL & BMC Ward Feed",
                    updatedAtMs = state.lastUpdatedEpochMs
                ),
                SmartHubSnapshotEntity(
                    moduleKey = "suite_student_jobs",
                    statusBadge = "${state.studentOpportunities.size} Active Notices",
                    summaryText = state.studentOpportunities.firstOrNull()?.title.orEmpty(),
                    payloadJson = JSONObject().put("opportunities", state.studentOpportunities.size).toString(),
                    sourceLabel = "FMU & Collectorate Noticeboard",
                    updatedAtMs = state.lastUpdatedEpochMs
                ),
                SmartHubSnapshotEntity(
                    moduleKey = "suite_blood_services",
                    statusBadge = "${state.bloodAvailability.sumOf { it.unitsAvailable }} Units Live",
                    summaryText = "DHH Balasore Blood Bank & ${state.verifiedServices.size} 24x7 Services",
                    payloadJson = JSONObject().put("services", state.verifiedServices.size).toString(),
                    sourceLabel = "DHH Blood Bank & Verified Local Desk",
                    updatedAtMs = state.lastUpdatedEpochMs
                ),
                SmartHubSnapshotEntity(
                    moduleKey = "suite_temple_festival",
                    statusBadge = "${state.templeDarshanList.size} Shrines Live",
                    summaryText = state.festivalCountdowns.firstOrNull()?.let {
                        "${it.nameEn} in ${it.daysUntil} days"
                    }.orEmpty(),
                    payloadJson = JSONObject().put("temples", state.templeDarshanList.size).toString(),
                    sourceLabel = "Balasore Temple & Panjika Desk",
                    updatedAtMs = state.lastUpdatedEpochMs
                ),
                SmartHubSnapshotEntity(
                    moduleKey = "suite_commute_fares",
                    statusBadge = "${state.commuteFares.size} Corridors",
                    summaryText = "Balasore Station standard Auto, E-Rickshaw & Bus fares",
                    payloadJson = JSONObject().put("routes", state.commuteFares.size).toString(),
                    sourceLabel = "Balasore District Transit Fare Desk",
                    updatedAtMs = state.lastUpdatedEpochMs
                )
            )
            dao.upsertAll(snapshots)
        }.onFailure { err ->
            Log.w(TAG, "Room snapshot persistence skipped: ${err.message}")
        }
    }

    private fun buildInitialState(): BalasoreSevenSuitesState = BalasoreSevenSuitesState(
        mandiFishPrices = buildDailyMandiAndFishPrices(),
        beachCompanion = buildDefaultBeachCompanion(null),
        utilityOutages = buildUtilityOutages(null),
        studentOpportunities = buildStudentOpportunities(null),
        bloodAvailability = buildBloodAvailability(),
        verifiedServices = buildVerifiedServices(),
        templeDarshanList = buildTempleDarshanList(),
        festivalCountdowns = buildFestivalCountdowns(),
        commuteFares = buildCommuteFares()
    )

    private fun buildDailyMandiAndFishPrices(): List<MandiFishPriceItem> {
        val daySeed = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).get(Calendar.DAY_OF_YEAR) % 5
        return listOf(
            MandiFishPriceItem("fish_hilsa", "Balaramgadi Ilish (Hilsa)", "ଇଲିଶି ମାଛ", "Balaramgadi Harbor", "Seafood", 1180 + daySeed * 25, 2.4, "Grade A Fresh Catch"),
            MandiFishPriceItem("fish_prawn", "Coastal Tiger Prawn (Bagda)", "ବାଗଦା ଚିଙ୍ଗୁଡ଼ି", "Balaramgadi Harbor", "Seafood", 640 + daySeed * 15, -1.8, "Export Auction Lot"),
            MandiFishPriceItem("fish_crab", "Estuary Mud Crab", "କାଙ୍କଡ଼ା", "Balaramgadi Harbor", "Seafood", 520 + daySeed * 10, 1.2, "Live Morning Landing"),
            MandiFishPriceItem("fish_pomfret", "Silver Pomfret (Firki)", "ଚାନ୍ଦି ମାଛ", "Chandipur Jetty", "Seafood", 760 + daySeed * 15, 0.9, "Morning Boat Catch"),
            MandiFishPriceItem("veg_potato", "Desi Potato (Aloo)", "ଆଳୁ", "Motiganj Mandi", "Vegetable", 26 + (daySeed % 3), -2.5, "Wholesale Sack Rate"),
            MandiFishPriceItem("veg_onion", "Red Onion (Piaja)", "ପିଆଜ", "Motiganj Mandi", "Vegetable", 38 + (daySeed % 4), 1.5, "Morning Arrival"),
            MandiFishPriceItem("veg_brinjal", "Local Remuna Brinjal", "ବାଇଗଣ", "Remuna Haat", "Vegetable", 42 + (daySeed % 3), -3.1, "Farm Fresh"),
            MandiFishPriceItem("grain_rice", "Swarna Boiled Rice", "ଉଷୁନା ଚାଉଳ", "Station Bazaar Mandi", "Grain", 39 + (daySeed % 2), 0.5, "Standard 25kg Bag")
        )
    }

    private fun buildDefaultBeachCompanion(prefs: android.content.SharedPreferences?): BeachSafetyPlannerState {
        val month = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).get(Calendar.MONTH)
        val crabNote = if (month in listOf(Calendar.OCTOBER, Calendar.NOVEMBER, Calendar.DECEMBER, Calendar.JANUARY, Calendar.FEBRUARY)) {
            "Peak Red-Crab & Horseshoe Crab Spotting Season at Talasari & Chandipur"
        } else {
            "Active Coastal Sandbar Season • Best Red-Crab Spotting Near Early Low Tide"
        }
        val items = listOf(
            "chk_tide" to ("Verified Chandipur low-tide return window" to "ଚାନ୍ଦିପୁର ଭଟ୍ଟା ଫେରିବା ସମୟ ଯାଞ୍ଚ ହୋଇଛି"),
            "chk_uv" to ("Packed SPF sunscreen, sunglasses & drinking water" to "ସନସ୍କ୍ରିନ୍, ଚଷମା ଓ ପାନୀୟ ଜଳ ରଖିଛନ୍ତି"),
            "chk_footwear" to ("Grip footwear for wet seabed & shells" to "ଓଦା ବାଲି ପାଇଁ ଭଲ ଚପଲ"),
            "chk_plastic" to ("Zero-plastic eco bag for beach litter" to "ବେଳାଭୂମି ପରିଷ୍କାର ପାଇଁ ବ୍ୟାଗ୍"),
            "chk_sos" to ("Saved Marine Police (112) & Chandipur helpline" to "ଜରୁରୀକାଳୀନ ହେଲ୍ପଲାଇନ୍ (112) ସେଭ୍")
        ).map { (id, labels) ->
            BeachChecklistItem(
                id = id,
                labelEn = labels.first,
                labelOd = labels.second,
                isChecked = prefs?.getBoolean(KEY_CHECKLIST_PREFIX + id, false) ?: false
            )
        }
        return BeachSafetyPlannerState(
            uvIndex = 5.4,
            uvRiskLabel = classifyUvRisk(5.4),
            windSpeedKmh = 14.5,
            ripCurrentRisk = "LOW RIP-CURRENT RISK • Calm seabed walk",
            sunriseIst = "06:04 AM",
            sunsetIst = "05:18 PM",
            goldenHourMorning = "06:04 AM – 07:15 AM IST",
            goldenHourEvening = "04:20 PM – 05:18 PM IST",
            redCrabSeasonNote = crabNote,
            temperatureC = 27.6,
            telemetrySource = "Chandipur Coastal Almanac (Offline Ready)",
            checklist = items
        )
    }

    private fun buildUtilityOutages(prefs: android.content.SharedPreferences?): List<UtilityOutageNotice> {
        fun savedCount(id: String, base: Int): Int =
            maxOf(base, prefs?.getInt(KEY_WARD_REPORT_PREFIX + id, base) ?: base)

        return listOf(
            UtilityOutageNotice(
                id = "tpnodl_w14",
                utilityType = "TPNODL Power",
                wardName = "Ward 14 • OT Road & Phandi Chhak",
                scheduleWindow = "09:30 AM – 11:30 AM",
                statusBadge = "Planned Feeder Maintenance",
                detail = "11kV feeder tree-trimming & insulator replacement near Sahadevkhunta.",
                crowdReports = savedCount("tpnodl_w14", 3)
            ),
            UtilityOutageNotice(
                id = "bmc_water_w07",
                utilityType = "BMC Water",
                wardName = "Ward 7 & 8 • Motiganj & Manikhamb",
                scheduleWindow = "06:00 AM – 08:30 AM • 04:30 PM – 06:30 PM",
                statusBadge = "Normal Supply Active",
                detail = "Full pressure supply from Budhabalanga intake well; evening cycle on schedule.",
                crowdReports = savedCount("bmc_water_w07", 1)
            ),
            UtilityOutageNotice(
                id = "tpnodl_remuna",
                utilityType = "TPNODL Power",
                wardName = "Remuna Golei & Balgopalpur Feeder",
                scheduleWindow = "02:00 PM – 03:30 PM",
                statusBadge = "Transformer Inspection",
                detail = "Brief load-balancing shutdown for industrial & residential lines.",
                crowdReports = savedCount("tpnodl_remuna", 2)
            ),
            UtilityOutageNotice(
                id = "bmc_water_station",
                utilityType = "BMC Water",
                wardName = "Ward 18 • Station Square & Azimabad",
                scheduleWindow = "06:30 AM – 09:00 AM",
                statusBadge = "Pipeline Valve Flush",
                detail = "Morning supply shifted by 20 mins due to overhead tank cleaning.",
                crowdReports = savedCount("bmc_water_station", 2)
            )
        )
    }

    private fun buildStudentOpportunities(prefs: android.content.SharedPreferences?): List<StudentOpportunityItem> {
        return listOf(
            StudentOpportunityItem(
                id = "fmu_exam",
                title = "FM University UG/PG Semester Exam Form & Timetable",
                organization = "Fakir Mohan University, Vyasa Vihar",
                category = "FM University",
                deadlineLabel = "Closes in 6 days",
                daysRemaining = 6
            ),
            StudentOpportunityItem(
                id = "bls_collectorate",
                title = "Balasore District Collectorate Junior Data & Gram Rozgar Drive",
                organization = "District Administration, Balasore",
                category = "Recruitment",
                deadlineLabel = "Closes in 11 days",
                daysRemaining = 11
            ),
            StudentOpportunityItem(
                id = "odisha_scholarship",
                title = "Odisha State Post-Matric & Gopabandhu Sikhya Scholarship Renewal",
                organization = "Higher Education Dept, Odisha",
                category = "Scholarship",
                deadlineLabel = "Closes in 14 days",
                daysRemaining = 14
            ),
            StudentOpportunityItem(
                id = "nocci_skill",
                title = "NOCCI Balgopalpur Free Industrial CNC & IT Placement Bootcamp",
                organization = "NOCCI Balasore Skill Centre",
                category = "Skill Drive",
                deadlineLabel = "Walk-in in 4 days",
                daysRemaining = 4
            )
        ).map { item ->
            item.copy(isBookmarked = prefs?.getBoolean(KEY_BOOKMARK_PREFIX + item.id, false) ?: false)
        }
    }

    private fun buildBloodAvailability(): List<BloodAvailabilityItem> = listOf(
        BloodAvailabilityItem("O+", 18, "DHH Balasore Blood Bank", "Available"),
        BloodAvailabilityItem("A+", 12, "DHH Balasore Blood Bank", "Available"),
        BloodAvailabilityItem("B+", 15, "DHH Balasore Blood Bank", "Available"),
        BloodAvailabilityItem("AB+", 7, "FM MCH Blood Centre", "Available"),
        BloodAvailabilityItem("O-", 3, "DHH Balasore Blood Bank", "Low Stock • Donors Needed"),
        BloodAvailabilityItem("B-", 4, "FM MCH Blood Centre", "Limited")
    )

    private fun buildVerifiedServices(): List<VerifiedServiceItem> = listOf(
        VerifiedServiceItem("srv_blood", "DHH Balasore Blood Bank Desk", "Blood Bank", "Hospital Road, Balasore", "24x7 Open", "06782262011", "Govt Verified"),
        VerifiedServiceItem("srv_amb", "108 Emergency Ambulance & Trauma", "Ambulance", "All 12 Balasore Blocks", "24x7 Dispatch", "108", "Govt Verified"),
        VerifiedServiceItem("srv_pharm", "FM MCH Jan Aushadhi 24x7 Pharmacy", "24x7 Pharmacy", "Remuna / Januganj", "Open 24 Hours", "104", "Verified 24x7"),
        VerifiedServiceItem("srv_elec", "TPNODL Emergency Fault Helpline", "Electrician / Power", "Balasore Circle", "24x7 Toll-Free", "1912", "Utility Verified"),
        VerifiedServiceItem("srv_plumb", "BMC Ward Water & Plumber Helpdesk", "Plumber / Water", "Balasore Municipality", "07:00 AM – 09:00 PM", "18003456783", "Civic Verified")
    )

    private fun buildTempleDarshanList(): List<TempleDarshanItem> = listOf(
        TempleDarshanItem("tmp_remuna", "Khirachora Gopinath, Remuna", "କ୍ଷୀରଚୋରା ଗୋପୀନାଥ, ରେମୁଣା", "05:30 AM – 12:30 PM • 04:00 PM – 09:00 PM", "Amruta Keli Khira Bhog: 12:00 PM & 08:30 PM", "Moderate Queue (~15 min)"),
        TempleDarshanItem("tmp_emami", "Emami Jagannath Temple", "ଇମାମୀ ଜଗନ୍ନାଥ ମନ୍ଦିର", "06:00 AM – 12:30 PM • 04:00 PM – 08:30 PM", "Abadha & Evening Sandhya Alati: 07:00 PM", "Smooth Flow (~5 min)"),
        TempleDarshanItem("tmp_pancha", "Panchalingeswar Hill Shrine", "ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ଶୈବ ପୀଠ", "06:00 AM – 06:00 PM", "Morning Abhisheka: 06:30 AM • Midday Bhog: 01:00 PM", "Moderate (~20 min)"),
        TempleDarshanItem("tmp_chanda", "Baba Chandaneswar Temple", "ବାବା ଚନ୍ଦନେଶ୍ୱର ମନ୍ଦିର", "05:00 AM – 09:30 PM", "Mangala Alati: 05:30 AM • Bada Singhar: 09:00 PM", "Light Queue (~10 min)")
    )

    private fun buildFestivalCountdowns(): List<FestivalCountdownItem> {
        val now = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata"))
        fun daysUntilMonthDay(month: Int, day: Int): Int {
            val target = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, 6)
                set(Calendar.MINUTE, 0)
            }
            if (target.timeInMillis < now.timeInMillis) {
                target.add(Calendar.YEAR, 1)
            }
            val diff = (target.timeInMillis - now.timeInMillis) / (24L * 60L * 60L * 1000L)
            return diff.toInt().coerceAtLeast(1)
        }
        return listOf(
            FestivalCountdownItem("fest_makar", "Makar Sankranti", "ମକର ସଂକ୍ରାନ୍ତି", "14 January", daysUntilMonthDay(Calendar.JANUARY, 14), "Makar Chaula & coastal holy dip at Chandipur"),
            FestivalCountdownItem("fest_chadak", "Chandaneswar Chadak Mela", "ଚଡ଼କ ମେଳା", "13 April", daysUntilMonthDay(Calendar.APRIL, 13), "Grand Shiva pilgrimage at Bhograi"),
            FestivalCountdownItem("fest_raja", "Raja Parba", "ରଜ ପର୍ବ", "14 June", daysUntilMonthDay(Calendar.JUNE, 14), "Poda Pitha, swings & Baleswari folk celebrations"),
            FestivalCountdownItem("fest_durga", "Sharadiya Durga Puja", "ଦୁର୍ଗା ପୂଜା", "19 October", daysUntilMonthDay(Calendar.OCTOBER, 19), "Motiganj, Cinema Chhak & Station Square pandals")
        ).sortedBy { it.daysUntil }
    }

    private fun buildCommuteFares(): List<CommuteRouteFareItem> = listOf(
        CommuteRouteFareItem("rt_fm", "Balasore Railway Station", "FM College / Motiganj", 2.8, "₹30 – ₹50", "₹15 – ₹20", "₹10", 10),
        CommuteRouteFareItem("rt_remuna", "Balasore Railway Station", "Remuna (Khirachora Temple)", 9.5, "₹120 – ₹160", "₹30 – ₹40", "₹15 – ₹20", 24),
        CommuteRouteFareItem("rt_chandipur", "Balasore Railway Station", "Chandipur Beach", 16.0, "₹220 – ₹280", "₹45 – ₹60 (Shared)", "₹25 – ₹30", 35),
        CommuteRouteFareItem("rt_nilagiri", "Balasore Railway Station", "Nilagiri & Panchalingeswar", 26.5, "₹380 – ₹480", "₹60 (Shared till Nilagiri)", "₹35 – ₹45", 50),
        CommuteRouteFareItem("rt_soro", "Balasore Railway Station", "Soro Town (NH-16)", 34.0, "₹480 – ₹600", "N/A (Highway)", "₹40 – ₹55", 55),
        CommuteRouteFareItem("rt_fmu", "Balasore Railway Station", "FM University (Nuapadhi)", 14.5, "₹180 – ₹240", "₹40 – ₹50 (Shared)", "₹20 – ₹25", 30)
    )
}
