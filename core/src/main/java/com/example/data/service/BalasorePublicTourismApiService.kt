package com.example.data.service

import android.content.Context
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.CacheMetadataDao
import com.example.data.local.CacheSyncMetadataEntity
import com.example.data.local.HotspotDao
import com.example.data.local.HotspotEntity
import com.example.data.maps.BalasoreTourismHotspotsDataSource
import com.example.data.repository.BalasoreRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Result summary of syncing Balasore tourism hotspots from public APIs
 * (Wikipedia GeoSearch REST API + OpenStreetMap Overpass API) into Room.
 */
data class PublicTourismSyncResult(
    val totalSynced: Int,
    val liveApiSpotsAdded: Int,
    val wikipediaCount: Int,
    val osmCount: Int,
    val sourceLabel: String,
    val isFromOfflineCache: Boolean,
    val syncedAtMs: Long
)

/**
 * Backend integration service that fetches real-world tourism, heritage, temple,
 * beach, and viewpoint data for Balasore district from keyless public APIs:
 *
 * 1. Wikipedia GeoSearch + Extracts + PageImages API (descriptions & thumbnails around
 *    Balasore Town, Chandipur Coast, and Nilagiri Hills).
 * 2. OpenStreetMap Overpass API (live `tourism=*` and `historic=*` POIs within Balasore).
 *
 * Persists merged records into Room's [HotspotDao] while preserving user favorites and
 * keeping the curated offline catalog available when offline.
 */
