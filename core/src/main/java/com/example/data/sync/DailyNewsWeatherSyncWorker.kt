package com.example.data.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.core.BuildConfig
import com.example.data.fcm.FcmSevereWeatherHandler
import com.example.data.local.AppDatabase
import com.example.data.local.CacheSyncMetadataEntity
import com.example.data.local.SevereWeatherAlertEntity
import com.example.data.local.WeatherCacheEntity
import com.example.data.notification.SevereWeatherDetection
import com.example.data.parser.BalasoreDailyDataParser
import com.example.data.parser.ParsedLocalNewsItem
import com.example.data.parser.ParsedWeatherDigest
import com.example.data.remote.OpenWeatherMapApiService
import com.example.data.repository.NewsApiOrgClient
import com.example.data.service.BalasorePublicNewsWeatherService
import com.example.data.service.BalasorePublicTourismApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Daily automatic background worker (scheduled every 24 hours via WorkManager) that:
 * 1. Fetches local Balasore & Odisha news from allowlisted RSS feeds.
 * 2. Fetches Balasore current + 5-day weather from OpenWeatherMap API (using
 *    [BuildConfig.OPENWEATHERMAP_API_KEY] from AI Studio Secrets, with automatic keyless
 *    Open-Meteo fallback via [BalasorePublicNewsWeatherService] when placeholder/unset).
 * 3. Runs all payloads through [BalasoreDailyDataParser] and persists structured,
 *    frontend-ready snapshots into Room (`daily_news_weather_updates`, `weather_cache`,
 *    `daily_forecasts`, and `news_articles`).
 */
class DailyNewsWeatherSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (!SyncManager.isMasterSyncEnabled(applicationContext)) {
            return@withContext Result.success(
                workDataOf(KEY_STATUS to "SKIPPED_DISABLED")
            )
        }

        val db = AppDatabase.getInstance(applicationContext)
        val httpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        try {
            val previousWeather = runCatching { db.weatherDao().getWeatherCacheSync() }.getOrNull()
            val tourismService = BalasorePublicTourismApiService.fromContext(applicationContext)
            val (weatherDigest, rssArticles, newsApiArticles, tourismSyncResult) = coroutineScope {
                val weatherJob = async { fetchParsedWeather(applicationContext) }
                val rssJob = async { fetchParsedRssNews(httpClient) }
                val newsApiJob = async { fetchParsedNewsApiArticles() }
                val tourismJob = async {
                    runCatching { tourismService.fetchAndSyncPublicTourism(forceRefresh = true).getOrNull() }
                        .getOrNull()
                }
                Quadruple(weatherJob.await(), rssJob.await(), newsApiJob.await(), tourismJob.await())
            }
            val mergedArticles = BalasoreDailyDataParser.deduplicateNews(newsApiArticles + rssArticles).take(25)
            val tourismSyncedCount = tourismSyncResult?.totalSynced ?: 0

            // If OpenWeatherMap is unconfigured/unreachable, delegate weather fallback to keyless Open-Meteo service
            if (weatherDigest == null) {
                val fallbackService = BalasorePublicNewsWeatherService.fromContext(applicationContext)
                val fallbackRes = fallbackService.fetchAndSyncDailyUpdates(forceRefresh = true)
                if (mergedArticles.isNotEmpty()) {
                    persistNewsArticles(db, mergedArticles)
                }
                val latestWeatherAfterFallback = runCatching { db.weatherDao().getWeatherCacheSync() }.getOrNull()
                val fallbackDispatched = evaluateAndDispatchFallbackSevereWeather(
                    previous = previousWeather,
                    current = latestWeatherAfterFallback
                )
                refreshHomeScreenWidgets(applicationContext)
                return@withContext if (fallbackRes.isSuccess || mergedArticles.isNotEmpty() || tourismSyncedCount > 0) {
                    Result.success(
                        workDataOf(
                            KEY_STATUS to "SUCCESS_FALLBACK",
                            KEY_NEWS_COUNT to mergedArticles.size,
                            KEY_TOURISM_COUNT to tourismSyncedCount,
                            KEY_SEVERE_PUSH_DISPATCHED to fallbackDispatched,
                            KEY_SYNCED_AT to System.currentTimeMillis()
                        )
                    )
                } else if (runAttemptCount < 3) {
                    Result.retry()
                } else {
                    Result.failure(workDataOf(KEY_STATUS to "FAILED_OFFLINE"))
                }
            }

            val brief = BalasoreDailyDataParser.organizeDailyBrief(
                weather = weatherDigest,
                rawArticles = mergedArticles,
                sourceLabel = when {
                    newsApiArticles.isNotEmpty() && rssArticles.isNotEmpty() -> "NewsAPI + Balasore Local RSS"
                    newsApiArticles.isNotEmpty() -> "NewsAPI Balasore"
                    rssArticles.isNotEmpty() -> "Balasore Local RSS Feeds"
                    else -> "Cached Local News"
                }
            )

            // Persist parsed weather, 5-day forecast, severe alerts, NewsAPI+RSS news, and unified daily snapshot
            db.weatherDao().insertOrUpdateWeather(brief.weather.toWeatherCacheEntity())
            if (brief.weather.dailyForecast.isNotEmpty()) {
                db.weatherDao().insertDailyForecasts(
                    brief.weather.dailyForecast.map { it.toRoomEntity(brief.generatedAtMs) }
                )
            }
            val severePushDispatched = persistAndNotifySevereWeatherIfChanged(
                db = db,
                previous = previousWeather,
                weather = brief.weather,
                nowMs = brief.generatedAtMs
            )
            if (brief.news.articles.isNotEmpty()) {
                persistNewsArticles(db, brief.news.articles)
            }
            db.dailyNewsWeatherUpdateDao().upsertDailyUpdate(brief.toDailyUpdateEntity())
            db.cacheMetadataDao().insertOrUpdate(
                CacheSyncMetadataEntity(
                    cacheKey = "DAILY_RSS_WEATHER_SYNC",
                    lastSyncedAt = brief.generatedAtMs,
                    itemCount = brief.news.totalCount,
                    status = "FRESH",
                    cacheLabel = "Daily NewsAPI, RSS & OpenWeatherMap",
                    details = "${brief.weather.provider} • ${brief.news.totalCount} articles"
                )
            )
            refreshHomeScreenWidgets(applicationContext)

            Log.i(
                TAG,
                "Daily sync succeeded: temp=${brief.weather.temperatureC}°C, news=${brief.news.totalCount}, tourism=$tourismSyncedCount"
            )
            Result.success(
                workDataOf(
                    KEY_STATUS to "SUCCESS",
                    KEY_WEATHER_PROVIDER to brief.weather.provider,
                    KEY_NEWS_COUNT to brief.news.totalCount,
                    KEY_TOURISM_COUNT to tourismSyncedCount,
                    KEY_SEVERE_PUSH_DISPATCHED to severePushDispatched,
                    KEY_SYNCED_AT to brief.generatedAtMs
                )
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Daily RSS + weather sync notice: ${e.message}")
            if (runAttemptCount < 3) Result.retry() else Result.failure(workDataOf(KEY_STATUS to "ERROR"))
        }
    }

    private suspend fun fetchParsedWeather(context: Context): ParsedWeatherDigest? {
        val rawKey = BuildConfig.OPENWEATHERMAP_API_KEY.trim()
        val hasValidOwmKey = rawKey.length >= 16 &&
            !rawKey.uppercase().startsWith("YOUR_") &&
            !rawKey.uppercase().contains("PLACEHOLDER")
        if (!hasValidOwmKey) {
            return null
        }

        return runCatching {
            val owmService = OpenWeatherMapApiService.create()
            coroutineScope {
                val currentDeferred = async {
                    owmService.getCurrentWeather(
                        lat = BALASORE_LAT,
                        lon = BALASORE_LON,
                        units = "metric",
                        apiKey = rawKey
                    )
                }
                val forecastDeferred = async {
                    runCatching {
                        owmService.getFiveDayForecast(
                            lat = BALASORE_LAT,
                            lon = BALASORE_LON,
                            units = "metric",
                            apiKey = rawKey
                        )
                    }.getOrNull()
                }
                BalasoreDailyDataParser.parseOpenWeatherMapResponses(
                    current = currentDeferred.await(),
                    forecast = forecastDeferred.await()
                )
            }
        }.onFailure { err ->
            Log.w(TAG, "OpenWeatherMap fetch fallback triggered: ${err.message}")
        }.getOrNull()
    }

    private fun fetchParsedRssNews(httpClient: OkHttpClient): List<ParsedLocalNewsItem> {
        val collected = mutableListOf<ParsedLocalNewsItem>()
        for ((sourceLabel, feedUrl, requireRelevance) in ALLOWLISTED_RSS_FEEDS) {
            runCatching {
                val request = Request.Builder()
                    .url(feedUrl)
                    .header("User-Agent", "Baleshwar360-Android/1.0 (RSS Daily Aggregator)")
                    .header("Accept", "application/rss+xml, application/xml, text/xml")
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string().orEmpty()
                        if (body.isNotBlank() && body.length <= MAX_RSS_BYTES) {
                            collected.addAll(
                                BalasoreDailyDataParser.parseRssFeedXml(
                                    rawXml = body,
                                    defaultSource = sourceLabel,
                                    requireBalasoreRelevance = requireRelevance,
                                    maxItems = 12
                                )
                            )
                        }
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "RSS feed fetch failed for $sourceLabel: ${err.message}")
            }
        }
        return BalasoreDailyDataParser.deduplicateNews(collected).take(20)
    }

    private suspend fun fetchParsedNewsApiArticles(): List<ParsedLocalNewsItem> {
        return runCatching {
            val client = NewsApiOrgClient()
            if (!client.isConfigured()) return emptyList()
            val items = client.fetchBalasoreDailyNews(pageSize = 12).getOrDefault(emptyList())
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
        }.onFailure { err ->
            Log.w(TAG, "NewsAPI daily fetch skipped: ${err.message}")
        }.getOrDefault(emptyList())
    }

    private suspend fun persistAndNotifySevereWeatherIfChanged(
        db: AppDatabase,
        previous: WeatherCacheEntity?,
        weather: ParsedWeatherDigest,
        nowMs: Long
    ): Boolean {
        val level = weather.alertLevel.trim().uppercase()
        if (level !in setOf("CYCLONE_ALERT", "CRITICAL", "SEVERE", "URGENT", "WARNING", "ADVISORY")) {
            return false
        }
        runCatching {
            val dateBucket = nowMs / (6 * 60 * 60 * 1000L)
            db.severeWeatherAlertDao().insertAlert(
                SevereWeatherAlertEntity(
                    id = "owm_auto_${level.lowercase()}_$dateBucket",
                    title = weather.alertTitle.ifBlank { "Balasore Weather $level" },
                    odiaTitle = "ବାଲେଶ୍ୱର ପାଣିପାଗ ସତର୍କତା ($level)",
                    summary = weather.alertMessage.ifBlank { weather.conditionSummary },
                    severity = level,
                    affectedZones = "Balasore Town, Chandipur, Remuna, Bhograi",
                    issuingAuthority = weather.provider,
                    validFromMillis = nowMs,
                    validUntilMillis = nowMs + (6 * 60 * 60 * 1000L),
                    receivedAtMillis = nowMs
                )
            )
        }.onFailure { err ->
            Log.w(TAG, "Severe alert cache persistence notice: ${err.message}")
        }

        val escalated = hasSeverityEscalated(previous?.alertLevel, level)
        if (level in setOf("CYCLONE_ALERT", "CRITICAL", "SEVERE", "URGENT", "WARNING") || escalated) {
            val detection = SevereWeatherDetection(
                alertLevel = level,
                title = weather.alertTitle.ifBlank { "Severe Weather Alert — Balasore" },
                message = weather.alertMessage.ifBlank {
                    "${weather.conditionSummary} (${weather.temperatureC}°C, winds ${weather.windSpeedKmh} km/h)."
                },
                fingerprint = "DAILY_${level}_${nowMs / (6 * 60 * 60 * 1000L)}"
            )
            return runCatching {
                FcmSevereWeatherHandler.handleOpenWeatherSevereAlert(
                    context = applicationContext,
                    detection = detection,
                    senderName = weather.provider,
                    validFromMillis = nowMs,
                    validUntilMillis = nowMs + (6 * 60 * 60 * 1000L),
                    forceNotify = escalated
                ).dispatched
            }.getOrDefault(false)
        }
        return false
    }

    private suspend fun evaluateAndDispatchFallbackSevereWeather(
        previous: WeatherCacheEntity?,
        current: WeatherCacheEntity?
    ): Boolean {
        if (current == null) return false
        val level = current.alertLevel.trim().uppercase()
        val isSevereReading = level in setOf("CYCLONE_ALERT", "CRITICAL", "SEVERE", "URGENT", "WARNING") ||
            current.windSpeed >= 45.0 ||
            current.windGusts >= 60.0 ||
            current.temperature >= 40.0
        if (!isSevereReading) return false

        val escalated = hasSeverityEscalated(previous?.alertLevel, level)
        val nowMs = System.currentTimeMillis()
        val detection = SevereWeatherDetection(
            alertLevel = if (level == "NORMAL" || level.isBlank()) "WARNING" else level,
            title = current.alertTitle.ifBlank { "Severe Weather Alert — Balasore" },
            message = current.alertMessage.ifBlank {
                "${current.weatherDescription} (${current.temperature}°C, winds ${current.windSpeed} km/h) in Balasore."
            },
            fingerprint = "DAILY_FALLBACK_${level}_${nowMs / (6 * 60 * 60 * 1000L)}"
        )
        return runCatching {
            FcmSevereWeatherHandler.handleOpenWeatherSevereAlert(
                context = applicationContext,
                detection = detection,
                senderName = "Balasore Daily Weather Monitor",
                validFromMillis = nowMs,
                validUntilMillis = nowMs + (6 * 60 * 60 * 1000L),
                forceNotify = escalated
            ).dispatched
        }.getOrDefault(false)
    }

    private fun refreshHomeScreenWidgets(context: Context) {
        runCatching { com.example.data.firebase.CoreModuleBridges.triggerWidgetUpdate(context, "com.example.widget.BalasoreWeatherWidgetProvider") }
        runCatching { com.example.data.firebase.CoreModuleBridges.triggerWidgetUpdate(context, "com.example.widget.BalasoreTideWeatherSummaryWidgetProvider") }
        runCatching { com.example.data.firebase.CoreModuleBridges.triggerWidgetUpdate(context, "com.example.widget.ChandipurSafeWalkWidgetProvider") }
    }

    private suspend fun persistNewsArticles(db: AppDatabase, parsed: List<ParsedLocalNewsItem>) {
        val existingTitles = db.newsDao().getAllArticlesSync()
            .map { it.title.trim().lowercase() }
            .toSet()
        val freshEntities = parsed
            .filter { it.title.trim().lowercase() !in existingTitles }
            .map { it.toRoomEntity() }
        if (freshEntities.isNotEmpty()) {
            db.newsDao().insertArticles(freshEntities)
        }
    }

    companion object {
        const val TAG = "DailyNewsWeatherSyncWorker"
        const val WORK_NAME_DAILY = "BalasoreDailyRssWeatherAutoUpdate"
        const val WORK_NAME_IMMEDIATE = "BalasoreDailyRssWeatherImmediate"

        const val KEY_STATUS = "daily_sync_status"
        const val KEY_WEATHER_PROVIDER = "daily_weather_provider"
        const val KEY_NEWS_COUNT = "daily_news_count"
        const val KEY_TOURISM_COUNT = "daily_tourism_count"
        const val KEY_SEVERE_PUSH_DISPATCHED = "daily_severe_push_dispatched"
        const val KEY_SYNCED_AT = "daily_synced_at"

        private data class Quadruple<A, B, C, D>(
            val first: A,
            val second: B,
            val third: C,
            val fourth: D
        )

        fun severityRank(level: String?): Int = when (level?.trim()?.uppercase()) {
            "CYCLONE_ALERT", "CRITICAL", "SEVERE" -> 4
            "URGENT" -> 3
            "WARNING" -> 2
            "ADVISORY" -> 1
            else -> 0
        }

        fun hasSeverityEscalated(previousLevel: String?, currentLevel: String?): Boolean {
            val prevRank = severityRank(previousLevel)
            val currRank = severityRank(currentLevel)
            return currRank > prevRank && currRank >= 2
        }

        private const val BALASORE_LAT = 21.4934
        private const val BALASORE_LON = 86.9135
        private const val MAX_RSS_BYTES = 1_500_000

        private val ALLOWLISTED_RSS_FEEDS = listOf(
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
    }
}
