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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Top-level calendar tradition switchable across the app.
 */
enum class CalendarSystemTab(
    val id: String,
    val labelEn: String,
    val labelNative: String
) {
    ODIA("odia", "Odia Panjika", "ଓଡ଼ିଆ ପାଞ୍ଜି"),
    ENGLISH("english", "English", "Gregorian"),
    HINDI("hindi", "Hindi Panchang", "हिन्दी पंचांग")
}

/**
 * Hindi Panchang calculation traditions.
 */
enum class HindiPanchangEdition(
    val id: String,
    val titleEn: String,
    val titleHi: String,
    val subtitleEn: String,
    val subtitleHi: String,
    val isPurnimanta: Boolean
) {
    THAKUR_PRASAD_PURNIMANTA(
        id = "thakur_prasad_purnimanta",
        titleEn = "Thakur Prasad (Purnimanta)",
        titleHi = "ठाकुर प्रसाद (पूर्णिमान्त)",
        subtitleEn = "North India & Varanasi Standard • Month ends on Purnima",
        subtitleHi = "काशी व उत्तर भारतीय मानक • पूर्णिमा पर मास समाप्त",
        isPurnimanta = true
    ),
    DRIK_HINDI_AMANTA(
        id = "drik_hindi_amanta",
        titleEn = "Drik Hindi (Amanta)",
        titleHi = "दृक् हिन्दी पंचांग (अमान्त)",
        subtitleEn = "Astronomical Drik Ganita • Month ends on Amavasya",
        subtitleHi = "खगोलीय दृक् गणित • अमावस्या पर मास समाप्त",
        isPurnimanta = false
    )
}

enum class EnglishHolidayKind {
    NATIONAL_PUBLIC,
    BANK_STATE,
    OBSERVANCE,
    SEASONAL
}

data class EnglishCalendarEvent(
    val title: String,
    val kind: EnglishHolidayKind,
    val detail: String,
    val isLiveApiSource: Boolean = false
)

data class EnglishCalendarDay(
    val year: Int,
    val month: Int, // 1..12
    val dayOfMonth: Int,
    val isoDate: String,
    val dayOfWeekIndex: Int, // 1 = Sun .. 7 = Sat
    val weekdayName: String,
    val shortWeekday: String,
    val monthName: String,
    val dayOfYear: Int,
    val daysRemainingInYear: Int,
    val isoWeekNumber: Int,
    val quarter: Int,
    val isLeapYear: Boolean,
    val isWeekend: Boolean,
    val isPublicHoliday: Boolean,
    val moonPhaseLabel: String,
    val moonIlluminationPercent: Int,
    val sunriseTime: String,
    val sunsetTime: String,
    val events: List<EnglishCalendarEvent>
)

data class EnglishCalendarMonthData(
    val year: Int,
    val month: Int,
    val monthName: String,
    val quarterLabel: String,
    val leadingBlankCells: Int,
    val days: List<EnglishCalendarDay>
)

enum class HindiEventKind {
    MAJOR_FESTIVAL,
    VRAT_EKADASHI,
    PURNIMA_AMAVASYA,
    SHUBH_MUHURTA
}

data class HindiCalendarEvent(
    val titleHi: String,
    val titleEn: String,
    val kind: HindiEventKind,
    val detailHi: String,
    val detailEn: String
)

data class HindiPanchangDay(
    val year: Int,
    val month: Int,
    val dayOfMonth: Int,
    val isoDate: String,
    val dayOfWeekIndex: Int, // 1 = Sun .. 7 = Sat
    val weekdayHi: String,
    val weekdayEn: String,
    val hindiDayNumeral: String,
    val vikramSamvat: Int,
    val shakaSamvat: Int,
    val hindiMaasHi: String,
    val hindiMaasEn: String,
    val pakshaHi: String,
    val pakshaEn: String,
    val tithiNumber: Int, // 1..30
    val tithiHi: String,
    val tithiEn: String,
    val tithiProgressPercent: Int,
    val nakshatraHi: String,
    val nakshatraEn: String,
    val yogaHi: String,
    val yogaEn: String,
    val karanaHi: String,
    val karanaEn: String,
    val chandraRasiHi: String,
    val chandraRasiEn: String,
    val rituHi: String,
    val rituEn: String,
    val sunriseTime: String,
    val sunsetTime: String,
    val brahmaMuhurta: String,
    val abhijitMuhurta: String,
    val amritKaal: String,
    val rahuKaal: String,
    val yamagandaKaal: String,
    val gulikaKaal: String,
    val isPurnima: Boolean,
    val isAmavasya: Boolean,
    val isEkadashi: Boolean,
    val isPradosh: Boolean,
    val isShubhVivahDay: Boolean,
    val isGrihaPraveshDay: Boolean,
    val events: List<HindiCalendarEvent>,
    val edition: HindiPanchangEdition
)

data class HindiCalendarMonthData(
    val year: Int,
    val month: Int,
    val gregorianMonthNameEn: String,
    val hindiMaasHeaderHi: String,
    val hindiMaasHeaderEn: String,
    val vikramSamvat: Int,
    val leadingBlankCells: Int,
    val days: List<HindiPanchangDay>,
    val edition: HindiPanchangEdition
)

data class MultiCalendarAutoSyncState(
    val selectedCalendarTab: CalendarSystemTab = CalendarSystemTab.ODIA,
    val selectedHindiEdition: HindiPanchangEdition = HindiPanchangEdition.THAKUR_PRASAD_PURNIMANTA,
    val todayEnglish: EnglishCalendarDay = EnglishHindiCalendarAutoUpdateEngine.computeEnglishDayForToday(),
    val todayHindi: HindiPanchangDay = EnglishHindiCalendarAutoUpdateEngine.computeHindiPanchangForToday(
        HindiPanchangEdition.THAKUR_PRASAD_PURNIMANTA
    ),
    val isSyncing: Boolean = false,
    val lastAutoSyncedAtMs: Long = 0L,
    val livePublicHolidaysCached: Int = 0,
    val autoSyncSource: String = "Auto-Synced • India/Odisha Holidays + Drik Vikram Samvat Panchang",
    val autoUpdateEnabled: Boolean = true
)

/**
 * WorkManager worker running every 6 hours to auto-update:
 * 1) Live English public holidays for India via Nager.Date public API (cached offline).
 * 2) Live Balasore solar ephemeris & astronomical English/Hindi Panchang rollover.
 * 3) Offline Room SmartHubSnapshotDao cache.
 */
class EnglishHindiCalendarAutoUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            EnglishHindiCalendarAutoUpdateEngine.refreshNow(applicationContext, forceNetwork = true)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "English/Hindi Calendar auto-update retryable error: ${e.message}")
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME_PERIODIC = "BalasoreEnglishHindiCalendarAutoUpdate"
        const val WORK_NAME_IMMEDIATE = "BalasoreEnglishHindiCalendarImmediateSync"
        const val TAG = "balasore_english_hindi_calendar_auto_update"
    }
}

/**
 * Auto-updating English (Gregorian + India/Odisha Holidays) and Hindi (Vikram Samvat Panchang)
 * calendar engine calibrated to IST and Baleshwar (21.4942°N, 86.9336°E).
 */
object EnglishHindiCalendarAutoUpdateEngine {

    private const val TAG = "EngHindiCalAutoSync"
    private const val PREFS_NAME = "english_hindi_calendar_prefs"
    private const val KEY_ACTIVE_TAB = "selected_calendar_tab"
    private const val KEY_HINDI_EDITION = "selected_hindi_panchang_edition"
    private const val KEY_LAST_SYNC_MS = "last_eng_hindi_sync_ms"
    private const val KEY_HOLIDAY_CACHE_JSON = "india_public_holidays_cache_json"
    private val IST_TZ: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    private val DEVANAGARI_DIGITS = charArrayOf('०', '१', '२', '३', '४', '५', '६', '७', '८', '९')

