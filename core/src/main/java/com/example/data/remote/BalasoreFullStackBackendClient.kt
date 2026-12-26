package com.example.data.remote

import android.content.Context
import com.example.data.config.BalasoreApiKeys
import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.net.URI
import java.util.concurrent.TimeUnit

data class LiveHubAlertDto(
    @Json(name = "isSevere") val isSevere: Boolean = false,
    @Json(name = "level") val level: String = "NORMAL",
    @Json(name = "title") val title: String = "",
    @Json(name = "message") val message: String = ""
)

data class LiveHubWeatherAlertsSectionDto(
    @Json(name = "hasActiveSevereAlert") val hasActiveSevereAlert: Boolean = false,
    @Json(name = "primaryAlert") val primaryAlert: LiveHubAlertDto = LiveHubAlertDto()
)

data class LiveHubNewsItemDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "title") val title: String = "",
    @Json(name = "category") val category: String = "Local News",
    @Json(name = "source") val source: String = "",
    @Json(name = "url") val url: String = "",
    @Json(name = "publishedAt") val publishedAt: String = ""
)

data class LiveHubDailyNewsSectionDto(
    @Json(name = "provider") val provider: String = "",
    @Json(name = "count") val count: Int = 0,
    @Json(name = "articles") val articles: List<LiveHubNewsItemDto> = emptyList()
)

data class LiveHubHotspotItemDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "name") val name: String = "",
    @Json(name = "odiaName") val odiaName: String = "",
    @Json(name = "category") val category: String = "",
    @Json(name = "shortDescription") val shortDescription: String = "",
    @Json(name = "rating") val rating: Double = 4.7
)

data class LiveHubHotspotsSectionDto(
    @Json(name = "total") val total: Int = 0,
    @Json(name = "items") val items: List<LiveHubHotspotItemDto> = emptyList()
)

data class BalasoreLiveHubResponseDto(
    @Json(name = "schemaVersion") val schemaVersion: String = "1.0.0",
    @Json(name = "weatherAlerts") val weatherAlerts: LiveHubWeatherAlertsSectionDto = LiveHubWeatherAlertsSectionDto(),
    @Json(name = "dailyNews") val dailyNews: LiveHubDailyNewsSectionDto = LiveHubDailyNewsSectionDto(),
    @Json(name = "tourismHotspots") val tourismHotspots: LiveHubHotspotsSectionDto = LiveHubHotspotsSectionDto()
)

data class DailyCronSchedulerDto(
    @Json(name = "schedulerRunning") val schedulerRunning: Boolean = false,
    @Json(name = "schedulerEngine") val schedulerEngine: String = "idle",
    @Json(name = "cronExpression") val cronExpression: String = "0 6 * * *",
    @Json(name = "timezone") val timezone: String = "Asia/Kolkata",
    @Json(name = "scheduleLabel") val scheduleLabel: String = "Daily at 06:00 IST",
    @Json(name = "nextScheduledAt") val nextScheduledAt: String = "",
    @Json(name = "totalRuns") val totalRuns: Int = 0
)

data class DailyCronRunAuditDto(
    @Json(name = "runId") val runId: String = "",
    @Json(name = "trigger") val trigger: String = "",
    @Json(name = "dateKey") val dateKey: String = "",
    @Json(name = "status") val status: String = "",
    @Json(name = "weatherProvider") val weatherProvider: String = "",
    @Json(name = "newsCount") val newsCount: Int = 0,
    @Json(name = "durationMs") val durationMs: Long = 0L
)

data class DailyCronStatusResponseDto(
    @Json(name = "district") val district: String = "Balasore, Odisha",
    @Json(name = "scheduler") val scheduler: DailyCronSchedulerDto = DailyCronSchedulerDto(),
    @Json(name = "recentRuns") val recentRuns: List<DailyCronRunAuditDto> = emptyList()
)

/**
 * Retrofit contract for the Balasore Node.js full-stack backend service
 * (`backend/node-service/server.js`).
 */
