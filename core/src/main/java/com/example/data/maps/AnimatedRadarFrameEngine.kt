package com.example.data.maps

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import com.google.android.gms.maps.model.Tile
import com.google.android.gms.maps.model.TileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.tilesource.ITileSource
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.TilesOverlay
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Single live Doppler precipitation radar frame returned by RainViewer's public weather-maps API.
 */
data class RadarAnimationFrame(
    val id: String,
    val host: String,
    val path: String,
    val timestampEpochSec: Long,
    val isNowcast: Boolean,
    val timeLabel: String,
    val relativeLabel: String
) {
    /**
     * Builds a concrete 256×256 Web Mercator PNG tile URL for OSMDroid/Google Maps/OkHttp.
     */
    fun buildTileUrl(zoom: Int, x: Int, y: Int): String =
        "$host$path/256/$zoom/$x/$y/2/1_1.png"

    /**
     * Builds a Leaflet-ready `{z}/{x}/{y}` template URL for `L.tileLayer(...)`.
     */
    fun buildLeafletTemplateUrl(): String =
        "$host$path/256/{z}/{x}/{y}/2/1_1.png"
}

enum class AnimatedRadarStatus {
    IDLE,
    LOADING,
    LIVE,
    OFFLINE,
    ERROR
}

data class AnimatedRadarSnapshot(
    val status: AnimatedRadarStatus = AnimatedRadarStatus.IDLE,
    val frames: List<RadarAnimationFrame> = emptyList(),
    val lastFetchedMs: Long = 0L,
    val tilesLoadedCount: Int = 0
)

/**
 * Keyless live animated Doppler precipitation radar engine powered by RainViewer's public
 * Web Mercator radar feed (`https://api.rainviewer.com/public/weather-maps.json`).
 *
 * Works immediately without requiring any API key, complementing [OpenWeatherRadarTileEngine]
 * (which provides OWM precipitation, clouds, wind, and temperature layers when a key is set).
 * Never draws synthetic/fake precipitation circles when offline or unavailable.
 */
object AnimatedRadarFrameEngine {

    private const val MANIFEST_URL = "https://api.rainviewer.com/public/weather-maps.json"
    private const val CACHE_DIR_NAME = "rainviewer_radar_tiles"
    private const val MANIFEST_TTL_MS = 5L * 60L * 1000L // 5 min manifest freshness
    private const val TILE_TTL_MS = 10L * 60L * 1000L // 10 min tile freshness
    private const val MAX_MEMORY_CACHE_BYTES = 10 * 1024 * 1024 // 10 MB
    private const val MAX_PAST_FRAMES = 6
    private const val MAX_NOWCAST_FRAMES = 2
    private const val TILE_SIZE_PX = 256

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlightTiles = ConcurrentHashMap.newKeySet<String>()
    private val tilesLoadedCounter = AtomicInteger(0)

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private data class CachedTile(
        val bytes: ByteArray,
        val fetchedAtMs: Long
    )

    private val memoryCache = object : LruCache<String, CachedTile>(MAX_MEMORY_CACHE_BYTES) {
        override fun sizeOf(key: String, value: CachedTile): Int = value.bytes.size.coerceAtLeast(1)
    }

    private val _snapshot = MutableStateFlow(AnimatedRadarSnapshot())
    val snapshot: StateFlow<AnimatedRadarSnapshot> = _snapshot.asStateFlow()

    /**
     * Fetches (or returns cached) live RainViewer radar animation frames.
     */
    suspend fun ensureFramesLoaded(
        context: Context,
        forceRefresh: Boolean = false
    ): List<RadarAnimationFrame> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext ?: context
        val current = _snapshot.value
        val now = System.currentTimeMillis()
        if (!forceRefresh && current.frames.isNotEmpty() && now - current.lastFetchedMs <= MANIFEST_TTL_MS) {
            return@withContext current.frames
        }

        if (BalasoreOfflineTileCacheManager.isNetworkUnstableOrOffline(appContext)) {
            _snapshot.value = current.copy(status = AnimatedRadarStatus.OFFLINE)
            return@withContext current.frames
        }

        _snapshot.value = current.copy(status = AnimatedRadarStatus.LOADING)

