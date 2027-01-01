package com.example.data.service

import android.content.Context
import android.util.Log
import com.example.core.BuildConfig
import com.example.data.local.AppDatabase
import com.example.data.local.CacheMetadataDao
import com.example.data.local.CacheSyncMetadataEntity
import com.example.data.local.DailyNewsWeatherUpdateDao
import com.example.data.local.DailyNewsWeatherUpdateEntity
import com.example.data.local.NewsArticleEntity
import com.example.data.local.NewsDao
import com.example.data.local.SevereWeatherAlertDao
import com.example.data.local.SevereWeatherAlertEntity
import com.example.data.local.WeatherCacheEntity
import com.example.data.local.WeatherDao
import com.example.data.parser.BalasoreDailyDataParser
import com.example.data.remote.OpenMeteoResponse
import com.example.data.remote.OpenWeatherMapApiService
import com.example.data.remote.WeatherApiService
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.abs

@JsonClass(generateAdapter = true)
data class DailyPublicNewsItem(
    val id: String,
    val title: String,
    val source: String,
    val category: String,
    val publishedAt: String,
    val url: String
)

data class DailyNewsWeatherFeed(
    val dateKey: String,
    val regionName: String,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val maxTempC: Double,
    val minTempC: Double,
    val humidityPct: Int,
    val windSpeedKmh: Double,
    val precipitationMm: Double,
    val weatherCode: Int,
    val weatherSummary: String,
    val weatherAlertLevel: String,
    val weatherAlertMessage: String,
    val weatherSource: String,
    val newsSource: String,
    val newsItems: List<DailyPublicNewsItem>,
    val fetchedAtMs: Long,
    val isFromOfflineCache: Boolean = false
)

data class UnifiedWeatherSnapshot(
    val temperatureC: Double,
    val feelsLikeC: Double,
    val maxTempC: Double,
    val minTempC: Double,
    val humidityPct: Int,
    val windSpeedKmh: Double,
    val windGustsKmh: Double,
    val precipitationMm: Double,
    val weatherCode: Int,
    val weatherSummary: String,
    val alertLevel: String,
    val alertTitle: String,
    val alertMessage: String,
    val sunrise: String?,
    val sunset: String?,
    val uvIndex: Double?,
    val sourceLabel: String
)

/**
 * Unified service layer for Balasore integrating public Weather (Open-Meteo + OpenWeatherMap
 * failover) and multi-source Regional News RSS feeds (Google News Balasore, Sambad English,
 * Odisha Bytes, Pragativadi) plus optional NewsAPI.
 *
 * Persists daily updates idempotently in Room ([DailyNewsWeatherUpdateDao]) while also
 * refreshing [WeatherDao] and [NewsDao] so the frontend dashboard stays fast and offline-ready.
 */