interface BalasoreFullStackBackendApi {
    @GET("api/v1/balasore/live-hub")
    suspend fun getLiveHub(
        @Query("category") category: String? = null,
        @Query("q") query: String? = null,
        @Query("newsLimit") newsLimit: Int = 15,
        @Query("hotspotLimit") hotspotLimit: Int = 12,
        @Query("lat") userLat: Double? = null,
        @Query("lon") userLon: Double? = null
    ): BalasoreLiveHubResponseDto

    @GET("api/cron/daily/status")
    suspend fun getDailyCronStatus(
        @Query("limit") limit: Int = 10
    ): DailyCronStatusResponseDto

    companion object {
        const val DEFAULT_EMULATOR_DEBUG_URL = "http://10.0.2.2:8080/"

        fun normalizeSafeBaseUrl(rawUrl: String): String {
            val trimmed = rawUrl.trim()
            require(trimmed.isNotEmpty()) { "Backend base URL must not be blank" }
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase().orEmpty()
            val host = uri.host?.lowercase().orEmpty()
            val isLocalDevHost = host == "10.0.2.2" || host == "localhost" || host == "127.0.0.1"
            require(scheme == "https" || (scheme == "http" && isLocalDevHost)) {
                "Production backend URL must use HTTPS (HTTP allowed only for local emulator hosts)"
            }
            return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
        }

        fun create(baseUrl: String): BalasoreFullStackBackendApi {
            val safeBaseUrl = normalizeSafeBaseUrl(baseUrl)
            val client = OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .addInterceptor { chain ->
                    val req = chain.request().newBuilder()
                        .header("User-Agent", "Baleshwar360-Android/1.0 (com.niharsales.baleshwar360)")
                        .header("Accept", "application/json")
                        .build()
                    chain.proceed(req)
                }
                .build()

            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()

            return Retrofit.Builder()
                .baseUrl(safeBaseUrl)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(BalasoreFullStackBackendApi::class.java)
        }
    }
}

sealed class BalasoreLiveHubState {
    data object Idle : BalasoreLiveHubState()
    data object Loading : BalasoreLiveHubState()
    data class Success(
        val payload: BalasoreLiveHubResponseDto,
        val servedFromDirectFallback: Boolean = false
    ) : BalasoreLiveHubState()
    data class Error(val message: String) : BalasoreLiveHubState()
}

/**
 * Full-stack coordinator connecting the Android app to the unified Balasore backend
 * (`GET /api/v1/balasore/live-hub`), automatically falling back to direct live APIs
 * (OpenWeatherMap / Open-Meteo, NewsAPI / RSS, Room-cached tourism hotspots) when offline
 * or when a custom production backend host is not yet configured.
 */
