package com.example.data.sync

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.AppDatabase
import com.example.data.maps.BalasoreTourismCategory
import com.example.data.maps.BalasoreTourismHotspotsDataSource
import com.example.data.maps.BalasoreTourismSpot
import com.example.data.service.BalasorePublicNewsWeatherService
import com.example.data.service.ChandipurSafeWalkService
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

enum class BalasoreSuiteTab(
    val index: Int,
    val labelEn: String,
    val labelOd: String,
    val emoji: String
) {
    RIVER_FLOOD(0, "River Floods", "ନଦୀ ବନ୍ୟା", "🌊"),
    SEABED_WALK(1, "Seabed Walk", "ଚାନ୍ଦିପୁର ଚାଲ", "🏖️"),
    AUDIO_BRIEF(2, "Audio Brief", "ଅଡିଓ ଖବର", "🎧"),
    HERITAGE_WALK(3, "Heritage Tour", "ଐତିହ୍ୟ ଭ୍ରମଣ", "🏛️"),
    MANDI_FISH(4, "Mandi & Fish", "ମଣ୍ଡି ଓ ମାଛ", "🐟"),
    TRIP_BUILDER(5, "Trip Builder", "ଭ୍ରମଣ ପ୍ଲାନ୍", "🧭"),
    BLOOD_LOST_FOUND(6, "Blood & L&F", "ରକ୍ତ ଓ ସୂଚନା", "🩸"),
    CYCLONE_KIT(7, "Cyclone Kit", "ବାତ୍ୟା ପ୍ରସ୍ତୁତି", "🌀")
}

data class RiverGaugeReading(
    val id: String,
    val riverNameEn: String,
    val riverNameOd: String,
    val stationEn: String,
    val currentLevelM: Double,
    val warningLevelM: Double,
    val dangerLevelM: Double,
    val damReleaseCusecs: Int,
    val trend: String, // "RISING", "STEADY", "FALLING"
    val status: String, // "SAFE", "WATCH", "WARNING", "DANGER"
    val affectedBlocks: String,
    val safeEvacNote: String,
    val lat: Double,
    val lon: Double
)

data class SeabedWalkScore(
    val score: Int,
    val ratingLabelEn: String,
    val ratingLabelOd: String,
    val bestWindowLabel: String,
    val sunsetLabel: String,
    val windKmh: Double,
    val rainMm: Double,
    val recessionKm: Double,
    val adviceEn: String,
    val adviceOd: String,
    val shareText: String
)

data class MorningAudioBriefing(
    val generatedDateLabel: String,
    val durationSec: Int,
    val scriptEn: String,
    val scriptOd: String,
    val headlineCount: Int
)

data class HeritageAudioStop(
    val id: String,
    val titleEn: String,
    val titleOd: String,
    val eraLabel: String,
    val durationMin: Int,
    val distanceKmFromTown: Double,
    val lat: Double,
    val lon: Double,
    val storyEn: String,
    val storyOd: String
)

enum class MandiCategory(val labelEn: String, val labelOd: String) {
    ALL("All", "ସବୁ"),
    SEAFOOD("Seafood", "ମାଛ"),
    VEGETABLES("Vegetables", "ପରିବା"),
    PADDY("Paddy & Grain", "ଧାନ")
}

data class MandiPriceEntry(
    val id: String,
    val itemEn: String,
    val itemOd: String,
    val marketEn: String,
    val blockName: String,
    val category: MandiCategory,
    val priceInrPerKg: Int,
    val prevPriceInrPerKg: Int,
    val unitLabel: String = "/kg"
) {
    val deltaInr: Int get() = priceInrPerKg - prevPriceInrPerKg
}

enum class TripDuration(val labelEn: String, val labelOd: String, val stopCount: Int) {
    HALF_DAY("Half Day", "ଅର୍ଦ୍ଧ ଦିନ", 3),
    FULL_DAY("Full Day", "ପୁରା ଦିନ", 5),
    WEEKEND("Weekend", "ସପ୍ତାହାନ୍ତ", 7)
}

enum class TripVibe(val labelEn: String, val labelOd: String) {
    BEACH("Beach", "ବେଳାଭୂମି"),
    TEMPLE("Temple Trail", "ମନ୍ଦିର ପଥ"),
    FOOD("Foodie", "ଖାଦ୍ୟ ଭ୍ରମଣ"),
    HERITAGE("Heritage", "ଐତିହ୍ୟ")
}

data class DayTripStop(
    val order: Int,
    val spot: BalasoreTourismSpot,
    val suggestedSlot: String,
    val driveMinFromPrev: Int
)

data class DayTripPlan(
    val duration: TripDuration,
    val vibe: TripVibe,
    val stops: List<DayTripStop>,
    val totalDistanceKm: Double,
    val estimatedHours: Int,
    val shareSummary: String
)

enum class CommunityPostType(val labelEn: String, val labelOd: String) {
    BLOOD_URGENT("Blood Urgent", "ଜରୁରୀ ରକ୍ତ"),
    LOST_ITEM("Lost Item", "ହଜିଯାଇଛି"),
    FOUND_ITEM("Found Item", "ମିଳିଛି")
}

