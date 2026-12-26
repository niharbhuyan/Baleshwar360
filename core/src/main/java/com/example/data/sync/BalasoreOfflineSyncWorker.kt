package com.example.data.sync

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkRequest
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.core.BuildConfig
import com.example.data.local.AppDatabase
import com.example.data.local.CacheSyncMetadataEntity
import com.example.data.local.NewsArticleEntity
import com.example.data.local.SevereWeatherAlertEntity
import com.example.data.local.WeatherCacheEntity
import com.example.data.parser.BalasoreDailyDataParser
import com.example.data.parser.ParsedLocalNewsItem
import com.example.data.parser.ParsedWeatherDigest
import com.example.data.remote.OpenWeatherMapApiService
import com.example.data.repository.NewsApiOrgClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * Snapshot of live Balasore meteorological readings used to derive severe weather alerts
 * and persist offline weather caches in Room.
 */
data class BalasoreWeatherTelemetry(
    val provider: String,
    val temperatureC: Double,
    val apparentTemperatureC: Double,
    val humidityPct: Int,
    val windSpeedKmh: Double,
    val windGustsKmh: Double,
    val rainfallMm: Double,
    val weatherCode: Int,
    val conditionSummary: String,
    val maxTempC: Double,
    val minTempC: Double,
    val uvIndex: Double,
    val sunriseLabel: String,
    val sunsetLabel: String,
    val upstreamAlertLevel: String = "NORMAL",
    val upstreamAlertTitle: String = "",
    val upstreamAlertMessage: String = "",
    val observedAtMs: Long = System.currentTimeMillis()
)

/**
 * Summary produced by [BalasoreOfflineSyncRepository.syncNewsAndWeatherAlerts].
 */
data class OfflineSyncResult(
    val newsSyncedCount: Int,
    val alertsSyncedCount: Int,
    val weatherSynced: Boolean,
    val weatherProvider: String,
    val syncedAtMs: Long
)

/**
 * Pure, deterministic evaluator that converts Balasore meteorological telemetry into
 * Room [SevereWeatherAlertEntity] records (coastal gales, cyclone winds, heavy rain / thunderstorms,
 * and coastal heatwaves) as well as offline [WeatherCacheEntity] rows.
 */
object BalasoreWeatherAlertEvaluator {

    private const val ALERT_BUCKET_MS = 6L * 60L * 60L * 1000L
    private const val ALERT_VALIDITY_MS = 6L * 60L * 60L * 1000L