class BalasorePublicTourismApiService(
    private val hotspotDao: HotspotDao,
    private val cacheMetadataDao: CacheMetadataDao,
    private val httpClient: OkHttpClient = defaultHttpClient()
) {
    private val moshi: Moshi = Moshi.Builder().build()
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    companion object {
        private const val TAG = "BalasoreTourismApi"
        const val CACHE_KEY_TOURISM_PUBLIC = "TOURISM_PUBLIC_API"
        const val DAILY_STALE_THRESHOLD_MS = 24L * 60L * 60L * 1000L

        private const val BALASORE_LAT = 21.4934
        private const val BALASORE_LON = 86.9335

        private val WIKIPEDIA_ANCHORS = listOf(
            Triple("Balasore", 21.4934, 86.9335),
            Triple("Chandipur", 21.4671, 87.0309),
            Triple("Nilagiri", 21.4622, 86.7686)
        )

        private const val OVERPASS_ENDPOINT = "https://overpass-api.de/api/interpreter"
        private const val OVERPASS_BALASORE_QUERY = """
            [out:json][timeout:15];
            (
              node["tourism"~"attraction|viewpoint|museum|picnic_site|beach"](21.25,86.60,21.95,87.45);
              node["historic"~"monument|memorial|fort|ruins|temple|archaeological_site"](21.25,86.60,21.95,87.45);
              way["tourism"~"attraction|museum|picnic_site"](21.25,86.60,21.95,87.45);
            );
            out center 35;
        """

        private val NOISE_TITLE_KEYWORDS = listOf(
            "railways", "railway station", "constituency", "district", "block", "tehsil",
            "college", "university", "hospital", "school", "highway", "pincode", "gram panchayat",
            "subdivision", "police station", "municipal", "census town"
        )

        fun fromContext(context: Context): BalasorePublicTourismApiService {
            val db = AppDatabase.getInstance(context.applicationContext)
            return BalasorePublicTourismApiService(
                hotspotDao = db.hotspotDao(),
                cacheMetadataDao = db.cacheMetadataDao()
            )
        }

        private fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        fun classifyCategory(nameAndExtract: String, osmTag: String = ""): String {
            val text = "$nameAndExtract $osmTag".lowercase(Locale.US)
            return when {
                text.contains("beach") || text.contains("coast") || text.contains("sea") -> "Beach"
                text.contains("temple") || text.contains("shrine") || text.contains("mandir") ||
                    text.contains("jagannath") || text.contains("shiva") || text.contains("gopinath") -> "Temple"
                text.contains("sanctuary") || text.contains("wildlife") || text.contains("forest") ||
                    text.contains("waterfall") || text.contains("eco") -> "Wildlife"
                text.contains("fort") || text.contains("memorial") || text.contains("monument") ||
                    text.contains("ruin") || text.contains("museum") || text.contains("palace") ||
                    text.contains("satyagraha") || text.contains("historic") || text.contains("archaeolog") -> "Heritage"
                text.contains("port") || text.contains("estuary") || text.contains("lighthouse") -> "Port"
                else -> "Heritage"
            }
        }

        fun isTourismRelevantTitle(title: String): Boolean {
            val lower = title.trim().lowercase(Locale.US)
            if (lower.length < 4) return false
            return NOISE_TITLE_KEYWORDS.none { keyword -> lower.contains(keyword) }
        }
    }

    /**
     * Reactive stream of persisted tourism hotspots from Room (curated + live public API entries).
     */
    fun observeHotspots(): Flow<List<HotspotEntity>> = hotspotDao.getAllHotspots()

    /**
     * Fetches Balasore tourism spots from Wikipedia GeoSearch API and OpenStreetMap Overpass API
     * concurrently, merges them with the curated offline Balasore catalog (preserving user
     * favorites), and persists into Room.
     */
    suspend fun fetchAndSyncPublicTourism(
        forceRefresh: Boolean = false
    ): Result<PublicTourismSyncResult> = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        val existingRows = runCatching { hotspotDao.getAllHotspotsSync() }.getOrDefault(emptyList())
        val existingMeta = runCatching { cacheMetadataDao.getMetadataSync(CACHE_KEY_TOURISM_PUBLIC) }.getOrNull()
        val isFresh = existingRows.isNotEmpty() &&
            existingMeta != null &&
            (nowMs - existingMeta.lastSyncedAt) < DAILY_STALE_THRESHOLD_MS

        if (!forceRefresh && isFresh) {
            return@withContext Result.success(
                PublicTourismSyncResult(
                    totalSynced = existingRows.size,
                    liveApiSpotsAdded = 0,
                    wikipediaCount = 0,
                    osmCount = 0,
                    sourceLabel = existingMeta?.details ?: "Room Tourism Cache",
                    isFromOfflineCache = false,
                    syncedAtMs = existingMeta?.lastSyncedAt ?: nowMs
                )
            )
        }

        try {
            val favoriteIds = runCatching {
                hotspotDao.getFavoriteHotspotsSync().map { it.id }.toSet()
            }.getOrDefault(emptySet())

            val (wikiSpots, osmSpots) = coroutineScope {
                val wikiDeferred = async { runCatching { fetchWikipediaGeoSpots(nowMs) }.getOrDefault(emptyList()) }
                val osmDeferred = async { runCatching { fetchOverpassSpots(nowMs) }.getOrDefault(emptyList()) }
                wikiDeferred.await() to osmDeferred.await()
            }

            // Always anchor with curated district hotspots so core Balasore landmarks stay rich & bilingual
            val curatedEntities = BalasoreRepository.hotspots.map { spot ->
                HotspotEntity(
                    id = spot.id,
                    name = spot.name,
                    odiaName = spot.odiaName.ifBlank { spot.name },
                    hindiName = spot.name,
                    category = spot.category,
                    shortDescription = spot.description,
                    fullDescription = spot.effectiveDetailedDescription,
                    highlights = spot.location,
                    distanceKmFromBls = spot.distanceKm.roundToInt(),
                    bestTimeToVisit = "October to March",
                    timings = spot.effectiveOperatingHours,
                    entryFee = "Free / Nominal Entry",
                    specialty = spot.historicalSignificance.ifBlank { spot.location },
                    localTip = "Best visited during morning or golden hour in Balasore.",
                    latitude = spot.latitude,
                    longitude = spot.longitude,
                    imageUrl = spot.imageUrl,
                    galleryImageUrls = spot.galleryImageUrls.joinToString("|"),
                    isFavorite = spot.id in favoriteIds,
                    timestamp = nowMs
                )
            }

            val existingKeys = curatedEntities.map { normalizeNameKey(it.name) }.toMutableSet()
            val uniqueLiveExtras = (wikiSpots + osmSpots).filter { candidate ->
                val key = normalizeNameKey(candidate.name)
                key.isNotBlank() && existingKeys.add(key)
            }.map { entity ->
                entity.copy(isFavorite = entity.id in favoriteIds)
            }

            val merged = curatedEntities + uniqueLiveExtras
            if (merged.isNotEmpty()) {
                hotspotDao.insertHotspots(merged)
            }

            val sourceLabel = when {
                wikiSpots.isNotEmpty() && osmSpots.isNotEmpty() -> "Wikipedia GeoSearch + OpenStreetMap Overpass"
                wikiSpots.isNotEmpty() -> "Wikipedia GeoSearch Public API"
                osmSpots.isNotEmpty() -> "OpenStreetMap Overpass API"
                else -> "Curated Offline Balasore Catalog"
            }
            val isOffline = wikiSpots.isEmpty() && osmSpots.isEmpty()

            cacheMetadataDao.insertOrUpdate(
                CacheSyncMetadataEntity(
                    cacheKey = CACHE_KEY_TOURISM_PUBLIC,
                    lastSyncedAt = nowMs,
                    itemCount = merged.size,
                    status = if (isOffline) "OFFLINE" else "FRESH",
                    cacheLabel = "${merged.size} Tourism Spots",
                    details = sourceLabel
                )
            )

            Result.success(
                PublicTourismSyncResult(
                    totalSynced = merged.size,
                    liveApiSpotsAdded = uniqueLiveExtras.size,
                    wikipediaCount = wikiSpots.size,
                    osmCount = osmSpots.size,
                    sourceLabel = sourceLabel,
                    isFromOfflineCache = isOffline,
                    syncedAtMs = nowMs
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Public tourism API sync notice: ${e.message}")
            val cached = runCatching { hotspotDao.getAllHotspotsSync() }.getOrDefault(emptyList())
            if (cached.isNotEmpty()) {
                Result.success(
                    PublicTourismSyncResult(
                        totalSynced = cached.size,
                        liveApiSpotsAdded = 0,
                        wikipediaCount = 0,
                        osmCount = 0,
                        sourceLabel = "Offline Room Tourism Cache",
                        isFromOfflineCache = true,
                        syncedAtMs = existingMeta?.lastSyncedAt ?: nowMs
                    )
                )
            } else {
                Result.failure(e)
            }
        }
    }

    private fun fetchWikipediaGeoSpots(nowMs: Long): List<HotspotEntity> {
        val collected = mutableListOf<HotspotEntity>()
        for ((anchorName, lat, lon) in WIKIPEDIA_ANCHORS) {
            runCatching {
                val coordParam = URLEncoder.encode("$lat|$lon", "UTF-8")
                val url = "https://en.wikipedia.org/w/api.php" +
                    "?action=query&format=json&generator=geosearch" +
                    "&ggscoord=$coordParam&ggsradius=10000&ggslimit=12" +
                    "&prop=coordinates|pageimages|extracts" +
                    "&exintro=1&explaintext=1&exsentences=2&piprop=thumbnail&pithumbsize=600"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Baleshwar360-Android/8.0 (Balasore Community Guide)")
                    .header("Accept", "application/json")
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val body = response.body?.string().orEmpty()
                    if (body.isNotBlank()) {
                        collected.addAll(parseWikipediaGeoJson(body, anchorName, nowMs))
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "Wikipedia GeoSearch skipped for $anchorName: ${err.message}")
            }
        }
        return collected.distinctBy { normalizeNameKey(it.name) }
    }

    private fun fetchOverpassSpots(nowMs: Long): List<HotspotEntity> {
        val requestBody = OVERPASS_BALASORE_QUERY
            .trimIndent()
            .toRequestBody("text/plain; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url(OVERPASS_ENDPOINT)
            .header("User-Agent", "Baleshwar360-Android/8.0 (Balasore Community Guide)")
            .post(requestBody)
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return emptyList()
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return emptyList()
            return parseOverpassJson(body, nowMs)
        }
    }

    // === Pure, Unit-Testable JSON Parsers (Moshi Map-based for JVM compatibility) ===

    @Suppress("UNCHECKED_CAST")
    fun parseWikipediaGeoJson(
        jsonText: String,
        anchorLabel: String = "Balasore",
        nowMs: Long = System.currentTimeMillis()
    ): List<HotspotEntity> {
        val root = runCatching { mapAdapter.fromJson(jsonText) }.getOrNull() ?: return emptyList()
        val pagesMap = ((root["query"] as? Map<String, Any?>)?.get("pages") as? Map<String, Any?>)
            ?: return emptyList()

        val results = mutableListOf<HotspotEntity>()
        for ((_, rawPage) in pagesMap) {
            val page = rawPage as? Map<String, Any?> ?: continue
            val title = (page["title"] as? String)?.trim().orEmpty()
            if (!isTourismRelevantTitle(title)) continue

            val extract = (page["extract"] as? String)?.trim().orEmpty()
            if (extract.length < 25) continue

            val coordsList = page["coordinates"] as? List<Any?>
            val firstCoord = coordsList?.firstOrNull() as? Map<String, Any?> ?: continue
            val lat = (firstCoord["lat"] as? Number)?.toDouble() ?: continue
            val lon = (firstCoord["lon"] as? Number)?.toDouble() ?: continue

            val thumbUrl = ((page["thumbnail"] as? Map<String, Any?>)?.get("source") as? String)
                ?.trim()
                .orEmpty()
            val distKm = BalasoreTourismHotspotsDataSource.haversineKm(
                BALASORE_LAT,
                BALASORE_LON,
                lat,
                lon
            ).roundToInt()
            val category = classifyCategory("$title $extract")
            val stableId = "wiki_${abs(title.lowercase(Locale.US).hashCode())}"

            results.add(
                HotspotEntity(
                    id = stableId,
                    name = title,
                    odiaName = title,
                    category = category,
                    shortDescription = extract.take(160),
                    fullDescription = extract,
                    highlights = "Wikipedia GeoSearch • $anchorLabel",
                    distanceKmFromBls = distKm,
                    bestTimeToVisit = "October to March",
                    timings = "06:00 AM - 06:00 PM",
                    entryFee = "Verify on site",
                    specialty = "Live public tourism listing near $anchorLabel",
                    localTip = "Discovered via Wikipedia public GeoSearch API.",
                    latitude = lat,
                    longitude = lon,
                    imageUrl = thumbUrl,
                    galleryImageUrls = thumbUrl,
                    isFavorite = false,
                    timestamp = nowMs
                )
            )
        }
        return results
    }

    @Suppress("UNCHECKED_CAST")
    fun parseOverpassJson(
        jsonText: String,
        nowMs: Long = System.currentTimeMillis()
    ): List<HotspotEntity> {
        val root = runCatching { mapAdapter.fromJson(jsonText) }.getOrNull() ?: return emptyList()
        val elements = root["elements"] as? List<Any?> ?: return emptyList()

        val results = mutableListOf<HotspotEntity>()
        for (rawElement in elements) {
            val el = rawElement as? Map<String, Any?> ?: continue
            val tags = el["tags"] as? Map<String, Any?> ?: continue
            val name = (tags["name:en"] as? String ?: tags["name"] as? String)?.trim().orEmpty()
            if (!isTourismRelevantTitle(name)) continue

            val centerMap = el["center"] as? Map<String, Any?>
            val lat = (el["lat"] as? Number)?.toDouble()
                ?: (centerMap?.get("lat") as? Number)?.toDouble()
                ?: continue
            val lon = (el["lon"] as? Number)?.toDouble()
                ?: (centerMap?.get("lon") as? Number)?.toDouble()
                ?: continue

            val osmType = (tags["tourism"] as? String)
                ?: (tags["historic"] as? String)
                ?: "attraction"
            val odiaName = (tags["name:or"] as? String)?.trim().orEmpty().ifBlank { name }
            val description = (tags["description"] as? String)?.trim().orEmpty()
                .ifBlank { "Verified ${osmType.replace('_', ' ')} landmark in Balasore district (OpenStreetMap)." }
            val distKm = BalasoreTourismHotspotsDataSource.haversineKm(
                BALASORE_LAT,
                BALASORE_LON,
                lat,
                lon
            ).roundToInt()
            val osmId = (el["id"] as? Number)?.toLong() ?: abs(name.hashCode()).toLong()

            results.add(
                HotspotEntity(
                    id = "osm_$osmId",
                    name = name,
                    odiaName = odiaName,
                    category = classifyCategory(name, osmType),
                    shortDescription = description.take(150),
                    fullDescription = description,
                    highlights = "OpenStreetMap • ${osmType.replace('_', ' ')}",
                    distanceKmFromBls = distKm,
                    bestTimeToVisit = "October to March",
                    timings = (tags["opening_hours"] as? String)?.trim().orEmpty()
                        .ifBlank { "06:00 AM - 06:00 PM" },
                    entryFee = if (tags["fee"] == "no") "Free Entry" else "Check on site",
                    specialty = "Community-mapped POI in Balasore",
                    localTip = "Coordinates synced live from OpenStreetMap Overpass API.",
                    latitude = lat,
                    longitude = lon,
                    imageUrl = "",
                    galleryImageUrls = "",
                    isFavorite = false,
                    timestamp = nowMs
                )
            )
        }
        return results.distinctBy { normalizeNameKey(it.name) }
    }

    private fun normalizeNameKey(name: String): String =
        name.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
}
