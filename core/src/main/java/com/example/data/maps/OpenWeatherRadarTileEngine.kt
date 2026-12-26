package com.example.data.maps

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import com.example.data.config.BalasoreApiKeys
import com.google.android.gms.maps.model.Tile
import com.google.android.gms.maps.model.TileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.tilesource.ITileSource
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.TilesOverlay
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Supported live OpenWeatherMap raster weather map layers.
 * Uses the official Web Mercator Slippy Map endpoint:
 * `https://tile.openweathermap.org/map/{owmLayerId}/{z}/{x}/{y}.png?appid={apiKey}`
 */
enum class OpenWeatherRadarLayer(
    val owmLayerId: String,
    val labelEn: String,
    val labelOr: String,
    val unitLabel: String
) {
    PRECIPITATION("precipitation_new", "Rain Radar", "ବର୍ଷା ରାଡାର୍", "mm/h"),
    CLOUDS("clouds_new", "Clouds", "ମେଘ", "%"),
    WIND("wind_new", "Wind", "ପବନ", "m/s"),
    TEMPERATURE("temp_new", "Temp", "ତାପମାତ୍ରା", "°C")
}

/**
 * Honest runtime streaming state for the OpenWeatherMap radar tile layer.
 */
enum class OpenWeatherRadarStatus {
    IDLE,
    LOADING,
    LIVE,
    MISSING_KEY,
    OFFLINE,
    AUTH_ERROR,
    HTTP_ERROR
}

data class OpenWeatherRadarSnapshot(
    val status: OpenWeatherRadarStatus = OpenWeatherRadarStatus.IDLE,
    val layer: OpenWeatherRadarLayer = OpenWeatherRadarLayer.PRECIPITATION,
    val lastUpdatedMs: Long = 0L,
    val tilesLoadedCount: Int = 0,
    val lastHttpCode: Int? = null
)

/**
 * Centralized live OpenWeatherMap precipitation & weather radar tile engine.
 *
 * Powers both:
 *  - Google Maps SDK via [LiveOpenWeatherRadarTileProvider]
 *  - OSMDroid MapView via [OpenWeatherRadarOsmTileProvider] + [TilesOverlay]
 *
 * Features a shared two-tier cache (in-memory LRU + disk cache with 10-minute live TTL),
 * graceful missing-key / offline handling (never draws fake placeholder radar circles),
 * and live [snapshot] telemetry for honest UI status indicators.
 */
object OpenWeatherRadarTileEngine {

    private const val TILE_CACHE_DIR_NAME = "owm_radar_tiles"
    private const val LIVE_TILE_TTL_MS = 10L * 60L * 1000L // 10 minutes live freshness
    private const val MAX_MEMORY_CACHE_BYTES = 8 * 1024 * 1024 // 8 MB
    private const val TILE_SIZE_PX = 256

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlightRequests = ConcurrentHashMap.newKeySet<String>()
    private val tilesLoadedCounter = AtomicInteger(0)

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val memoryCache = object : LruCache<String, CachedRadarTile>(MAX_MEMORY_CACHE_BYTES) {
        override fun sizeOf(key: String, value: CachedRadarTile): Int = value.bytes.size.coerceAtLeast(1)
    }

    private data class CachedRadarTile(
        val bytes: ByteArray,
        val fetchedAtMs: Long
    )

    private val _snapshot = MutableStateFlow(OpenWeatherRadarSnapshot())
    val snapshot: StateFlow<OpenWeatherRadarSnapshot> = _snapshot.asStateFlow()

    fun resolveApiKey(context: Context?): String =
        BalasoreApiKeys.openWeatherApiKey(context)

    fun isApiKeyConfigured(context: Context?): Boolean =
        resolveApiKey(context).isNotBlank()

    fun buildTileUrl(
        layer: OpenWeatherRadarLayer,
        zoom: Int,
        x: Int,
        y: Int,
        apiKey: String
    ): String {
        return "https://tile.openweathermap.org/map/${layer.owmLayerId}/$zoom/$x/$y.png?appid=$apiKey"
    }

    fun cacheKey(layer: OpenWeatherRadarLayer, zoom: Int, x: Int, y: Int): String =
        "${layer.owmLayerId}_${zoom}_${x}_${y}"

    private fun diskFile(context: Context, key: String): File {
        val dir = File(context.applicationContext.cacheDir, TILE_CACHE_DIR_NAME)
        if (!dir.exists()) {
            runCatching { dir.mkdirs() }
        }
        return File(dir, "$key.png")
    }

    fun markMissingKey(layer: OpenWeatherRadarLayer) {
        _snapshot.value = _snapshot.value.copy(
            status = OpenWeatherRadarStatus.MISSING_KEY,
            layer = layer,
            lastHttpCode = null
        )
    }