    fun evaluateAlerts(
        telemetry: BalasoreWeatherTelemetry,
        nowMs: Long = telemetry.observedAtMs
    ): List<SevereWeatherAlertEntity> {
        val alerts = mutableListOf<SevereWeatherAlertEntity>()
        val bucket = nowMs / ALERT_BUCKET_MS

        // 1. Cyclone / Severe Coastal Gale Wind Check
        when {
            telemetry.windGustsKmh >= 62.0 || telemetry.windSpeedKmh >= 48.0 -> {
                alerts += SevereWeatherAlertEntity(
                    id = "bls_offline_cyclone_wind_$bucket",
                    title = "Bay of Bengal Severe Coastal Gale Alert",
                    odiaTitle = "ବଙ୍ଗୋପସାଗର ଭୀଷଣ ସାମୁଦ୍ରିକ ଝଡ଼ ସତର୍କତା",
                    summary = "Sustained winds ${telemetry.windSpeedKmh.roundToInt()} km/h with gusts up to ${telemetry.windGustsKmh.roundToInt()} km/h detected near Chandipur & Balasore coast. Avoid marine outings and low-lying seaflats.",
                    severity = "CRITICAL",
                    affectedZones = "Chandipur Coast, Balaramgadi, Bhograi, Talasari, Balasore Town",
                    issuingAuthority = "${telemetry.provider} • OSDMA Coastal Guard",
                    validFromMillis = nowMs,
                    validUntilMillis = nowMs + ALERT_VALIDITY_MS,
                    receivedAtMillis = nowMs
                )
            }
            telemetry.windGustsKmh >= 42.0 || telemetry.windSpeedKmh >= 32.0 -> {
                alerts += SevereWeatherAlertEntity(
                    id = "bls_offline_squall_wind_$bucket",
                    title = "Coastal High-Wind & Squall Warning",
                    odiaTitle = "ଉପକୂଳବର୍ତ୍ତୀ ପ୍ରବଳ ପବନ ସତର୍କତା",
                    summary = "Strong coastal gusts reaching ${telemetry.windGustsKmh.roundToInt()} km/h along Balasore shoreline. Fishermen and Chandipur mud-flat visitors advised caution.",
                    severity = "WARNING",
                    affectedZones = "Chandipur, Balaramgadi Jetty, Kirtania, Bahanaga",
                    issuingAuthority = "${telemetry.provider} • Marine Advisory",
                    validFromMillis = nowMs,
                    validUntilMillis = nowMs + ALERT_VALIDITY_MS,
                    receivedAtMillis = nowMs
                )
            }
        }

        // 2. Heavy Rainfall / Thunderstorm Check
        val isThunderstormCode = telemetry.weatherCode in 95..99 || telemetry.weatherCode in 200..232
        val isHeavyRainCode = telemetry.weatherCode in setOf(65, 81, 82, 502, 503, 504)
        when {
            telemetry.rainfallMm >= 35.0 || isThunderstormCode -> {
                alerts += SevereWeatherAlertEntity(
                    id = "bls_offline_storm_rain_$bucket",
                    title = if (isThunderstormCode) "Thunderstorm & Lightning Warning" else "Heavy Rainfall Flood Watch",
                    odiaTitle = if (isThunderstormCode) "ବଜ୍ରପାତ ଓ କାଳବୈଶାଖୀ ସତର୍କତା" else "ପ୍ରବଳ ବର୍ଷା ଓ ବନ୍ୟା ସତର୍କତା",
                    summary = "${telemetry.conditionSummary} (${String.format("%.1f", telemetry.rainfallMm)} mm rain). Monitor Budhabalanga and Subarnarekha river gauges and avoid waterlogged roads.",
                    severity = if (telemetry.rainfallMm >= 50.0) "SEVERE" else "WARNING",
                    affectedZones = "Balasore Town, Remuna, Jaleswar, Basta, Soro",
                    issuingAuthority = "${telemetry.provider} • District Weather Desk",
                    validFromMillis = nowMs,
                    validUntilMillis = nowMs + ALERT_VALIDITY_MS,
                    receivedAtMillis = nowMs
                )
            }
            telemetry.rainfallMm >= 15.0 || isHeavyRainCode -> {
                alerts += SevereWeatherAlertEntity(
                    id = "bls_offline_rain_advisory_$bucket",
                    title = "Moderate-to-Heavy Rain Advisory",
                    odiaTitle = "ମଧ୍ୟମରୁ ପ୍ରବଳ ବର୍ଷା ପରାମର୍ଶ",
                    summary = "Active rain band (${String.format("%.1f", telemetry.rainfallMm)} mm) over Balasore district. Expect slower transit on NH-16 and rural link roads.",
                    severity = "ADVISORY",
                    affectedZones = "Balasore Town, Nilagiri, Remuna, Simulia",
                    issuingAuthority = telemetry.provider,
                    validFromMillis = nowMs,
                    validUntilMillis = nowMs + ALERT_VALIDITY_MS,
                    receivedAtMillis = nowMs
                )
            }
        }

        // 3. Extreme Coastal Heatwave / Heat-Index Check
        when {
            telemetry.temperatureC >= 40.0 || telemetry.apparentTemperatureC >= 44.0 -> {
                alerts += SevereWeatherAlertEntity(
                    id = "bls_offline_heatwave_$bucket",
                    title = "Balasore Heatwave & High Heat-Index Warning",
                    odiaTitle = "ବାଲେଶ୍ୱର ଗ୍ରୀଷ୍ମ ପ୍ରବାହ ସତର୍କତା",
                    summary = "Temperature ${telemetry.temperatureC.roundToInt()}°C (feels like ${telemetry.apparentTemperatureC.roundToInt()}°C, humidity ${telemetry.humidityPct}%). Avoid outdoor exposure between 11 AM and 3 PM.",
                    severity = "WARNING",
                    affectedZones = "Balasore Town, Soro, Nilagiri, Khaira, Remuna",
                    issuingAuthority = "${telemetry.provider} • Heat Action Desk",
                    validFromMillis = nowMs,
                    validUntilMillis = nowMs + ALERT_VALIDITY_MS,
                    receivedAtMillis = nowMs
                )
            }
            telemetry.temperatureC >= 37.0 && telemetry.humidityPct >= 70 -> {
                alerts += SevereWeatherAlertEntity(
                    id = "bls_offline_humid_heat_$bucket",
                    title = "Humid Coastal Heat Advisory",
                    odiaTitle = "ଗୁଳୁଗୁଳି ଓ ଉତ୍ତାପ ପରାମର୍ଶ",
                    summary = "High coastal humidity (${telemetry.humidityPct}%) combined with ${telemetry.temperatureC.roundToInt()}°C heat. Stay hydrated and limit midday travel.",
                    severity = "ADVISORY",
                    affectedZones = "Balasore District & Chandipur Coast",
                    issuingAuthority = telemetry.provider,
                    validFromMillis = nowMs,
                    validUntilMillis = nowMs + ALERT_VALIDITY_MS,
                    receivedAtMillis = nowMs
                )
            }
        }

        // 4. Upstream provider alert passthrough (if none of the explicit thresholds fired)
        val upstreamLevel = telemetry.upstreamAlertLevel.trim().uppercase()
        if (alerts.isEmpty() && upstreamLevel in setOf("CRITICAL", "SEVERE", "WARNING", "ADVISORY", "CYCLONE_ALERT")) {
            alerts += SevereWeatherAlertEntity(
                id = "bls_offline_upstream_${upstreamLevel.lowercase()}_$bucket",
                title = telemetry.upstreamAlertTitle.ifBlank { "Balasore Weather $upstreamLevel" },
                odiaTitle = "ବାଲେଶ୍ୱର ପାଣିପାଗ ସତର୍କତା ($upstreamLevel)",
                summary = telemetry.upstreamAlertMessage.ifBlank { telemetry.conditionSummary },
                severity = upstreamLevel,
                affectedZones = "Balasore Town, Chandipur, Remuna, Bhograi",
                issuingAuthority = telemetry.provider,
                validFromMillis = nowMs,
                validUntilMillis = nowMs + ALERT_VALIDITY_MS,
                receivedAtMillis = nowMs
            )
        }

        return alerts
    }