    private val ENGLISH_MONTHS = arrayOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
    private val WEEKDAYS_EN = arrayOf(
        "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"
    )
    private val SHORT_WEEKDAYS_EN = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    private val WEEKDAYS_HI = arrayOf(
        "रविवार", "सोमवार", "मंगलवार", "बुधवार", "गुरुवार", "शुक्रवार", "शनिवार"
    )

    // Indexed 0..11 matching OdiaCalendarPanjikaAutoUpdateEngine solar/lunar month order:
    // 0 = Vaishakha (Baisakha), 1 = Jyeshtha, ..., 10 = Phalguna, 11 = Chaitra
    private val HINDI_MAAS_HI = arrayOf(
        "वैशाख", "ज्येष्ठ", "आषाढ़", "श्रावण", "भाद्रपद", "आश्विन",
        "कार्तिक", "मार्गशीर्ष", "पौष", "माघ", "फाल्गुन", "चैत्र"
    )
    private val HINDI_MAAS_EN = arrayOf(
        "Vaishakha", "Jyeshtha", "Ashadha", "Shravana", "Bhadrapada", "Ashwin",
        "Kartik", "Margashirsha", "Pausha", "Magha", "Phalguna", "Chaitra"
    )

    private val HINDI_TITHIS_HI = arrayOf(
        "प्रतिपदा", "द्वितीया", "तृतीया", "चतुर्थी", "पंचमी",
        "षष्ठी", "सप्तमी", "अष्टमी", "नवमी", "दशमी",
        "एकादशी", "द्वादशी", "त्रयोदशी", "चतुर्दशी", "पूर्णिमा",
        "प्रतिपदा", "द्वितीया", "तृतीया", "चतुर्थी", "पंचमी",
        "षष्ठी", "सप्तमी", "अष्टमी", "नवमी", "दशमी",
        "एकादशी", "द्वादशी", "त्रयोदशी", "चतुर्दशी", "अमावस्या"
    )

    private val HINDI_NAKSHATRA_HI = mapOf(
        "Ashwini" to "अश्विनी", "Bharani" to "भरणी", "Krittika" to "कृत्तिका",
        "Rohini" to "रोहिणी", "Mrigashira" to "मृगशिरा", "Ardra" to "आर्द्रा",
        "Punarvasu" to "पुनर्वसु", "Pushya" to "पुष्य", "Ashlesha" to "आश्लेषा",
        "Magha" to "मघा", "Purva Phalguni" to "पूर्व फाल्गुनी", "Uttara Phalguni" to "उत्तर फाल्गुनी",
        "Hasta" to "हस्त", "Chitra" to "चित्रा", "Swati" to "स्वाती",
        "Vishakha" to "विशाखा", "Anuradha" to "अनुराधा", "Jyeshtha" to "ज्येष्ठा",
        "Mula" to "मूल", "Purva Ashadha" to "पूर्वाषाढ़ा", "Uttara Ashadha" to "उत्तराषाढ़ा",
        "Shravana" to "श्रवण", "Dhanishta" to "धनिष्ठा", "Shatabhisha" to "शतभिषा",
        "Purva Bhadrapada" to "पूर्व भाद्रपद", "Uttara Bhadrapada" to "उत्तर भाद्रपद", "Revati" to "रेवती"
    )

    private val HINDI_YOGA_HI = mapOf(
        "Vishkumbha" to "विष्कुम्भ", "Priti" to "प्रीति", "Ayushman" to "आयुष्मान्",
        "Saubhagya" to "सौभाग्य", "Shobhana" to "शोभन", "Atiganda" to "अतिगण्ड",
        "Sukarma" to "सुकर्मा", "Dhriti" to "धृति", "Shula" to "शूल",
        "Ganda" to "गण्ड", "Vriddhi" to "वृद्धि", "Dhruva" to "ध्रुव",
        "Vyaghata" to "व्याघात", "Harshana" to "हर्षण", "Vajra" to "वज्र",
        "Siddhi" to "सिद्धि", "Vyatipata" to "व्यतीपात", "Variyana" to "वरीयान्",
        "Parigha" to "परिघ", "Shiva" to "शिव", "Siddha" to "सिद्ध",
        "Sadhya" to "साध्य", "Shubha" to "शुभ", "Shukla" to "शुक्ल",
        "Brahma" to "ब्रह्म", "Indra" to "इन्द्र", "Vaidhriti" to "वैधृति"
    )

    private val HINDI_KARANA_HI = mapOf(
        "Kimstughna" to "किंस्तुघ्न", "Bava" to "बव", "Balava" to "बालव",
        "Kaulava" to "कौलव", "Taitila" to "तैतिल", "Garaja" to "गर",
        "Vanija" to "वणिज", "Vishti" to "विष्टि (भद्रा)", "Shakuni" to "शकुनि",
        "Chatushpada" to "चतुष्पाद", "Naga" to "नाग"
    )

    private val HINDI_RASI_HI = mapOf(
        "Mesha" to "मेष", "Brusha" to "वृषभ", "Mithuna" to "मिथुन",
        "Karkata" to "कर्क", "Singha" to "सिंह", "Kanya" to "कन्या",
        "Tula" to "तुला", "Bichha" to "वृश्चिक", "Dhanu" to "धनु",
        "Makara" to "मकर", "Kumbha" to "कुम्भ", "Mina" to "मीन"
    )

    private val liveHolidaysByIsoDate = ConcurrentHashMap<String, List<EnglishCalendarEvent>>()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    private val moshi: Moshi by lazy { Moshi.Builder().build() }
    private val listAdapter by lazy {
        val type = Types.newParameterizedType(List::class.java, Any::class.java)
        moshi.adapter<List<Any?>>(type)
    }
    private val mapAdapter by lazy {
        val type = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        moshi.adapter<Map<String, Any?>>(type)
    }

    private val _state = MutableStateFlow(MultiCalendarAutoSyncState())
    val state: StateFlow<MultiCalendarAutoSyncState> = _state.asStateFlow()

    fun toHindiDigits(value: Int): String = toHindiDigits(value.toString())

    fun toHindiDigits(text: String): String = buildString(text.length) {
        for (ch in text) {
            if (ch in '0'..'9') append(DEVANAGARI_DIGITS[ch - '0']) else append(ch)
        }
    }