    fun markOffline(layer: OpenWeatherRadarLayer) {
        _snapshot.value = _snapshot.value.copy(
            status = OpenWeatherRadarStatus.OFFLINE,
            layer = layer
        )
    }

    /**
     * Clears both memory and disk cache for the given layer (or all layers when null)
     * so manual refresh immediately pulls fresh live OpenWeatherMap radar imagery.
     */
    fun invalidateCache(context: Context, layer: OpenWeatherRadarLayer? = null) {
        if (layer == null) {
            memoryCache.evictAll()
        } else {
            val prefix = "${layer.owmLayerId}_"
            val keysToRemove = memoryCache.snapshot().keys.filter { it.startsWith(prefix) }
            keysToRemove.forEach { memoryCache.remove(it) }
        }
        val dir = File(context.applicationContext.cacheDir, TILE_CACHE_DIR_NAME)
        if (dir.exists()) {
            val prefix = layer?.let { "${it.owmLayerId}_" }
            dir.listFiles()?.forEach { file ->
                if (prefix == null || file.name.startsWith(prefix)) {
                    runCatching { file.delete() }
                }
            }
        }
    }

    /**
     * Reads a fresh cached tile (within [LIVE_TILE_TTL_MS]) from memory or disk without hitting the network.
     */
    fun getCachedTileBytes(
        context: Context,
        layer: OpenWeatherRadarLayer,
        zoom: Int,
        x: Int,
        y: Int,
        allowStale: Boolean = false
    ): ByteArray? {
        val key = cacheKey(layer, zoom, x, y)
        val now = System.currentTimeMillis()
        val memEntry = memoryCache.get(key)
        if (memEntry != null && (allowStale || now - memEntry.fetchedAtMs <= LIVE_TILE_TTL_MS)) {
            return memEntry.bytes
        }
        val file = diskFile(context, key)
        if (file.exists() && file.length() > 0L) {
            val ageMs = now - file.lastModified()
            if (allowStale || ageMs <= LIVE_TILE_TTL_MS) {
                val bytes = runCatching { file.readBytes() }.getOrNull()
                if (bytes != null && bytes.isNotEmpty()) {
                    memoryCache.put(key, CachedRadarTile(bytes, file.lastModified()))
                    return bytes
                }
            }
        }
        return null
    }

    /**
     * Synchronously fetches a live OpenWeatherMap tile PNG (for Google Maps [TileProvider] worker threads
     * or background coroutines). Returns null when missing API key, offline without cache, or HTTP error.
     */
    fun fetchTileBytesSync(
        context: Context,
        layer: OpenWeatherRadarLayer,
        zoom: Int,
        x: Int,
        y: Int,
        forceRefresh: Boolean = false,
        isOfflineOnly: Boolean = false
    ): ByteArray? {
        val appContext = context.applicationContext ?: context
        if (zoom !in 0..19) return null

        val maxTile = 1 shl zoom.coerceAtMost(20)
        val wrappedX = ((x % maxTile) + maxTile) % maxTile
        if (y !in 0 until maxTile) return null

        if (!forceRefresh) {
            val cached = getCachedTileBytes(appContext, layer, zoom, wrappedX, y, allowStale = false)
            if (cached != null) {
                if (_snapshot.value.status != OpenWeatherRadarStatus.LIVE || _snapshot.value.layer != layer) {
                    _snapshot.value = OpenWeatherRadarSnapshot(
                        status = OpenWeatherRadarStatus.LIVE,
                        layer = layer,
                        lastUpdatedMs = System.currentTimeMillis(),
                        tilesLoadedCount = tilesLoadedCounter.get(),
                        lastHttpCode = 200
                    )
                }
                return cached
            }
        }

        val apiKey = resolveApiKey(appContext)
        if (apiKey.isBlank()) {
            markMissingKey(layer)
            return null
        }

        if (isOfflineOnly || BalasoreOfflineTileCacheManager.isNetworkUnstableOrOffline(appContext)) {
            val stale = getCachedTileBytes(appContext, layer, zoom, wrappedX, y, allowStale = true)
            markOffline(layer)
            return stale
        }

        val current = _snapshot.value
        if (current.status == OpenWeatherRadarStatus.IDLE || current.layer != layer) {
            _snapshot.value = current.copy(status = OpenWeatherRadarStatus.LOADING, layer = layer)
        }

        val url = buildTileUrl(layer, zoom, wrappedX, y, apiKey)
        val key = cacheKey(layer, zoom, wrappedX, y)
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "image/png")
                .build()
            httpClient.newCall(request).execute().use { response ->
                val code = response.code
                if (code == 401 || code == 403) {
                    _snapshot.value = OpenWeatherRadarSnapshot(
                        status = OpenWeatherRadarStatus.AUTH_ERROR,
                        layer = layer,
                        lastUpdatedMs = System.currentTimeMillis(),
                        tilesLoadedCount = tilesLoadedCounter.get(),
                        lastHttpCode = code
                    )
                    return@use null
                }
                if (!response.isSuccessful) {
                    _snapshot.value = _snapshot.value.copy(
                        status = OpenWeatherRadarStatus.HTTP_ERROR,
                        layer = layer,
                        lastHttpCode = code
                    )
                    return@use getCachedTileBytes(appContext, layer, zoom, wrappedX, y, allowStale = true)
                }
                val bytes = response.body?.bytes()
                if (bytes != null && bytes.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    memoryCache.put(key, CachedRadarTile(bytes, now))
                    runCatching {
                        val target = diskFile(appContext, key)
                        FileOutputStream(target).use { fos -> fos.write(bytes) }
                        target.setLastModified(now)
                    }
                    val count = tilesLoadedCounter.incrementAndGet()
                    _snapshot.value = OpenWeatherRadarSnapshot(
                        status = OpenWeatherRadarStatus.LIVE,
                        layer = layer,
                        lastUpdatedMs = now,
                        tilesLoadedCount = count,
                        lastHttpCode = code
                    )
                    bytes
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            val stale = getCachedTileBytes(appContext, layer, zoom, wrappedX, y, allowStale = true)
            _snapshot.value = _snapshot.value.copy(
                status = if (stale != null) OpenWeatherRadarStatus.OFFLINE else OpenWeatherRadarStatus.HTTP_ERROR,
                layer = layer
            )
            stale
        }
    }