    fun toWeatherCacheEntity(
        telemetry: BalasoreWeatherTelemetry,
        derivedAlerts: List<SevereWeatherAlertEntity>
    ): WeatherCacheEntity {
        val topAlert = derivedAlerts.firstOrNull()
        val alertLevel = when (topAlert?.severity) {
            "CRITICAL", "SEVERE" -> "CYCLONE_ALERT"
            "WARNING" -> "WARNING"
            "ADVISORY" -> "ADVISORY"
            else -> "NORMAL"
        }
        return WeatherCacheEntity(
            id = 1,
            temperature = telemetry.temperatureC,
            apparentTemperature = telemetry.apparentTemperatureC,
            weatherCode = telemetry.weatherCode,
            weatherDescription = telemetry.conditionSummary,
            windSpeed = telemetry.windSpeedKmh,
            windGusts = telemetry.windGustsKmh,
            humidity = telemetry.humidityPct,
            alertLevel = alertLevel,
            alertTitle = topAlert?.title ?: "Balasore Coastal Weather Normal",
            alertMessage = topAlert?.summary ?: "Synced offline via ${telemetry.provider}",
            tideState = "RECEDING",
            tideDescription = "Chandipur tidal cycle synced for offline reference",
            sunrise = telemetry.sunriseLabel,
            sunset = telemetry.sunsetLabel,
            uvIndex = telemetry.uvIndex,
            maxTemp = telemetry.maxTempC,
            minTemp = telemetry.minTempC,
            lastUpdated = telemetry.observedAtMs
        )
    }