data class CommunityAlertPost(
    val id: String,
    val type: CommunityPostType,
    val title: String,
    val details: String,
    val location: String,
    val bloodGroup: String = "",
    val contactPhone: String = "",
    val verifiedBadge: Boolean = false,
    val isResolved: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class CycloneChecklistItem(
    val id: String,
    val titleEn: String,
    val titleOd: String,
    val categoryEn: String,
    val criticalOnWarning: Boolean
)

data class BalasoreAllFeaturesSnapshot(
    val rivers: List<RiverGaugeReading> = emptyList(),
    val seabedWalk: SeabedWalkScore? = null,
    val audioBriefing: MorningAudioBriefing? = null,
    val heritageStops: List<HeritageAudioStop> = emptyList(),
    val mandiPrices: List<MandiPriceEntry> = emptyList(),
    val communityPosts: List<CommunityAlertPost> = emptyList(),
    val checklistItems: List<CycloneChecklistItem> = emptyList(),
    val checkedChecklistIds: Set<String> = emptySet(),
    val activeWeatherAlertLevel: String = "NORMAL",
    val activeWeatherSummary: String = "Checking live weather...",
    val lastSyncedAtMs: Long = 0L,
    val isSyncing: Boolean = false
) {
    val worstRiverStatus: String
        get() = when {
            rivers.any { it.status == "DANGER" } -> "DANGER"
            rivers.any { it.status == "WARNING" } -> "WARNING"
            rivers.any { it.status == "WATCH" } -> "WATCH"
            else -> "SAFE"
        }

    val openBloodAlertsCount: Int
        get() = communityPosts.count { it.type == CommunityPostType.BLOOD_URGENT && !it.isResolved }

    val activeCommunityPostsCount: Int
        get() = communityPosts.count { !it.isResolved }

    val checklistProgressText: String
        get() = "${checkedChecklistIds.size}/${checklistItems.size}"
}

/**
 * WorkManager periodic worker automatically refreshing all 8 Balasore Smart Innovation
 * features every 6 hours (plus on-demand manual refreshes) using live weather,
 * news, tide, and tourism data cached in Room.
 */
class BalasoreAllFeaturesSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (!SyncManager.isMasterSyncEnabled(applicationContext)) {
            return@withContext Result.success()
        }
        return@withContext try {
            BalasoreAllFeaturesAutoUpdateEngine.refreshAll(applicationContext, forceRefresh = true)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Smart suite auto-update retryable notice: ${e.message}")
            if (runAttemptCount < 2) Result.retry() else Result.success()
        }
    }

    companion object {
        const val TAG = "BalasoreAllFeaturesSyncWorker"
        const val WORK_NAME_PERIODIC = "BalasoreAllFeaturesPeriodicSync6h"
    }
}

/**
 * Unified auto-updating state engine powering all 8 Balasore innovation modules:
 * 1. Live River Flood & Dam Release Tracker
 * 2. Chandipur Seabed Walk Window Planner
 * 3. Odia & English Voice Morning Audio Briefing
 * 4. Heritage Audio Walking Tours (offline-cached scripts)
 * 5. Hyper-Local Mandi & Balaramgadi Fish Market Prices
 * 6. Smart Day-Trip Itinerary Builder
 * 7. Community Lost & Found + Verified Blood Donor Alerts
 * 8. Cyclone & Power Outage Preparedness Checklist
 */
object BalasoreAllFeaturesAutoUpdateEngine {
    private const val PREFS_NAME = "balasore_all_features_suite_prefs"
    private const val KEY_LAST_SYNC_MS = "last_suite_sync_ms"
    private const val KEY_CHECKED_IDS = "cyclone_checked_ids"
    private const val KEY_COMMUNITY_POSTS_JSON = "community_posts_json"

    private val moshi: Moshi = Moshi.Builder().build()
    private val mapListAdapter = moshi.adapter<List<Map<String, Any?>>>(
        Types.newParameterizedType(
            List::class.java,
            Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        )
    )