        return@withContext try {
            val request = Request.Builder()
                .url(MANIFEST_URL)
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    _snapshot.value = current.copy(
                        status = if (current.frames.isNotEmpty()) AnimatedRadarStatus.OFFLINE else AnimatedRadarStatus.ERROR
                    )
                    return@use current.frames
                }
                val rawBody = response.body?.string().orEmpty()
                val frames = parseManifest(rawBody)
                if (frames.isNotEmpty()) {
                    _snapshot.value = AnimatedRadarSnapshot(
                        status = AnimatedRadarStatus.LIVE,
                        frames = frames,
                        lastFetchedMs = System.currentTimeMillis(),
                        tilesLoadedCount = tilesLoadedCounter.get()
                    )
                    frames
                } else {
                    _snapshot.value = current.copy(status = AnimatedRadarStatus.ERROR)
                    current.frames
                }
            }
        } catch (_: Exception) {
            _snapshot.value = current.copy(
                status = if (current.frames.isNotEmpty()) AnimatedRadarStatus.OFFLINE else AnimatedRadarStatus.ERROR
            )
            current.frames
        }
    }

    private fun parseManifest(rawJson: String): List<RadarAnimationFrame> {
        if (rawJson.isBlank()) return emptyList()
        val root = JSONObject(rawJson)
        val host = root.optString("host", "https://tilecache.rainviewer.com").trimEnd('/')
        val radarObj = root.optJSONObject("radar") ?: return emptyList()
        val pastArray = radarObj.optJSONArray("past")
        val nowcastArray = radarObj.optJSONArray("nowcast")
        val timeFmt = SimpleDateFormat("h:mm a", Locale.US)

        val pastList = mutableListOf<Pair<Long, String>>()
        if (pastArray != null) {
            for (i in 0 until pastArray.length()) {
                val item = pastArray.optJSONObject(i) ?: continue
                val ts = item.optLong("time", 0L)
                val path = item.optString("path", "")
                if (ts > 0L && path.isNotBlank()) {
                    pastList.add(ts to path)
                }
            }
        }
        val trimmedPast = pastList.takeLast(MAX_PAST_FRAMES)
        val latestPastTs = trimmedPast.lastOrNull()?.first ?: (System.currentTimeMillis() / 1000L)

        val nowcastList = mutableListOf<Pair<Long, String>>()
        if (nowcastArray != null) {
            for (i in 0 until nowcastArray.length()) {
                val item = nowcastArray.optJSONObject(i) ?: continue
                val ts = item.optLong("time", 0L)
                val path = item.optString("path", "")
                if (ts > 0L && path.isNotBlank()) {
                    nowcastList.add(ts to path)
                }
            }
        }
        val trimmedNowcast = nowcastList.take(MAX_NOWCAST_FRAMES)

        val out = mutableListOf<RadarAnimationFrame>()
        trimmedPast.forEachIndexed { idx, (ts, path) ->
            val diffMins = ((ts - latestPastTs) / 60L).toInt()
            val rel = if (idx == trimmedPast.lastIndex) "NOW" else "${diffMins}m"
            out.add(
                RadarAnimationFrame(
                    id = "past_$ts",
                    host = host,
                    path = path,
                    timestampEpochSec = ts,
                    isNowcast = false,
                    timeLabel = timeFmt.format(Date(ts * 1000L)),
                    relativeLabel = rel
                )
            )
        }
        trimmedNowcast.forEach { (ts, path) ->
            val diffMins = ((ts - latestPastTs) / 60L).toInt().coerceAtLeast(1)
            out.add(
                RadarAnimationFrame(
                    id = "fc_$ts",
                    host = host,
                    path = path,
                    timestampEpochSec = ts,
                    isNowcast = true,
                    timeLabel = timeFmt.format(Date(ts * 1000L)),
                    relativeLabel = "+${diffMins}m"
                )
            )
        }
        return out
    }

    private fun cacheKey(frame: RadarAnimationFrame, zoom: Int, x: Int, y: Int): String =
        "${frame.id}_${zoom}_${x}_${y}"

    private fun diskFile(context: Context, key: String): File {
        val dir = File(context.applicationContext.cacheDir, CACHE_DIR_NAME)
        if (!dir.exists()) {
            runCatching { dir.mkdirs() }
        }
        return File(dir, "$key.png")
    }

    fun invalidateCache(context: Context) {
        memoryCache.evictAll()
        val dir = File(context.applicationContext.cacheDir, CACHE_DIR_NAME)
        if (dir.exists()) {
            dir.listFiles()?.forEach { runCatching { it.delete() } }
        }
    }

    fun getCachedTileBytes(
        context: Context,
        frame: RadarAnimationFrame,
        zoom: Int,
        x: Int,
        y: Int,
        allowStale: Boolean = false
    ): ByteArray? {
        val key = cacheKey(frame, zoom, x, y)
        val now = System.currentTimeMillis()
        val mem = memoryCache.get(key)
        if (mem != null && (allowStale || now - mem.fetchedAtMs <= TILE_TTL_MS)) {
            return mem.bytes
        }
        val file = diskFile(context, key)
        if (file.exists() && file.length() > 0L && (allowStale || now - file.lastModified() <= TILE_TTL_MS)) {
            val bytes = runCatching { file.readBytes() }.getOrNull()
            if (bytes != null && bytes.isNotEmpty()) {
                memoryCache.put(key, CachedTile(bytes, file.lastModified()))
                return bytes
            }
        }
        return null
    }

    fun fetchTileBytesSync(
        context: Context,
        frame: RadarAnimationFrame,
        zoom: Int,
        x: Int,
        y: Int,
        isOfflineOnly: Boolean = false
    ): ByteArray? {
        val appContext = context.applicationContext ?: context
        if (zoom !in 0..19) return null
        val maxTile = 1 shl zoom.coerceAtMost(20)
        val wrappedX = ((x % maxTile) + maxTile) % maxTile
        if (y !in 0 until maxTile) return null

        val cached = getCachedTileBytes(appContext, frame, zoom, wrappedX, y, allowStale = false)
        if (cached != null) return cached

        if (isOfflineOnly || BalasoreOfflineTileCacheManager.isNetworkUnstableOrOffline(appContext)) {
            return getCachedTileBytes(appContext, frame, zoom, wrappedX, y, allowStale = true)
        }

        val key = cacheKey(frame, zoom, wrappedX, y)
        return try {
            val request = Request.Builder()
                .url(frame.buildTileUrl(zoom, wrappedX, y))
                .header("Accept", "image/png")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@use getCachedTileBytes(appContext, frame, zoom, wrappedX, y, allowStale = true)
                }
                val bytes = response.body?.bytes()
                if (bytes != null && bytes.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    memoryCache.put(key, CachedTile(bytes, now))
                    runCatching {
                        val target = diskFile(appContext, key)
                        FileOutputStream(target).use { fos -> fos.write(bytes) }
                        target.setLastModified(now)
                    }
                    val count = tilesLoadedCounter.incrementAndGet()
                    _snapshot.value = _snapshot.value.copy(
                        status = AnimatedRadarStatus.LIVE,
                        tilesLoadedCount = count
                    )
                    bytes
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            getCachedTileBytes(appContext, frame, zoom, wrappedX, y, allowStale = true)
        }
    }

    fun prefetchTileAsync(
        context: Context,
        frame: RadarAnimationFrame,
        zoom: Int,
        x: Int,
        y: Int,
        isOfflineOnly: Boolean,
        onTileReady: () -> Unit
    ) {
        val key = cacheKey(frame, zoom, x, y)
        if (!inFlightTiles.add(key)) return
        ioScope.launch {
            try {
                val bytes = fetchTileBytesSync(
                    context = context,
                    frame = frame,
                    zoom = zoom,
                    x = x,
                    y = y,
                    isOfflineOnly = isOfflineOnly
                )
                if (bytes != null) {
                    launch(Dispatchers.Main) { onTileReady() }
                }
            } finally {
                inFlightTiles.remove(key)
            }
        }
    }

    fun createOsmTileSource(frame: RadarAnimationFrame?): OnlineTileSourceBase {
        val id = frame?.id ?: "empty"
        val host = frame?.host ?: "https://tilecache.rainviewer.com"
        return object : OnlineTileSourceBase(
            "RAINVIEWER_$id",
            0,
            19,
            TILE_SIZE_PX,
            ".png",
            arrayOf("$host/")
        ) {
            override fun getTileURLString(pMapTileIndex: Long): String {
                val f = frame ?: return ""
                return f.buildTileUrl(
                    MapTileIndex.getZoom(pMapTileIndex),
                    MapTileIndex.getX(pMapTileIndex),
                    MapTileIndex.getY(pMapTileIndex)
                )
            }
        }
    }
}