    fun selectCalendarTab(context: Context, tab: CalendarSystemTab) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_TAB, tab.id)
            .apply()
        _state.value = _state.value.copy(selectedCalendarTab = tab)
    }

    fun selectHindiEdition(context: Context, edition: HindiPanchangEdition) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HINDI_EDITION, edition.id)
            .apply()
        _state.value = _state.value.copy(
            selectedHindiEdition = edition,
            todayHindi = computeHindiPanchangForToday(edition)
        )
    }

    fun loadSavedCalendarTab(context: Context): CalendarSystemTab {
        val id = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_TAB, CalendarSystemTab.ODIA.id)
        return CalendarSystemTab.entries.firstOrNull { it.id == id } ?: CalendarSystemTab.ODIA
    }

    fun loadSavedHindiEdition(context: Context): HindiPanchangEdition {
        val id = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_HINDI_EDITION, HindiPanchangEdition.THAKUR_PRASAD_PURNIMANTA.id)
        return HindiPanchangEdition.entries.firstOrNull { it.id == id }
            ?: HindiPanchangEdition.THAKUR_PRASAD_PURNIMANTA
    }

    fun scheduleAutoUpdates(context: Context) {
        try {
            val appCtx = context.applicationContext
            restoreCachedHolidays(appCtx)
            val savedTab = loadSavedCalendarTab(appCtx)
            val savedHindi = loadSavedHindiEdition(appCtx)
            val lastSync = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(KEY_LAST_SYNC_MS, 0L)

            _state.value = _state.value.copy(
                selectedCalendarTab = savedTab,
                selectedHindiEdition = savedHindi,
                todayEnglish = computeEnglishDayForToday(),
                todayHindi = computeHindiPanchangForToday(savedHindi),
                livePublicHolidaysCached = liveHolidaysByIsoDate.size,
                lastAutoSyncedAtMs = lastSync
            )

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val periodicWork = PeriodicWorkRequestBuilder<EnglishHindiCalendarAutoUpdateWorker>(
                6L,
                TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15L, TimeUnit.MINUTES)
                .addTag(EnglishHindiCalendarAutoUpdateWorker.TAG)
                .build()

            WorkManager.getInstance(appCtx).enqueueUniquePeriodicWork(
                EnglishHindiCalendarAutoUpdateWorker.WORK_NAME_PERIODIC,
                ExistingPeriodicWorkPolicy.KEEP,
                periodicWork
            )

            val immediateWork = OneTimeWorkRequestBuilder<EnglishHindiCalendarAutoUpdateWorker>()
                .setConstraints(constraints)
                .addTag(EnglishHindiCalendarAutoUpdateWorker.TAG)
                .build()

            WorkManager.getInstance(appCtx).enqueueUniqueWork(
                EnglishHindiCalendarAutoUpdateWorker.WORK_NAME_IMMEDIATE,
                ExistingWorkPolicy.KEEP,
                immediateWork
            )
        } catch (e: Exception) {
            Log.w(TAG, "Unable to schedule EnglishHindiCalendarAutoUpdateWorker: ${e.message}")
        }
    }

    suspend fun refreshNow(context: Context, forceNetwork: Boolean = false): MultiCalendarAutoSyncState =
        withContext(Dispatchers.IO) {
            val appCtx = context.applicationContext
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val tab = loadSavedCalendarTab(appCtx)
            val hindiEdition = loadSavedHindiEdition(appCtx)
            restoreCachedHolidays(appCtx)

            val nowMs = System.currentTimeMillis()
            val lastSync = prefs.getLong(KEY_LAST_SYNC_MS, 0L)
            if (!forceNetwork && nowMs - lastSync < 3L * 3600_000L && liveHolidaysByIsoDate.isNotEmpty()) {
                val refreshed = _state.value.copy(
                    selectedCalendarTab = tab,
                    selectedHindiEdition = hindiEdition,
                    todayEnglish = computeEnglishDayForToday(),
                    todayHindi = computeHindiPanchangForToday(hindiEdition),
                    livePublicHolidaysCached = liveHolidaysByIsoDate.size,
                    lastAutoSyncedAtMs = lastSync,
                    isSyncing = false
                )
                _state.value = refreshed
                return@withContext refreshed
            }

            _state.value = _state.value.copy(
                isSyncing = true,
                selectedCalendarTab = tab,
                selectedHindiEdition = hindiEdition
            )

            // Also ensure shared Balasore live sunrise/sunset ephemeris is fresh.
            runCatching {
                OdiaCalendarPanjikaAutoUpdateEngine.refreshNow(appCtx, forceNetwork = forceNetwork)
            }

            val currentYear = Calendar.getInstance(IST_TZ).get(Calendar.YEAR)
            var fetchedHolidayCount = 0
            val fetchedMap = LinkedHashMap<String, MutableList<EnglishCalendarEvent>>()

            for (targetYear in listOf(currentYear, currentYear + 1)) {
                try {
                    val url = "https://date.nager.at/api/v3/PublicHolidays/$targetYear/IN"
                    val req = Request.Builder()
                        .url(url)
                        .header("User-Agent", "Baleshwar360-Android/2.0")
                        .get()
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val body = resp.body?.string().orEmpty()
                            val parsed = parseNagerPublicHolidaysJson(body)
                            for ((iso, events) in parsed) {
                                fetchedMap.getOrPut(iso) { mutableListOf() }.addAll(events)
                                fetchedHolidayCount += events.size
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Nager.Date holiday fetch fallback ($targetYear): ${e.message}")
                }
            }

            if (fetchedMap.isNotEmpty()) {
                for ((iso, list) in fetchedMap) {
                    liveHolidaysByIsoDate[iso] = list.distinctBy { it.title }
                }
                persistHolidaysCache(appCtx)
            }

            val todayEng = computeEnglishDayForToday()
            val todayHi = computeHindiPanchangForToday(hindiEdition)
            val sourceDesc = if (fetchedHolidayCount > 0 || liveHolidaysByIsoDate.isNotEmpty()) {
                "Auto-Updated • Live India Holiday API + Balasore Solar + Drik Hindi Panchang"
            } else {
                "Offline Auto-Engine • India/Odisha Holidays + Vikram Samvat Panchang"
            }

            runCatching {
                val db = AppDatabase.getInstance(appCtx)
                val snapshotJson = mapAdapter.toJson(
                    mapOf(
                        "isoDate" to todayEng.isoDate,
                        "englishDay" to "${todayEng.weekdayName}, ${todayEng.monthName} ${todayEng.dayOfMonth}, ${todayEng.year}",
                        "isoWeek" to todayEng.isoWeekNumber,
                        "hindiEdition" to hindiEdition.id,
                        "vikramSamvat" to todayHi.vikramSamvat,
                        "hindiMaas" to todayHi.hindiMaasHi,
                        "hindiTithi" to "${todayHi.pakshaHi} ${todayHi.tithiHi}",
                        "livePublicHolidaysCached" to liveHolidaysByIsoDate.size
                    )
                )
                db.smartHubSnapshotDao().upsertSnapshot(
                    SmartHubSnapshotEntity(
                        moduleKey = "english_hindi_calendar_auto_sync",
                        statusBadge = "AUTO-SYNCED",
                        summaryText = "${todayEng.monthName} ${todayEng.dayOfMonth} (W${todayEng.isoWeekNumber}) • ${todayHi.hindiMaasHi} ${todayHi.tithiHi} (${toHindiDigits(todayHi.vikramSamvat)})",
                        payloadJson = snapshotJson,
                        sourceLabel = sourceDesc,
                        updatedAtMs = nowMs
                    )
                )
            }

            prefs.edit().putLong(KEY_LAST_SYNC_MS, nowMs).apply()

            val nextState = MultiCalendarAutoSyncState(
                selectedCalendarTab = tab,
                selectedHindiEdition = hindiEdition,
                todayEnglish = todayEng,
                todayHindi = todayHi,
                isSyncing = false,
                lastAutoSyncedAtMs = nowMs,
                livePublicHolidaysCached = liveHolidaysByIsoDate.size,
                autoSyncSource = sourceDesc,
                autoUpdateEnabled = true
            )
            _state.value = nextState
            nextState
        }

    /**
     * Parses Nager.Date PublicHolidays JSON array using Moshi (pure-JVM unit-test safe).
     */
    @Suppress("UNCHECKED_CAST")
    fun parseNagerPublicHolidaysJson(jsonText: String): Map<String, List<EnglishCalendarEvent>> {
        if (jsonText.isBlank()) return emptyMap()
        val items = runCatching { listAdapter.fromJson(jsonText) }.getOrNull() ?: return emptyMap()
        val out = LinkedHashMap<String, MutableList<EnglishCalendarEvent>>()
        for (item in items) {
            val map = item as? Map<String, Any?> ?: continue
            val iso = map["date"]?.toString()?.trim().orEmpty()
            val name = map["name"]?.toString()?.trim().orEmpty()
            val localName = map["localName"]?.toString()?.trim().orEmpty()
            val isGlobal = (map["global"] as? Boolean) ?: true
            if (iso.length == 10 && name.isNotBlank()) {
                val detail = if (localName.isNotBlank() && !localName.equals(name, ignoreCase = true)) {
                    "$localName • Official India Holiday Calendar"
                } else {
                    "Official India Gazetted / Public Holiday"
                }
                val kind = if (isGlobal) EnglishHolidayKind.NATIONAL_PUBLIC else EnglishHolidayKind.BANK_STATE
                out.getOrPut(iso) { mutableListOf() }.add(
                    EnglishCalendarEvent(
                        title = name,
                        kind = kind,
                        detail = detail,
                        isLiveApiSource = true
                    )
                )
            }
        }
        return out
    }

    private fun persistHolidaysCache(context: Context) {
        val rawMap = liveHolidaysByIsoDate.mapValues { (_, list) ->
            list.map { ev ->
                mapOf(
                    "title" to ev.title,
                    "kind" to ev.kind.name,
                    "detail" to ev.detail
                )
            }
        }
        val json = mapAdapter.toJson(rawMap)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HOLIDAY_CACHE_JSON, json)
            .apply()
    }

    @Suppress("UNCHECKED_CAST")
    private fun restoreCachedHolidays(context: Context) {
        if (liveHolidaysByIsoDate.isNotEmpty()) return
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_HOLIDAY_CACHE_JSON, null)
            .orEmpty()
        if (raw.isBlank()) return
        val parsed = runCatching { mapAdapter.fromJson(raw) }.getOrNull() ?: return
        for ((iso, value) in parsed) {
            val entries = value as? List<*> ?: continue
            val events = entries.mapNotNull { entry ->
                val m = entry as? Map<String, Any?> ?: return@mapNotNull null
                val title = m["title"]?.toString()?.trim().orEmpty()
                if (title.isBlank()) return@mapNotNull null
                val kindName = m["kind"]?.toString().orEmpty()
                val kind = runCatching { EnglishHolidayKind.valueOf(kindName) }
                    .getOrDefault(EnglishHolidayKind.NATIONAL_PUBLIC)
                val detail = m["detail"]?.toString().orEmpty()
                EnglishCalendarEvent(title = title, kind = kind, detail = detail, isLiveApiSource = true)
            }
            if (events.isNotEmpty()) {
                liveHolidaysByIsoDate[iso] = events
            }
        }
    }

    fun computeEnglishDayForToday(): EnglishCalendarDay {
        val cal = Calendar.getInstance(IST_TZ)
        return computeEnglishDayForDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun buildEnglishMonthCalendar(year: Int, month: Int): EnglishCalendarMonthData {
        val cal = Calendar.getInstance(IST_TZ).apply {
            clear()
            set(year, month - 1, 1, 6, 0, 0)
        }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val leadingBlanks = cal.get(Calendar.DAY_OF_WEEK) - 1
        val days = (1..daysInMonth).map { d -> computeEnglishDayForDate(year, month, d) }
        val quarter = ((month - 1) / 3) + 1
        return EnglishCalendarMonthData(
            year = year,
            month = month,
            monthName = ENGLISH_MONTHS[(month - 1).coerceIn(0, 11)],
            quarterLabel = "Q$quarter • $year",
            leadingBlankCells = leadingBlanks,
            days = days
        )
    }

    fun computeEnglishDayForDate(year: Int, month: Int, day: Int): EnglishCalendarDay {
        val cal = Calendar.getInstance(IST_TZ).apply {
            clear()
            set(year, month - 1, day, 6, 0, 0)
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
        }
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        val isLeap = isLeapYear(year)
        val totalDaysInYear = if (isLeap) 366 else 365
        val isoWeek = cal.get(Calendar.WEEK_OF_YEAR)
        val quarter = ((month - 1) / 3) + 1
        val isoDate = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

        // Reuse Balasore astronomical sunrise/sunset & lunar tithi
        val astro = OdiaCalendarPanjikaAutoUpdateEngine.computePanjikaForDate(
            year = year,
            month = month,
            day = day,
            edition = OdiaPanjikaEdition.SAMANTA_CHANDRASEKHAR
        )
        val (moonLabel, moonIllum) = describeMoonPhase(astro.tithiNumber)

        val events = mutableListOf<EnglishCalendarEvent>()
        liveHolidaysByIsoDate[isoDate]?.let { events.addAll(it) }
        events.addAll(detectFixedEnglishAndIndiaHolidays(year, month, day, dow, astro))
        val deduplicated = events.distinctBy { it.title.lowercase(Locale.US) }

        val isWeekend = dow == Calendar.SUNDAY || dow == Calendar.SATURDAY
        val isPublicHoliday = dow == Calendar.SUNDAY || deduplicated.any {
            it.kind == EnglishHolidayKind.NATIONAL_PUBLIC || it.kind == EnglishHolidayKind.BANK_STATE
        }

        return EnglishCalendarDay(
            year = year,
            month = month,
            dayOfMonth = day,
            isoDate = isoDate,
            dayOfWeekIndex = dow,
            weekdayName = WEEKDAYS_EN[dow - 1],
            shortWeekday = SHORT_WEEKDAYS_EN[dow - 1],
            monthName = ENGLISH_MONTHS[(month - 1).coerceIn(0, 11)],
            dayOfYear = dayOfYear,
            daysRemainingInYear = (totalDaysInYear - dayOfYear).coerceAtLeast(0),
            isoWeekNumber = isoWeek,
            quarter = quarter,
            isLeapYear = isLeap,
            isWeekend = isWeekend,
            isPublicHoliday = isPublicHoliday,
            moonPhaseLabel = moonLabel,
            moonIlluminationPercent = moonIllum,
            sunriseTime = astro.sunriseTime,
            sunsetTime = astro.sunsetTime,
            events = deduplicated
        )
    }

    private fun detectFixedEnglishAndIndiaHolidays(
        year: Int,
        month: Int,
        day: Int,
        dow: Int,
        astro: OdiaPanjikaDay
    ): List<EnglishCalendarEvent> {
        val list = mutableListOf<EnglishCalendarEvent>()
        when (month to day) {
            1 to 1 -> list.add(EnglishCalendarEvent("New Year's Day", EnglishHolidayKind.OBSERVANCE, "Start of Gregorian Calendar Year $year."))
            1 to 12 -> list.add(EnglishCalendarEvent("National Youth Day", EnglishHolidayKind.OBSERVANCE, "Birth anniversary of Swami Vivekananda."))
            1 to 14 -> list.add(EnglishCalendarEvent("Makar Sankranti / Pongal", EnglishHolidayKind.BANK_STATE, "Harvest festival & solar Uttarayana celebration across India."))
            1 to 23 -> list.add(EnglishCalendarEvent("Netaji Subhas Chandra Bose Jayanti", EnglishHolidayKind.BANK_STATE, "Parakram Diwas • Odisha State & Bank Holiday."))
            1 to 26 -> list.add(EnglishCalendarEvent("Republic Day", EnglishHolidayKind.NATIONAL_PUBLIC, "National Gazetted Holiday • Constitution of India Day."))
            2 to 14 -> list.add(EnglishCalendarEvent("Valentine's Day", EnglishHolidayKind.OBSERVANCE, "Global observance day."))
            2 to 28 -> list.add(EnglishCalendarEvent("National Science Day", EnglishHolidayKind.OBSERVANCE, "Commemorating C.V. Raman's discovery of the Raman Effect."))
            3 to 5 -> list.add(EnglishCalendarEvent("Panchayati Raj Dibasa (Odisha)", EnglishHolidayKind.BANK_STATE, "Odisha State Holiday honouring Biju Patnaik."))
            3 to 8 -> list.add(EnglishCalendarEvent("International Women's Day", EnglishHolidayKind.OBSERVANCE, "Global celebration of women's achievements."))
            3 to 20 -> list.add(EnglishCalendarEvent("Vernal Equinox (Spring)", EnglishHolidayKind.SEASONAL, "Astronomical start of Spring • Equal day & night."))
            4 to 1 -> list.add(EnglishCalendarEvent("Utkala Dibasa (Odisha Day)", EnglishHolidayKind.BANK_STATE, "Odisha Foundation Day • State Government & Bank Holiday."))
            4 to 14 -> list.add(EnglishCalendarEvent("Dr. B.R. Ambedkar Jayanti & Maha Vishuba Sankranti", EnglishHolidayKind.BANK_STATE, "Public Holiday across India & Odisha New Year."))
            4 to 22 -> list.add(EnglishCalendarEvent("Earth Day", EnglishHolidayKind.OBSERVANCE, "Global environmental & coastal conservation day."))
            5 to 1 -> list.add(EnglishCalendarEvent("International Workers' Day (May Day)", EnglishHolidayKind.BANK_STATE, "Labour Day & Odisha Bank Holiday."))
            6 to 5 -> list.add(EnglishCalendarEvent("World Environment Day", EnglishHolidayKind.OBSERVANCE, "UN global day for nature & marine protection."))
            6 to 21 -> list.add(EnglishCalendarEvent("Summer Solstice & International Yoga Day", EnglishHolidayKind.SEASONAL, "Longest day of the year in Northern Hemisphere & World Yoga Day."))
            8 to 15 -> list.add(EnglishCalendarEvent("Independence Day", EnglishHolidayKind.NATIONAL_PUBLIC, "National Gazetted Holiday celebrating India's Independence."))
            9 to 5 -> list.add(EnglishCalendarEvent("Teachers' Day (India)", EnglishHolidayKind.OBSERVANCE, "Honouring Dr. Sarvepalli Radhakrishnan & educators."))
            9 to 22 -> list.add(EnglishCalendarEvent("Autumnal Equinox", EnglishHolidayKind.SEASONAL, "Astronomical transition into Autumn."))
            10 to 2 -> list.add(EnglishCalendarEvent("Gandhi Jayanti", EnglishHolidayKind.NATIONAL_PUBLIC, "National Gazetted Holiday • Birth anniversary of Mahatma Gandhi."))
            11 to 14 -> list.add(EnglishCalendarEvent("Children's Day (Bal Diwas)", EnglishHolidayKind.OBSERVANCE, "Celebrated across schools in Balasore & India."))
            12 to 21 -> list.add(EnglishCalendarEvent("Winter Solstice", EnglishHolidayKind.SEASONAL, "Shortest day of the year in Northern Hemisphere."))
            12 to 25 -> list.add(EnglishCalendarEvent("Christmas Day", EnglishHolidayKind.NATIONAL_PUBLIC, "National Gazetted Holiday across India."))
        }

        // Second & Fourth Saturday RBI Bank Holidays in India
        if (dow == Calendar.SATURDAY) {
            val weekOfMonth = ((day - 1) / 7) + 1
            if (weekOfMonth == 2 || weekOfMonth == 4) {
                list.add(
                    EnglishCalendarEvent(
                        title = if (weekOfMonth == 2) "2nd Saturday Bank Holiday" else "4th Saturday Bank Holiday",
                        kind = EnglishHolidayKind.BANK_STATE,
                        detail = "Scheduled RBI Bank Holiday across Balasore & India."
                    )
                )
            }
        }

        // Dynamically map lunar major national festivals (Holi, Dussehra, Diwali, etc.) into English calendar too!
        astro.events.filter { it.kind == OdiaEventKind.MAJOR_FESTIVAL }.forEach { odiaEv ->
            val mappedName = when {
                odiaEv.titleEn.contains("Holi", ignoreCase = true) -> "Holi (Festival of Colours)"
                odiaEv.titleEn.contains("Maha Shivaratri", ignoreCase = true) -> "Maha Shivaratri"
                odiaEv.titleEn.contains("Rath Yatra", ignoreCase = true) -> "Rath Yatra (Odisha State Holiday)"
                odiaEv.titleEn.contains("Ganesh Chaturthi", ignoreCase = true) -> "Ganesh Chaturthi"
                odiaEv.titleEn.contains("Vijaya Dashami", ignoreCase = true) -> "Dussehra (Vijaya Dashami)"
                odiaEv.titleEn.contains("Deepavali", ignoreCase = true) -> "Diwali (Deepavali)"
                odiaEv.titleEn.contains("Raksha Bandhan", ignoreCase = true) -> "Raksha Bandhan"
                else -> null
            }
            if (mappedName != null) {
                list.add(
                    EnglishCalendarEvent(
                        title = mappedName,
                        kind = EnglishHolidayKind.BANK_STATE,
                        detail = "Lunar-calendar public festival automatically calculated for $year."
                    )
                )
            }
        }

        return list
    }

    private fun describeMoonPhase(tithiNumber: Int): Pair<String, Int> = when (tithiNumber) {
        15 -> "Full Moon (Purnima)" to 100
        30 -> "New Moon (Amavasya)" to 0
        in 1..6 -> "Waxing Crescent" to ((tithiNumber / 15.0) * 100).toInt().coerceIn(5, 45)
        7, 8 -> "First Quarter" to 50
        in 9..14 -> "Waxing Gibbous" to ((tithiNumber / 15.0) * 100).toInt().coerceIn(55, 96)
        in 16..21 -> "Waning Gibbous" to (((30 - tithiNumber) / 15.0) * 100).toInt().coerceIn(55, 95)
        22, 23 -> "Last Quarter" to 50
        else -> "Waning Crescent" to (((30 - tithiNumber) / 15.0) * 100).toInt().coerceIn(4, 45)
    }

    private fun isLeapYear(year: Int): Boolean =
        (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

    // -------------------------------------------------------------------------
    // HINDI CALENDAR & VIKRAM SAMVAT PANCHANG ENGINE
    // -------------------------------------------------------------------------

    fun computeHindiPanchangForToday(
        edition: HindiPanchangEdition = HindiPanchangEdition.THAKUR_PRASAD_PURNIMANTA
    ): HindiPanchangDay {
        val cal = Calendar.getInstance(IST_TZ)
        return computeHindiPanchangForDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
            edition = edition
        )
    }

    fun buildHindiMonthCalendar(
        year: Int,
        month: Int,
        edition: HindiPanchangEdition = HindiPanchangEdition.THAKUR_PRASAD_PURNIMANTA
    ): HindiCalendarMonthData {
        val cal = Calendar.getInstance(IST_TZ).apply {
            clear()
            set(year, month - 1, 1, 6, 0, 0)
        }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val leadingBlanks = cal.get(Calendar.DAY_OF_WEEK) - 1
        val days = (1..daysInMonth).map { d -> computeHindiPanchangForDate(year, month, d, edition) }

        val first = days.first()
        val last = days.last()
        val headerHi = if (first.hindiMaasHi == last.hindiMaasHi) {
            "${first.hindiMaasHi} • विक्रम संवत ${toHindiDigits(last.vikramSamvat)}"
        } else {
            "${first.hindiMaasHi} – ${last.hindiMaasHi} • संवत ${toHindiDigits(last.vikramSamvat)}"
        }
        val headerEn = if (first.hindiMaasEn == last.hindiMaasEn) {
            "${first.hindiMaasEn} • Vikram Samvat ${last.vikramSamvat}"
        } else {
            "${first.hindiMaasEn} – ${last.hindiMaasEn} • Vikram Samvat ${last.vikramSamvat}"
        }

        return HindiCalendarMonthData(
            year = year,
            month = month,
            gregorianMonthNameEn = ENGLISH_MONTHS[(month - 1).coerceIn(0, 11)],
            hindiMaasHeaderHi = headerHi,
            hindiMaasHeaderEn = headerEn,
            vikramSamvat = last.vikramSamvat,
            leadingBlankCells = leadingBlanks,
            days = days,
            edition = edition
        )
    }

    fun computeHindiPanchangForDate(
        year: Int,
        month: Int,
        day: Int,
        edition: HindiPanchangEdition = HindiPanchangEdition.THAKUR_PRASAD_PURNIMANTA
    ): HindiPanchangDay {
        val base = OdiaCalendarPanjikaAutoUpdateEngine.computePanjikaForDate(
            year = year,
            month = month,
            day = day,
            edition = OdiaPanjikaEdition.SAMANTA_CHANDRASEKHAR
        )
        val tithiIndex = (base.tithiNumber - 1).coerceIn(0, 29)
        val isShukla = base.tithiNumber <= 15

        val solarMasaIndex = resolveOdiaMasaIndex(base.solarMasaEn)
        // Purnimanta (North India / Thakur Prasad): Krishna Paksha takes next lunar month name
        // Amanta (Drik / West-South): Krishna Paksha stays in same lunar month
        val hindiMaasIndex = if (edition.isPurnimanta) {
            if (isShukla) solarMasaIndex else (solarMasaIndex + 1) % 12
        } else {
            solarMasaIndex
        }

        // Vikram Samvat rolls over on Chaitra Shukla Pratipada (~late March / early April)
        val vikramSamvat = if (month > 4 || (month == 4 && day >= 1) || (month == 3 && hindiMaasIndex == 11 && isShukla)) {
            year + 57
        } else {
            year + 56
        }

        val (rituHi, rituEn) = resolveHindiRitu(hindiMaasIndex)
        val brahmaMuhurta = computeBrahmaMuhurta(base.sunriseTime)
        val gulikaKaal = computeGulikaKaal(base.sunriseTime, base.sunsetTime, base.dayOfWeekIndex)

        val isPradosh = base.tithiNumber == 13 || base.tithiNumber == 28
        val isSankashti = base.tithiNumber == 19 // Krishna Chaturthi

        val hindiEvents = detectHindiEventsForDay(
            month = month,
            day = day,
            hindiMaasIndex = hindiMaasIndex,
            tithiNumber = base.tithiNumber,
            isSankranti = base.isSankranti,
            solarMasaIndex = solarMasaIndex,
            isPurnima = base.isPurnima,
            isAmavasya = base.isAmavasya,
            isEkadashi = base.isEkadashi,
            isPradosh = isPradosh,
            isSankashti = isSankashti,
            isShubhVivah = base.isShubhaBibahaDay,
            isGrihaPravesh = base.isGruhaPraveshDay
        )

        return HindiPanchangDay(
            year = year,
            month = month,
            dayOfMonth = day,
            isoDate = base.isoDate,
            dayOfWeekIndex = base.dayOfWeekIndex,
            weekdayHi = WEEKDAYS_HI[(base.dayOfWeekIndex - 1).coerceIn(0, 6)],
            weekdayEn = base.weekdayEn,
            hindiDayNumeral = toHindiDigits(day),
            vikramSamvat = vikramSamvat,
            shakaSamvat = base.sakaYear,
            hindiMaasHi = HINDI_MAAS_HI[hindiMaasIndex],
            hindiMaasEn = HINDI_MAAS_EN[hindiMaasIndex],
            pakshaHi = if (isShukla) "शुक्ल पक्ष" else "कृष्ण पक्ष",
            pakshaEn = base.pakshaEn,
            tithiNumber = base.tithiNumber,
            tithiHi = HINDI_TITHIS_HI[tithiIndex],
            tithiEn = base.tithiNameEn,
            tithiProgressPercent = base.tithiProgressPercent,
            nakshatraHi = HINDI_NAKSHATRA_HI[base.nakshatraNameEn] ?: base.nakshatraNameEn,
            nakshatraEn = base.nakshatraNameEn,
            yogaHi = HINDI_YOGA_HI[base.yogaNameEn] ?: base.yogaNameEn,
            yogaEn = base.yogaNameEn,
            karanaHi = HINDI_KARANA_HI[base.karanaNameEn] ?: base.karanaNameEn,
            karanaEn = base.karanaNameEn,
            chandraRasiHi = HINDI_RASI_HI[base.chandraRasiEn] ?: base.chandraRasiEn,
            chandraRasiEn = base.chandraRasiEn,
            rituHi = rituHi,
            rituEn = rituEn,
            sunriseTime = base.sunriseTime,
            sunsetTime = base.sunsetTime,
            brahmaMuhurta = brahmaMuhurta,
            abhijitMuhurta = base.abhijitMuhurta,
            amritKaal = base.amritaBela,
            rahuKaal = base.rahuKala,
            yamagandaKaal = base.yamaganda,
            gulikaKaal = gulikaKaal,
            isPurnima = base.isPurnima,
            isAmavasya = base.isAmavasya,
            isEkadashi = base.isEkadashi,
            isPradosh = isPradosh,
            isShubhVivahDay = base.isShubhaBibahaDay,
            isGrihaPraveshDay = base.isGruhaPraveshDay,
            events = hindiEvents,
            edition = edition
        )
    }

    private fun resolveOdiaMasaIndex(solarMasaEn: String): Int = when (solarMasaEn) {
        "Baisakha" -> 0
        "Jyestha" -> 1
        "Ashadha" -> 2
        "Shravana" -> 3
        "Bhadraba" -> 4
        "Ashwina" -> 5
        "Kartika" -> 6
        "Margashira" -> 7
        "Pausha" -> 8
        "Magha" -> 9
        "Phalguna" -> 10
        "Chaitra" -> 11
        else -> 0
    }

    private fun resolveHindiRitu(maasIndex: Int): Pair<String, String> = when (maasIndex) {
        11, 0 -> "वसंत ऋतु" to "Vasanta (Spring)"
        1, 2 -> "ग्रीष्म ऋतु" to "Grishma (Summer)"
        3, 4 -> "वर्षा ऋतु" to "Varsha (Monsoon)"
        5, 6 -> "शरद ऋतु" to "Sharad (Autumn)"
        7, 8 -> "हेमंत ऋतु" to "Hemanta (Pre-Winter)"
        else -> "शिशिर ऋतु" to "Shishira (Winter)"
    }

    private fun computeBrahmaMuhurta(sunriseLabel: String): String {
        val srMin = parse12HourToMinutes(sunriseLabel) ?: 360
        val start = (srMin - 96).coerceAtLeast(180)
        val end = (srMin - 48).coerceAtLeast(220)
        return "${formatMinutesAs12Hour(start)} – ${formatMinutesAs12Hour(end)}"
    }

    private fun computeGulikaKaal(sunriseLabel: String, sunsetLabel: String, dow: Int): String {
        val sr = parse12HourToMinutes(sunriseLabel) ?: 360
        val ss = parse12HourToMinutes(sunsetLabel) ?: 1080
        val eighth = (ss - sr).coerceAtLeast(600) / 8.0
        val seg = when (dow) {
            1 -> 6 // Sunday
            2 -> 5 // Monday
            3 -> 4 // Tuesday
            4 -> 3 // Wednesday
            5 -> 2 // Thursday
            6 -> 1 // Friday
            else -> 0 // Saturday
        }
        val start = sr + (seg * eighth).toInt()
        val end = sr + ((seg + 1) * eighth).toInt()
        return "${formatMinutesAs12Hour(start)} – ${formatMinutesAs12Hour(end)}"
    }

    private fun parse12HourToMinutes(label: String): Int? {
        val parts = label.trim().split(" ")
        if (parts.size != 2) return null
        val hm = parts[0].split(":")
        if (hm.size != 2) return null
        val hRaw = hm[0].toIntOrNull() ?: return null
        val m = hm[1].toIntOrNull() ?: return null
        val isPm = parts[1].equals("PM", ignoreCase = true)
        val h24 = when {
            isPm && hRaw < 12 -> hRaw + 12
            !isPm && hRaw == 12 -> 0
            else -> hRaw
        }
        return h24 * 60 + m
    }

    private fun formatMinutesAs12Hour(totalMinutes: Int): String {
        val wrapped = ((totalMinutes % 1440) + 1440) % 1440
        val h24 = wrapped / 60
        val m = wrapped % 60
        val amPm = if (h24 < 12) "AM" else "PM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.US, "%d:%02d %s", h12, m, amPm)
    }

    private fun detectHindiEventsForDay(
        month: Int,
        day: Int,
        hindiMaasIndex: Int,
        tithiNumber: Int,
        isSankranti: Boolean,
        solarMasaIndex: Int,
        isPurnima: Boolean,
        isAmavasya: Boolean,
        isEkadashi: Boolean,
        isPradosh: Boolean,
        isSankashti: Boolean,
        isShubhVivah: Boolean,
        isGrihaPravesh: Boolean
    ): List<HindiCalendarEvent> {
        val list = mutableListOf<HindiCalendarEvent>()

        if (isSankranti && solarMasaIndex == 9) {
            list.add(
                HindiCalendarEvent(
                    titleHi = "मकर संक्रांति",
                    titleEn = "Makar Sankranti",
                    kind = HindiEventKind.MAJOR_FESTIVAL,
                    detailHi = "सूर्य का मकर राशि में प्रवेश, उत्तरायण पर्व व तिल-गुड़ दान।",
                    detailEn = "Sun enters Capricorn (Uttarayana) • Sacred bath & Til-Gud offering."
                )
            )
        }
        if (month == 1 && day == 26) {
            list.add(
                HindiCalendarEvent(
                    titleHi = "गणतंत्र दिवस",
                    titleEn = "Republic Day",
                    kind = HindiEventKind.MAJOR_FESTIVAL,
                    detailHi = "राष्ट्रीय पर्व • भारतीय संविधान लागू होने का दिवस।",
                    detailEn = "National Holiday across India."
                )
            )
        }
        if (month == 8 && day == 15) {
            list.add(
                HindiCalendarEvent(
                    titleHi = "स्वतंत्रता दिवस",
                    titleEn = "Independence Day",
                    kind = HindiEventKind.MAJOR_FESTIVAL,
                    detailHi = "भारत का राष्ट्रीय स्वतंत्रता दिवस।",
                    detailEn = "India Independence Day."
                )
            )
        }

        when {
            hindiMaasIndex == 9 && tithiNumber == 5 -> list.add(
                HindiCalendarEvent("वसंत पंचमी (सरस्वती पूजा)", "Vasant Panchami", HindiEventKind.MAJOR_FESTIVAL, "माँ सरस्वती की आराधना व वसंत ऋतु का स्वागत।", "Worship of Goddess Saraswati & arrival of spring.")
            )
            hindiMaasIndex == 10 && tithiNumber == 29 -> list.add(
                HindiCalendarEvent("महाशिवरात्रि", "Maha Shivaratri", HindiEventKind.MAJOR_FESTIVAL, "भगवान शिव की रात्रि जागरण पूजा व रुद्राभिषेक।", "Sacred night vigil & Rudrabhishek of Lord Shiva.")
            )
            hindiMaasIndex == 10 && isPurnima -> list.add(
                HindiCalendarEvent("होलिका दहन व फाल्गुन पूर्णिमा", "Holika Dahan & Holi", HindiEventKind.MAJOR_FESTIVAL, "होलिका दहन एवं रंगोत्सव होली पर्व।", "Holika Dahan bonfire & Festival of Colours.")
            )
            hindiMaasIndex == 11 && tithiNumber == 1 -> list.add(
                HindiCalendarEvent("चैत्र नवरात्रि व हिन्दू नववर्ष", "Chaitra Navratri & Hindu New Year", HindiEventKind.MAJOR_FESTIVAL, "विक्रम संवत नववर्ष प्रारंभ व घटस्थापना।", "Vikram Samvat New Year & Ghatasthapana.")
            )
            hindiMaasIndex == 11 && tithiNumber == 9 -> list.add(
                HindiCalendarEvent("श्री राम नवमी", "Ram Navami", HindiEventKind.MAJOR_FESTIVAL, "मर्यादा पुरुषोत्तम श्रीराम का जन्मोत्सव।", "Birth celebration of Lord Shri Ram.")
            )
            hindiMaasIndex == 11 && isPurnima -> list.add(
                HindiCalendarEvent("हनुमान जयंती", "Hanuman Jayanti", HindiEventKind.MAJOR_FESTIVAL, "संकटमोचन श्री हनुमान जन्मोत्सव।", "Birth anniversary of Lord Hanuman.")
            )
            hindiMaasIndex == 0 && tithiNumber == 3 -> list.add(
                HindiCalendarEvent("अक्षय तृतीया", "Akshaya Tritiya", HindiEventKind.MAJOR_FESTIVAL, "अबूझ शुभ मुहूर्त • स्वर्ण क्रय व नए कार्य का शुभारंभ।", "Auspicious Abujh Muhurta for new beginnings & charity.")
            )
            hindiMaasIndex == 2 && isPurnima -> list.add(
                HindiCalendarEvent("गुरु पूर्णिमा (व्यास पूर्णिमा)", "Guru Purnima", HindiEventKind.MAJOR_FESTIVAL, "महर्षि वेदव्यास जयंती व गुरु वंदना।", "Sacred day dedicated to spiritual & academic teachers.")
            )
            hindiMaasIndex == 3 && tithiNumber == 5 -> list.add(
                HindiCalendarEvent("नाग पंचमी", "Nag Panchami", HindiEventKind.MAJOR_FESTIVAL, "श्रावण शुक्ल पंचमी को नाग देवता पूजन।", "Traditional Shravana Shukla Panchami festival.")
            )
            hindiMaasIndex == 3 && isPurnima -> list.add(
                HindiCalendarEvent("रक्षा बंधन (श्रावणी पूर्णिमा)", "Raksha Bandhan", HindiEventKind.MAJOR_FESTIVAL, "भाई-बहन के पावन स्नेह का महापर्व।", "Sacred festival celebrating sibling bond.")
            )
            hindiMaasIndex == 4 && tithiNumber == 23 -> list.add(
                HindiCalendarEvent("श्रीकृष्ण जन्माष्टमी", "Krishna Janmashtami", HindiEventKind.MAJOR_FESTIVAL, "भगवान श्रीकृष्ण का मध्यरात्रि जन्मोत्सव।", "Midnight birth celebration of Lord Krishna.")
            )
            hindiMaasIndex == 4 && tithiNumber == 4 -> list.add(
                HindiCalendarEvent("गणेश चतुर्थी", "Ganesh Chaturthi", HindiEventKind.MAJOR_FESTIVAL, "विघ्नहर्ता श्री गणेश स्थापना व पूजन।", "Auspicious Ganeshotsav festival.")
            )
            hindiMaasIndex == 5 && tithiNumber == 1 -> list.add(
                HindiCalendarEvent("शारदीय नवरात्रि घटस्थापना", "Sharadiya Navratri Begins", HindiEventKind.MAJOR_FESTIVAL, "नौ दिवसीय माँ दुर्गा उपासना प्रारंभ।", "Nine-night Devi Durga festival commences.")
            )
            hindiMaasIndex == 5 && tithiNumber == 10 -> list.add(
                HindiCalendarEvent("विजयादशमी (दशहरा)", "Dussehra (Vijaya Dashami)", HindiEventKind.MAJOR_FESTIVAL, "असत्य पर सत्य की विजय का महापर्व।", "Triumph of Dharma • Dussehra festival.")
            )
            hindiMaasIndex == 6 && tithiNumber == 19 -> list.add(
                HindiCalendarEvent("करवा चौथ व्रत", "Karwa Chauth", HindiEventKind.MAJOR_FESTIVAL, "सुहागिन महिलाओं का अखंड सौभाग्य व्रत व चंद्रोदय अर्घ्य।", "Traditional fasting ritual with moonrise worship.")
            )
            hindiMaasIndex == 6 && tithiNumber == 28 -> list.add(
                HindiCalendarEvent("धनतेरस (धनत्रयोदशी)", "Dhanteras", HindiEventKind.MAJOR_FESTIVAL, "भगवान धन्वंतरि व माँ लक्ष्मी पूजन।", "Auspicious start of Diwali festivities.")
            )
            hindiMaasIndex == 6 && isAmavasya -> list.add(
                HindiCalendarEvent("दीपावली (लक्ष्मी-गणेश पूजन)", "Diwali (Deepavali)", HindiEventKind.MAJOR_FESTIVAL, "दीपों का महापर्व व महालक्ष्मी पूजन।", "Festival of Lights & Lakshmi-Ganesh Puja.")
            )
            hindiMaasIndex == 6 && tithiNumber == 2 -> list.add(
                HindiCalendarEvent("भाई दूज (यम द्वितीया)", "Bhai Dooj", HindiEventKind.MAJOR_FESTIVAL, "भाई के दीर्घायु की कामना व तिलक पर्व।", "Sister-brother blessing ceremony after Diwali.")
            )
            hindiMaasIndex == 6 && tithiNumber == 6 -> list.add(
                HindiCalendarEvent("छठ महापर्व (सूर्य षष्ठी)", "Chhath Puja", HindiEventKind.MAJOR_FESTIVAL, "अस्ताचलगामी सूर्य को संध्या अर्घ्य व छठी मैया पूजन।", "Sacred Surya Shashthi worship at riverbanks.")
            )
            hindiMaasIndex == 6 && tithiNumber == 11 -> list.add(
                HindiCalendarEvent("देवउठनी एकादशी (तुलसी विवाह)", "Dev Uthani Ekadashi", HindiEventKind.MAJOR_FESTIVAL, "चातुर्मास समाप्ति व मांगलिक विवाह मुहूर्त प्रारंभ।", "End of Chaturmas & auspicious Tulsi Vivah.")
            )
        }

        if (isEkadashi) {
            val pakshaHi = if (tithiNumber == 11) "शुक्ल" else "कृष्ण"
            list.add(
                HindiCalendarEvent(
                    titleHi = "${HINDI_MAAS_HI[hindiMaasIndex]} $pakshaHi एकादशी व्रत",
                    titleEn = "${HINDI_MAAS_EN[hindiMaasIndex]} Ekadashi Vrat",
                    kind = HindiEventKind.VRAT_EKADASHI,
                    detailHi = "भगवान श्री विष्णु उपासना व एकादशी उपवास।",
                    detailEn = "Sacred Vishnu fasting day in Hindi Panchang."
                )
            )
        }
        if (isPradosh) {
            list.add(
                HindiCalendarEvent(
                    titleHi = "प्रदोष व्रत",
                    titleEn = "Pradosh Vrat",
                    kind = HindiEventKind.VRAT_EKADASHI,
                    detailHi = "संध्याकाल भगवान शिव-पार्वती पूजन हेतु श्रेष्ठ तिथि।",
                    detailEn = "Twilight worship of Lord Shiva on Trayodashi."
                )
            )
        }
        if (isSankashti) {
            list.add(
                HindiCalendarEvent(
                    titleHi = "संकष्टी चतुर्थी व्रत",
                    titleEn = "Sankashti Chaturthi",
                    kind = HindiEventKind.VRAT_EKADASHI,
                    detailHi = "श्री गणेश संकष्टी व्रत व चंद्रोदय दर्शन।",
                    detailEn = "Monthly Ganesh fasting day on Krishna Chaturthi."
                )
            )
        }
        if (isPurnima && list.none { it.kind == HindiEventKind.MAJOR_FESTIVAL }) {
            list.add(
                HindiCalendarEvent(
                    titleHi = "${HINDI_MAAS_HI[hindiMaasIndex]} पूर्णिमा",
                    titleEn = "${HINDI_MAAS_EN[hindiMaasIndex]} Purnima",
                    kind = HindiEventKind.PURNIMA_AMAVASYA,
                    detailHi = "सत्यनारायण व्रत कथा, स्नान व दान हेतु पावन तिथि।",
                    detailEn = "Full Moon day auspicious for Satyanarayan Puja."
                )
            )
        }
        if (isAmavasya && list.none { it.kind == HindiEventKind.MAJOR_FESTIVAL }) {
            list.add(
                HindiCalendarEvent(
                    titleHi = "${HINDI_MAAS_HI[hindiMaasIndex]} अमावस्या",
                    titleEn = "${HINDI_MAAS_EN[hindiMaasIndex]} Amavasya",
                    kind = HindiEventKind.PURNIMA_AMAVASYA,
                    detailHi = "पितृ तर्पण व पवित्र स्नान-दान तिथि।",
                    detailEn = "New Moon day observed for ancestral offerings."
                )
            )
        }
        if (isShubhVivah) {
            list.add(
                HindiCalendarEvent(
                    titleHi = "शुभ विवाह मुहूर्त",
                    titleEn = "Shubh Vivah Muhurta",
                    kind = HindiEventKind.SHUBH_MUHURTA,
                    detailHi = "विवाह, सगाई एवं मांगलिक संस्कार हेतु उत्तम योग।",
                    detailEn = "Auspicious Hindi Panchang wedding date."
                )
            )
        } else if (isGrihaPravesh) {
            list.add(
                HindiCalendarEvent(
                    titleHi = "गृह प्रवेश / वाहन क्रय मुहूर्त",
                    titleEn = "Griha Pravesh Muhurta",
                    kind = HindiEventKind.SHUBH_MUHURTA,
                    detailHi = "गृह प्रवेश, भूमि पूजन व नए व्यापार हेतु शुभ दिन।",
                    detailEn = "Auspicious day for housewarming & property purchase."
                )
            )
        }

        return list
    }
}