    fun deduplicateFreshArticles(
        incoming: List<ParsedLocalNewsItem>,
        existingTitles: Set<String>
    ): List<NewsArticleEntity> {
        val seen = existingTitles.map { it.trim().lowercase() }.toMutableSet()
        val result = mutableListOf<NewsArticleEntity>()
        for (item in incoming) {
            val key = item.title.trim().lowercase()
            if (key.isNotBlank() && seen.add(key)) {
                result += item.toRoomEntity()
            }
        }
        return result
    }
}

/**
 * Coordinates fetching live Balasore RSS/NewsAPI feeds and weather/alert telemetry
 * and persisting them cleanly into the local Room [AppDatabase] for offline access.
 */
class BalasoreOfflineSyncRepository(
    private val context: Context,
    private val database: AppDatabase = AppDatabase.getInstance(context),
    private val httpClient: OkHttpClient = defaultHttpClient()
) {

    suspend fun syncNewsAndWeatherAlerts(): OfflineSyncResult = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()

        val (rssArticles, newsApiArticles, weatherTelemetry) = coroutineScope {
            val rssDeferred = async { fetchBalasoreRssNews() }
            val newsApiDeferred = async { fetchBalasoreNewsApi() }
            val weatherDeferred = async { fetchLiveWeatherTelemetry(nowMs) }
            Triple(rssDeferred.await(), newsApiDeferred.await(), weatherDeferred.await())
        }

        val mergedNews = BalasoreDailyDataParser
            .deduplicateNews(newsApiArticles + rssArticles)
            .take(MAX_BATCH_NEWS_ITEMS)

        val existingTitles = database.newsDao().getAllArticlesSync()
            .map { it.title.trim().lowercase() }
            .toSet()

        val freshNewsEntities = BalasoreWeatherAlertEvaluator.deduplicateFreshArticles(
            incoming = mergedNews,
            existingTitles = existingTitles
        )
        if (freshNewsEntities.isNotEmpty()) {
            database.newsDao().insertArticles(freshNewsEntities)
        }

        var alertsSyncedCount = 0
        var weatherSynced = false
        var weatherProvider = "Offline Room Cache"

        if (weatherTelemetry != null) {
            weatherProvider = weatherTelemetry.provider
            val derivedAlerts = BalasoreWeatherAlertEvaluator.evaluateAlerts(weatherTelemetry, nowMs)
            val cacheEntity = BalasoreWeatherAlertEvaluator.toWeatherCacheEntity(weatherTelemetry, derivedAlerts)

            database.weatherDao().insertOrUpdateWeather(cacheEntity)
            weatherSynced = true

            if (derivedAlerts.isNotEmpty()) {
                database.severeWeatherAlertDao().insertAlerts(derivedAlerts)
                alertsSyncedCount = derivedAlerts.size
            }
        }

        val totalCachedNews = database.newsDao().getCount()
        val totalCachedAlerts = database.severeWeatherAlertDao().getAlertCount()

        database.cacheMetadataDao().insertOrUpdate(
            CacheSyncMetadataEntity(
                cacheKey = CACHE_METADATA_KEY,
                lastSyncedAt = nowMs,
                itemCount = totalCachedNews + totalCachedAlerts,
                status = if (weatherSynced || freshNewsEntities.isNotEmpty()) "FRESH" else "CACHED",
                cacheLabel = "Offline Balasore News & Weather Alerts",
                details = "$weatherProvider • $totalCachedNews news cached • $totalCachedAlerts alerts stored"
            )
        )

        refreshHomeScreenWidgets()

        OfflineSyncResult(
            newsSyncedCount = freshNewsEntities.size,
            alertsSyncedCount = alertsSyncedCount,
            weatherSynced = weatherSynced,
            weatherProvider = weatherProvider,
            syncedAtMs = nowMs
        )
    }

    private fun fetchBalasoreRssNews(): List<ParsedLocalNewsItem> {
        val collected = mutableListOf<ParsedLocalNewsItem>()
        for ((sourceLabel, feedUrl, requireRelevance) in BALASORE_RSS_FEEDS) {
            runCatching {
                val request = Request.Builder()
                    .url(feedUrl)
                    .header("User-Agent", "Balasore360-Android/1.0 (WorkManager Offline Sync)")
                    .header("Accept", "application/rss+xml, application/xml, text/xml")
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string().orEmpty()
                        if (body.isNotBlank() && body.length <= MAX_RSS_PAYLOAD_BYTES) {
                            collected += BalasoreDailyDataParser.parseRssFeedXml(
                                rawXml = body,
                                defaultSource = sourceLabel,
                                requireBalasoreRelevance = requireRelevance,
                                maxItems = 12
                            )
                        }
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "Offline RSS fetch skipped for $sourceLabel: ${err.message}")
            }
        }
        return collected
    }

    private suspend fun fetchBalasoreNewsApi(): List<ParsedLocalNewsItem> {
        return runCatching {
            val client = NewsApiOrgClient()
            if (!client.isConfigured()) return emptyList()
            val items = client.fetchBalasoreDailyNews(pageSize = 10).getOrDefault(emptyList())
            val nowMs = System.currentTimeMillis()
            items.mapIndexed { idx, item ->
                ParsedLocalNewsItem(
                    id = item.id,
                    title = item.title,
                    summary = "${item.source} • ${item.category} update for Balasore district.",
                    source = item.source,
                    category = item.category,
                    regionCode = "BALASORE_TOWN",
                    publishedAtLabel = item.publishedAt,
                    publishedAtMs = nowMs - (idx * 60_000L),
                    linkUrl = item.url,
                    imageUrl = null,
                    isBreaking = idx == 0 && item.category.equals("Weather", ignoreCase = true)
                )
            }
        }.getOrDefault(emptyList())
    }

    private suspend fun fetchLiveWeatherTelemetry(nowMs: Long): BalasoreWeatherTelemetry? {
        // 1. Prefer OpenWeatherMap when API key is configured in Secrets / BuildConfig
        val owmDigest = fetchOpenWeatherMapDigest()
        if (owmDigest != null) {
            return BalasoreWeatherTelemetry(
                provider = owmDigest.provider,
                temperatureC = owmDigest.temperatureC,
                apparentTemperatureC = owmDigest.feelsLikeC,
                humidityPct = owmDigest.humidityPct,
                windSpeedKmh = owmDigest.windSpeedKmh,
                windGustsKmh = owmDigest.windGustsKmh,
                rainfallMm = owmDigest.rainfallMm,
                weatherCode = owmDigest.weatherCode,
                conditionSummary = owmDigest.conditionSummary,
                maxTempC = owmDigest.maxTempC,
                minTempC = owmDigest.minTempC,
                uvIndex = 6.5,
                sunriseLabel = owmDigest.sunriseLabel,
                sunsetLabel = owmDigest.sunsetLabel,
                upstreamAlertLevel = owmDigest.alertLevel,
                upstreamAlertTitle = owmDigest.alertTitle,
                upstreamAlertMessage = owmDigest.alertMessage,
                observedAtMs = nowMs
            )
        }

        // 2. Seamless keyless fallback to Open-Meteo for Balasore (21.4934° N, 86.9135° E)
        return fetchOpenMeteoTelemetry(nowMs)
    }

    private suspend fun fetchOpenWeatherMapDigest(): ParsedWeatherDigest? {
        val rawKey = BuildConfig.OPENWEATHERMAP_API_KEY.trim()
        val hasValidKey = rawKey.length >= 16 &&
            !rawKey.uppercase().startsWith("YOUR_") &&
            !rawKey.uppercase().contains("PLACEHOLDER")
        if (!hasValidKey) return null

        return runCatching {
            val service = OpenWeatherMapApiService.create()
            coroutineScope {
                val current = async {
                    service.getCurrentWeather(
                        lat = BALASORE_LAT,
                        lon = BALASORE_LON,
                        units = "metric",
                        apiKey = rawKey
                    )
                }
                val forecast = async {
                    runCatching {
                        service.getFiveDayForecast(
                            lat = BALASORE_LAT,
                            lon = BALASORE_LON,
                            units = "metric",
                            apiKey = rawKey
                        )
                    }.getOrNull()
                }
                BalasoreDailyDataParser.parseOpenWeatherMapResponses(
                    current = current.await(),
                    forecast = forecast.await()
                )
            }
        }.onFailure { err ->
            Log.w(TAG, "OpenWeatherMap offline sync fallback to Open-Meteo: ${err.message}")
        }.getOrNull()
    }

    private fun fetchOpenMeteoTelemetry(nowMs: Long): BalasoreWeatherTelemetry? {
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$BALASORE_LAT&longitude=$BALASORE_LON" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m,wind_gusts_10m" +
            "&daily=temperature_2m_max,temperature_2m_min,uv_index_max" +
            "&timezone=Asia%2FKolkata&forecast_days=1"

        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Balasore360-Android/1.0 (Open-Meteo Offline Sync)")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return@use null

                val json = JSONObject(body)
                val current = json.optJSONObject("current") ?: return@use null
                val daily = json.optJSONObject("daily")

                val tempC = current.optDouble("temperature_2m", 30.0)
                val apparentC = current.optDouble("apparent_temperature", tempC)
                val humidity = current.optInt("relative_humidity_2m", 72)
                val precipMm = current.optDouble("precipitation", 0.0)
                val weatherCode = current.optInt("weather_code", 1)
                val windKmh = current.optDouble("wind_speed_10m", 12.0)
                val gustsKmh = current.optDouble("wind_gusts_10m", windKmh)

                val maxTemp = daily?.optJSONArray("temperature_2m_max")?.optDouble(0, tempC + 3.0) ?: (tempC + 3.0)
                val minTemp = daily?.optJSONArray("temperature_2m_min")?.optDouble(0, tempC - 4.0) ?: (tempC - 4.0)
                val uvMax = daily?.optJSONArray("uv_index_max")?.optDouble(0, 6.5) ?: 6.5

                BalasoreWeatherTelemetry(
                    provider = "Open-Meteo Live",
                    temperatureC = tempC,
                    apparentTemperatureC = apparentC,
                    humidityPct = humidity,
                    windSpeedKmh = windKmh,
                    windGustsKmh = gustsKmh,
                    rainfallMm = precipMm,
                    weatherCode = weatherCode,
                    conditionSummary = mapWmoWeatherCode(weatherCode),
                    maxTempC = maxTemp,
                    minTempC = minTemp,
                    uvIndex = uvMax,
                    sunriseLabel = "05:38 AM",
                    sunsetLabel = "05:56 PM",
                    observedAtMs = nowMs
                )
            }
        }.onFailure { err ->
            Log.w(TAG, "Open-Meteo offline telemetry fetch failed: ${err.message}")
        }.getOrNull()
    }

    private fun refreshHomeScreenWidgets() {
        runCatching { com.example.data.firebase.CoreModuleBridges.triggerWidgetUpdate(context, "com.example.widget.BalasoreWeatherWidgetProvider") }
        runCatching { com.example.data.firebase.CoreModuleBridges.triggerWidgetUpdate(context, "com.example.widget.BalasoreTideWeatherSummaryWidgetProvider") }
        runCatching { com.example.data.firebase.CoreModuleBridges.triggerWidgetUpdate(context, "com.example.widget.ChandipurSafeWalkWidgetProvider") }
    }

    companion object {
        const val TAG = "BalasoreOfflineSyncRepo"
        const val CACHE_METADATA_KEY = "OFFLINE_NEWS_WEATHER_ALERTS_SYNC"
        private const val BALASORE_LAT = 21.4934
        private const val BALASORE_LON = 86.9135
        private const val MAX_RSS_PAYLOAD_BYTES = 1_500_000
        private const val MAX_BATCH_NEWS_ITEMS = 30

        private val BALASORE_RSS_FEEDS = listOf(
            Triple(
                "Google News Balasore",
                "https://news.google.com/rss/search?q=Balasore+OR+Baleshwar+OR+Chandipur+Odisha&hl=en-IN&gl=IN&ceid=IN:en",
                false
            ),
            Triple(
                "Sambad English Odisha",
                "https://sambadenglish.com/feed/",
                true
            ),
            Triple(
                "Pragativadi Odisha",
                "https://pragativadi.com/feed/",
                true
            )
        )

        private fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        fun mapWmoWeatherCode(code: Int): String = when (code) {
            0 -> "Clear Coastal Sky"
            1, 2 -> "Partly Cloudy"
            3 -> "Overcast Clouds"
            45, 48 -> "Coastal Fog / Mist"
            51, 53, 55 -> "Light Drizzle"
            61, 63 -> "Moderate Rain Showers"
            65, 81, 82 -> "Heavy Rain Showers"
            80 -> "Passing Coastal Showers"
            95, 96, 99 -> "Thunderstorm & Lightning"
            else -> "Bay of Bengal Coastal Weather"
        }
    }
}

