package com.example.data.remote

import com.example.data.model.Hotspot
import com.example.data.repository.BalasoreRepository
import com.example.data.repository.ITourismRepository
import com.example.data.repository.toDomainModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Sealed result envelope designed for clean mobile UI consumption (Jetpack Compose / MVI / MVVM).
 */
sealed class ApiIntegrationResult<out T> {
    data object Loading : ApiIntegrationResult<Nothing>()
    data class Success<T>(val data: T, val isFromCache: Boolean = false) : ApiIntegrationResult<T>()
    data class Error(val message: String, val cause: Throwable? = null) : ApiIntegrationResult<Nothing>()
}

data class MobileDistrictMeta(
    val id: String = "IN-OD-BLS",
    val name: String = "Balasore (Baleshwar)",
    val odiaName: String = "ବାଲେଶ୍ୱର",
    val state: String = "Odisha",
    val country: String = "India",
    val timezone: String = "Asia/Kolkata",
    val latitude: Double = 21.4934,
    val longitude: Double = 86.9135
)

data class DailyTourismWeatherSuitability(
    val outdoorScore: Int,
    val isIdealOutdoor: Boolean,
    val comfortBadge: String,
    val recommendedSlot: String,
    val advisoryEn: String,
    val advisoryOd: String
)

data class MobileDailyWeatherForecast(
    val dayIndex: Int,
    val date: String,
    val dayName: String,
    val isToday: Boolean,
    val minTempCelsius: Double,
    val maxTempCelsius: Double,
    val conditionLabel: String,
    val weatherCode: Int,
    val precipitationProbabilityPercent: Int,
    val windSpeedMaxKmh: Double,
    val windDirectionCardinal: String,
    val uvIndexMax: Double,
    val sunrise: String,
    val sunset: String,
    val tourismSuitability: DailyTourismWeatherSuitability
)

data class MobileCurrentWeatherSnapshot(
    val temperatureCelsius: Double,
    val feelsLikeCelsius: Double,
    val conditionLabel: String,
    val weatherCode: Int,
    val humidityPercent: Int,
    val windSpeedKmh: Double,
    val windDirectionCardinal: String,
    val isDay: Boolean,
    val tourismSuitability: DailyTourismWeatherSuitability
)

data class MobileWeatherForecastBundle(
    val provider: String,
    val district: MobileDistrictMeta,
    val current: MobileCurrentWeatherSnapshot,
    val dailyForecasts: List<MobileDailyWeatherForecast>,
    val fetchedAtEpochMs: Long
)

data class HotspotCoordinates(
    val latitude: Double,
    val longitude: Double,
    val geoUri: String,
    val googleMapsUrl: String
)

data class HotspotGeoJsonPoint(
    val type: String = "Point",
    val coordinates: List<Double>
)

data class HotspotDistanceMeta(
    val fromBalasoreCenterKm: Double,
    val fromUserKm: Double? = null
)

data class HotspotWeatherContext(
    val outdoorScore: Int,
    val isRecommendedToday: Boolean,
    val recommendedVisitWindow: String,
    val weatherNote: String
)

data class MobileTourismHotspot(
    val id: String,
    val name: String,
    val odiaName: String,
    val category: String,
    val isFeatured: Boolean,
    val rating: Double,
    val reviewCount: Int,
    val locationLabel: String,
    val shortDescription: String,
    val detailedDescription: String,
    val historicalSignificance: String,
    val operatingHours: String,
    val entryFee: String,
    val bestTimeToVisit: String,
    val imageUrl: String = "",
    val galleryImageUrls: List<String> = emptyList(),
    val coordinates: HotspotCoordinates,
    val geoJson: HotspotGeoJsonPoint,
    val distance: HotspotDistanceMeta,
    val weatherContext: HotspotWeatherContext
)

data class MobileBalasoreFeedBundle(
    val schemaVersion: String = "1.0.0",
    val district: MobileDistrictMeta = MobileDistrictMeta(),
    val weather: MobileWeatherForecastBundle,
    val selectedCategory: String = "ALL",
    val availableCategories: List<String>,
    val hotspots: List<MobileTourismHotspot>,
    val generatedAtEpochMs: Long,
    val cacheTtlSeconds: Int = 300
)