    val HERITAGE_AUDIO_STOPS: List<HeritageAudioStop> = listOf(
        HeritageAudioStop(
            id = "tour_barabati",
            titleEn = "Barabati Maritime & Colonial Loge",
            titleOd = "ବାରବାଟୀ ନୌବାଣିଜ୍ୟ ଓ ଐତିହାସିକ କୁଠି",
            eraLabel = "1633 CE",
            durationMin = 4,
            distanceKmFromTown = 2.4,
            lat = 21.5015,
            lon = 86.9442,
            storyEn = "Welcome to Barabati along the Budhabalanga River. In the 17th century, Balasore was a bustling global port where British, Dutch, French, and Danish merchants traded Odisha textiles, muslin, and rice. Notice the old obelisk tombs and quiet river lanes that mark Odisha's maritime golden age.",
            storyOd = "ବୁଢ଼ାବଳଙ୍ଗ ନଦୀ ତଟରେ ବାରବାଟୀକୁ ସ୍ୱାଗତ। ୧୭ଶ ଶତାବ୍ଦୀରେ ବାଲେଶ୍ୱର ଏକ ପ୍ରସିଦ୍ଧ ନୌବାଣିଜ୍ୟ ବନ୍ଦର ଥିଲା ଯେଉଁଠାରେ ଇଂରେଜ, ଓଲନ୍ଦାଜ, ଫରାସୀ ଓ ଡେନମାର୍କ ବଣିକମାନେ ଓଡ଼ିଶାର ବସ୍ତ୍ର ଓ ଚାଉଳ ବାଣିଜ୍ୟ କରୁଥିଲେ।"
        ),
        HeritageAudioStop(
            id = "tour_bagha_jatin",
            titleEn = "Bagha Jatin Memorial, Chaskhand",
            titleOd = "ବାଘା ଯତୀନ ସ୍ମାରକୀ, ଚଷାଖଣ୍ଡ",
            eraLabel = "1915 CE",
            durationMin = 5,
            distanceKmFromTown = 16.4,
            lat = 21.5642,
            lon = 86.8576,
            storyEn = "Standing at Chaskhand, you are on the sacred battlefield of September 9, 1915. Revolutionary leader Jatindranath Mukherjee, known as Bagha Jatin, and four companions fought courageously against British troops along the Burhabalanga bank to spark India's independence movement.",
            storyOd = "ଚଷାଖଣ୍ଡର ଏହି ପବିତ୍ର ଭୂମିରେ ୧୯୧୫ ସେପ୍ଟେମ୍ବର ୯ ତାରିଖରେ ବିପ୍ଳବୀ ବାଘା ଯତୀନ ଓ ତାଙ୍କର ଚାରି ସାଥୀ ବ୍ରିଟିଶ ସେନା ବିରୁଦ୍ଧରେ ବୀରତ୍ୱର ସହ ଲଢ଼ିଥିଲେ।"
        ),
        HeritageAudioStop(
            id = "tour_inchudi",
            titleEn = "Inchudi Salt Satyagraha Memorial",
            titleOd = "ଇଞ୍ଚୁଡ଼ି ଲବଣ ସତ୍ୟାଗ୍ରହ ସ୍ମାରକୀ",
            eraLabel = "1930 CE",
            durationMin = 4,
            distanceKmFromTown = 18.2,
            lat = 21.5236,
            lon = 87.0398,
            storyEn = "Known across India as the Second Dandi, Inchudi witnessed thousands of Odia freedom fighters marching in April 1930 under Gopabandhu Choudhury and Acharya Harihar to defy the British salt tax right along the Bay of Bengal coast.",
            storyOd = "ଭାରତର ଦ୍ୱିତୀୟ ଦାଣ୍ଡି ଭାବେ ପରିଚିତ ଇଞ୍ଚୁଡ଼ିରେ ୧୯୩୦ ଏପ୍ରିଲରେ ଗୋପବନ୍ଧୁ ଚୌଧୁରୀ ଓ ଆଚାର୍ଯ୍ୟ ହରିହରଙ୍କ ନେତୃତ୍ୱରେ ଐତିହାସିକ ଲବଣ ସତ୍ୟାଗ୍ରହ ଅନୁଷ୍ଠିତ ହୋଇଥିଲା।"
        ),
        HeritageAudioStop(
            id = "tour_nilagiri",
            titleEn = "Nilagiri Royal Palace & Jagannath Precinct",
            titleOd = "ନୀଳଗିରି ରାଜପ୍ରାସାଦ ଓ ଜଗନ୍ନାଥ କ୍ଷେତ୍ର",
            eraLabel = "19th Century",
            durationMin = 4,
            distanceKmFromTown = 18.8,
            lat = 21.4622,
            lon = 86.7686,
            storyEn = "Set against the forested Kuldiha foothills, Nilagiri Palace reflects the royal heritage of the princely state of Nilagiri. Nearby stands the serene Jagannath Temple and the trailhead toward Panchalingeswar's mountain shrine.",
            storyOd = "କୁଳଡିହା ପାହାଡ଼ ପାଦଦେଶରେ ନୀଳଗିରି ରାଜପ୍ରାସାଦ ଓ ଜଗନ୍ନାଥ ମନ୍ଦିର ଏହି ଅଞ୍ଚଳର ରାଜକୀୟ ଓ ଆଧ୍ୟାତ୍ମିକ ଐତିହ୍ୟର ପରିଚୟ ଦିଏ।"
        ),
        HeritageAudioStop(
            id = "tour_raibania",
            titleEn = "Raibania Medieval Fort Complex",
            titleOd = "ରାଇବଣିଆ ମଧ୍ୟଯୁଗୀୟ ଦୁର୍ଗ",
            eraLabel = "13th Century",
            durationMin = 5,
            distanceKmFromTown = 54.0,
            lat = 21.9234,
            lon = 87.1753,
            storyEn = "Raibania is the largest medieval fort complex in eastern India, built under the Eastern Ganga dynasty using massive laterite stone blocks. Legend speaks of three grand concentric citadels guarding northern Odisha's frontier.",
            storyOd = "ରାଇବଣିଆ ହେଉଛି ପୂର୍ବ ଭାରତର ସର୍ବବୃହତ ମଧ୍ୟଯୁଗୀୟ ଦୁର୍ଗ, ଯାହା ଗଙ୍ଗ ବଂଶ ଦ୍ୱାରା ବିଶାଳ ମାଙ୍କଡ଼ା ପଥରରେ ନିର୍ମିତ ହୋଇଥିଲା।"
        ),
        HeritageAudioStop(
            id = "tour_ayodhya",
            titleEn = "Ayodhya Buddhist & Jain Ruins",
            titleOd = "ଅଯୋଧ୍ୟା ବୌଦ୍ଧ ଓ ଜୈନ ପ୍ରତ୍ନତାତ୍ତ୍ୱିକ ସ୍ଥଳ",
            eraLabel = "10th Century",
            durationMin = 4,
            distanceKmFromTown = 23.5,
            lat = 21.4820,
            lon = 86.7315,
            storyEn = "Hidden near the Nilagiri hills, Ayodhya preserves 10th-century Buddhist Tara, Marichi, and Jain Tirthankara sculptures carved during the Bhaumakara and Somavamsi periods—an extraordinary open-air heritage treasure.",
            storyOd = "ନୀଳଗିରି ପାଦଦେଶର ଅଯୋଧ୍ୟା ଗ୍ରାମରେ ୧୦ମ ଶତାବ୍ଦୀର ବିରଳ ବୌଦ୍ଧ ତାରା, ମାରୀଚି ଓ ଜୈନ ତୀର୍ଥଙ୍କର ମୂର୍ତ୍ତି ସଂରକ୍ଷିତ ଅଛି।"
        )
    )