    /**
     * Triggers an async fetch of a tile for OSMDroid's non-blocking [MapView.invalidate] pipeline.
     */
    fun prefetchTileAsync(
        context: Context,
        layer: OpenWeatherRadarLayer,
        zoom: Int,
        x: Int,
        y: Int,
        isOfflineOnly: Boolean,
        onTileReady: () -> Unit
    ) {
        val key = cacheKey(layer, zoom, x, y)
        if (!inFlightRequests.add(key)) return
        ioScope.launch {
            try {
                val bytes = fetchTileBytesSync(
                    context = context,
                    layer = layer,
                    zoom = zoom,
                    x = x,
                    y = y,
                    isOfflineOnly = isOfflineOnly
                )
                if (bytes != null) {
                    launch(Dispatchers.Main) { onTileReady() }
                }
            } finally {
                inFlightRequests.remove(key)
            }
        }
    }

    /**
     * Builds an alpha-scaling [ColorMatrixColorFilter] for smooth OSMDroid radar opacity adjustments
     * without re-downloading tiles.
     */
    fun buildOpacityColorFilter(opacity: Float): ColorMatrixColorFilter {
        val clamped = opacity.coerceIn(0f, 1f)
        val matrix = ColorMatrix(
            floatArrayOf(
                1f, 0f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f, 0f,
                0f, 0f, 1f, 0f, 0f,
                0f, 0f, 0f, clamped, 0f
            )
        )
        return ColorMatrixColorFilter(matrix)
    }

    fun buildGoogleTileProvider(
        context: Context,
        layer: OpenWeatherRadarLayer = OpenWeatherRadarLayer.PRECIPITATION,
        isOfflineOnly: Boolean = false
    ): LiveOpenWeatherRadarTileProvider {
        return LiveOpenWeatherRadarTileProvider(
            context = context.applicationContext ?: context,
            layer = layer,
            isOfflineOnly = isOfflineOnly
        )
    }

    fun createOsmTileSource(
        context: Context,
        layer: OpenWeatherRadarLayer = OpenWeatherRadarLayer.PRECIPITATION
    ): OnlineTileSourceBase {
        val apiKey = resolveApiKey(context)
        return object : OnlineTileSourceBase(
            "OWM_${layer.owmLayerId}",
            0,
            19,
            TILE_SIZE_PX,
            ".png",
            arrayOf("https://tile.openweathermap.org/map/${layer.owmLayerId}/")
        ) {
            override fun getTileURLString(pMapTileIndex: Long): String {
                val z = MapTileIndex.getZoom(pMapTileIndex)
                val x = MapTileIndex.getX(pMapTileIndex)
                val y = MapTileIndex.getY(pMapTileIndex)
                return buildTileUrl(layer, z, x, y, apiKey)
            }
        }
    }
}

/**
 * Live Google Maps SDK [TileProvider] streaming transparent 256×256 OpenWeatherMap weather tiles.
 */