/**
 * Unified API Integration Module for Balasore (Baleshwar), Odisha.
 *
 * Connects to the live Open-Meteo weather service (`WeatherApiService`) to deliver structured
 * 7-day daily forecasts with outdoor tourism suitability scoring, and aggregates top Balasore
 * tourism hotspots with exact GPS coordinates, GeoJSON points, map deep links, Haversine
 * distances, and visiting details—ready for direct consumption by Jetpack Compose screens.
 */
class BalasoreMobileApiIntegrationModule(
    private val weatherApiService: WeatherApiService = WeatherApiService.create(),
    private val tourismRepository: ITourismRepository? = null,
    private val fallbackHotspotsProvider: () -> List<Hotspot> = { BalasoreRepository.hotspots },
    private val cacheTtlMs: Long = DEFAULT_CACHE_TTL_MS
) {

    private val _bundleState = MutableStateFlow<ApiIntegrationResult<MobileBalasoreFeedBundle>>(
        ApiIntegrationResult.Loading
    )
    val bundleState: StateFlow<ApiIntegrationResult<MobileBalasoreFeedBundle>> = _bundleState.asStateFlow()

    @Volatile
    private var cachedWeather: MobileWeatherForecastBundle? = null

    /**
     * Fetches the normalized 7-day daily weather forecast for Balasore from Open-Meteo,
     * falling back to an in-memory TTL cache or seasonal Balasore coastal baseline if offline.
     */
    suspend fun fetchDailyBalasoreForecast(
        forceRefresh: Boolean = false
    ): MobileWeatherForecastBundle = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val existing = cachedWeather
        if (!forceRefresh && existing != null && (now - existing.fetchedAtEpochMs) < cacheTtlMs) {
            return@withContext existing
        }

        val bundle = runCatching {
            val response = weatherApiService.getBalasoreForecast(
                latitude = BALASORE_LAT,
                longitude = BALASORE_LON,
                forecastDays = 7
            )
            mapOpenMeteoToMobileBundle(response, now)
        }.getOrElse {
            existing ?: buildOfflineFallbackWeatherBundle(now)
        }

        cachedWeather = bundle
        bundle
    }

    /**
     * Fetches top Balasore tourism hotspots with normalized coordinates, map deep links,
     * GeoJSON Point structures, distances, and today's weather recommendations.
     */
    suspend fun fetchTopTourismHotspots(
        category: String? = null,
        searchQuery: String? = null,
        limit: Int = 12,
        userLat: Double? = null,
        userLon: Double? = null,
        todayWeather: MobileWeatherForecastBundle? = null
    ): List<MobileTourismHotspot> = withContext(Dispatchers.IO) {
        val effectiveLimit = limit.coerceIn(1, 50)
        val normalizedCategory = category?.trim()?.uppercase(Locale.US)?.takeIf { it.isNotEmpty() && it != "ALL" }
        val normalizedQuery = searchQuery?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotEmpty() }

        val rawSpots: List<Hotspot> = runCatching {
            tourismRepository?.allHotspots?.firstOrNull()?.map { it.toDomainModel() }
        }.getOrNull()?.takeIf { it.isNotEmpty() } ?: fallbackHotspotsProvider()

        val weather = todayWeather ?: cachedWeather ?: buildOfflineFallbackWeatherBundle(System.currentTimeMillis())

        val filtered = rawSpots.filter { spot ->
            val categoryOk = normalizedCategory == null ||
                spot.category.uppercase(Locale.US).contains(normalizedCategory)
            val searchOk = normalizedQuery == null ||
                spot.name.lowercase(Locale.US).contains(normalizedQuery) ||
                spot.odiaName.lowercase(Locale.US).contains(normalizedQuery) ||
                spot.description.lowercase(Locale.US).contains(normalizedQuery) ||
                spot.location.lowercase(Locale.US).contains(normalizedQuery) ||
                spot.category.lowercase(Locale.US).contains(normalizedQuery)
            categoryOk && searchOk
        }

        val mapped = filtered.map { spot ->
            normalizeHotspotForMobile(
                spot = spot,
                userLat = userLat,
                userLon = userLon,
                todaySuitability = weather.current.tourismSuitability
            )
        }

        val sorted = if (userLat != null && userLon != null) {
            mapped.sortedBy { it.distance.fromUserKm ?: Double.MAX_VALUE }
        } else {
            mapped.sortedWith(
                compareByDescending<MobileTourismHotspot> { it.isFeatured }
                    .thenByDescending { it.rating }
                    .thenBy { it.distance.fromBalasoreCenterKm }
            )
        }

        sorted.take(effectiveLimit)
    }

    /**
     * Concurrently fetches Balasore's 7-day daily weather forecast and top tourism hotspots,
     * updating [bundleState] and returning a typed [ApiIntegrationResult].
     */
    suspend fun fetchMobileBundle(
        category: String? = null,
        searchQuery: String? = null,
        limit: Int = 12,
        userLat: Double? = null,
        userLon: Double? = null,
        forceRefresh: Boolean = false
    ): ApiIntegrationResult<MobileBalasoreFeedBundle> {
        val existingCacheValid = !forceRefresh &&
            cachedWeather != null &&
            (System.currentTimeMillis() - (cachedWeather?.fetchedAtEpochMs ?: 0L)) < cacheTtlMs

        _bundleState.value = ApiIntegrationResult.Loading

        return try {
            val bundle = coroutineScope {
                val weatherDeferred = async { fetchDailyBalasoreForecast(forceRefresh = forceRefresh) }
                val weather = weatherDeferred.await()
                val hotspots = fetchTopTourismHotspots(
                    category = category,
                    searchQuery = searchQuery,
                    limit = limit,
                    userLat = userLat,
                    userLon = userLon,
                    todayWeather = weather
                )
                val categories = hotspots.map { it.category }.distinct().sorted()
                MobileBalasoreFeedBundle(
                    district = MobileDistrictMeta(),
                    weather = weather,
                    selectedCategory = category?.trim()?.uppercase(Locale.US)?.ifEmpty { "ALL" } ?: "ALL",
                    availableCategories = categories,
                    hotspots = hotspots,
                    generatedAtEpochMs = System.currentTimeMillis(),
                    cacheTtlSeconds = (cacheTtlMs / 1000L).toInt()
                )
            }
            val result = ApiIntegrationResult.Success(data = bundle, isFromCache = existingCacheValid)
            _bundleState.value = result
            result
        } catch (t: Throwable) {
            val error = ApiIntegrationResult.Error(
                message = t.message ?: "Unable to load Balasore weather and tourism bundle",
                cause = t
            )
            _bundleState.value = error
            error
        }
    }

    private fun mapOpenMeteoToMobileBundle(
        response: OpenMeteoResponse,
        fetchedAtEpochMs: Long
    ): MobileWeatherForecastBundle {
        val currentDto = response.current
        val dailyDto = response.daily

        val times = dailyDto?.time.orEmpty()
        val maxTemps = dailyDto?.temperatureMax.orEmpty()
        val minTemps = dailyDto?.temperatureMin.orEmpty()
        val codes = dailyDto?.weatherCode.orEmpty()
        val rainProbs = dailyDto?.precipitationProbabilityMax.orEmpty()
        val windMaxList = dailyDto?.windSpeedMax.orEmpty()
        val windDirList = dailyDto?.windDirectionDominant.orEmpty()
        val uvList = dailyDto?.uvIndexMax.orEmpty()
        val sunrises = dailyDto?.sunrise.orEmpty()
        val sunsets = dailyDto?.sunset.orEmpty()

        val dailyForecasts = times.take(7).mapIndexed { index, dateStr ->
            val maxC = roundOneDecimal(maxTemps.getOrNull(index) ?: 31.5)
            val minC = roundOneDecimal(minTemps.getOrNull(index) ?: 22.5)
            val code = codes.getOrNull(index) ?: 1
            val rainProb = (rainProbs.getOrNull(index) ?: 15).coerceIn(0, 100)
            val windMax = roundOneDecimal(windMaxList.getOrNull(index) ?: 16.0)
            val windDir = degreesToCardinal(windDirList.getOrNull(index) ?: 150)
            val uvMax = roundOneDecimal(uvList.getOrNull(index) ?: 6.5)
            val suitability = computeDailyTourismSuitability(
                tempMaxC = maxC,
                rainProbPercent = rainProb,
                windSpeedKmh = windMax,
                uvIndexMax = uvMax
            )
            MobileDailyWeatherForecast(
                dayIndex = index,
                date = dateStr,
                dayName = formatDayName(dateStr, index),
                isToday = index == 0,
                minTempCelsius = minC,
                maxTempCelsius = maxC,
                conditionLabel = wmoCodeToCondition(code),
                weatherCode = code,
                precipitationProbabilityPercent = rainProb,
                windSpeedMaxKmh = windMax,
                windDirectionCardinal = windDir,
                uvIndexMax = uvMax,
                sunrise = formatIsoTimeToIstClock(sunrises.getOrNull(index), "05:38 AM IST"),
                sunset = formatIsoTimeToIstClock(sunsets.getOrNull(index), "05:24 PM IST"),
                tourismSuitability = suitability
            )
        }.ifEmpty {
            buildOfflineFallbackWeatherBundle(fetchedAtEpochMs).dailyForecasts
        }

        val currentTemp = roundOneDecimal(currentDto?.temperature ?: dailyForecasts.first().maxTempCelsius)
        val feelsLike = roundOneDecimal(currentDto?.apparentTemperature ?: (currentTemp + 1.4))
        val currentCode = currentDto?.weatherCode ?: dailyForecasts.first().weatherCode
        val currentHumidity = (currentDto?.relativeHumidity ?: 74).coerceIn(0, 100)
        val currentWind = roundOneDecimal(currentDto?.windSpeed ?: dailyForecasts.first().windSpeedMaxKmh)
        val currentDir = degreesToCardinal(currentDto?.windDirection ?: 150)

        val currentSnapshot = MobileCurrentWeatherSnapshot(
            temperatureCelsius = currentTemp,
            feelsLikeCelsius = feelsLike,
            conditionLabel = wmoCodeToCondition(currentCode),
            weatherCode = currentCode,
            humidityPercent = currentHumidity,
            windSpeedKmh = currentWind,
            windDirectionCardinal = currentDir,
            isDay = (currentDto?.isDay ?: 1) == 1,
            tourismSuitability = dailyForecasts.first().tourismSuitability
        )

        return MobileWeatherForecastBundle(
            provider = "Open-Meteo Balasore Telemetry",
            district = MobileDistrictMeta(),
            current = currentSnapshot,
            dailyForecasts = dailyForecasts,
            fetchedAtEpochMs = fetchedAtEpochMs
        )
    }

    private fun buildOfflineFallbackWeatherBundle(fetchedAtEpochMs: Long): MobileWeatherForecastBundle {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata"))
        val days = (0 until 7).map { idx ->
            val dateStr = dateFormat.format(calendar.time)
            calendar.add(Calendar.DAY_OF_YEAR, 1)
            val maxC = roundOneDecimal(31.2 - (idx % 3) * 0.5)
            val minC = roundOneDecimal(22.4 + (idx % 2) * 0.4)
            val rainProb = (15 + idx * 8) % 55
            val windMax = roundOneDecimal(15.5 + (idx % 4) * 1.4)
            val uvMax = roundOneDecimal(6.2 + (idx % 3) * 0.6)
            MobileDailyWeatherForecast(
                dayIndex = idx,
                date = dateStr,
                dayName = formatDayName(dateStr, idx),
                isToday = idx == 0,
                minTempCelsius = minC,
                maxTempCelsius = maxC,
                conditionLabel = if (rainProb >= 40) "Coastal Showers Possible" else "Partly Cloudy Breeze",
                weatherCode = if (rainProb >= 40) 61 else 2,
                precipitationProbabilityPercent = rainProb,
                windSpeedMaxKmh = windMax,
                windDirectionCardinal = "SSE",
                uvIndexMax = uvMax,
                sunrise = "05:38 AM IST",
                sunset = "05:24 PM IST",
                tourismSuitability = computeDailyTourismSuitability(maxC, rainProb, windMax, uvMax)
            )
        }
        val today = days.first()
        return MobileWeatherForecastBundle(
            provider = "Balasore Offline Coastal Baseline",
            district = MobileDistrictMeta(),
            current = MobileCurrentWeatherSnapshot(
                temperatureCelsius = 30.2,
                feelsLikeCelsius = 32.0,
                conditionLabel = today.conditionLabel,
                weatherCode = today.weatherCode,
                humidityPercent = 74,
                windSpeedKmh = today.windSpeedMaxKmh,
                windDirectionCardinal = today.windDirectionCardinal,
                isDay = true,
                tourismSuitability = today.tourismSuitability
            ),
            dailyForecasts = days,
            fetchedAtEpochMs = fetchedAtEpochMs
        )
    }

    private fun normalizeHotspotForMobile(
        spot: Hotspot,
        userLat: Double?,
        userLon: Double?,
        todaySuitability: DailyTourismWeatherSuitability
    ): MobileTourismHotspot {
        val lat = if (spot.latitude != 0.0) spot.latitude else BALASORE_LAT
        val lon = if (spot.longitude != 0.0) spot.longitude else BALASORE_LON
        val encodedQuery = URLEncoder.encode("${spot.name}, Balasore, Odisha", "UTF-8")
        val normalizedCategory = spot.category.trim().uppercase(Locale.US)

        val distCenter = haversineDistanceKm(BALASORE_LAT, BALASORE_LON, lat, lon)
        val distUser = if (userLat != null && userLon != null) {
            haversineDistanceKm(userLat, userLon, lat, lon)
        } else {
            null
        }

        val weatherNote = when {
            normalizedCategory.contains("BEACH") ->
                "Check Chandipur low-tide recession window and return 30 minutes before high tide."
            normalizedCategory.contains("TEMPLE") || normalizedCategory.contains("HERITAGE") ->
                "All-weather heritage destination; morning and evening darshan hours recommended."
            else ->
                "Carry drinking water and light footwear for foothill & sanctuary trails."
        }

        val isRecommended = normalizedCategory.contains("TEMPLE") || todaySuitability.isIdealOutdoor

        return MobileTourismHotspot(
            id = spot.id,
            name = spot.name,
            odiaName = spot.odiaName,
            category = normalizedCategory,
            isFeatured = spot.isFeatured,
            rating = spot.rating,
            reviewCount = spot.reviewCount,
            locationLabel = spot.location,
            shortDescription = spot.description,
            detailedDescription = spot.effectiveDetailedDescription,
            historicalSignificance = spot.historicalSignificance,
            operatingHours = spot.effectiveOperatingHours,
            entryFee = "Free / Nominal Entry",
            bestTimeToVisit = "October to March • Morning & Late Afternoon",
            imageUrl = spot.imageUrl,
            galleryImageUrls = spot.galleryImageUrls,
            coordinates = HotspotCoordinates(
                latitude = lat,
                longitude = lon,
                geoUri = "geo:$lat,$lon?q=$encodedQuery",
                googleMapsUrl = "https://www.google.com/maps/search/?api=1&query=$lat,$lon"
            ),
            geoJson = HotspotGeoJsonPoint(
                type = "Point",
                coordinates = listOf(lon, lat)
            ),
            distance = HotspotDistanceMeta(
                fromBalasoreCenterKm = distCenter,
                fromUserKm = distUser
            ),
            weatherContext = HotspotWeatherContext(
                outdoorScore = todaySuitability.outdoorScore,
                isRecommendedToday = isRecommended,
                recommendedVisitWindow = todaySuitability.recommendedSlot,
                weatherNote = weatherNote
            )
        )
    }

    companion object {
        const val BALASORE_LAT = 21.4934
        const val BALASORE_LON = 86.9135
        const val DEFAULT_CACHE_TTL_MS = 5 * 60 * 1000L

        fun computeDailyTourismSuitability(
            tempMaxC: Double,
            rainProbPercent: Int,
            windSpeedKmh: Double,
            uvIndexMax: Double
        ): DailyTourismWeatherSuitability {
            var score = 92
            if (rainProbPercent >= 70) score -= 35 else if (rainProbPercent >= 40) score -= 18
            if (tempMaxC >= 39.0) score -= 22 else if (tempMaxC >= 35.0) score -= 10
            if (windSpeedKmh >= 45.0) score -= 25 else if (windSpeedKmh >= 30.0) score -= 10

            val clamped = score.coerceIn(15, 100)
            val isIdeal = clamped >= 72 && rainProbPercent < 50

            return when {
                rainProbPercent >= 60 || windSpeedKmh >= 40.0 -> DailyTourismWeatherSuitability(
                    outdoorScore = clamped,
                    isIdealOutdoor = isIdeal,
                    comfortBadge = "MONSOON_SQUALL_CAUTION",
                    recommendedSlot = "08:00 AM – 12:00 PM (Indoor Heritage & Temple Circuit)",
                    advisoryEn = "Elevated rain/wind probability. Prioritize Remuna Khirachora Gopinatha Temple, Nilagiri Palace & indoor GI craft clusters; avoid outer Chandipur mudflats.",
                    advisoryOd = "ବର୍ଷା ଓ ପବନ ସମ୍ଭାବନା ରହିଛି। ସମୁଦ୍ର ଭିତରକୁ ନଯାଇ ରେମୁଣା ମନ୍ଦିର ଓ ନୀଳଗିରି ରାଜବାଟୀ ଭ୍ରମଣକୁ ପ୍ରାଥମିକତା ଦିଅନ୍ତୁ।"
                )
                tempMaxC >= 36.0 || uvIndexMax >= 8.0 -> DailyTourismWeatherSuitability(
                    outdoorScore = clamped,
                    isIdealOutdoor = isIdeal,
                    comfortBadge = "WARM_UV_MODERATE",
                    recommendedSlot = "06:00 AM – 10:00 AM & 04:00 PM – 06:30 PM",
                    advisoryEn = "Warm midday UV index. Schedule Kuldiha canopy treks or Chandipur beach walks in early morning or late afternoon slots.",
                    advisoryOd = "ମଧ୍ୟାହ୍ନରେ ଖରା ଅଧିକ ରହିବ। ସକାଳ କିମ୍ବା ଅପରାହ୍ନ ସମୟରେ ଚାନ୍ଦିପୁର ଓ କୁଲଡ଼ିହା ଭ୍ରମଣ କରନ୍ତୁ।"
                )
                else -> DailyTourismWeatherSuitability(
                    outdoorScore = clamped,
                    isIdealOutdoor = isIdeal,
                    comfortBadge = "EXCELLENT_OUTDOOR",
                    recommendedSlot = "06:30 AM – 11:30 AM & 03:30 PM – 06:30 PM",
                    advisoryEn = "Ideal coastal & foothill weather for Chandipur low-tide seabed walk, Panchalingeswar stream, and Remuna temple darshan.",
                    advisoryOd = "ଚାନ୍ଦିପୁର ବେଳାଭୂମି ଭଟ୍ଟା ଭ୍ରମଣ, ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ଓ ରେମୁଣା ମନ୍ଦିର ଦର୍ଶନ ପାଇଁ ଅନୁକୂଳ ପାଣିପାଗ।"
                )
            }
        }

        fun haversineDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val earthRadiusKm = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return ((earthRadiusKm * c) * 10.0).roundToInt() / 10.0
        }

        fun degreesToCardinal(degrees: Int): String {
            val normalized = ((degrees % 360) + 360) % 360
            val directions = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
            val idx = ((normalized + 22.5) / 45.0).toInt() % 8
            return directions[idx]
        }

        fun wmoCodeToCondition(code: Int): String = when (code) {
            0 -> "Clear Sky"
            1 -> "Mainly Clear"
            2 -> "Partly Cloudy"
            3 -> "Overcast"
            45, 48 -> "Coastal Fog"
            51, 53, 55 -> "Light Drizzle"
            61, 63 -> "Rain Showers"
            65 -> "Heavy Rain"
            80, 81, 82 -> "Passing Squall Showers"
            95, 96, 99 -> "Thunderstorm Alert"
            else -> "Coastal Breeze"
        }

        private fun roundOneDecimal(value: Double): Double = (value * 10.0).roundToInt() / 10.0

        private fun formatDayName(isoDate: String, fallbackIndex: Int): String {
            if (fallbackIndex == 0) return "Today"
            return runCatching {
                val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val parsed: Date = parser.parse(isoDate) ?: return@runCatching "Day ${fallbackIndex + 1}"
                SimpleDateFormat("EEE", Locale.US).format(parsed)
            }.getOrDefault("Day ${fallbackIndex + 1}")
        }

        private fun formatIsoTimeToIstClock(isoDateTime: String?, fallback: String): String {
            if (isoDateTime.isNullOrBlank()) return fallback
            return runCatching {
                val timePart = isoDateTime.substringAfter("T", "")
                if (timePart.length < 5) return@runCatching fallback
                val hour24 = timePart.substring(0, 2).toInt()
                val minute = timePart.substring(3, 5)
                val suffix = if (hour24 >= 12) "PM" else "AM"
                val hour12 = when {
                    hour24 == 0 -> 12
                    hour24 > 12 -> hour24 - 12
                    else -> hour24
                }
                String.format(Locale.US, "%02d:%s %s IST", hour12, minute, suffix)
            }.getOrDefault(fallback)
        }
    }
}