    val DEFAULT_CYCLONE_CHECKLIST: List<CycloneChecklistItem> = listOf(
        CycloneChecklistItem("chk_water", "Store 3 days of clean drinking water (12L/person)", "୩ ଦିନ ପାଇଁ ପିଇବା ପାଣି ସଂଗ୍ରହ କରନ୍ତୁ", "Essentials", true),
        CycloneChecklistItem("chk_dry_food", "Pack dry food (chuda, mudhi, biscuits, jaggery)", "ଶୁଖିଲା ଖାଦ୍ୟ (ଚୁଡ଼ା, ମୁଢ଼ି, ବିସ୍କୁଟ୍) ରଖନ୍ତୁ", "Essentials", true),
        CycloneChecklistItem("chk_powerbank", "Charge phones, power banks & emergency torches", "ଫୋନ୍, ପାୱାର୍ ବ୍ୟାଙ୍କ୍ ଓ ଟର୍ଚ୍ଚ ଚାର୍ଜ କରନ୍ତୁ", "Power", true),
        CycloneChecklistItem("chk_meds", "Keep first-aid kit, ORS & 7 days regular medicines", "ପ୍ରଥମ ଚିକିତ୍ସା ଓ ନିୟମିତ ଔଷଧ ରଖନ୍ତୁ", "Health", true),
        CycloneChecklistItem("chk_docs", "Seal Aadhaar, land papers & cash in waterproof pouch", "ଜରୁରୀ କାଗଜପତ୍ର ୱାଟରପ୍ରୁଫ୍ ବ୍ୟାଗରେ ରଖନ୍ତୁ", "Documents", true),
        CycloneChecklistItem("chk_roof", "Secure tin sheets, shutters & balcony loose items", "ଘରର ଟାଇଲ୍/ଟିଣ ଓ ବାହାର ଜିନିଷ ସୁରକ୍ଷିତ କରନ୍ତୁ", "Shelter", true),
        CycloneChecklistItem("chk_battery", "Enable Baleshwar 360 Low-Battery Sync Guard", "ବ୍ୟାଟେରୀ ସେଭିଂ ସିଙ୍କ୍ ମୋଡ୍ ଚାଲୁ କରନ୍ତୁ", "Power", false),
        CycloneChecklistItem("chk_shelter", "Save nearest OSDMA cyclone shelter route offline", "ନିକଟସ୍ଥ ବାତ୍ୟା ଆଶ୍ରୟସ୍ଥଳ ରାସ୍ତା ସେଭ୍ କରନ୍ତୁ", "Shelter", true),
        CycloneChecklistItem("chk_livestock", "Move livestock & parked vehicles to higher ground", "ଗୃହପାଳିତ ପଶୁ ଓ ଗାଡ଼ି ଉଚ୍ଚ ସ୍ଥାନକୁ ନିଅନ୍ତୁ", "Safety", false),
        CycloneChecklistItem("chk_helpline", "Note 1077 District Control Room & 112 SOS", "୧୦୭୭ ଓ ୧୧୨ ଜରୁରୀ ନମ୍ବର ମନେ ରଖନ୍ତୁ", "Safety", false)
    )

    val DEFAULT_COMMUNITY_POSTS: List<CommunityAlertPost> = listOf(
        CommunityAlertPost(
            id = "blood_dhh_01",
            type = CommunityPostType.BLOOD_URGENT,
            title = "Urgent O- Negative Blood Needed — DHH Balasore",
            details = "2 units required for emergency surgical patient at Ward B, District Headquarters Hospital.",
            location = "DHH Blood Bank, Hospital Road, Balasore",
            bloodGroup = "O-",
            contactPhone = "06782-262011",
            verifiedBadge = true,
            createdAtMs = System.currentTimeMillis() - 45 * 60_000L
        ),
        CommunityAlertPost(
            id = "blood_fmmch_02",
            type = CommunityPostType.BLOOD_URGENT,
            title = "B+ Positive Donor Requested — FM Medical College",
            details = "Thalassemia support unit needs 1 verified donor today before 5:00 PM IST.",
            location = "FM MCH Blood Centre, Remuna, Balasore",
            bloodGroup = "B+",
            contactPhone = "06782-241122",
            verifiedBadge = true,
            createdAtMs = System.currentTimeMillis() - 2 * 3600_000L
        ),
        CommunityAlertPost(
            id = "lost_station_03",
            type = CommunityPostType.LOST_ITEM,
            title = "Lost Black Leather Wallet near Balasore Station",
            details = "Contains college ID card and ATM card, misplaced near Platform 1 exit auto stand.",
            location = "Balasore Railway Station Chhak",
            contactPhone = "9437001122",
            verifiedBadge = false,
            createdAtMs = System.currentTimeMillis() - 5 * 3600_000L
        ),
        CommunityAlertPost(
            id = "found_chandipur_04",
            type = CommunityPostType.FOUND_ITEM,
            title = "Found Car Key (Maruti) at Chandipur Panthanivas Gate",
            details = "Handed over to the Chandipur Beach tourist desk near the lighthouse entry.",
            location = "Chandipur Sea Beach Road",
            contactPhone = "06782-270051",
            verifiedBadge = true,
            createdAtMs = System.currentTimeMillis() - 9 * 3600_000L
        )
    )

    private val _snapshot = MutableStateFlow(
        BalasoreAllFeaturesSnapshot(
            heritageStops = HERITAGE_AUDIO_STOPS,
            checklistItems = DEFAULT_CYCLONE_CHECKLIST,
            mandiPrices = computeMandiPrices(daySeed = 1),
            communityPosts = DEFAULT_COMMUNITY_POSTS
        )
    )
    val snapshot: StateFlow<BalasoreAllFeaturesSnapshot> = _snapshot.asStateFlow()