class BalasorePublicNewsWeatherService(
    private val dailyUpdateDao: DailyNewsWeatherUpdateDao,
    private val weatherDao: WeatherDao,
    private val newsDao: NewsDao,
    private val cacheMetadataDao: CacheMetadataDao,
    private val weatherApiService: WeatherApiService = WeatherApiService.create(),
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val newsApiOrgClient: com.example.data.repository.NewsApiOrgClient = com.example.data.repository.NewsApiOrgClient(),
    private val openWeatherApiKey: String = BuildConfig.OPENWEATHERMAP_API_KEY,
    private val severeWeatherAlertDao: SevereWeatherAlertDao? = null
) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val newsListAdapter = moshi.adapter<List<DailyPublicNewsItem>>(
        Types.newParameterizedType(List::class.java, DailyPublicNewsItem::class.java)
    )

    companion object {
        private const val TAG = "BalasorePublicService"
        const val BALASORE_LAT = 21.4934
        const val BALASORE_LON = 86.9335
        private const val GOOGLE_NEWS_BALASORE_RSS =
            "https://news.google.com/rss/search?q=Balasore+OR+Chandipur+OR+Baleshwar+Odisha&hl=en-IN&gl=IN&ceid=IN:en"
        private const val SAMBAD_BALASORE_RSS =
            "https://sambadenglish.com/tag/balasore/feed/"
        private const val ODISHA_BYTES_BALASORE_RSS =
            "https://odishabytes.com/tag/balasore/feed/"
        private const val PRAGATIVADI_ODISHA_RSS =
            "https://pragativadi.com/feed/"
        private const val SAMBAD_ODISHA_RSS =
            "https://sambadenglish.com/feed/"
        const val HOURLY_REFRESH_INTERVAL_MS = 1 * 60 * 60 * 1000L // Refresh live news & weather every 1 hour
        private const val STALE_THRESHOLD_MS = HOURLY_REFRESH_INTERVAL_MS
        private const val MAX_STORED_HEADLINES = 10
        private const val MAX_RSS_BYTES = 1_500_000

        fun fromContext(context: Context): BalasorePublicNewsWeatherService {
            val db = AppDatabase.getInstance(context.applicationContext)
            return BalasorePublicNewsWeatherService(
                dailyUpdateDao = db.dailyNewsWeatherUpdateDao(),
                weatherDao = db.weatherDao(),
                newsDao = db.newsDao(),
                cacheMetadataDao = db.cacheMetadataDao(),
                severeWeatherAlertDao = db.severeWeatherAlertDao()
            )
        }

        private fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        fun todayDateKey(): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("Asia/Kolkata")
            }
            return sdf.format(Date())
        }

        private fun cutoffDateKey(daysAgo: Int): String {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata"))
            cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("Asia/Kolkata")
            }
            return sdf.format(cal.time)
        }

        fun parseRssFeedForBalasore(
            xml: String,
            defaultSourceName: String,
            requireBalasoreRelevance: Boolean,
            maxItems: Int = MAX_STORED_HEADLINES
        ): List<DailyPublicNewsItem> {
            return BalasoreDailyDataParser.parseRssFeedXml(
                rawXml = xml,
                defaultSource = defaultSourceName,
                requireBalasoreRelevance = requireBalasoreRelevance,
                maxItems = maxItems
            ).map { parsed ->
                val cleanedTitle = parsed.title.substringBeforeLast(" - ").trim().ifBlank { parsed.title }
                parsed.toDailyPublicNewsItem().copy(title = cleanedTitle.take(180))
            }
        }
    }

    /**
     * Reactive stream of the latest daily Balasore weather & news snapshot stored in Room.
     */
    fun observeLatestDailyFeed(): Flow<DailyNewsWeatherFeed?> =
        dailyUpdateDao.observeLatestDailyUpdate().map { entity -> entity?.toFeed(isOffline = false) }

    /**
     * Reactive stream of recent daily snapshots (up to 7 days) stored in Room.
     */
    fun observeRecentDailyFeeds(limit: Int = 7): Flow<List<DailyNewsWeatherFeed>> =
        dailyUpdateDao.observeRecentDailyUpdates(limit).map { rows ->
            rows.map { it.toFeed(isOffline = false) }
        }

    /**
     * Fetches fresh public weather (Open-Meteo with OpenWeatherMap failover) and Balasore
     * regional news (Google News RSS + Sambad + Odisha Bytes + Pragativadi + optional NewsAPI),
     * merges them into today's [DailyNewsWeatherUpdateEntity], persists to Room, and returns
     * the live [DailyNewsWeatherFeed]. Falls back cleanly to cached Room data when offline.
     */
    suspend fun fetchAndSyncDailyUpdates(forceRefresh: Boolean = false): Result<DailyNewsWeatherFeed> =
        withContext(Dispatchers.IO) {
            val today = todayDateKey()
            val existingToday = dailyUpdateDao.getDailyUpdateByDate(today)
            val isFreshToday = existingToday != null &&
                (System.currentTimeMillis() - existingToday.fetchedAtMs) < STALE_THRESHOLD_MS

            if (!forceRefresh && isFreshToday) {
                return@withContext Result.success(existingToday!!.toFeed(isOffline = false))
            }

            try {
                val (weatherResult, newsResult) = coroutineScope {
                    val weatherDeferred = async { runCatching { fetchWeatherWithFailover() } }
                    val newsDeferred = async { runCatching { fetchBalasoreNewsWithAutoKey() } }
                    weatherDeferred.await() to newsDeferred.await()
                }

                val liveWeather = weatherResult.getOrNull()
                val newsFetchPair = newsResult.getOrNull()
                val liveNews = newsFetchPair?.first.orEmpty()
                val liveNewsSourceLabel = newsFetchPair?.second ?: "Local Room News Cache"

                if (liveWeather == null && liveNews.isEmpty()) {
                    val cached = existingToday ?: dailyUpdateDao.getRecentDailyUpdatesSync(1).firstOrNull()
                    if (cached != null) {
                        return@withContext Result.success(cached.toFeed(isOffline = true))
                    }
                    // Bootstrap once from local Room weather/news caches if available
                    val bootstrapped = buildFromExistingRoomCaches(today)
                    dailyUpdateDao.upsertDailyUpdate(bootstrapped)
                    return@withContext Result.success(bootstrapped.toFeed(isOffline = true))
                }

                val fallbackWeather = weatherDao.getWeatherCacheSync()
                val tempC = liveWeather?.temperatureC ?: fallbackWeather?.temperature ?: 29.5
                val feelsLikeC = liveWeather?.feelsLikeC ?: fallbackWeather?.apparentTemperature ?: (tempC + 2.0)
                val maxTempC = liveWeather?.maxTempC ?: fallbackWeather?.maxTemp ?: (tempC + 3.5)
                val minTempC = liveWeather?.minTempC ?: fallbackWeather?.minTemp ?: (tempC - 5.0)
                val humidityPct = liveWeather?.humidityPct ?: fallbackWeather?.humidity ?: 72
                val windKmh = liveWeather?.windSpeedKmh ?: fallbackWeather?.windSpeed ?: 14.0
                val gustsKmh = liveWeather?.windGustsKmh ?: fallbackWeather?.windGusts ?: (windKmh + 6.0)
                val precipMm = liveWeather?.precipitationMm ?: 0.0
                val wmoCode = liveWeather?.weatherCode ?: fallbackWeather?.weatherCode ?: 1
                val weatherSummary = liveWeather?.weatherSummary ?: describeWmoCode(wmoCode)
                val (alertLevel, alertMessage) = if (liveWeather != null) {
                    liveWeather.alertLevel to liveWeather.alertMessage
                } else {
                    deriveCoastalAlert(tempC, windKmh, gustsKmh, precipMm, wmoCode)
                }

                val effectiveNews = if (liveNews.isNotEmpty()) {
                    liveNews.take(MAX_STORED_HEADLINES)
                } else {
                    existingToday?.let { decodeNewsJson(it.topNewsJson) }
                        ?.takeIf { it.isNotEmpty() }
                        ?: loadNewsFromRoomFallback()
                }

                val nowMs = System.currentTimeMillis()
                val snapshot = DailyNewsWeatherUpdateEntity(
                    dateKey = today,
                    regionName = "Balasore, Odisha",
                    latitude = BALASORE_LAT,
                    longitude = BALASORE_LON,
                    temperatureC = tempC,
                    feelsLikeC = feelsLikeC,
                    maxTempC = maxTempC,
                    minTempC = minTempC,
                    humidityPct = humidityPct,
                    windSpeedKmh = windKmh,
                    precipitationMm = precipMm,
                    weatherCode = wmoCode,
                    weatherSummary = weatherSummary,
                    weatherAlertLevel = alertLevel,
                    weatherAlertMessage = alertMessage,
                    weatherSource = liveWeather?.sourceLabel ?: "Cached Telemetry",
                    headlineCount = effectiveNews.size,
                    topNewsJson = encodeNewsJson(effectiveNews),
                    newsSource = if (liveNews.isNotEmpty()) liveNewsSourceLabel else "Local Room News Cache",
                    fetchedAtMs = nowMs
                )

                dailyUpdateDao.upsertDailyUpdate(snapshot)
                dailyUpdateDao.pruneOlderThan(cutoffDateKey(30))

                // Keep core WeatherCacheEntity & NewsArticleEntity synced for the rest of the app
                if (liveWeather != null) {
                    val existingCache = weatherDao.getWeatherCacheSync()
                    weatherDao.insertOrUpdateWeather(
                        WeatherCacheEntity(
                            id = 1,
                            temperature = tempC,
                            apparentTemperature = feelsLikeC,
                            weatherCode = wmoCode,
                            weatherDescription = weatherSummary,
                            windSpeed = windKmh,
                            windGusts = gustsKmh,
                            humidity = humidityPct,
                            alertLevel = alertLevel,
                            alertTitle = liveWeather.alertTitle,
                            alertMessage = alertMessage,
                            tideState = existingCache?.tideState ?: "RECEDING",
                            tideDescription = existingCache?.tideDescription ?: "Check Chandipur Tide Clock before seabed walk.",
                            sunrise = liveWeather.sunrise ?: (existingCache?.sunrise ?: "05:52"),
                            sunset = liveWeather.sunset ?: (existingCache?.sunset ?: "17:12"),
                            uvIndex = liveWeather.uvIndex ?: (existingCache?.uvIndex ?: 6.0),
                            maxTemp = maxTempC,
                            minTemp = minTempC,
                            lastUpdated = nowMs
                        )
                    )
                    val normalizedLevel = alertLevel.trim().uppercase(Locale.US)
                    if (severeWeatherAlertDao != null &&
                        normalizedLevel in setOf("CYCLONE_ALERT", "CRITICAL", "SEVERE", "URGENT", "WARNING", "ADVISORY")
                    ) {
                        val bucket = nowMs / (6 * 60 * 60 * 1000L)
                        runCatching {
                            severeWeatherAlertDao.insertAlert(
                                SevereWeatherAlertEntity(
                                    id = "live_api_${normalizedLevel.lowercase(Locale.US)}_$bucket",
                                    title = liveWeather.alertTitle.ifBlank { "Balasore Weather $normalizedLevel" },
                                    odiaTitle = "ବାଲେଶ୍ୱର ପାଣିପାଗ ସତର୍କତା ($normalizedLevel)",
                                    summary = alertMessage,
                                    severity = normalizedLevel,
                                    affectedZones = "Balasore Town, Chandipur, Remuna, Bhograi, Nilagiri",
                                    issuingAuthority = liveWeather.sourceLabel,
                                    validFromMillis = nowMs,
                                    validUntilMillis = nowMs + (6 * 60 * 60 * 1000L),
                                    receivedAtMillis = nowMs
                                )
                            )
                        }.onFailure { err ->
                            Log.w(TAG, "Severe alert Room persist notice: ${err.message}")
                        }
                    }
                }

                if (liveNews.isNotEmpty()) {
                    val bookmarkedIds = runCatching {
                        newsDao.getBookmarkedNewsSync().map { it.id }.toSet()
                    }.getOrDefault(emptySet())
                    val articleEntities = liveNews.take(MAX_STORED_HEADLINES).mapIndexed { idx, item ->
                        val stableId = 900_000L + (abs(item.title.lowercase(Locale.US).hashCode()) % 90_000L)
                        NewsArticleEntity(
                            id = stableId,
                            title = item.title,
                            summary = "${item.source} • ${item.category} update for Balasore district.",
                            content = "${item.title}\n\nSource: ${item.source}\nPublished: ${item.publishedAt}\nLink: ${item.url}",
                            category = item.category,
                            source = item.source,
                            publishedAt = item.publishedAt,
                            timestamp = nowMs - idx * 60_000L,
                            isBreaking = idx == 0 && (item.category == "Weather" || item.title.contains("Alert", ignoreCase = true)),
                            isBookmarked = bookmarkedIds.contains(stableId)
                        )
                    }
                    newsDao.insertArticles(articleEntities)
                }

                cacheMetadataDao.insertOrUpdate(
                    CacheSyncMetadataEntity(
                        cacheKey = "DAILY_PUBLIC_FEED",
                        lastSyncedAt = nowMs,
                        itemCount = effectiveNews.size + 1,
                        status = if (liveWeather != null || liveNews.isNotEmpty()) "FRESH" else "CACHED",
                        cacheLabel = "Public News & Weather APIs",
                        details = "${snapshot.weatherSource} • ${snapshot.newsSource}"
                    )
                )

                Result.success(snapshot.toFeed(isOffline = liveWeather == null && liveNews.isEmpty()))
            } catch (e: Exception) {
                Log.w(TAG, "Public API sync notice: ${e.message}")
                val fallback = existingToday ?: dailyUpdateDao.getRecentDailyUpdatesSync(1).firstOrNull()
                if (fallback != null) {
                    Result.success(fallback.toFeed(isOffline = true))
                } else {
                    val bootstrapped = buildFromExistingRoomCaches(today)
                    dailyUpdateDao.upsertDailyUpdate(bootstrapped)
                    Result.success(bootstrapped.toFeed(isOffline = true))
                }
            }
        }

    private suspend fun fetchWeatherWithFailover(): UnifiedWeatherSnapshot? {
        val openMeteo = runCatching { fetchPublicOpenMeteoWeather() }.getOrNull()
        if (openMeteo?.current != null) {
            val current = openMeteo.current
            val tempC = current.temperature ?: 29.5
            val windKmh = current.windSpeed ?: 14.0
            val gustsKmh = current.windGusts ?: (windKmh + 6.0)
            val precipMm = current.precipitation ?: 0.0
            val wmoCode = current.weatherCode ?: 1
            val (alertLevel, alertMessage) = deriveCoastalAlert(tempC, windKmh, gustsKmh, precipMm, wmoCode)
            return UnifiedWeatherSnapshot(
                temperatureC = tempC,
                feelsLikeC = current.apparentTemperature ?: (tempC + 2.0),
                maxTempC = openMeteo.daily?.temperatureMax?.firstOrNull() ?: (tempC + 3.5),
                minTempC = openMeteo.daily?.temperatureMin?.firstOrNull() ?: (tempC - 5.0),
                humidityPct = current.relativeHumidity ?: 72,
                windSpeedKmh = windKmh,
                windGustsKmh = gustsKmh,
                precipitationMm = precipMm,
                weatherCode = wmoCode,
                weatherSummary = describeWmoCode(wmoCode),
                alertLevel = alertLevel,
                alertTitle = when (alertLevel) {
                    "CYCLONE_ALERT" -> "Balasore Coastal Gale Alert"
                    "WARNING" -> "Balasore Severe Weather Warning"
                    "ADVISORY" -> "Balasore Coastal Weather Advisory"
                    else -> "Balasore Weather Normal"
                },
                alertMessage = alertMessage,
                sunrise = openMeteo.daily?.sunrise?.firstOrNull()?.substringAfter("T"),
                sunset = openMeteo.daily?.sunset?.firstOrNull()?.substringAfter("T"),
                uvIndex = openMeteo.daily?.uvIndexMax?.firstOrNull(),
                sourceLabel = "Open-Meteo Public API"
            )
        }

        // Secondary live failover: OpenWeatherMap when configured in AI Studio Secrets
        val rawOwmKey = openWeatherApiKey.trim()
        val hasValidOwmKey = rawOwmKey.length >= 16 &&
            !rawOwmKey.uppercase(Locale.US).startsWith("YOUR_") &&
            !rawOwmKey.uppercase(Locale.US).contains("PLACEHOLDER")
        if (!hasValidOwmKey) return null

        return runCatching {
            val owm = OpenWeatherMapApiService.create()
            val current = owm.getCurrentWeather(
                lat = BALASORE_LAT,
                lon = BALASORE_LON,
                units = "metric",
                apiKey = rawOwmKey
            )
            val parsed = BalasoreDailyDataParser.parseOpenWeatherMapResponses(current = current)
            UnifiedWeatherSnapshot(
                temperatureC = parsed.temperatureC,
                feelsLikeC = parsed.feelsLikeC,
                maxTempC = parsed.maxTempC,
                minTempC = parsed.minTempC,
                humidityPct = parsed.humidityPct,
                windSpeedKmh = parsed.windSpeedKmh,
                windGustsKmh = parsed.windGustsKmh,
                precipitationMm = parsed.rainfallMm,
                weatherCode = parsed.weatherCode,
                weatherSummary = parsed.conditionSummary,
                alertLevel = parsed.alertLevel,
                alertTitle = parsed.alertTitle,
                alertMessage = parsed.alertMessage,
                sunrise = parsed.sunriseLabel,
                sunset = parsed.sunsetLabel,
                uvIndex = null,
                sourceLabel = "OpenWeatherMap Live API"
            )
        }.getOrNull()
    }

    private suspend fun fetchPublicOpenMeteoWeather(): OpenMeteoResponse {
        return weatherApiService.getBalasoreForecast(
            latitude = BALASORE_LAT,
            longitude = BALASORE_LON
        )
    }

    /**
     * Concurrently fetches Balasore-focused news from Google News RSS, Sambad English,
     * Odisha Bytes, Pragativadi (filtered strictly for Balasore district keywords), and
     * NewsAPI (when `NEWS_API_KEY` is configured via AI Studio Secrets).
     */
    private suspend fun fetchBalasoreNewsWithAutoKey(): Pair<List<DailyPublicNewsItem>, String> = coroutineScope {
        val apiDeferred = async {
            if (newsApiOrgClient.isConfigured()) {
                newsApiOrgClient.fetchBalasoreDailyNews(pageSize = MAX_STORED_HEADLINES)
                    .getOrDefault(emptyList())
            } else {
                emptyList()
            }
        }
        val googleDeferred = async {
            runCatching {
                fetchRssFromUrl(GOOGLE_NEWS_BALASORE_RSS, "Google News Balasore", requireRelevance = false)
            }.getOrDefault(emptyList())
        }
        val sambadTagDeferred = async {
            runCatching {
                fetchRssFromUrl(SAMBAD_BALASORE_RSS, "Sambad English", requireRelevance = false)
            }.getOrDefault(emptyList())
        }
        val odishaBytesDeferred = async {
            runCatching {
                fetchRssFromUrl(ODISHA_BYTES_BALASORE_RSS, "Odisha Bytes", requireRelevance = false)
            }.getOrDefault(emptyList())
        }
        val pragativadiDeferred = async {
            runCatching {
                fetchRssFromUrl(PRAGATIVADI_ODISHA_RSS, "Pragativadi", requireRelevance = true)
            }.getOrDefault(emptyList())
        }
        val sambadGeneralDeferred = async {
            runCatching {
                fetchRssFromUrl(SAMBAD_ODISHA_RSS, "Sambad Odisha", requireRelevance = true)
            }.getOrDefault(emptyList())
        }

        val apiItems = apiDeferred.await()
        val googleRssItems = googleDeferred.await()
        val regionalRssItems = sambadTagDeferred.await() +
            odishaBytesDeferred.await() +
            pragativadiDeferred.await() +
            sambadGeneralDeferred.await()

        val rssItems = googleRssItems + regionalRssItems
        val seenTitles = mutableSetOf<String>()
        val merged = (apiItems + rssItems).filter { item ->
            val key = item.title.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
            key.isNotBlank() && seenTitles.add(key)
        }.take(MAX_STORED_HEADLINES)

        val sourceLabel = when {
            apiItems.isNotEmpty() && rssItems.isNotEmpty() -> "NewsAPI + Odisha Regional RSS"
            apiItems.isNotEmpty() -> "NewsAPI (Auto-Configured)"
            regionalRssItems.isNotEmpty() && googleRssItems.isNotEmpty() -> "Google News + Odisha Regional RSS"
            regionalRssItems.isNotEmpty() -> "Odisha Regional RSS Feeds"
            googleRssItems.isNotEmpty() -> "Google News Public RSS"
            else -> "Local Room News Cache"
        }
        merged to sourceLabel
    }

    private fun fetchRssFromUrl(
        rssUrl: String,
        defaultSourceName: String,
        requireRelevance: Boolean
    ): List<DailyPublicNewsItem> {
        val request = Request.Builder()
            .url(rssUrl)
            .header("User-Agent", "Baleshwar360-Android/1.0 (RSS Daily Aggregator)")
            .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("News RSS ($defaultSourceName) returned HTTP ${response.code}")
            }
            val xml = response.body?.string().orEmpty()
            if (xml.isBlank() || xml.length > MAX_RSS_BYTES) return emptyList()
            return parseRssFeedForBalasore(
                xml = xml,
                defaultSourceName = defaultSourceName,
                requireBalasoreRelevance = requireRelevance,
                maxItems = MAX_STORED_HEADLINES
            )
        }
    }

    private fun describeWmoCode(code: Int): String = when (code) {
        0 -> "Clear Coastal Sky"
        1, 2 -> "Partly Cloudy"
        3 -> "Overcast Sky"
        45, 48 -> "Coastal Fog & Mist"
        51, 53, 55 -> "Light Drizzle"
        61, 63 -> "Moderate Rain"
        65, 80, 81, 82 -> "Heavy Rain Showers"
        95, 96, 99 -> "Thunderstorm & Squall"
        else -> "Warm & Humid"
    }

    private fun deriveCoastalAlert(
        tempC: Double,
        windKmh: Double,
        gustsKmh: Double,
        precipMm: Double,
        wmoCode: Int
    ): Pair<String, String> = when {
        windKmh >= 55.0 || gustsKmh >= 70.0 -> "CYCLONE_ALERT" to "High coastal winds (${windKmh.toInt()} km/h) along Chandipur & Balaramgadi coast."
        wmoCode >= 95 || precipMm >= 15.0 -> "WARNING" to "Heavy rain / thunderstorm cell detected over Balasore district."
        tempC >= 39.0 -> "ADVISORY" to "Elevated coastal heat (${tempC.toInt()}°C); stay hydrated during midday."
        windKmh >= 30.0 -> "ADVISORY" to "Breezy Bay of Bengal conditions; follow Chandipur low-tide advisories."
        else -> "NORMAL" to "Favorable coastal weather across Balasore, Chandipur & Remuna."
    }

    private suspend fun loadNewsFromRoomFallback(): List<DailyPublicNewsItem> {
        return newsDao.getAllArticlesSync()
            .sortedByDescending { it.timestamp }
            .take(5)
            .map { art ->
                DailyPublicNewsItem(
                    id = "room_${art.id}",
                    title = art.title,
                    source = art.source,
                    category = art.category,
                    publishedAt = art.publishedAt,
                    url = ""
                )
            }
    }

    private suspend fun buildFromExistingRoomCaches(dateKey: String): DailyNewsWeatherUpdateEntity {
        val weather = weatherDao.getWeatherCacheSync()
        val roomNews = loadNewsFromRoomFallback()
        return DailyNewsWeatherUpdateEntity(
            dateKey = dateKey,
            regionName = "Balasore, Odisha",
            temperatureC = weather?.temperature ?: 29.0,
            feelsLikeC = weather?.apparentTemperature ?: 31.0,
            maxTempC = weather?.maxTemp ?: 32.5,
            minTempC = weather?.minTemp ?: 24.0,
            humidityPct = weather?.humidity ?: 74,
            windSpeedKmh = weather?.windSpeed ?: 13.5,
            precipitationMm = 0.0,
            weatherCode = weather?.weatherCode ?: 1,
            weatherSummary = weather?.weatherDescription ?: "Partly Cloudy",
            weatherAlertLevel = weather?.alertLevel ?: "NORMAL",
            weatherAlertMessage = weather?.alertMessage ?: "Cached coastal telemetry active.",
            weatherSource = "Local Room Weather Cache",
            headlineCount = roomNews.size,
            topNewsJson = encodeNewsJson(roomNews),
            newsSource = "Local Room News Cache",
            fetchedAtMs = weather?.lastUpdated ?: System.currentTimeMillis()
        )
    }

    private fun encodeNewsJson(items: List<DailyPublicNewsItem>): String {
        return runCatching { newsListAdapter.toJson(items) }.getOrDefault("[]")
    }

    private fun decodeNewsJson(rawJson: String): List<DailyPublicNewsItem> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching { newsListAdapter.fromJson(rawJson).orEmpty() }.getOrDefault(emptyList())
    }

    private fun DailyNewsWeatherUpdateEntity.toFeed(isOffline: Boolean): DailyNewsWeatherFeed {
        return DailyNewsWeatherFeed(
            dateKey = dateKey,
            regionName = regionName,
            temperatureC = temperatureC,
            feelsLikeC = feelsLikeC,
            maxTempC = maxTempC,
            minTempC = minTempC,
            humidityPct = humidityPct,
            windSpeedKmh = windSpeedKmh,
            precipitationMm = precipitationMm,
            weatherCode = weatherCode,
            weatherSummary = weatherSummary,
            weatherAlertLevel = weatherAlertLevel,
            weatherAlertMessage = weatherAlertMessage,
            weatherSource = weatherSource,
            newsSource = newsSource,
            newsItems = decodeNewsJson(topNewsJson),
            fetchedAtMs = fetchedAtMs,
            isFromOfflineCache = isOffline
        )
    }
}