class BalasoreFullStackSyncRepository(
    private val context: Context,
    private val backendBaseUrl: String? = null,
    private val weatherAndPlacesCache: BalasoreWeatherAndPlacesCacheModule =
        BalasoreWeatherAndPlacesCacheModule(context),
    private val newsApiOrgService: NewsApiOrgService = NewsApiOrgService.create()
) {
    private val _liveHubState = MutableStateFlow<BalasoreLiveHubState>(BalasoreLiveHubState.Idle)
    val liveHubState: StateFlow<BalasoreLiveHubState> = _liveHubState.asStateFlow()

    suspend fun syncLiveHub(
        category: String? = null,
        query: String? = null,
        newsLimit: Int = 15,
        hotspotLimit: Int = 12,
        forceRefresh: Boolean = false
    ): BalasoreLiveHubState = withContext(Dispatchers.IO) {
        _liveHubState.value = BalasoreLiveHubState.Loading

        val configuredUrl = backendBaseUrl?.trim().orEmpty()
        if (configuredUrl.isNotEmpty()) {
            val remoteResult = runCatching {
                val api = BalasoreFullStackBackendApi.create(configuredUrl)
                api.getLiveHub(
                    category = category,
                    query = query,
                    newsLimit = newsLimit.coerceIn(1, 50),
                    hotspotLimit = hotspotLimit.coerceIn(1, 50)
                )
            }.getOrNull()

            if (remoteResult != null) {
                val state = BalasoreLiveHubState.Success(
                    payload = remoteResult,
                    servedFromDirectFallback = false
                )
                _liveHubState.value = state
                return@withContext state
            }
        }

        // Direct resilient fallback using live third-party APIs + Room offline cache
        val fallbackState = runCatching {
            val weather = weatherAndPlacesCache.getBalasoreRealTimeWeather(forceRefresh = forceRefresh)
            val allAttractions = weatherAndPlacesCache.getLocalTouristAttractions(
                query = query?.takeIf { it.isNotBlank() } ?: "tourist attractions in Balasore Odisha",
                forceRefresh = forceRefresh
            )
            val attractions = allAttractions
                .let { list ->
                    if (category.isNullOrBlank() || category.equals("ALL", ignoreCase = true)) {
                        list
                    } else {
                        list.filter { it.category.equals(category, ignoreCase = true) }
                    }
                }
                .take(hotspotLimit.coerceIn(1, 50))

            val newsKey = BalasoreApiKeys.newsApiKey()
            var directNewsProvider = "Offline Room / RSS Cache"
            val directArticles = if (newsKey.isNotBlank()) {
                runCatching {
                    newsApiOrgService.searchEverything(
                        query = "Balasore OR Baleshwar OR Chandipur Odisha",
                        pageSize = newsLimit.coerceIn(1, 20),
                        apiKey = newsKey
                    ).articles.mapIndexed { idx, article ->
                        LiveHubNewsItemDto(
                            id = "newsapi_$idx",
                            title = article.title.orEmpty(),
                            category = "Local News",
                            source = article.source?.name.orEmpty(),
                            url = article.url.orEmpty(),
                            publishedAt = article.publishedAt.orEmpty()
                        )
                    }.also { if (it.isNotEmpty()) directNewsProvider = "NewsAPI Live" }
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }.ifEmpty {
                runCatching {
                    val dailyFeed = com.example.data.service.BalasorePublicNewsWeatherService
                        .fromContext(context)
                        .fetchAndSyncDailyUpdates(forceRefresh = forceRefresh)
                        .getOrNull()
                    if (dailyFeed != null) {
                        directNewsProvider = dailyFeed.newsSource.ifBlank { "Keyless Odisha RSS" }
                        dailyFeed.newsItems.take(newsLimit.coerceIn(1, 20)).map { item ->
                            LiveHubNewsItemDto(
                                id = item.id,
                                title = item.title,
                                category = item.category,
                                source = item.source,
                                url = item.url,
                                publishedAt = item.publishedAt
                            )
                        }
                    } else {
                        emptyList()
                    }
                }.getOrDefault(emptyList())
            }

            val isSevere = !weather.alertLevel.equals("NORMAL", ignoreCase = true) &&
                !weather.alertLevel.equals("NONE", ignoreCase = true)

            BalasoreLiveHubState.Success(
                payload = BalasoreLiveHubResponseDto(
                    schemaVersion = "1.0.0",
                    weatherAlerts = LiveHubWeatherAlertsSectionDto(
                        hasActiveSevereAlert = isSevere,
                        primaryAlert = LiveHubAlertDto(
                            isSevere = isSevere,
                            level = weather.alertLevel,
                            title = weather.alertTitle,
                            message = weather.alertMessage
                        )
                    ),
                    dailyNews = LiveHubDailyNewsSectionDto(
                        provider = directNewsProvider,
                        count = directArticles.size,
                        articles = directArticles
                    ),
                    tourismHotspots = LiveHubHotspotsSectionDto(
                        total = attractions.size,
                        items = attractions.map { spot ->
                            LiveHubHotspotItemDto(
                                id = spot.id,
                                name = spot.name,
                                odiaName = spot.odiaName,
                                category = spot.category,
                                shortDescription = spot.summary,
                                rating = spot.rating
                            )
                        }
                    )
                ),
                servedFromDirectFallback = true
            )
        }.getOrElse { err ->
            BalasoreLiveHubState.Error(err.message ?: "Unable to sync Balasore live hub")
        }

        _liveHubState.value = fallbackState
        fallbackState
    }
}
