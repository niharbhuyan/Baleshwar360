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
import com.example.data.local.AppDatabase
import com.example.data.local.SmartHubSnapshotEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * Four widely followed Odia Panjika editions across Odisha and Baleshwar district.
 */
enum class OdiaPanjikaEdition(
    val id: String,
    val titleEn: String,
    val titleOr: String,
    val publisherOrigin: String,
    val calculationStyleEn: String,
    val calculationStyleOr: String,
    val solarMinuteOffset: Int
) {
    KOHINOOR(
        id = "kohinoor",
        titleEn = "Kohinoor Panjika",
        titleOr = "କୋହିନୂର ପାଞ୍ଜି",
        publisherOrigin = "Cuttack • Odisha's Classic Almanac",
        calculationStyleEn = "Traditional Purnimanta & Solar Sankranti",
        calculationStyleOr = "ପାରମ୍ପରିକ ପୂର୍ଣ୍ଣିମାନ୍ତ ଓ ସୌର ସଂକ୍ରାନ୍ତି",
        solarMinuteOffset = 0
    ),
    BIRAJA(
        id = "biraja",
        titleEn = "Biraja Panjika",
        titleOr = "ବିରଜା ପାଞ୍ଜି",
        publisherOrigin = "Jajpur • North Odisha & Baleshwar Standard",
        calculationStyleEn = "Maa Biraja Shakti Peetha Siddhanta",
        calculationStyleOr = "ମାଆ ବିରଜା ଶକ୍ତିପୀଠ ସିଦ୍ଧାନ୍ତ",
        solarMinuteOffset = -1
    ),
    RADHARAMAN(
        id = "radharaman",
        titleEn = "Radharaman Panjika",
        titleOr = "ରାଧାରମଣ ପାଞ୍ଜି",
        publisherOrigin = "Cuttack • Sri Jagannath Muktimandap Aligned",
        calculationStyleEn = "Srimandira Puri Ritual & Ekadashi Schedule",
        calculationStyleOr = "ଶ୍ରୀମନ୍ଦିର ପୁରୀ ନୀତିକାନ୍ତି ଅନୁସାରେ",
        solarMinuteOffset = 1
    ),
    SAMANTA_CHANDRASEKHAR(
        id = "samanta_chandrasekhar",
        titleEn = "Samanta Chandrasekhar",
        titleOr = "ସାମନ୍ତ ଚନ୍ଦ୍ରଶେଖର ପାଞ୍ଜି",
        publisherOrigin = "Pathani Samanta • Drik Astronomical Precision",
        calculationStyleEn = "Drik Siddhanta calibrated to Balasore (21.49°N)",
        calculationStyleOr = "ବାଲେଶ୍ୱର ଅକ୍ଷାଂଶ ଅନୁସାରେ ଦୃକ୍ ସିଦ୍ଧାନ୍ତ",
        solarMinuteOffset = 0
    )
}

enum class OdiaEventKind {
    MAJOR_FESTIVAL,
    EKADASHI,
    SANKRANTI,
    PURNIMA_AMAVASYA,
    SHUBHA_MUHURTA
}

data class OdiaCalendarEvent(
    val titleEn: String,
    val titleOr: String,
    val kind: OdiaEventKind,
    val detailEn: String,
    val detailOr: String
)

data class OdiaPanjikaDay(
    val year: Int,
    val month: Int, // 1..12
    val dayOfMonth: Int,
    val isoDate: String,
    val dayOfWeekIndex: Int, // 1 = Sunday .. 7 = Saturday
    val weekdayEn: String,
    val weekdayOr: String,
    val odiaDayNumeral: String,
    val odiaSalYear: Int,
    val sakaYear: Int,
    val solarMasaEn: String,
    val solarMasaOr: String,
    val solarDayNumber: Int,
    val lunarMasaEn: String,
    val lunarMasaOr: String,
    val pakshaEn: String,
    val pakshaOr: String,
    val tithiNumber: Int, // 1..30 (15 = Purnima, 30 = Amavasya)
    val tithiNameEn: String,
    val tithiNameOr: String,
    val tithiProgressPercent: Int,
    val nakshatraNameEn: String,
    val nakshatraNameOr: String,
    val yogaNameEn: String,
    val yogaNameOr: String,
    val karanaNameEn: String,
    val karanaNameOr: String,
    val chandraRasiEn: String,
    val chandraRasiOr: String,
    val chandrashtamaEn: String,
    val chandrashtamaOr: String,
    val sunriseTime: String,
    val sunsetTime: String,
    val amritaBela: String,
    val mahendraBela: String,
    val abhijitMuhurta: String,
    val rahuKala: String,
    val kalaBela: String,
    val baraBela: String,
    val yamaganda: String,
    val isPurnima: Boolean,
    val isAmavasya: Boolean,
    val isEkadashi: Boolean,
    val isSankranti: Boolean,
    val isShubhaBibahaDay: Boolean,
    val isGruhaPraveshDay: Boolean,
    val isOdishaHoliday: Boolean,
    val events: List<OdiaCalendarEvent>,
    val edition: OdiaPanjikaEdition,
    val solarSourceLive: Boolean
)

data class OdiaCalendarMonthData(
    val year: Int,
    val month: Int, // 1..12
    val gregorianMonthNameEn: String,
    val odiaSolarMonthsHeaderOr: String,
    val odiaSolarMonthsHeaderEn: String,
    val odiaSalYear: Int,
    val leadingBlankCells: Int, // 0 = Sunday .. 6 = Saturday
    val days: List<OdiaPanjikaDay>,
    val edition: OdiaPanjikaEdition
)

data class OdiaPanjikaAutoSyncState(
    val selectedEdition: OdiaPanjikaEdition = OdiaPanjikaEdition.KOHINOOR,
    val todayPanjika: OdiaPanjikaDay = OdiaCalendarPanjikaAutoUpdateEngine.computePanjikaForToday(OdiaPanjikaEdition.KOHINOOR),
    val isSyncing: Boolean = false,
    val lastAutoSyncedAtMs: Long = 0L,
    val liveSolarDaysCached: Int = 0,
    val autoSyncSource: String = "Astronomical Drik Engine (Balasore 21.49°N, 86.93°E)",
    val autoUpdateEnabled: Boolean = true
)

/**
 * WorkManager worker running every 6 hours to refresh live Balasore solar sunrise/sunset
 * ephemeris from Open-Meteo, roll over midnight IST Odia Panjika tithis, and save an
 * offline Room snapshot.
 */
class OdiaCalendarPanjikaAutoUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            OdiaCalendarPanjikaAutoUpdateEngine.refreshNow(applicationContext, forceNetwork = true)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Odia Panjika auto-update retryable error: ${e.message}")
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME_PERIODIC = "BalasoreOdiaCalendarPanjikaAutoUpdate"
        const val WORK_NAME_IMMEDIATE = "BalasoreOdiaCalendarPanjikaImmediateSync"
        const val TAG = "balasore_odia_calendar_panjika_auto_update"
    }
}

/**
 * Astronomical Odia Calendar & Multi-Edition Panjika Engine with automatic background
 * solar ephemeris updates calibrated for Baleshwar (21.4942°N, 86.9336°E, IST).
 */
object OdiaCalendarPanjikaAutoUpdateEngine {

    private const val TAG = "OdiaPanjikaAutoSync"
    private const val PREFS_NAME = "odia_calendar_panjika_prefs"
    private const val KEY_EDITION = "selected_panjika_edition"
    private const val KEY_LAST_SYNC_MS = "last_panjika_sync_ms"
    private const val KEY_SOLAR_CACHE_JSON = "balasore_solar_ephemeris_json"
    private const val BALASORE_LAT = 21.4942
    private const val BALASORE_LON = 86.9336
    private val IST_TZ: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    private val ODIA_DIGITS = charArrayOf('୦', '୧', '୨', '୩', '୪', '୫', '୬', '୭', '୮', '୯')