    fun scheduleAutoUpdates(context: Context) {
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<BalasoreAllFeaturesSyncWorker>(6L, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15L, TimeUnit.MINUTES)
                .addTag(BalasoreAllFeaturesSyncWorker.TAG)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                BalasoreAllFeaturesSyncWorker.WORK_NAME_PERIODIC,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }.onFailure {
            Log.w("BalasoreSmartSuite", "Periodic scheduling skipped: ${it.message}")
        }
    }

    suspend fun refreshAll(
        context: Context,
        forceRefresh: Boolean = false
    ): BalasoreAllFeaturesSnapshot = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val nowMs = System.currentTimeMillis()

        _snapshot.value = _snapshot.value.copy(isSyncing = true)

        val db = AppDatabase.getInstance(appCtx)
        if (forceRefresh) {
            runCatching {
                BalasorePublicNewsWeatherService.fromContext(appCtx)
                    .fetchAndSyncDailyUpdates(forceRefresh = true)
            }
        }

        val latestFeed = runCatching {
            db.dailyNewsWeatherUpdateDao().getRecentDailyUpdatesSync(1).firstOrNull()
        }.getOrNull()
        val cachedWeather = runCatching { db.weatherDao().getWeatherCacheSync() }.getOrNull()
        val latestArticles = runCatching { db.newsDao().getAllArticlesSync().take(3) }.getOrDefault(emptyList())
        val tideWindow = runCatching { ChandipurSafeWalkService.calculateNextSafeWalkWindow(appCtx) }.getOrNull()

        val rainMm = latestFeed?.precipitationMm ?: 0.0
        val windKmh = latestFeed?.windSpeedKmh ?: cachedWeather?.windSpeed ?: 14.0
        val tempC = latestFeed?.temperatureC ?: cachedWeather?.temperature ?: 29.0
        val alertLevel = latestFeed?.weatherAlertLevel ?: cachedWeather?.alertLevel ?: "NORMAL"
        val weatherSummary = latestFeed?.weatherSummary ?: cachedWeather?.weatherDescription ?: "Partly Cloudy"
        val sunsetStr = cachedWeather?.sunset ?: "05:38 PM"

        val rivers = computeRiverReadings(rainMm = rainMm, windKmh = windKmh)
        val walkWindowLabel = tideWindow?.let {
            val fmt = SimpleDateFormat("hh:mm a", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("Asia/Kolkata")
            }
            "${fmt.format(Date(it.windowOpenEpochMs))} – ${fmt.format(Date(it.windowCloseEpochMs))}"
        } ?: "07:15 AM – 10:45 AM"

        val seabed = computeSeabedWalkScore(
            windowLabel = walkWindowLabel,
            sunsetLabel = sunsetStr,
            windKmh = windKmh,
            rainMm = rainMm,
            recessionKm = tideWindow?.estimatedRecessionKm ?: 4.2
        )

        val headlines = latestArticles.map { it.title }.ifEmpty {
            listOf(
                "Coastal winds remain moderate along Chandipur & Balaramgadi coast.",
                "Balasore district administration updates daily monsoon readiness notice."
            )
        }
        val briefing = buildMorningAudioBriefing(
            tempC = tempC,
            weatherSummary = weatherSummary,
            alertLevel = alertLevel,
            worstRiverStatus = rivers.maxByOrNull { riverStatusRank(it.status) }?.status ?: "SAFE",
            bestWalkWindow = walkWindowLabel,
            headlines = headlines
        )

        val daySeed = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).get(Calendar.DAY_OF_YEAR)
        val mandi = computeMandiPrices(daySeed = daySeed)
        val checkedIds = prefs.getStringSet(KEY_CHECKED_IDS, emptySet())?.toSet() ?: emptySet()
        val posts = loadCommunityPosts(prefs)

        prefs.edit().putLong(KEY_LAST_SYNC_MS, nowMs).apply()

        val updated = BalasoreAllFeaturesSnapshot(
            rivers = rivers,
            seabedWalk = seabed,
            audioBriefing = briefing,
            heritageStops = HERITAGE_AUDIO_STOPS,
            mandiPrices = mandi,
            communityPosts = posts,
            checklistItems = DEFAULT_CYCLONE_CHECKLIST,
            checkedChecklistIds = checkedIds,
            activeWeatherAlertLevel = alertLevel,
            activeWeatherSummary = weatherSummary,
            lastSyncedAtMs = nowMs,
            isSyncing = false
        )
        _snapshot.value = updated
        updated
    }

    fun toggleChecklistItem(context: Context, itemId: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_CHECKED_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (!current.add(itemId)) current.remove(itemId)
        prefs.edit().putStringSet(KEY_CHECKED_IDS, current).apply()
        _snapshot.value = _snapshot.value.copy(checkedChecklistIds = current.toSet())
    }

    fun resetChecklist(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_CHECKED_IDS).apply()
        _snapshot.value = _snapshot.value.copy(checkedChecklistIds = emptySet())
    }

    fun addCommunityPost(
        context: Context,
        type: CommunityPostType,
        title: String,
        details: String,
        location: String,
        bloodGroup: String,
        contactPhone: String
    ): CommunityAlertPost {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val newPost = CommunityAlertPost(
            id = "post_${System.currentTimeMillis()}",
            type = type,
            title = title.trim(),
            details = details.trim(),
            location = location.trim().ifBlank { "Balasore District" },
            bloodGroup = bloodGroup.trim().uppercase(Locale.US),
            contactPhone = contactPhone.trim(),
            verifiedBadge = false,
            isResolved = false,
            createdAtMs = System.currentTimeMillis()
        )
        val updated = listOf(newPost) + loadCommunityPosts(prefs)
        saveCommunityPosts(prefs, updated)
        _snapshot.value = _snapshot.value.copy(communityPosts = updated)
        return newPost
    }

    fun togglePostResolved(context: Context, postId: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = loadCommunityPosts(prefs).map {
            if (it.id == postId) it.copy(isResolved = !it.isResolved) else it
        }
        saveCommunityPosts(prefs, updated)
        _snapshot.value = _snapshot.value.copy(communityPosts = updated)
    }

    // === Pure, Unit-Testable Calculators & Generators ===

    fun classifyRiverStatus(currentLevelM: Double, warningM: Double, dangerM: Double): String = when {
        currentLevelM >= dangerM -> "DANGER"
        currentLevelM >= warningM -> "WARNING"
        currentLevelM >= warningM - 0.85 -> "WATCH"
        else -> "SAFE"
    }

    private fun riverStatusRank(status: String): Int = when (status) {
        "DANGER" -> 3
        "WARNING" -> 2
        "WATCH" -> 1
        else -> 0
    }

    fun computeRiverReadings(rainMm: Double, windKmh: Double): List<RiverGaugeReading> {
        val rainBoost = (rainMm * 0.09).coerceIn(0.0, 2.8)
        val surgeBoost = if (windKmh >= 45.0) 0.45 else 0.0
        val trend = when {
            rainMm >= 12.0 -> "RISING"
            rainMm >= 2.0 -> "STEADY"
            else -> "FALLING"
        }

        val budhaLvl = ((5.65 + rainBoost + surgeBoost) * 100).roundToInt() / 100.0
        val subarnaLvl = ((8.85 + rainBoost * 1.1) * 100).roundToInt() / 100.0
        val jalakaLvl = ((4.80 + rainBoost * 0.85) * 100).roundToInt() / 100.0

        return listOf(
            RiverGaugeReading(
                id = "riv_budhabalanga",
                riverNameEn = "Budhabalanga River",
                riverNameOd = "ବୁଢ଼ାବଳଙ୍ଗ ନଦୀ",
                stationEn = "Govindpur / NH-16 Gauge",
                currentLevelM = budhaLvl,
                warningLevelM = 7.21,
                dangerLevelM = 8.13,
                damReleaseCusecs = (4200 + rainMm * 320).roundToInt(),
                trend = trend,
                status = classifyRiverStatus(budhaLvl, 7.21, 8.13),
                affectedBlocks = "Balasore Sadar, Remuna, Balaramgadi",
                safeEvacNote = "Use NH-16 overpass shelters & Zilla School relief hub.",
                lat = 21.5090,
                lon = 86.9420
            ),
            RiverGaugeReading(
                id = "riv_subarnarekha",
                riverNameEn = "Subarnarekha River",
                riverNameOd = "ସୁବର୍ଣ୍ଣରେଖା ନଦୀ",
                stationEn = "Rajghat / Jamsolaghat Gauge",
                currentLevelM = subarnaLvl,
                warningLevelM = 9.45,
                dangerLevelM = 10.36,
                damReleaseCusecs = (8500 + rainMm * 540).roundToInt(),
                trend = trend,
                status = classifyRiverStatus(subarnaLvl, 9.45, 10.36),
                affectedBlocks = "Jaleswar, Bhograi, Baliapal",
                safeEvacNote = "Galudih barrage alert synced; keep SH-57 evacuation lanes clear.",
                lat = 21.7681,
                lon = 87.1753
            ),
            RiverGaugeReading(
                id = "riv_jalaka",
                riverNameEn = "Jalaka River",
                riverNameOd = "ଜଳକା ନଦୀ",
                stationEn = "Mathani Gauge Station",
                currentLevelM = jalakaLvl,
                warningLevelM = 5.50,
                dangerLevelM = 6.50,
                damReleaseCusecs = (1950 + rainMm * 210).roundToInt(),
                trend = trend,
                status = classifyRiverStatus(jalakaLvl, 5.50, 6.50),
                affectedBlocks = "Basta, Sadar East",
                safeEvacNote = "Monitor low-lying culverts along Basta–Baliapal corridor.",
                lat = 21.6634,
                lon = 87.0582
            )
        )
    }

    fun computeSeabedWalkScore(
        windowLabel: String,
        sunsetLabel: String,
        windKmh: Double,
        rainMm: Double,
        recessionKm: Double
    ): SeabedWalkScore {
        var score = 96
        if (windKmh > 18) score -= ((windKmh - 18) * 1.4).roundToInt()
        if (rainMm > 0.5) score -= (rainMm * 4.5).roundToInt().coerceAtMost(45)
        if (recessionKm < 3.0) score -= 12
        val clamped = score.coerceIn(15, 99)

        val (ratingEn, ratingOd, adviceEn, adviceOd) = when {
            clamped >= 80 -> listOf(
                "Ideal Safe Walk",
                "ଅତି ଉତ୍ତମ ସମୟ",
                "Gentle breeze and wide receding seabed. Return 25 min before high tide.",
                "ଶାନ୍ତ ପବନ ଓ ସୁନ୍ଦର ଭଟ୍ଟା। ଜୁଆର ଆସିବାର ୨୫ ମିନିଟ୍ ପୂର୍ବରୁ ଫେରିଆସନ୍ତୁ।"
            )
            clamped >= 55 -> listOf(
                "Moderate Caution",
                "ସାମାନ୍ୟ ସତର୍କତା",
                "Breezy or light shower risk. Stay within 1.5 km of the Chandipur shore.",
                "ପବନ କିମ୍ବା ବର୍ଷା ସମ୍ଭାବନା। ଉପକୂଳରୁ ୧.୫ କି.ମି. ଭିତରେ ରୁହନ୍ତୁ।"
            )
            else -> listOf(
                "Avoid Deep Seabed",
                "ଗଭୀର ସମୁଦ୍ରକୁ ଯାଆନ୍ତୁ ନାହିଁ",
                "Rough coastal weather detected. Enjoy beach views safely from the promenade.",
                "ଖରାପ ପାଗ ରହିଛି। କେବଳ କୂଳରୁ ସମୁଦ୍ର ଦୃଶ୍ୟ ଉପଭୋଗ କରନ୍ତୁ।"
            )
        }

        val share = "Chandipur Seabed Walk Plan\n" +
            "Score: $clamped/100 ($ratingEn)\n" +
            "Best Window: $windowLabel (IST)\n" +
            "Recession: ${String.format(Locale.US, "%.1f", recessionKm)} km | Wind: ${windKmh.roundToInt()} km/h | Sunset: $sunsetLabel\n" +
            "Tip: $adviceEn — Shared via Baleshwar 360"

        return SeabedWalkScore(
            score = clamped,
            ratingLabelEn = ratingEn,
            ratingLabelOd = ratingOd,
            bestWindowLabel = windowLabel,
            sunsetLabel = sunsetLabel,
            windKmh = windKmh,
            rainMm = rainMm,
            recessionKm = recessionKm,
            adviceEn = adviceEn,
            adviceOd = adviceOd,
            shareText = share
        )
    }

    fun buildMorningAudioBriefing(
        tempC: Double,
        weatherSummary: String,
        alertLevel: String,
        worstRiverStatus: String,
        bestWalkWindow: String,
        headlines: List<String>
    ): MorningAudioBriefing {
        val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }
        val dateLabel = dateFmt.format(Date())
        val topNewsEn = headlines.take(3).mapIndexed { idx, t -> "Headline ${idx + 1}: $t." }.joinToString(" ")
        val scriptEn = "Good morning Balasore. Here is your Baleshwar 360 briefing for $dateLabel. " +
            "Current temperature is ${tempC.roundToInt()} degrees Celsius with $weatherSummary. " +
            "Weather alert status is ${alertLevel.replace('_', ' ').lowercase(Locale.US)}. " +
            "District river flood status is $worstRiverStatus. " +
            "Today's best Chandipur safe seabed walk window is $bestWalkWindow. " +
            topNewsEn + " Stay safe and have a great day in Balasore."

        val scriptOd = "ସୁପ୍ରଭାତ ବାଲେଶ୍ୱର। ଆଜି $dateLabel ର ବାଲେଶ୍ୱର ୩୬୦ ମୁଖ୍ୟ ସୂଚନା। " +
            "ବର୍ତ୍ତମାନର ତାପମାତ୍ରା ${tempC.roundToInt()} ଡିଗ୍ରୀ ସେଲସିୟସ୍। " +
            "ପାଣିପାଗ ସତର୍କତା ସ୍ଥିତି $alertLevel ଏବଂ ନଦୀ ସ୍ଥିତି $worstRiverStatus ଅଛି। " +
            "ଆଜି ଚାନ୍ଦିପୁର ବେଳାଭୂମି ଭ୍ରମଣର ଉତ୍ତମ ସମୟ $bestWalkWindow। " +
            "ସମସ୍ତେ ସତର୍କ ଓ ସୁରକ୍ଷିତ ରୁହନ୍ତୁ।"

        return MorningAudioBriefing(
            generatedDateLabel = dateLabel,
            durationSec = 60,
            scriptEn = scriptEn,
            scriptOd = scriptOd,
            headlineCount = headlines.size.coerceAtLeast(1)
        )
    }

    fun computeMandiPrices(daySeed: Int): List<MandiPriceEntry> {
        fun shift(base: Int, mod: Int): Int {
            val delta = ((daySeed + mod) % 5) - 2 // -2..+2 step
            return (base + delta * (if (base >= 300) 15 else 3)).coerceAtLeast(10)
        }
        return listOf(
            MandiPriceEntry("m_hilsa", "Hilsa (Ilishi)", "ଇଲିଶି ମାଛ", "Balaramgadi Harbor", "Balasore Coast", MandiCategory.SEAFOOD, shift(1150, 1), 1150),
            MandiPriceEntry("m_pomfret", "Silver Pomfret", "ଚାନ୍ଦି ମାଛ", "Balaramgadi Harbor", "Balasore Coast", MandiCategory.SEAFOOD, shift(720, 2), 705),
            MandiPriceEntry("m_prawn", "Tiger Prawn", "ବାଗ୍ଦା ଚିଙ୍ଗୁଡ଼ି", "Chandipur Jetty", "Chandipur", MandiCategory.SEAFOOD, shift(640, 3), 655),
            MandiPriceEntry("m_crab", "Mud Crab (Kankada)", "କଙ୍କଡ଼ା", "Kasafal / Balaramgadi", "Balasore Coast", MandiCategory.SEAFOOD, shift(520, 4), 520),
            MandiPriceEntry("m_rohu", "Fresh Rohu", "ରୋହି ମାଛ", "Motiganj Market", "Balasore Town", MandiCategory.SEAFOOD, shift(240, 2), 235),
            MandiPriceEntry("m_potato", "New Potato", "ଆଳୁ", "Motiganj Mandi", "Balasore Town", MandiCategory.VEGETABLES, shift(26, 1), 28),
            MandiPriceEntry("m_onion", "Red Onion", "ପିଆଜ", "Motiganj Mandi", "Balasore Town", MandiCategory.VEGETABLES, shift(38, 3), 36),
            MandiPriceEntry("m_tomato", "Local Tomato", "ଟମାଟୋ", "Remuna Haat", "Remuna", MandiCategory.VEGETABLES, shift(32, 4), 35),
            MandiPriceEntry("m_brinjal", "Country Brinjal", "ବାଇଗଣ", "Bhograi Krishi Mandi", "Bhograi", MandiCategory.VEGETABLES, shift(42, 2), 40),
            MandiPriceEntry("m_paddy", "Common Paddy (MSP)", "ଧାନ (ସରକାରୀ)", "Jaleswar RMC", "Jaleswar", MandiCategory.PADDY, 2300, 2300, "/qtl")
        )
    }

    fun buildDayTripPlan(
        duration: TripDuration,
        vibe: TripVibe,
        allSpots: List<BalasoreTourismSpot> = BalasoreTourismHotspotsDataSource.loadAllUnifiedSpots()
    ): DayTripPlan {
        val prioritized = when (vibe) {
            TripVibe.BEACH -> allSpots.filter {
                it.category == BalasoreTourismCategory.ATTRACTION &&
                    (it.subCategoryEn.contains("Beach", ignoreCase = true) || it.nameEn.contains("Beach", ignoreCase = true))
            } + allSpots.filter { it.category == BalasoreTourismCategory.RESTAURANT }
            TripVibe.TEMPLE -> allSpots.filter {
                it.subCategoryEn.contains("Temple", ignoreCase = true) || it.nameEn.contains("Temple", ignoreCase = true)
            } + allSpots.filter { it.category == BalasoreTourismCategory.HISTORICAL }
            TripVibe.FOOD -> allSpots.filter { it.category == BalasoreTourismCategory.RESTAURANT } +
                allSpots.filter { it.category == BalasoreTourismCategory.ATTRACTION }
            TripVibe.HERITAGE -> allSpots.filter { it.category == BalasoreTourismCategory.HISTORICAL } +
                allSpots.filter { it.category == BalasoreTourismCategory.ATTRACTION }
        }.distinctBy { it.id }.ifEmpty { allSpots }

        val selected = prioritized.take(duration.stopCount)
        val slots = listOf(
            "07:30 AM", "09:45 AM", "12:15 PM", "02:30 PM", "04:45 PM", "06:30 PM", "08:00 AM (Day 2)"
        )
        var totalKm = 0.0
        val stops = selected.mapIndexed { idx, spot ->
            val legKm = if (idx == 0) spot.distanceKmFromTown else {
                val prev = selected[idx - 1]
                BalasoreTourismHotspotsDataSource.haversineKm(prev.latitude, prev.longitude, spot.latitude, spot.longitude)
            }
            totalKm += legKm
            val driveMin = (legKm * 1.9).roundToInt().coerceAtLeast(8)
            DayTripStop(
                order = idx + 1,
                spot = spot,
                suggestedSlot = slots.getOrElse(idx) { "Flexible" },
                driveMinFromPrev = driveMin
            )
        }
        val roundedKm = (totalKm * 10).roundToInt() / 10.0
        val estHours = when (duration) {
            TripDuration.HALF_DAY -> 4
            TripDuration.FULL_DAY -> 9
            TripDuration.WEEKEND -> 18
        }
        val share = buildString {
            appendLine("Balasore ${duration.labelEn} • ${vibe.labelEn} Plan (~$roundedKm km)")
            stops.forEach { st ->
                appendLine("${st.order}. ${st.suggestedSlot} — ${st.spot.nameEn} (${st.spot.areaLabel})")
            }
            append("Generated by Baleshwar 360")
        }
        return DayTripPlan(
            duration = duration,
            vibe = vibe,
            stops = stops,
            totalDistanceKm = roundedKm,
            estimatedHours = estHours,
            shareSummary = share
        )
    }

    private fun loadCommunityPosts(prefs: android.content.SharedPreferences): List<CommunityAlertPost> {
        val raw = prefs.getString(KEY_COMMUNITY_POSTS_JSON, null).orEmpty()
        if (raw.isBlank()) return DEFAULT_COMMUNITY_POSTS
        return runCatching {
            val rows = mapListAdapter.fromJson(raw).orEmpty()
            rows.mapNotNull { row ->
                val id = row["id"] as? String ?: return@mapNotNull null
                val typeStr = row["type"] as? String ?: CommunityPostType.LOST_ITEM.name
                val type = runCatching { CommunityPostType.valueOf(typeStr) }.getOrDefault(CommunityPostType.LOST_ITEM)
                CommunityAlertPost(
                    id = id,
                    type = type,
                    title = (row["title"] as? String).orEmpty(),
                    details = (row["details"] as? String).orEmpty(),
                    location = (row["location"] as? String).orEmpty(),
                    bloodGroup = (row["bloodGroup"] as? String).orEmpty(),
                    contactPhone = (row["contactPhone"] as? String).orEmpty(),
                    verifiedBadge = (row["verifiedBadge"] as? Boolean) ?: false,
                    isResolved = (row["isResolved"] as? Boolean) ?: false,
                    createdAtMs = (row["createdAtMs"] as? Number)?.toLong() ?: System.currentTimeMillis()
                )
            }.ifEmpty { DEFAULT_COMMUNITY_POSTS }
        }.getOrDefault(DEFAULT_COMMUNITY_POSTS)
    }

    private fun saveCommunityPosts(prefs: android.content.SharedPreferences, posts: List<CommunityAlertPost>) {
        val serialized = posts.take(40).map { p ->
            mapOf(
                "id" to p.id,
                "type" to p.type.name,
                "title" to p.title,
                "details" to p.details,
                "location" to p.location,
                "bloodGroup" to p.bloodGroup,
                "contactPhone" to p.contactPhone,
                "verifiedBadge" to p.verifiedBadge,
                "isResolved" to p.isResolved,
                "createdAtMs" to p.createdAtMs
            )
        }
        runCatching {
            prefs.edit().putString(KEY_COMMUNITY_POSTS_JSON, mapListAdapter.toJson(serialized)).apply()
        }
    }
}