/**
 * Dedicated Android WorkManager [CoroutineWorker] that periodically synchronizes Balasore local news
 * and coastal severe weather alerts into Room DB (`news_articles`, `severe_weather_alerts`,
 * `weather_cache`, `cache_sync_metadata`) for reliable offline persistence.
 */
class BalasoreOfflineSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val forceCriticalAlerts = inputData.getBoolean(KEY_FORCE_CRITICAL_ALERTS, false)

        if (!SyncManager.isMasterSyncEnabled(applicationContext) && !forceCriticalAlerts) {
            return@withContext Result.success(
                workDataOf(KEY_STATUS to STATUS_SKIPPED_DISABLED)
            )
        }

        if (!forceCriticalAlerts && SyncManager.shouldThrottleNonCriticalJob(applicationContext, isCritical = false)) {
            SyncManager.recordSyncRun(applicationContext, durationMs = 40L, wasThrottled = true)
            return@withContext Result.success(
                workDataOf(KEY_STATUS to STATUS_THROTTLED_LOW_BATTERY)
            )
        }

        val startedAtMs = System.currentTimeMillis()
        try {
            val repository = BalasoreOfflineSyncRepository(applicationContext)
            val syncResult = repository.syncNewsAndWeatherAlerts()
            val elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L)

            SyncManager.recordSyncRun(
                context = applicationContext,
                durationMs = elapsedMs,
                dataSavedBytes = (syncResult.newsSyncedCount * 2_400L) + (syncResult.alertsSyncedCount * 1_200L),
                wasThrottled = false
            )

            if (!syncResult.weatherSynced && syncResult.newsSyncedCount == 0 && runAttemptCount < MAX_RETRY_ATTEMPTS) {
                Log.w(TAG, "No live payload fetched on attempt ${runAttemptCount + 1}; scheduling exponential retry")
                return@withContext Result.retry()
            }

            Log.i(
                TAG,
                "Offline Room sync completed in ${elapsedMs}ms: news=+${syncResult.newsSyncedCount}, alerts=${syncResult.alertsSyncedCount}, weather=${syncResult.weatherProvider}"
            )

            Result.success(
                workDataOf(
                    KEY_STATUS to STATUS_SUCCESS,
                    KEY_NEWS_SYNCED_COUNT to syncResult.newsSyncedCount,
                    KEY_ALERTS_SYNCED_COUNT to syncResult.alertsSyncedCount,
                    KEY_WEATHER_PROVIDER to syncResult.weatherProvider,
                    KEY_SYNCED_AT_MS to syncResult.syncedAtMs
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Offline news & weather alert sync error (attempt ${runAttemptCount + 1}): ${e.message}")
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                Result.retry()
            } else {
                Result.failure(
                    workDataOf(
                        KEY_STATUS to STATUS_FAILED,
                        KEY_ERROR_MESSAGE to (e.message ?: "Unknown offline sync failure")
                    )
                )
            }
        }
    }

    companion object {
        const val TAG = "BalasoreOfflineSyncWorker"
        const val WORK_NAME_PERIODIC = "BalasoreOfflineNewsWeatherAlertsPeriodicSync"
        const val WORK_NAME_IMMEDIATE = "BalasoreOfflineNewsWeatherAlertsImmediateSync"

        const val DEFAULT_PERIODIC_INTERVAL_MINUTES = 60L
        const val MIN_PERIODIC_INTERVAL_MINUTES = 15L
        const val MAX_RETRY_ATTEMPTS = 3

        const val KEY_FORCE_CRITICAL_ALERTS = "force_critical_alerts"
        const val KEY_STATUS = "offline_sync_status"
        const val KEY_NEWS_SYNCED_COUNT = "offline_news_synced_count"
        const val KEY_ALERTS_SYNCED_COUNT = "offline_alerts_synced_count"
        const val KEY_WEATHER_PROVIDER = "offline_weather_provider"
        const val KEY_SYNCED_AT_MS = "offline_synced_at_ms"
        const val KEY_ERROR_MESSAGE = "offline_sync_error"

        const val STATUS_SUCCESS = "SUCCESS"
        const val STATUS_SKIPPED_DISABLED = "SKIPPED_DISABLED"
        const val STATUS_THROTTLED_LOW_BATTERY = "THROTTLED_LOW_BATTERY"
        const val STATUS_FAILED = "FAILED"

        fun buildPeriodicWorkRequest(
            repeatIntervalMinutes: Long = DEFAULT_PERIODIC_INTERVAL_MINUTES,
            requireUnmeteredNetwork: Boolean = false
        ): PeriodicWorkRequest {
            val safeIntervalMinutes = repeatIntervalMinutes.coerceAtLeast(MIN_PERIODIC_INTERVAL_MINUTES)
            val flexMinutes = (safeIntervalMinutes / 4L).coerceAtLeast(5L)

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(
                    if (requireUnmeteredNetwork) NetworkType.UNMETERED else NetworkType.CONNECTED
                )
                .setRequiresBatteryNotLow(true)
                .build()

            return PeriodicWorkRequestBuilder<BalasoreOfflineSyncWorker>(
                safeIntervalMinutes,
                TimeUnit.MINUTES,
                flexMinutes,
                TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    WorkRequest.MIN_BACKOFF_MILLIS,
                    TimeUnit.MILLISECONDS
                )
                .setInputData(workDataOf(KEY_FORCE_CRITICAL_ALERTS to false))
                .addTag(TAG)
                .build()
        }

        fun buildOneTimeWorkRequest(forceCriticalAlerts: Boolean = true): OneTimeWorkRequest {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            return OneTimeWorkRequestBuilder<BalasoreOfflineSyncWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    WorkRequest.MIN_BACKOFF_MILLIS,
                    TimeUnit.MILLISECONDS
                )
                .setInputData(workDataOf(KEY_FORCE_CRITICAL_ALERTS to forceCriticalAlerts))
                .addTag(TAG)
                .build()
        }

        fun schedulePeriodicSync(
            context: Context,
            repeatIntervalMinutes: Long = DEFAULT_PERIODIC_INTERVAL_MINUTES,
            requireUnmeteredNetwork: Boolean = false
        ) {
            val request = buildPeriodicWorkRequest(
                repeatIntervalMinutes = repeatIntervalMinutes,
                requireUnmeteredNetwork = requireUnmeteredNetwork
            )
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME_PERIODIC,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun triggerImmediateSync(context: Context, forceCriticalAlerts: Boolean = true) {
            val request = buildOneTimeWorkRequest(forceCriticalAlerts = forceCriticalAlerts)
            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME_IMMEDIATE,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        fun cancelPeriodicSync(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME_PERIODIC)
        }
    }
}