/**
 * Live Google Maps SDK [TileProvider] serving an animated RainViewer Doppler precipitation frame.
 */
class LiveAnimatedRadarGoogleTileProvider(
    private val context: Context,
    private val frame: RadarAnimationFrame,
    private val isOfflineOnly: Boolean = false
) : TileProvider {
    override fun getTile(x: Int, y: Int, zoom: Int): Tile {
        val bytes = AnimatedRadarFrameEngine.fetchTileBytesSync(
            context = context,
            frame = frame,
            zoom = zoom,
            x = x,
            y = y,
            isOfflineOnly = isOfflineOnly
        ) ?: return TileProvider.NO_TILE
        return Tile(256, 256, bytes)
    }
}

/**
 * Non-blocking OSMDroid [MapTileProviderBasic] serving live animated RainViewer Doppler frames.
 * Supports smooth in-place frame switching via [updateFrame] while reusing cached bitmaps.
 */
class AnimatedRadarOsmTileProvider(
    rawContext: Context,
    initialFrame: RadarAnimationFrame? = null,
    private val onTileLoaded: () -> Unit = {}
) : MapTileProviderBasic(
    rawContext.applicationContext ?: rawContext,
    AnimatedRadarFrameEngine.createOsmTileSource(initialFrame)
) {
    private val appContext: Context = rawContext.applicationContext ?: rawContext

    @Volatile
    var activeFrame: RadarAnimationFrame? = initialFrame
        private set

    @Volatile
    var isOfflineOnly: Boolean = false

    fun updateFrame(frame: RadarAnimationFrame?) {
        if (activeFrame?.id == frame?.id) return
        activeFrame = frame
        clearTileCache()
    }

    override fun getTileSource(): ITileSource =
        super.getTileSource() ?: AnimatedRadarFrameEngine.createOsmTileSource(activeFrame)

    override fun getMapTile(pMapTileIndex: Long): Drawable? {
        val frame = activeFrame ?: return null
        val zoom = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)

        val memDrawable = tileCache?.getMapTile(pMapTileIndex)
        if (memDrawable != null) return memDrawable

        val cachedBytes = AnimatedRadarFrameEngine.getCachedTileBytes(
            context = appContext,
            frame = frame,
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

        if (isOfflineOnly) return null

        AnimatedRadarFrameEngine.prefetchTileAsync(
            context = appContext,
            frame = frame,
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
 * Helper to mount or update a live animated RainViewer [TilesOverlay] on an OSMDroid [MapView]
 * beneath markers and pulsing radar rings.
 */
object AnimatedRadarOsmHelper {
    fun syncOverlayOnMap(
        mapView: MapView,
        existingOverlay: TilesOverlay?,
        isEnabled: Boolean,
        frame: RadarAnimationFrame?,
        opacity: Float,
        isOfflineOnly: Boolean,
        provider: AnimatedRadarOsmTileProvider
    ): TilesOverlay? {
        provider.isOfflineOnly = isOfflineOnly
        if (!isEnabled || frame == null) {
            if (existingOverlay != null) {
                mapView.overlays.remove(existingOverlay)
            }
            return null
        }
        val frameChanged = provider.activeFrame?.id != frame.id
        provider.updateFrame(frame)
        val overlay = existingOverlay ?: TilesOverlay(provider, mapView.context.applicationContext ?: mapView.context).apply {
            loadingBackgroundColor = Color.TRANSPARENT
            loadingLineColor = Color.TRANSPARENT
        }
        overlay.setColorFilter(OpenWeatherRadarTileEngine.buildOpacityColorFilter(opacity))
        if (!mapView.overlays.contains(overlay)) {
            mapView.overlays.add(0, overlay)
        }
        if (frameChanged) {
            mapView.invalidate()
        }
        return overlay
    }
}