    private val GREGORIAN_MONTHS = arrayOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    private val WEEKDAYS_EN = arrayOf(
        "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"
    )
    private val WEEKDAYS_OR = arrayOf(
        "ରବିବାର", "ସୋମବାର", "ମଙ୍ଗଳବାର", "ବୁଧବାର", "ଗୁରୁବାର", "ଶୁକ୍ରବାର", "ଶନିବାର"
    )

    private val ODIA_MASAS_EN = arrayOf(
        "Baisakha", "Jyestha", "Ashadha", "Shravana", "Bhadraba", "Ashwina",
        "Kartika", "Margashira", "Pausha", "Magha", "Phalguna", "Chaitra"
    )
    private val ODIA_MASAS_OR = arrayOf(
        "ବୈଶାଖ", "ଜ୍ୟେଷ୍ଠ", "ଆଷାଢ଼", "ଶ୍ରାବଣ", "ଭାଦ୍ରବ", "ଆଶ୍ୱିନ",
        "କାର୍ତ୍ତିକ", "ମାର୍ଗଶିର", "ପୌଷ", "ମାଘ", "ଫାଲ୍ଗୁନ", "ଚୈତ୍ର"
    )

    private val TITHIS_EN = arrayOf(
        "Pratipada", "Dwitiya", "Tritiya", "Chaturthi", "Panchami",
        "Shashthi", "Saptami", "Ashtami", "Navami", "Dashami",
        "Ekadashi", "Dwadashi", "Trayodashi", "Chaturdashi", "Purnima",
        "Pratipada", "Dwitiya", "Tritiya", "Chaturthi", "Panchami",
        "Shashthi", "Saptami", "Ashtami", "Navami", "Dashami",
        "Ekadashi", "Dwadashi", "Trayodashi", "Chaturdashi", "Amavasya"
    )
    private val TITHIS_OR = arrayOf(
        "ପ୍ରତିପଦା", "ଦ୍ୱିତୀୟା", "ତୃତୀୟା", "ଚତୁର୍ଥୀ", "ପଞ୍ଚମୀ",
        "ଷଷ୍ଠୀ", "ସପ୍ତମୀ", "ଅଷ୍ଟମୀ", "ନବମୀ", "ଦଶମୀ",
        "ଏକାଦଶୀ", "ଦ୍ୱାଦଶୀ", "ତ୍ରୟୋଦଶୀ", "ଚତୁର୍ଦ୍ଦଶୀ", "ପୂର୍ଣ୍ଣିମା",
        "ପ୍ରତିପଦା", "ଦ୍ୱିତୀୟା", "ତୃତୀୟା", "ଚତୁର୍ଥୀ", "ପଞ୍ଚମୀ",
        "ଷଷ୍ଠୀ", "ସପ୍ତମୀ", "ଅଷ୍ଟମୀ", "ନବମୀ", "ଦଶମୀ",
        "ଏକାଦଶୀ", "ଦ୍ୱାଦଶୀ", "ତ୍ରୟୋଦଶୀ", "ଚତୁର୍ଦ୍ଦଶୀ", "ଅମାବାସ୍ୟା"
    )

    private val NAKSHATRAS_EN = arrayOf(
        "Ashwini", "Bharani", "Krittika", "Rohini", "Mrigashira", "Ardra",
        "Punarvasu", "Pushya", "Ashlesha", "Magha", "Purva Phalguni", "Uttara Phalguni",
        "Hasta", "Chitra", "Swati", "Vishakha", "Anuradha", "Jyeshtha",
        "Mula", "Purva Ashadha", "Uttara Ashadha", "Shravana", "Dhanishta", "Shatabhisha",
        "Purva Bhadrapada", "Uttara Bhadrapada", "Revati"
    )
    private val NAKSHATRAS_OR = arrayOf(
        "ଅଶ୍ୱିନୀ", "ଭରଣୀ", "କୃତ୍ତିକା", "ରୋହିଣୀ", "ମୃଗଶିରା", "ଆର୍ଦ୍ରା",
        "ପୁନର୍ବସୁ", "ପୁଷ୍ୟା", "ଅଶ୍ଳେଷା", "ମଘା", "ପୂର୍ବା ଫାଲ୍ଗୁନୀ", "ଉତ୍ତରା ଫାଲ୍ଗୁନୀ",
        "ହସ୍ତା", "ଚିତ୍ରା", "ସ୍ୱାତୀ", "ବିଶାଖା", "ଅନୁରାଧା", "ଜ୍ୟେଷ୍ଠା",
        "ମୂଳା", "ପୂର୍ବାଷାଢ଼ା", "ଉତ୍ତରାଷାଢ଼ା", "ଶ୍ରବଣା", "ଧନିଷ୍ଠା", "ଶତଭିଷା",
        "ପୂର୍ବଭାଦ୍ରପଦ", "ଉତ୍ତରଭାଦ୍ରପଦ", "ରେବତୀ"
    )

    private val YOGAS_EN = arrayOf(
        "Vishkumbha", "Priti", "Ayushman", "Saubhagya", "Shobhana", "Atiganda",
        "Sukarma", "Dhriti", "Shula", "Ganda", "Vriddhi", "Dhruva",
        "Vyaghata", "Harshana", "Vajra", "Siddhi", "Vyatipata", "Variyana",
        "Parigha", "Shiva", "Siddha", "Sadhya", "Shubha", "Shukla",
        "Brahma", "Indra", "Vaidhriti"
    )
    private val YOGAS_OR = arrayOf(
        "ବିଷ୍କୁମ୍ଭ", "ପ୍ରୀତି", "ଆୟୁଷ୍ମାନ", "ସୌଭାଗ୍ୟ", "ଶୋଭନ", "ଅତିଗଣ୍ଡ",
        "ସୁକର୍ମା", "ଧୃତି", "ଶୂଳ", "ଗଣ୍ଡ", "ବୃଦ୍ଧି", "ଧ୍ରୁବ",
        "ବ୍ୟାଘାତ", "ହର୍ଷଣ", "ବଜ୍ର", "ସିଦ୍ଧି", "ବ୍ୟତୀପାତ", "ବରୀୟାନ",
        "ପରିଘ", "ଶିବ", "ସିଦ୍ଧ", "ସାଧ୍ୟ", "ଶୁଭ", "ଶୁକ୍ଳ",
        "ବ୍ରହ୍ମ", "ଇନ୍ଦ୍ର", "ବୈଧୃତି"
    )

    private val KARANAS_MOVABLE_EN = arrayOf("Bava", "Balava", "Kaulava", "Taitila", "Garaja", "Vanija", "Vishti")
    private val KARANAS_MOVABLE_OR = arrayOf("ବବ", "ବାଳବ", "କୌଳବ", "ତୈତିଳ", "ଗରଜ", "ବଣିଜ", "ବିଷ୍ଟି")

    private val RASIS_EN = arrayOf(
        "Mesha", "Brusha", "Mithuna", "Karkata", "Singha", "Kanya",
        "Tula", "Bichha", "Dhanu", "Makara", "Kumbha", "Mina"
    )
    private val RASIS_OR = arrayOf(
        "ମେଷ", "ବୃଷ", "ମିଥୁନ", "କର୍କଟ", "ସିଂହ", "କନ୍ୟା",
        "ତୁଳା", "ବିଛା", "ଧନୁ", "ମକର", "କୁମ୍ଭ", "ମୀନ"
    )

    private val liveSolarMinutesByDate = java.util.concurrent.ConcurrentHashMap<String, Pair<Int, Int>>()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    private val moshi: Moshi by lazy { Moshi.Builder().build() }
    private val mapAdapter by lazy {
        val type = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        moshi.adapter<Map<String, Any?>>(type)
    }

    private val _state = MutableStateFlow(OdiaPanjikaAutoSyncState())
    val state: StateFlow<OdiaPanjikaAutoSyncState> = _state.asStateFlow()

    fun toOdiaDigits(value: Int): String = toOdiaDigits(value.toString())