class LiveOpenWeatherRadarTileProvider(
    private val context: Context,
    var layer: OpenWeatherRadarLayer = OpenWeatherRadarLayer.PRECIPITATION,
    var isOfflineOnly: Boolean = false
) : TileProvider {

    override fun getTile(x: Int, y: Int, zoom: Int): Tile {
        val bytes = OpenWeatherRadarTileEngine.fetchTileBytesSync(
            context = context,
            layer = layer,
            zoom = zoom,
            x = x,
            y = y,
            isOfflineOnly = isOfflineOnly
        ) ?: return TileProvider.NO_TILE
        return Tile(256, 256, bytes)
    }
}

/**
 * Non-blocking OSMDroid [MapTileProviderBasic] backed by [OpenWeatherRadarTileEngine]'s
 * shared 10-minute TTL memory/disk cache and live status tracking.
 */
class OpenWeatherRadarOsmTileProvider(
    rawContext: Context,
    private val layer: OpenWeatherRadarLayer = OpenWeatherRadarLayer.PRECIPITATION,
    private val onTileLoaded: () -> Unit = {}
) : MapTileProviderBasic(
    rawContext.applicationContext ?: rawContext,
    OpenWeatherRadarTileEngine.createOsmTileSource(rawContext.applicationContext ?: rawContext, layer)
) {
    private val appContext: Context = rawContext.applicationContext ?: rawContext
    @Volatile
    var isOfflineOnly: Boolean = false

    override fun getTileSource(): ITileSource =
        super.getTileSource() ?: OpenWeatherRadarTileEngine.createOsmTileSource(appContext, layer)

    override fun getMapTile(pMapTileIndex: Long): Drawable? {
        val zoom = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)

        val memDrawable = tileCache?.getMapTile(pMapTileIndex)
        if (memDrawable != null) return memDrawable

        val cachedBytes = OpenWeatherRadarTileEngine.getCachedTileBytes(
            context = appContext,
            layer = layer,
            zoom = zoom,
            x = x,
            y = y,
            allowStale = isOfflineOnly
        )
        if (cachedBytes != null) {
            val bmp = runCatching { BitmapFactory.decodeByteArray(cachedBytes, 0, cachedBytes.size) }.getOrNull()
            if (bmp != null) {
                val drawable = BitmapDrawable(appContext.resources, bmp)
                tileCache?.putTile(pMapTileIndex, drawable)
                return drawable
            }
        }

        if (!OpenWeatherRadarTileEngine.isApiKeyConfigured(appContext)) {
            OpenWeatherRadarTileEngine.markMissingKey(layer)
            return null
        }

        if (isOfflineOnly) {
            OpenWeatherRadarTileEngine.markOffline(layer)
            return null
        }

        OpenWeatherRadarTileEngine.prefetchTileAsync(
            context = appContext,
            layer = layer,
            zoom = zoom,
            x = x,
            y = y,
            isOfflineOnly = false,
            onTileReady = onTileLoaded
        )
        return null
    }
}

/**
 * Helper to mount or update a live transparent OpenWeatherMap [TilesOverlay] inside any OSMDroid [MapView]
 * right above the base map tiles and strictly below markers/polygons.
 */
object OpenWeatherRadarOsmHelper {

    fun createRadarOverlay(
        mapView: MapView,
        provider: OpenWeatherRadarOsmTileProvider,
        opacity: Float
    ): TilesOverlay {
        return TilesOverlay(provider, mapView.context.applicationContext ?: mapView.context).apply {
            loadingBackgroundColor = Color.TRANSPARENT
            loadingLineColor = Color.TRANSPARENT
            setColorFilter(OpenWeatherRadarTileEngine.buildOpacityColorFilter(opacity))
        }
    }

    fun syncOverlayOnMap(
        mapView: MapView,
        existingOverlay: TilesOverlay?,
        isEnabled: Boolean,
        opacity: Float,
        isOfflineOnly: Boolean,
        provider: OpenWeatherRadarOsmTileProvider
    ): TilesOverlay? {
        provider.isOfflineOnly = isOfflineOnly
        if (!isEnabled) {
            if (existingOverlay != null) {
                mapView.overlays.remove(existingOverlay)
            }
            return null
        }
        val overlay = existingOverlay ?: createRadarOverlay(mapView, provider, opacity)
        overlay.setColorFilter(OpenWeatherRadarTileEngine.buildOpacityColorFilter(opacity))
        if (!mapView.overlays.contains(overlay)) {
            // Insert at index 0 so radar sits cleanly over the base map and beneath markers/compass
            mapView.overlays.add(0, overlay)
        }
        return overlay
    }
}