    fun toOdiaDigits(text: String): String = buildString(text.length) {
        for (ch in text) {
            if (ch in '0'..'9') append(ODIA_DIGITS[ch - '0']) else append(ch)
        }
    }

    fun selectEdition(context: Context, edition: OdiaPanjikaEdition) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_EDITION, edition.id)
            .apply()
        val updatedToday = computePanjikaForToday(edition)
        _state.value = _state.value.copy(
            selectedEdition = edition,
            todayPanjika = updatedToday
        )
    }

    fun loadSavedEdition(context: Context): OdiaPanjikaEdition {
        val savedId = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_EDITION, OdiaPanjikaEdition.KOHINOOR.id)
        return OdiaPanjikaEdition.entries.firstOrNull { it.id == savedId } ?: OdiaPanjikaEdition.KOHINOOR
    }

    fun scheduleAutoUpdates(context: Context) {
        try {
            val appCtx = context.applicationContext
            restoreCachedSolarEphemeris(appCtx)
            val edition = loadSavedEdition(appCtx)
            _state.value = _state.value.copy(
                selectedEdition = edition,
                todayPanjika = computePanjikaForToday(edition),
                liveSolarDaysCached = liveSolarMinutesByDate.size,
                lastAutoSyncedAtMs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getLong(KEY_LAST_SYNC_MS, 0L)
            )

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val periodicWork = PeriodicWorkRequestBuilder<OdiaCalendarPanjikaAutoUpdateWorker>(
                6L,
                TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15L, TimeUnit.MINUTES)
                .addTag(OdiaCalendarPanjikaAutoUpdateWorker.TAG)
                .build()

            WorkManager.getInstance(appCtx).enqueueUniquePeriodicWork(
                OdiaCalendarPanjikaAutoUpdateWorker.WORK_NAME_PERIODIC,
                ExistingPeriodicWorkPolicy.KEEP,
                periodicWork
            )

            val immediateWork = OneTimeWorkRequestBuilder<OdiaCalendarPanjikaAutoUpdateWorker>()
                .setConstraints(constraints)
                .addTag(OdiaCalendarPanjikaAutoUpdateWorker.TAG)
                .build()

            WorkManager.getInstance(appCtx).enqueueUniqueWork(
                OdiaCalendarPanjikaAutoUpdateWorker.WORK_NAME_IMMEDIATE,
                ExistingWorkPolicy.KEEP,
                immediateWork
            )
        } catch (e: Exception) {
            Log.w(TAG, "Unable to schedule OdiaCalendarPanjikaAutoUpdateWorker: ${e.message}")
        }
    }

    suspend fun refreshNow(context: Context, forceNetwork: Boolean = false): OdiaPanjikaAutoSyncState =
        withContext(Dispatchers.IO) {
            val appCtx = context.applicationContext
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val edition = loadSavedEdition(appCtx)
            restoreCachedSolarEphemeris(appCtx)

            val nowMs = System.currentTimeMillis()
            val lastSync = prefs.getLong(KEY_LAST_SYNC_MS, 0L)
            if (!forceNetwork && nowMs - lastSync < 3L * 3600_000L && liveSolarMinutesByDate.isNotEmpty()) {
                val refreshed = _state.value.copy(
                    selectedEdition = edition,
                    todayPanjika = computePanjikaForToday(edition),
                    liveSolarDaysCached = liveSolarMinutesByDate.size,
                    lastAutoSyncedAtMs = lastSync,
                    isSyncing = false
                )
                _state.value = refreshed
                return@withContext refreshed
            }

            _state.value = _state.value.copy(isSyncing = true, selectedEdition = edition)

            var liveFetchedDays = 0
            try {
                val url = "https://api.open-meteo.com/v1/forecast?latitude=$BALASORE_LAT&longitude=$BALASORE_LON&daily=sunrise,sunset&forecast_days=16&timezone=Asia%2FKolkata"
                val req = Request.Builder().url(url).get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        val parsed = parseOpenMeteoSolarEphemeris(body)
                        if (parsed.isNotEmpty()) {
                            liveSolarMinutesByDate.putAll(parsed)
                            liveFetchedDays = parsed.size
                            persistSolarEphemerisCache(appCtx, parsed)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Live solar ephemeris fetch fell back to astronomical formula: ${e.message}")
            }

            val todayPanjika = computePanjikaForToday(edition)
            val sourceDesc = if (liveFetchedDays > 0 || liveSolarMinutesByDate.isNotEmpty()) {
                "Auto-Updated • Balasore Live Solar API + Drik Panchanga (${edition.titleEn})"
            } else {
                "Offline Astronomical Engine • Balasore 21.49°N (${edition.titleEn})"
            }

            runCatching {
                val db = AppDatabase.getInstance(appCtx)
                val snapshotJson = mapAdapter.toJson(
                    mapOf(
                        "isoDate" to todayPanjika.isoDate,
                        "edition" to edition.id,
                        "odiaSal" to todayPanjika.odiaSalYear,
                        "solarMasaOr" to todayPanjika.solarMasaOr,
                        "tithiOr" to "${todayPanjika.pakshaOr} ${todayPanjika.tithiNameOr}",
                        "nakshatraOr" to todayPanjika.nakshatraNameOr,
                        "sunrise" to todayPanjika.sunriseTime,
                        "sunset" to todayPanjika.sunsetTime,
                        "liveSolarDaysCached" to liveSolarMinutesByDate.size
                    )
                )
                db.smartHubSnapshotDao().upsertSnapshot(
                    SmartHubSnapshotEntity(
                        moduleKey = "odia_calendar_panjika_auto_sync",
                        statusBadge = "AUTO-SYNCED",
                        summaryText = "${todayPanjika.solarMasaOr} ${toOdiaDigits(todayPanjika.solarDayNumber)} • ${todayPanjika.tithiNameOr} • ${todayPanjika.nakshatraNameOr}",
                        payloadJson = snapshotJson,
                        sourceLabel = sourceDesc,
                        updatedAtMs = nowMs
                    )
                )
            }

            prefs.edit().putLong(KEY_LAST_SYNC_MS, nowMs).apply()

            val nextState = OdiaPanjikaAutoSyncState(
                selectedEdition = edition,
                todayPanjika = todayPanjika,
                isSyncing = false,
                lastAutoSyncedAtMs = nowMs,
                liveSolarDaysCached = liveSolarMinutesByDate.size,
                autoSyncSource = sourceDesc,
                autoUpdateEnabled = true
            )
            _state.value = nextState
            nextState
        }

    @Suppress("UNCHECKED_CAST")
    fun parseOpenMeteoSolarEphemeris(jsonText: String): Map<String, Pair<Int, Int>> {
        if (jsonText.isBlank()) return emptyMap()
        val root = runCatching { mapAdapter.fromJson(jsonText) }.getOrNull() ?: return emptyMap()
        val daily = root["daily"] as? Map<String, Any?> ?: return emptyMap()
        val dates = daily["time"] as? List<Any?> ?: return emptyMap()
        val sunrises = daily["sunrise"] as? List<Any?> ?: return emptyMap()
        val sunsets = daily["sunset"] as? List<Any?> ?: return emptyMap()
        val count = minOf(dates.size, sunrises.size, sunsets.size)
        val out = LinkedHashMap<String, Pair<Int, Int>>(count)
        for (i in 0 until count) {
            val d = dates[i]?.toString()?.trim().orEmpty()
            val sr = parseIsoLocalTimeToMinutes(sunrises[i]?.toString().orEmpty())
            val ss = parseIsoLocalTimeToMinutes(sunsets[i]?.toString().orEmpty())
            if (d.length == 10 && sr != null && ss != null) {
                out[d] = sr to ss
            }
        }
        return out
    }

    private fun parseIsoLocalTimeToMinutes(isoDateTime: String): Int? {
        val tIndex = isoDateTime.indexOf('T')
        if (tIndex < 0 || tIndex + 5 >= isoDateTime.length) return null
        val hh = isoDateTime.substring(tIndex + 1, tIndex + 3).toIntOrNull() ?: return null
        val mm = isoDateTime.substring(tIndex + 4, tIndex + 6).toIntOrNull() ?: return null
        return hh * 60 + mm
    }

    private fun persistSolarEphemerisCache(context: Context, map: Map<String, Pair<Int, Int>>) {
        val serialized = mapAdapter.toJson(map.mapValues { listOf(it.value.first, it.value.second) })
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SOLAR_CACHE_JSON, serialized)
            .apply()
    }

    private fun restoreCachedSolarEphemeris(context: Context) {
        if (liveSolarMinutesByDate.isNotEmpty()) return
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SOLAR_CACHE_JSON, null)
            .orEmpty()
        if (raw.isBlank()) return
        val parsed = runCatching { mapAdapter.fromJson(raw) }.getOrNull() ?: return
        for ((dateKey, v) in parsed) {
            val pairList = v as? List<*> ?: continue
            if (pairList.size == 2) {
                val sr = (pairList[0] as? Number)?.toInt() ?: continue
                val ss = (pairList[1] as? Number)?.toInt() ?: continue
                liveSolarMinutesByDate[dateKey] = sr to ss
            }
        }
    }

    fun computePanjikaForToday(edition: OdiaPanjikaEdition = OdiaPanjikaEdition.KOHINOOR): OdiaPanjikaDay {
        val cal = Calendar.getInstance(IST_TZ)
        return computePanjikaForDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
            edition = edition
        )
    }

    fun buildMonthCalendar(
        year: Int,
        month: Int,
        edition: OdiaPanjikaEdition = OdiaPanjikaEdition.KOHINOOR
    ): OdiaCalendarMonthData {
        val cal = Calendar.getInstance(IST_TZ).apply {
            clear()
            set(year, month - 1, 1, 6, 0, 0)
        }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1

        val days = (1..daysInMonth).map { d ->
            computePanjikaForDate(year, month, d, edition)
        }

        val firstDay = days.first()
        val lastDay = days.last()
        val headerOr = if (firstDay.solarMasaOr == lastDay.solarMasaOr) {
            "${firstDay.solarMasaOr} ${toOdiaDigits(firstDay.odiaSalYear)} ସାଲ"
        } else {
            "${firstDay.solarMasaOr} – ${lastDay.solarMasaOr} ${toOdiaDigits(lastDay.odiaSalYear)} ସାଲ"
        }
        val headerEn = if (firstDay.solarMasaEn == lastDay.solarMasaEn) {
            "${firstDay.solarMasaEn} (Odia Sal ${firstDay.odiaSalYear})"
        } else {
            "${firstDay.solarMasaEn} – ${lastDay.solarMasaEn} (Odia Sal ${lastDay.odiaSalYear})"
        }

        return OdiaCalendarMonthData(
            year = year,
            month = month,
            gregorianMonthNameEn = GREGORIAN_MONTHS[(month - 1).coerceIn(0, 11)],
            odiaSolarMonthsHeaderOr = headerOr,
            odiaSolarMonthsHeaderEn = headerEn,
            odiaSalYear = lastDay.odiaSalYear,
            leadingBlankCells = firstDayOfWeek,
            days = days,
            edition = edition
        )
    }

    fun computePanjikaForDate(
        year: Int,
        month: Int,
        day: Int,
        edition: OdiaPanjikaEdition = OdiaPanjikaEdition.KOHINOOR
    ): OdiaPanjikaDay {
        val cal = Calendar.getInstance(IST_TZ).apply {
            clear()
            set(year, month - 1, day, 6, 0, 0)
        }
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val isoDate = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

        val livePair = liveSolarMinutesByDate[isoDate]
        val (baseSunriseMin, baseSunsetMin) = livePair ?: estimateBalasoreSunriseSunsetMinutes(cal.get(Calendar.DAY_OF_YEAR))
        val sunriseMin = (baseSunriseMin + edition.solarMinuteOffset).coerceIn(290, 410)
        val sunsetMin = (baseSunsetMin + edition.solarMinuteOffset).coerceIn(990, 1140)
        val dayDurationMin = (sunsetMin - sunriseMin).coerceAtLeast(600)

        val utcHourAtSunrise = (sunriseMin / 60.0) - 5.5
        val jd = julianDay(year, month, day, utcHourAtSunrise)
        val ayanamsa = lahiriAyanamsaDegrees(jd)
        val sunSidereal = normalizeDegrees(tropicalSunLongitude(jd) - ayanamsa)
        val moonSidereal = normalizeDegrees(tropicalMoonLongitude(jd) - ayanamsa)

        val prevSunSidereal = normalizeDegrees(tropicalSunLongitude(jd - 1.0) - ayanamsa)
        val solarMasaIndex = floor(sunSidereal / 30.0).toInt().coerceIn(0, 11)
        val prevSolarMasaIndex = floor(prevSunSidereal / 30.0).toInt().coerceIn(0, 11)
        val isSankranti = solarMasaIndex != prevSolarMasaIndex
        val solarDayNumber = (floor(sunSidereal % 30.0).toInt() + 1).coerceIn(1, 32)

        val elongation = normalizeDegrees(moonSidereal - sunSidereal)
        val tithiIndex = floor(elongation / 12.0).toInt().coerceIn(0, 29)
        val tithiNumber = tithiIndex + 1
        val tithiProgress = (((elongation % 12.0) / 12.0) * 100.0).roundToInt().coerceIn(1, 99)
        val isShukla = tithiNumber <= 15
        val pakshaEn = if (isShukla) "Shukla Paksha" else "Krishna Paksha"
        val pakshaOr = if (isShukla) "ଶୁକ୍ଳ ପକ୍ଷ" else "କୃଷ୍ଣ ପକ୍ଷ"

        val lunarMasaIndex = if (isShukla) solarMasaIndex else (solarMasaIndex + 1) % 12
        val nakshatraIndex = floor(moonSidereal / (360.0 / 27.0)).toInt().coerceIn(0, 26)
        val yogaIndex = floor(normalizeDegrees(sunSidereal + moonSidereal) / (360.0 / 27.0)).toInt().coerceIn(0, 26)
        val halfTithiIndex = floor(elongation / 6.0).toInt().coerceIn(0, 59)
        val (karanaEn, karanaOr) = resolveKarana(halfTithiIndex)

        val moonRasiIndex = floor(moonSidereal / 30.0).toInt().coerceIn(0, 11)
        val chandrashtamaIndex = (moonRasiIndex + 5) % 12

        val odiaSal = if (month > 9 || (month == 9 && day >= 15)) year - 592 else year - 593
        val sakaYear = if (month > 3 || (month == 3 && day >= 22)) year - 78 else year - 79

        val eighthMin = dayDurationMin / 8.0
        val rahuSegment = when (dow) {
            1 -> 7; 2 -> 1; 3 -> 6; 4 -> 4; 5 -> 5; 6 -> 3; else -> 2
        }
        val yamaSegment = when (dow) {
            1 -> 4; 2 -> 3; 3 -> 2; 4 -> 1; 5 -> 0; 6 -> 6; else -> 5
        }
        val kalaSegment = when (dow) {
            1 -> 3; 2 -> 1; 3 -> 5; 4 -> 2; 5 -> 6; 6 -> 4; else -> 0
        }
        val baraSegment = when (dow) {
            1 -> 4; 2 -> 6; 3 -> 1; 4 -> 5; 5 -> 2; 6 -> 3; else -> 0
        }

        val rahuStart = sunriseMin + (rahuSegment * eighthMin).roundToInt()
        val rahuEnd = sunriseMin + ((rahuSegment + 1) * eighthMin).roundToInt()
        val yamaStart = sunriseMin + (yamaSegment * eighthMin).roundToInt()
        val yamaEnd = sunriseMin + ((yamaSegment + 1) * eighthMin).roundToInt()
        val kalaStart = sunriseMin + (kalaSegment * eighthMin).roundToInt()
        val kalaEnd = sunriseMin + ((kalaSegment + 1) * eighthMin).roundToInt()
        val baraStart = sunriseMin + (baraSegment * eighthMin).roundToInt()
        val baraEnd = sunriseMin + ((baraSegment + 1) * eighthMin).roundToInt()

        val solarNoonMin = sunriseMin + (dayDurationMin / 2)
        val abhijitStart = solarNoonMin - 24
        val abhijitEnd = solarNoonMin + 24

        val amritaStart = sunriseMin + when (dow) {
            1 -> 95; 2 -> 55; 3 -> 140; 4 -> 80; 5 -> 60; 6 -> 110; else -> 150
        }
        val amritaEnd = amritaStart + 115
        val mahendraStart = sunsetMin - 185
        val mahendraEnd = mahendraStart + 85

        val isPurnima = tithiNumber == 15
        val isAmavasya = tithiNumber == 30
        val isEkadashi = tithiNumber == 11 || tithiNumber == 26

        val auspiciousNakshatra = nakshatraIndex in setOf(3, 4, 7, 11, 12, 14, 16, 20, 21, 25, 26)
        val auspiciousTithi = tithiNumber in setOf(2, 3, 5, 7, 10, 11, 13, 17, 18, 20, 22)
        val nonKharaSolarMonth = solarMasaIndex in setOf(0, 1, 2, 7, 9, 10)
        val isShubhaBibaha = nonKharaSolarMonth && auspiciousNakshatra && auspiciousTithi && dow in setOf(1, 2, 4, 5, 6)
        val isGruhaPravesh = solarMasaIndex in setOf(0, 1, 7, 9, 10) && auspiciousNakshatra && tithiNumber in setOf(2, 3, 5, 7, 10, 11, 12, 13) && dow in setOf(2, 4, 5, 6)

        val events = detectOdiaEventsForDay(
            month = month,
            day = day,
            dow = dow,
            solarMasaIndex = solarMasaIndex,
            lunarMasaIndex = lunarMasaIndex,
            tithiNumber = tithiNumber,
            isSankranti = isSankranti,
            isPurnima = isPurnima,
            isAmavasya = isAmavasya,
            isEkadashi = isEkadashi,
            isShubhaBibaha = isShubhaBibaha,
            isGruhaPravesh = isGruhaPravesh,
            edition = edition
        )
        val isHoliday = dow == 1 || events.any { it.kind == OdiaEventKind.MAJOR_FESTIVAL }

        return OdiaPanjikaDay(
            year = year,
            month = month,
            dayOfMonth = day,
            isoDate = isoDate,
            dayOfWeekIndex = dow,
            weekdayEn = WEEKDAYS_EN[dow - 1],
            weekdayOr = WEEKDAYS_OR[dow - 1],
            odiaDayNumeral = toOdiaDigits(day),
            odiaSalYear = odiaSal,
            sakaYear = sakaYear,
            solarMasaEn = ODIA_MASAS_EN[solarMasaIndex],
            solarMasaOr = ODIA_MASAS_OR[solarMasaIndex],
            solarDayNumber = solarDayNumber,
            lunarMasaEn = ODIA_MASAS_EN[lunarMasaIndex],
            lunarMasaOr = ODIA_MASAS_OR[lunarMasaIndex],
            pakshaEn = pakshaEn,
            pakshaOr = pakshaOr,
            tithiNumber = tithiNumber,
            tithiNameEn = TITHIS_EN[tithiIndex],
            tithiNameOr = TITHIS_OR[tithiIndex],
            tithiProgressPercent = tithiProgress,
            nakshatraNameEn = NAKSHATRAS_EN[nakshatraIndex],
            nakshatraNameOr = NAKSHATRAS_OR[nakshatraIndex],
            yogaNameEn = YOGAS_EN[yogaIndex],
            yogaNameOr = YOGAS_OR[yogaIndex],
            karanaNameEn = karanaEn,
            karanaNameOr = karanaOr,
            chandraRasiEn = RASIS_EN[moonRasiIndex],
            chandraRasiOr = RASIS_OR[moonRasiIndex],
            chandrashtamaEn = RASIS_EN[chandrashtamaIndex],
            chandrashtamaOr = RASIS_OR[chandrashtamaIndex],
            sunriseTime = formatMinutesAs12Hour(sunriseMin),
            sunsetTime = formatMinutesAs12Hour(sunsetMin),
            amritaBela = "${formatMinutesAs12Hour(amritaStart)} – ${formatMinutesAs12Hour(amritaEnd)}",
            mahendraBela = "${formatMinutesAs12Hour(mahendraStart)} – ${formatMinutesAs12Hour(mahendraEnd)}",
            abhijitMuhurta = "${formatMinutesAs12Hour(abhijitStart)} – ${formatMinutesAs12Hour(abhijitEnd)}",
            rahuKala = "${formatMinutesAs12Hour(rahuStart)} – ${formatMinutesAs12Hour(rahuEnd)}",
            kalaBela = "${formatMinutesAs12Hour(kalaStart)} – ${formatMinutesAs12Hour(kalaEnd)}",
            baraBela = "${formatMinutesAs12Hour(baraStart)} – ${formatMinutesAs12Hour(baraEnd)}",
            yamaganda = "${formatMinutesAs12Hour(yamaStart)} – ${formatMinutesAs12Hour(yamaEnd)}",
            isPurnima = isPurnima,
            isAmavasya = isAmavasya,
            isEkadashi = isEkadashi,
            isSankranti = isSankranti,
            isShubhaBibahaDay = isShubhaBibaha,
            isGruhaPraveshDay = isGruhaPravesh,
            isOdishaHoliday = isHoliday,
            events = events,
            edition = edition,
            solarSourceLive = livePair != null
        )
    }

    private fun detectOdiaEventsForDay(
        month: Int,
        day: Int,
        dow: Int,
        solarMasaIndex: Int,
        lunarMasaIndex: Int,
        tithiNumber: Int,
        isSankranti: Boolean,
        isPurnima: Boolean,
        isAmavasya: Boolean,
        isEkadashi: Boolean,
        isShubhaBibaha: Boolean,
        isGruhaPravesh: Boolean,
        edition: OdiaPanjikaEdition
    ): List<OdiaCalendarEvent> {
        val list = mutableListOf<OdiaCalendarEvent>()

        if (isSankranti) {
            when (solarMasaIndex) {
                0 -> list.add(
                    OdiaCalendarEvent(
                        titleEn = "Pana Sankranti & Odia New Year (Maha Vishuba)",
                        titleOr = "ପଣା ସଂକ୍ରାନ୍ତି ଓ ଓଡ଼ିଆ ନବବର୍ଷ",
                        kind = OdiaEventKind.MAJOR_FESTIVAL,
                        detailEn = "Odia New Year celebrated with Chhatua-Pana offering & Chandaneswar Chadak Mela culmination.",
                        detailOr = "ଛତୁଆ ପଣା ଭୋଗ ଓ ଚନ୍ଦନେଶ୍ୱର ଚଡ଼କ ମେଳା ସମାପ୍ତି ପର୍ବ ।"
                    )
                )
                2 -> list.add(
                    OdiaCalendarEvent(
                        titleEn = "Raja Sankranti (Mithuna Sankranti)",
                        titleOr = "ରଜ ସଂକ୍ରାନ୍ତି (ମିଥୁନ ସଂକ୍ରାନ୍ତି)",
                        kind = OdiaEventKind.MAJOR_FESTIVAL,
                        detailEn = "Odisha's iconic 3-day festival of womanhood, Poda Pitha, swings (Doli) & Raja Pana.",
                        detailOr = "ଓଡ଼ିଶାର ଗଣପର୍ବ ରଜ — ପୋଡ଼ପିଠା, ଦୋଳି ଓ ରଜପାନ ।"
                    )
                )
                8 -> list.add(
                    OdiaCalendarEvent(
                        titleEn = "Dhanu Sankranti & Pahili Bhoga",
                        titleOr = "ଧନୁ ସଂକ୍ରାନ୍ତି ଓ ପହିଲି ଭୋଗ",
                        kind = OdiaEventKind.SANKRANTI,
                        detailEn = "Beginning of sacred Pahili Bhoga at Sri Jagannath Puri & Emami Jagannath Balasore.",
                        detailOr = "ଶ୍ରୀମନ୍ଦିର ଓ ବାଲେଶ୍ୱର ଜଗନ୍ନାଥ ମନ୍ଦିରରେ ପହିଲି ଭୋଗ ଆରମ୍ଭ ।"
                    )
                )
                9 -> list.add(
                    OdiaCalendarEvent(
                        titleEn = "Makara Sankranti & Makara Chaula",
                        titleOr = "ମକର ସଂକ୍ରାନ୍ତି ଓ ମକର ଚାଉଳ",
                        kind = OdiaEventKind.MAJOR_FESTIVAL,
                        detailEn = "Uttarayana harvest festival across Balasore, Remuna & Nilagiri with Makara Chaula.",
                        detailOr = "ଉତ୍ତରାୟଣ ପର୍ବ — ମକର ଚାଉଳ ଭୋଗ ଓ ବାଲେଶ୍ୱର ମକର ମେଳା ।"
                    )
                )
                else -> list.add(
                    OdiaCalendarEvent(
                        titleEn = "${ODIA_MASAS_EN[solarMasaIndex]} Sankranti",
                        titleOr = "${ODIA_MASAS_OR[solarMasaIndex]} ସଂକ୍ରାନ୍ତି",
                        kind = OdiaEventKind.SANKRANTI,
                        detailEn = "Sun enters ${RASIS_EN[solarMasaIndex]} Rasi — first day of Odia ${ODIA_MASAS_EN[solarMasaIndex]} month.",
                        detailOr = "ସୂର୍ଯ୍ୟଙ୍କ ${RASIS_OR[solarMasaIndex]} ରାଶି ସଂକ୍ରମଣ ଓ ନୂତନ ସୌର ମାସ ଆରମ୍ଭ ।"
                    )
                )
            }
        }

        if (month == 4 && day == 1) {
            list.add(
                OdiaCalendarEvent(
                    titleEn = "Utkala Dibasa (Odisha Foundation Day)",
                    titleOr = "ଉତ୍କଳ ଦିବସ (ଓଡ଼ିଶା ପ୍ରତିଷ୍ଠା ଦିବସ)",
                    kind = OdiaEventKind.MAJOR_FESTIVAL,
                    detailEn = "Commemorating the formation of Odisha state on 1 April 1936.",
                    detailOr = "୧୯୩୬ ଏପ୍ରିଲ ୧ରେ ସ୍ୱତନ୍ତ୍ର ଓଡ଼ିଶା ପ୍ରଦେଶ ଗଠନ ସ୍ମୃତି ଦିବସ ।"
                )
            )
        }
        if (month == 1 && day == 26) {
            list.add(
                OdiaCalendarEvent(
                    titleEn = "Republic Day",
                    titleOr = "ସାଧାରଣତନ୍ତ୍ର ଦିବସ",
                    kind = OdiaEventKind.MAJOR_FESTIVAL,
                    detailEn = "National Holiday • Balasore Police Line Parade Ground celebrations.",
                    detailOr = "ଜାତୀୟ ଛୁଟିଦିନ • ବାଲେଶ୍ୱର ପୋଲିସ ଲାଇନ ପଡ଼ିଆରେ ପ୍ୟାରେଡ୍ ।"
                )
            )
        }
        if (month == 8 && day == 15) {
            list.add(
                OdiaCalendarEvent(
                    titleEn = "Independence Day",
                    titleOr = "ସ୍ୱାଧୀନତା ଦିବସ",
                    kind = OdiaEventKind.MAJOR_FESTIVAL,
                    detailEn = "National Holiday across Odisha & Balasore district.",
                    detailOr = "ଜାତୀୟ ସ୍ୱାଧୀନତା ଦିବସ ।"
                )
            )
        }

        when {
            lunarMasaIndex == 9 && tithiNumber == 5 -> list.add(
                OdiaCalendarEvent(
                    titleEn = "Vasant Panchami (Saraswati Puja)",
                    titleOr = "ବସନ୍ତ ପଞ୍ଚମୀ (ସରସ୍ୱତୀ ପୂଜା)",
                    kind = OdiaEventKind.MAJOR_FESTIVAL,
                    detailEn = "Worship of Maa Saraswati across schools, FM University & Balasore educational hubs.",
                    detailOr = "ବିଦ୍ୟାଦାତ୍ରୀ ମାଆ ସରସ୍ୱତୀଙ୍କ ପୂଜା ଓ ବସନ୍ତ ଉତ୍ସବ ।"
                )
            )
            lunarMasaIndex == 10 && tithiNumber == 29 -> list.add(
                OdiaCalendarEvent(
                    titleEn = "Maha Shivaratri (Jagara Yatra)",
                    titleOr = "ମହାଶିବରାତ୍ରୀ (ଜାଗର ଯାତ୍ରା)",
                    kind = OdiaEventKind.MAJOR_FESTIVAL,
                    detailEn = "All-night Jagara Mahadeepa at Panchalingeswar, Chandaneswar & Bhusandheswar shrines.",
                    detailOr = "ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର, ଚନ୍ଦନେଶ୍ୱର ଓ ଭୂଷଣ୍ଡେଶ୍ୱର ପୀଠରେ ମହାଦୀପ ଉତ୍ସବ ।"
                )
            )
            lunarMasaIndex == 10 && isPurnima -> list.add(
                OdiaCalendarEvent(
                    titleEn = "Dola Purnima & Holi",
                    titleOr = "ଦୋଳ ପୂର୍ଣ୍ଣିମା ଓ ହୋଲି",
                    kind = OdiaEventKind.MAJOR_FESTIVAL,
                    detailEn = "Sacred Dola Melana procession & unveiling of the new annual Odia Panjika.",
                    detailOr = "ଦୋଳ ମେଳଣ ଓ ନୂତନ ବର୍ଷର ଓଡ଼ିଆ ପାଞ୍ଜି ପଠନ ପର୍ବ ।"
                )
            )
            lunarMasaIndex == 0 && tithiNumber == 3 -> list.add(
                OdiaCalendarEvent(
                    titleEn = "Akshaya Tritiya (Chandan Yatra & Akhi Muthi)",
                    titleOr = "ଅକ୍ଷୟ ତୃତୀୟା (ଅଖିମୁଠି ଅନୁକୂଳ)",
                    kind = OdiaEventKind.MAJOR_FESTIVAL,
                    detailEn = "Auspicious start of paddy sowing & Rath construction in Puri.",
                    detailOr = "ଚାଷ ଅନୁକୂଳ ଅଖିମୁଠି ଓ ଶ୍ରୀଜଗନ୍ନାଥଙ୍କ ଚନ୍ଦନ ଯାତ୍ରା ଆରମ୍ଭ ।"
                )
            )
            lunarMasaIndex == 1 && isAmavasya -> list.add(
                OdiaCalendarEvent(
                    titleEn = "Sabitri Brata (Sabitri Amavasya)",
                    titleOr = "ସାବିତ୍ରୀ ବ୍ରତ (ସାବିତ୍ରୀ ଅମାବାସ୍ୟା)",
                    kind = OdiaEventKind.MAJOR_FESTIVAL,
                    detailEn = "Sacred fasting ritual observed by married Odia women with seasonal mangoes & jackfruit.",
                    detailOr = "ଓଡ଼ିଆ ସଧବା ନାରୀଙ୍କ ପବିତ୍ର ସାବିତ୍ରୀ ବ୍ରତ ।"
                )
            )
            lunarMasaIndex == 2 && tithiNumber == 2 -> list.add(
                OdiaCalendarEvent(
                    titleEn = "Rath Yatra (Gundicha Yatra)",
                    titleOr = "ଶ୍ରୀଗୁଣ୍ଡିଚା ରଥଯାତ୍ରା",
                    kind = OdiaEventKind.MAJOR_FESTIVAL,
                    detailEn = "Grand Chariot Festival at Puri, Emami Jagannath & Nilagiri Jagannath Temple.",
                    detailOr = "ପୁରୀ, ଇମାମୀ ଜଗନ୍ନାଥ ଓ ନୀଳଗିରିରେ ବିଶ୍ୱପ୍ରସିଦ୍ଧ ରଥଯାତ୍ରା ।"
                )
            )
            lunarMasaIndex == 3 && isPurnima -> list.add(
                OdiaCalendarEvent(
                    titleEn = "Gamha Purnima & Raksha Bandhan",
                    titleOr = "ଗହ୍ମା ପୂର୍ଣ୍ଣିମା ଓ ରାକ୍ଷୀ ପୂର୍ଣ୍ଣିମା",
                    kind = OdiaEventKind.MAJOR_FESTIVAL,
                    detailEn = "Birthday of Lord Balabhadra, worship of cattle & Rakhi festival.",
                    detailOr = "ପ୍ରଭୁ ବଳଭଦ୍ରଙ୍କ ଜନ୍ମୋତ୍ସବ, ଗୋ-ପୂଜା ଓ ରାକ୍ଷୀ ବନ୍ଧନ ।"
                )
            )
            lunarMasaIndex == 4 && tithiNumber == 4 -> list.add(
                OdiaCalendarEvent(
                    titleEn = "Ganesh Chaturthi",
                    titleOr = "ଗଣେଶ ଚତୁର୍ଥୀ",
                    kind = OdiaEventKind.MAJOR_FESTIVAL,
                    detailEn = "Grand Ganesh Puja pandals across Balasore Town, Remuna & Soro.",
                    detailOr = "ଶ୍ରୀଗଣେଶ ପୂଜା ଉତ୍ସବ ।"
                )
            )
            lunarMasaIndex == 5 && tithiNumber == 8 -> list.add(
                OdiaCalendarEvent(
                    titleEn = "Maha Ashtami (Durga Puja)",
                    titleOr = "ମହାଷ୍ଟମୀ (ଦୁର୍ଗା ପୂଜା)",
                    kind = OdiaEventKind.MAJOR_FESTIVAL,
                    detailEn = "Sandhi Puja & Pushpanjali across Balasore Durga Puja mandaps.",
                    detailOr = "ବାଲେଶ୍ୱର ଶାରଦୀୟ ଦୁର୍ଗାପୂଜା ମହାଷ୍ଟମୀ ଓ ସନ୍ଧିପୂଜା ।"
                )
            )
            lunarMasaIndex == 5 && tithiNumber == 10 -> list.add(
                OdiaCalendarEvent(
                    titleEn = "Vijaya Dashami (Dussehra)",
                    titleOr = "ବିଜୟା ଦଶମୀ (ଦଶହରା)",
                    kind = OdiaEventKind.MAJOR_FESTIVAL,
                    detailEn = "Victory of Maa Durga & Ravana Podi celebrations in Balasore.",
                    detailOr = "ଦଶହରା ବିଜୟା ଦଶମୀ ଓ ରାବଣ ପୋଡ଼ି ଉତ୍ସବ ।"
                )
            )
            lunarMasaIndex == 5 && isPurnima -> list.add(
                OdiaCalendarEvent(
                    titleEn = "Kumar Purnima",
                    titleOr = "କୁମାର ପୂର୍ଣ୍ଣିମା",
                    kind = OdiaEventKind.MAJOR_FESTIVAL,
                    detailEn = "Moonlight worship of Lord Kartikeya & Maa Gajalakshmi with Chanda Chakata.",
                    detailOr = "କୁଆଁର ପୁନେଇଁ — ଜହ୍ନ ପୂଜା, ଖଇ ଉଖୁଡ଼ା ଓ ଗଜଲକ୍ଷ୍ମୀ ପୂଜା ।"
                )
            )
            lunarMasaIndex == 6 && isAmavasya -> list.add(
                OdiaCalendarEvent(
                    titleEn = "Deepavali & Bada Badua Daka",
                    titleOr = "ଦୀପାବଳି ଓ ବଡ଼ବଡୁଆ ଡାକ",
                    kind = OdiaEventKind.MAJOR_FESTIVAL,
                    detailEn = "Festival of lights, Kaunria Kathi lighting for ancestors & Kali Puja.",
                    detailOr = "ଆଲୋକର ପର୍ବ ଦୀପାବଳି, କାଉଁରିଆ କାଠି ଓ ଶ୍ୟାମାକାଳୀ ପୂଜା ।"
                )
            )
            lunarMasaIndex == 6 && isPurnima -> list.add(
                OdiaCalendarEvent(
                    titleEn = "Kartika Purnima & Boita Bandana",
                    titleOr = "କାର୍ତ୍ତିକ ପୂର୍ଣ୍ଣିମା ଓ ବୋଇତ ବନ୍ଦାଣ",
                    kind = OdiaEventKind.MAJOR_FESTIVAL,
                    detailEn = "Dawn sailing of miniature boats at Budhabalanga river & Chandipur beach.",
                    detailOr = "ଆ କା ମା ବୈ — ବୁଢ଼ାବଳଙ୍ଗ ଓ ଚାନ୍ଦିପୁର ବେଳାଭୂମିରେ ବୋଇତ ବନ୍ଦାଣ ।"
                )
            )
            lunarMasaIndex == 7 && tithiNumber == 23 -> list.add(
                OdiaCalendarEvent(
                    titleEn = "Prathamastami (Enduri Pitha)",
                    titleOr = "ପ୍ରଥମାଷ୍ଟମୀ (ଏଣ୍ଡୁରି ପିଠା ପର୍ବ)",
                    kind = OdiaEventKind.MAJOR_FESTIVAL,
                    detailEn = "Celebrating the eldest child (Podhuan) with turmeric-leaf steamed Enduri Pitha.",
                    detailOr = "ଜ୍ୟେଷ୍ଠ ସନ୍ତାନଙ୍କ ପୋଢୁଆଁ ଓ ହଳଦୀପତ୍ର ଏଣ୍ଡୁରି ପିଠା ପର୍ବ ।"
                )
            )
        }

        if ((solarMasaIndex == 7 || lunarMasaIndex == 7) && dow == 5) {
            list.add(
                OdiaCalendarEvent(
                    titleEn = "Manabasa Gurubara (Maa Lakshmi Puja)",
                    titleOr = "ମାଣବସା ଗୁରୁବାର (ମାଆ ଲକ୍ଷ୍ମୀ ପୂଜା)",
                    kind = OdiaEventKind.MAJOR_FESTIVAL,
                    detailEn = "Sacred Margashira Thursday worship of Goddess Lakshmi with Jhoti Chita & Pitha.",
                    detailOr = "ମାର୍ଗଶିର ଗୁରୁବାର ଝୋଟି ଚିତା, ମାଣବସା ଓ ଲକ୍ଷ୍ମୀପୁରାଣ ପାଠ ।"
                )
            )
        }

        if (isEkadashi) {
            val ekadashiNote = if (edition == OdiaPanjikaEdition.RADHARAMAN) {
                "Srimandira Puri Vaishnava Ekadashi fasting (Radharaman Muktimandap alignment)."
            } else {
                "Sacred Ekadashi Upabasa & Harinam Sankirtan (${edition.titleEn})."
            }
            list.add(
                OdiaCalendarEvent(
                    titleEn = if (tithiNumber == 11) "Shukla Ekadashi Brata" else "Krishna Ekadashi Brata",
                    titleOr = if (tithiNumber == 11) "ଶୁକ୍ଳ ଏକାଦଶୀ ବ୍ରତ" else "କୃଷ୍ଣ ଏକାଦଶୀ ବ୍ରତ",
                    kind = OdiaEventKind.EKADASHI,
                    detailEn = ekadashiNote,
                    detailOr = "ପବିତ୍ର ଏକାଦଶୀ ଉପବାସ ଓ ହରିନାମ ସଙ୍କୀର୍ତ୍ତନ (${edition.titleOr}) ।"
                )
            )
        }

        if (isPurnima && list.none { it.kind == OdiaEventKind.MAJOR_FESTIVAL }) {
            list.add(
                OdiaCalendarEvent(
                    titleEn = "${ODIA_MASAS_EN[lunarMasaIndex]} Purnima",
                    titleOr = "${ODIA_MASAS_OR[lunarMasaIndex]} ପୂର୍ଣ୍ଣିମା",
                    kind = OdiaEventKind.PURNIMA_AMAVASYA,
                    detailEn = "Full Moon day — Satyanarayana Puja & coastal spring tide vigilance at Chandipur.",
                    detailOr = "ପୂର୍ଣ୍ଣିମା ତିଥି — ସତ୍ୟନାରାୟଣ ପୂଜା ଓ ଚାନ୍ଦିପୁରରେ ଉଚ୍ଚ ଜୁଆର ।"
                )
            )
        }

        if (isAmavasya && list.none { it.kind == OdiaEventKind.MAJOR_FESTIVAL }) {
            list.add(
                OdiaCalendarEvent(
                    titleEn = "${ODIA_MASAS_EN[lunarMasaIndex]} Amavasya",
                    titleOr = "${ODIA_MASAS_OR[lunarMasaIndex]} ଅମାବାସ୍ୟା",
                    kind = OdiaEventKind.PURNIMA_AMAVASYA,
                    detailEn = "New Moon day — Pitru Tarpan & Chandipur spring tide cycle.",
                    detailOr = "ଅମାବାସ୍ୟା ତିଥି — ପିତୃ ତର୍ପଣ ଓ ସମୁଦ୍ର ଉଚ୍ଚ ଜୁଆର ।"
                )
            )
        }

        if (isShubhaBibaha) {
            list.add(
                OdiaCalendarEvent(
                    titleEn = "Shubha Bibaha & Mangalik Muhurta",
                    titleOr = "ଶୁଭ ବିବାହ ଓ ମାଙ୍ଗଳିକ ମୁହୂର୍ତ୍ତ",
                    kind = OdiaEventKind.SHUBHA_MUHURTA,
                    detailEn = "Auspicious planetary & Nakshatra alignment for marriage, Brataghara & new ventures.",
                    detailOr = "ବିବାହ, ବ୍ରତଘର ଓ ନୂତନ ଶୁଭକାର୍ଯ୍ୟ ପାଇଁ ପ୍ରଶସ୍ତ ଦିନ ।"
                )
            )
        } else if (isGruhaPravesh) {
            list.add(
                OdiaCalendarEvent(
                    titleEn = "Shubha Gruha Pravesh & Bahana Kraya",
                    titleOr = "ଶୁଭ ଗୃହପ୍ରବେଶ ଓ ବାହନ କ୍ରୟ ଯୋଗ",
                    kind = OdiaEventKind.SHUBHA_MUHURTA,
                    detailEn = "Favorable Muhurta for housewarming, business launch & vehicle purchase.",
                    detailOr = "ଗୃହପ୍ରବେଶ, ବ୍ୟବସାୟ ଆରମ୍ଭ ଓ ନୂତନ ବାହନ କ୍ରୟ ପାଇଁ ଶୁଭ ଯୋଗ ।"
                )
            )
        }

        return list
    }

    private fun resolveKarana(halfTithiIndex: Int): Pair<String, String> {
        return when (halfTithiIndex) {
            0 -> "Kimstughna" to "କିଂସ୍ତୁଘ୍ନ"
            57 -> "Shakuni" to "ଶକୁନି"
            58 -> "Chatushpada" to "ଚତୁଷ୍ପଦ"
            59 -> "Naga" to "ନାଗ"
            else -> {
                val idx = (halfTithiIndex - 1) % 7
                KARANAS_MOVABLE_EN[idx] to KARANAS_MOVABLE_OR[idx]
            }
        }
    }

    private fun julianDay(year: Int, month: Int, day: Int, utcHour: Double): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2.0 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + utcHour / 24.0 + b - 1524.5
    }

    private fun tropicalSunLongitude(jd: Double): Double {
        val d = jd - 2451545.0
        val g = Math.toRadians(normalizeDegrees(357.529 + 0.98560028 * d))
        val q = normalizeDegrees(280.459 + 0.98564736 * d)
        return normalizeDegrees(q + 1.915 * sin(g) + 0.020 * sin(2.0 * g))
    }

    private fun tropicalMoonLongitude(jd: Double): Double {
        val d = jd - 2451545.0
        val l0 = normalizeDegrees(218.3164477 + 13.17639648 * d)
        val mMoon = Math.toRadians(normalizeDegrees(134.9633964 + 13.06499295 * d))
        val mSun = Math.toRadians(normalizeDegrees(357.5291092 + 0.98560028 * d))
        val elongation = Math.toRadians(normalizeDegrees(297.8501921 + 12.19074912 * d))
        val f = Math.toRadians(normalizeDegrees(93.2720950 + 13.22935024 * d))
        val corr = 6.288774 * sin(mMoon) +
            1.274027 * sin(2.0 * elongation - mMoon) +
            0.658314 * sin(2.0 * elongation) +
            0.213618 * sin(2.0 * mMoon) -
            0.185116 * sin(mSun) -
            0.114332 * sin(2.0 * f)
        return normalizeDegrees(l0 + corr)
    }

    private fun lahiriAyanamsaDegrees(jd: Double): Double {
        val yearsSince2000 = (jd - 2451545.0) / 365.2425
        return 23.853056 + yearsSince2000 * (50.29 / 3600.0)
    }

    private fun normalizeDegrees(deg: Double): Double {
        val m = deg % 360.0
        return if (m < 0.0) m + 360.0 else m
    }

    private fun estimateBalasoreSunriseSunsetMinutes(dayOfYear: Int): Pair<Int, Int> {
        val gamma = 2.0 * PI / 365.0 * (dayOfYear - 1)
        val eqTime = 229.18 * (
            0.000075 +
                0.001868 * cos(gamma) -
                0.032077 * sin(gamma) -
                0.014615 * cos(2.0 * gamma) -
                0.040849 * sin(2.0 * gamma)
            )
        val decl = 0.006918 -
            0.399912 * cos(gamma) +
            0.070257 * sin(gamma) -
            0.006758 * cos(2.0 * gamma) +
            0.000907 * sin(2.0 * gamma) -
            0.002697 * cos(3.0 * gamma) +
            0.00148 * sin(3.0 * gamma)
        val latRad = Math.toRadians(BALASORE_LAT)
        val zenithRad = Math.toRadians(90.833)
        val cosHa = ((cos(zenithRad) / (cos(latRad) * cos(decl))) - tan(latRad) * tan(decl))
            .coerceIn(-1.0, 1.0)
        val haDeg = Math.toDegrees(acos(cosHa))
        val tzOffsetMin = 330.0
        val solarNoon = 720.0 - 4.0 * BALASORE_LON - eqTime + tzOffsetMin
        val sunrise = (solarNoon - 4.0 * haDeg).roundToInt()
        val sunset = (solarNoon + 4.0 * haDeg).roundToInt()
        return sunrise to sunset
    }

    fun formatMinutesAs12Hour(totalMinutes: Int): String {
        val wrapped = ((totalMinutes % 1440) + 1440) % 1440
        val h24 = wrapped / 60
        val m = wrapped % 60
        val amPm = if (h24 < 12) "AM" else "PM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.US, "%02d:%02d %s", h12, m, amPm)
    }
}
