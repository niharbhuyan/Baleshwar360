package com.example.ui.features.map

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Streetview
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.CivicReportEntity
import com.example.data.local.HotspotEntity
import com.example.data.maps.BalasoreOfflineTileCacheManager
import com.example.data.maps.BalasoreOsmDarkStyleHelper
import com.example.data.maps.BalasoreOsmOfflineTileProvider
import com.example.data.model.AppLanguage
import com.example.ui.screens.CivicReportDetailCard
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.ScaleBarOverlay
import org.osmdroid.views.overlay.compass.CompassOverlay
import org.osmdroid.views.overlay.compass.InternalCompassOrientationProvider
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Represents either a single Civic Eye infrastructure pin or a spatial aggregate cluster
 * of overlapping reports when the tourism map is zoomed out.
 */
sealed class CivicEyeClusterNode {
    abstract val centroidLat: Double
    abstract val centroidLng: Double
    abstract val count: Int

    data class Single(
        val report: CivicReportEntity,
        val statusStyle: CivicPinStatusStyle,
        override val centroidLat: Double,
        override val centroidLng: Double
    ) : CivicEyeClusterNode() {
        override val count: Int = 1
    }

    data class Cluster(
        val clusterId: String,
        override val centroidLat: Double,
        override val centroidLng: Double,
        val reports: List<CivicReportEntity>,
        val pendingCount: Int,
        val inProgressCount: Int,
        val resolvedCount: Int,
        val minLat: Double,
        val maxLat: Double,
        val minLng: Double,
        val maxLng: Double
    ) : CivicEyeClusterNode() {
        override val count: Int = reports.size

        val dominantStatus: CivicPinStatusStyle
            get() = when {
                pendingCount >= inProgressCount && pendingCount >= resolvedCount -> CivicPinStatusStyle.PENDING
                inProgressCount >= resolvedCount -> CivicPinStatusStyle.IN_PROGRESS
                else -> CivicPinStatusStyle.RESOLVED
            }
    }
}

/**
 * Pure Kotlin zoom-aware spatial clustering engine for Civic Eye infrastructure markers.
 * Declutters overlapping markers in high-density town wards (e.g., OT Road, Station Square,
 * Motiganj, Cinema Chhak) when zoomed out and seamlessly expands them as the user zooms in.
 */
object CivicEyeMarkerClusterer {

    /** OSM zoom level at or above which all markers render individually without clustering. */
    const val OSM_EXPAND_ZOOM_THRESHOLD: Double = 13.5

    /** Vector map zoomScale at or above which all markers render individually without clustering. */
    const val VECTOR_EXPAND_ZOOM_THRESHOLD: Float = 1.75f

    /**
     * Computes a dynamic spatial clustering radius in geographic degrees based on OSM zoom level.
     * Lower zoom (zoomed out) -> larger radius -> tighter decluttering.
     */
    fun clusterRadiusDegreesForOsmZoom(zoomLevel: Double): Double {
        if (zoomLevel >= OSM_EXPAND_ZOOM_THRESHOLD) return 0.0
        // At zoom 11.0 => ~0.048 deg (~5.2 km); at zoom 12.0 => ~0.024 deg (~2.6 km); at zoom 13.0 => ~0.012 deg (~1.3 km)
        return (0.048 * 2.0.pow(11.0 - zoomLevel)).coerceIn(0.006, 0.22)
    }

    /**
     * Computes a dynamic spatial clustering radius in geographic degrees for the 2D vector map.
     */
    fun clusterRadiusDegreesForVectorZoom(zoomScale: Float): Double {
        if (zoomScale >= VECTOR_EXPAND_ZOOM_THRESHOLD) return 0.0
        val effectiveScale = zoomScale.coerceIn(0.75f, VECTOR_EXPAND_ZOOM_THRESHOLD)
        return (0.045 / effectiveScale).coerceIn(0.014, 0.08)
    }

    /**
     * Clusters [reports] using greedy centroid distance aggregation for an OSM zoom level.
     */
    fun clusterForOsmZoom(
        reports: List<CivicReportEntity>,
        zoomLevel: Double,
        clusteringEnabled: Boolean = true
    ): List<CivicEyeClusterNode> {
        val radiusDeg = if (clusteringEnabled) clusterRadiusDegreesForOsmZoom(zoomLevel) else 0.0
        return clusterReports(reports, radiusDeg)
    }

    /**
     * Clusters [reports] for the 2D offline vector map zoom scale.
     */
    fun clusterForVectorZoom(
        reports: List<CivicReportEntity>,
        zoomScale: Float,
        clusteringEnabled: Boolean = true
    ): List<CivicEyeClusterNode> {
        val radiusDeg = if (clusteringEnabled) clusterRadiusDegreesForVectorZoom(zoomScale) else 0.0
        return clusterReports(reports, radiusDeg)
    }

    /**
     * Core distance-based clustering algorithm returning [CivicEyeClusterNode.Single] and
     * [CivicEyeClusterNode.Cluster] nodes with accurate centroids, bounds, and status counts.
     */
    fun clusterReports(
        reports: List<CivicReportEntity>,
        radiusDegrees: Double
    ): List<CivicEyeClusterNode> {
        if (reports.isEmpty()) return emptyList()

        val validReports = reports.map { report ->
            Triple(report, report.latitude ?: 21.4934, report.longitude ?: 86.9135)
        }

        if (radiusDegrees <= 0.0 || validReports.size == 1) {
            return validReports.map { (report, lat, lng) ->
                CivicEyeClusterNode.Single(
                    report = report,
                    statusStyle = CivicPinStatusStyle.resolve(report.status),
                    centroidLat = lat,
                    centroidLng = lng
                )
            }
        }

        val assigned = BooleanArray(validReports.size)
        val result = mutableListOf<CivicEyeClusterNode>()

        for (i in validReports.indices) {
            if (assigned[i]) continue
            assigned[i] = true

            val (seedReport, seedLat, seedLng) = validReports[i]
            val members = mutableListOf(Triple(seedReport, seedLat, seedLng))
            var sumLat = seedLat
            var sumLng = seedLng

            for (j in i + 1 until validReports.size) {
                if (assigned[j]) continue
                val (_, candLat, candLng) = validReports[j]
                val curLat = sumLat / members.size
                val curLng = sumLng / members.size

                val cosLat = cos(Math.toRadians(curLat)).coerceAtLeast(0.2)
                val dLat = candLat - curLat
                val dLng = (candLng - curLng) * cosLat
                val distDeg = hypot(dLat, dLng)

                if (distDeg <= radiusDegrees) {
                    assigned[j] = true
                    members.add(validReports[j])
                    sumLat += candLat
                    sumLng += candLng
                }
            }

            if (members.size == 1) {
                result.add(
                    CivicEyeClusterNode.Single(
                        report = seedReport,
                        statusStyle = CivicPinStatusStyle.resolve(seedReport.status),
                        centroidLat = seedLat,
                        centroidLng = seedLng
                    )
                )
            } else {
                var pending = 0
                var inProgress = 0
                var resolved = 0
                var minLat = Double.MAX_VALUE
                var maxLat = -Double.MAX_VALUE
                var minLng = Double.MAX_VALUE
                var maxLng = -Double.MAX_VALUE

                for ((rep, lat, lng) in members) {
                    when (CivicPinStatusStyle.resolve(rep.status)) {
                        CivicPinStatusStyle.PENDING -> pending++
                        CivicPinStatusStyle.IN_PROGRESS -> inProgress++
                        CivicPinStatusStyle.RESOLVED -> resolved++
                    }
                    minLat = min(minLat, lat)
                    maxLat = max(maxLat, lat)
                    minLng = min(minLng, lng)
                    maxLng = max(maxLng, lng)
                }

                result.add(
                    CivicEyeClusterNode.Cluster(
                        clusterId = "cluster_${i}_${members.size}",
                        centroidLat = sumLat / members.size,
                        centroidLng = sumLng / members.size,
                        reports = members.map { it.first },
                        pendingCount = pending,
                        inProgressCount = inProgress,
                        resolvedCount = resolved,
                        minLat = minLat,
                        maxLat = maxLat,
                        minLng = minLng,
                        maxLng = maxLng
                    )
                )
            }
        }

        return result
    }
}

/**
 * Custom Canvas renderer for OSMDroid Civic Eye cluster markers displaying the aggregate count
 * surrounded by a proportional color-coded status arc ring (Pending / In-Progress / Resolved).
 */
object BalasoreCivicClusterIconFactory {

    private val iconCache = LruCache<String, Bitmap>(32)

    fun createClusterDrawable(
        context: Context,
        cluster: CivicEyeClusterNode.Cluster
    ): BitmapDrawable {
        val density = context.resources.displayMetrics.density.coerceIn(1.5f, 4.0f)
        val cacheKey = "cl_${cluster.count}_${cluster.pendingCount}_${cluster.inProgressCount}_${cluster.resolvedCount}_${density.toInt()}"
        val bitmap = iconCache.get(cacheKey) ?: renderClusterBitmap(
            cluster = cluster,
            density = density
        ).also { iconCache.put(cacheKey, it) }
        return BitmapDrawable(context.resources, bitmap)
    }

    private fun renderClusterBitmap(
        cluster: CivicEyeClusterNode.Cluster,
        density: Float
    ): Bitmap {
        val sizeScale = when {
            cluster.count >= 10 -> 1.18f
            cluster.count >= 5 -> 1.08f
            else -> 1.0f
        }
        val sizePx = (52f * density * sizeScale).toInt().coerceAtLeast(72)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val outerR = sizePx * 0.44f
        val ringStroke = 5.2f * density

        // Soft outer translucent halo
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.argb(
                64,
                AndroidColor.red(cluster.dominantStatus.haloColor),
                AndroidColor.green(cluster.dominantStatus.haloColor),
                AndroidColor.blue(cluster.dominantStatus.haloColor)
            )
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, outerR * 1.12f, haloPaint)

        // Dark slate center fill for crisp high-contrast aggregate count
        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.rgb(15, 23, 42)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, outerR - ringStroke * 0.45f, corePaint)

        // Proportional status arc ring (Pending = Amber, In-Progress = Cobalt, Resolved = Emerald)
        val arcBounds = RectF(
            cx - outerR + ringStroke / 2f,
            cy - outerR + ringStroke / 2f,
            cx + outerR - ringStroke / 2f,
            cy + outerR - ringStroke / 2f
        )
        val total = cluster.count.coerceAtLeast(1).toFloat()
        var startAngle = -90f
        val segments = listOf(
            cluster.pendingCount to CivicPinStatusStyle.PENDING.primaryColor,
            cluster.inProgressCount to CivicPinStatusStyle.IN_PROGRESS.primaryColor,
            cluster.resolvedCount to CivicPinStatusStyle.RESOLVED.primaryColor
        )
        for ((segCount, segColor) in segments) {
            if (segCount <= 0) continue
            val sweep = (segCount / total) * 360f
            val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = segColor
                style = Paint.Style.STROKE
                strokeWidth = ringStroke
                strokeCap = Paint.Cap.BUTT
            }
            canvas.drawArc(arcBounds, startAngle, sweep, false, arcPaint)
            startAngle += sweep
        }

        // Crisp white separator ring inside arc
        val innerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * density
        }
        canvas.drawCircle(cx, cy, outerR - ringStroke, innerBorder)

        // Aggregate count text
        val countText = if (cluster.count > 99) "99+" else cluster.count.toString()
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            textAlign = Paint.Align.CENTER
            textSize = (if (countText.length >= 3) 13.5f else 16f) * density
            isFakeBoldText = true
        }
        val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(countText, cx, textY, textPaint)

        return bitmap
    }
}

/**
 * Adds zoom-aware clustered Civic Eye markers onto an existing OSMDroid [MapView].
 * Single pins use [BalasoreCivicPinIconFactory] custom status markers; dense overlapping pins
 * collapse into [BalasoreCivicClusterIconFactory] aggregate count markers that zoom to expand on tap.
 */
fun applyOsmCivicEyeClusteredOverlays(
    mapView: MapView,
    context: Context,
    reports: List<CivicReportEntity>,
    zoomLevel: Double,
    language: AppLanguage,
    selectedReportId: String?,
    clusteringEnabled: Boolean = true,
    onSingleReportTapped: (CivicReportEntity) -> Unit,
    onClusterTapped: (CivicEyeClusterNode.Cluster) -> Unit = { cluster ->
        val latSpan = (cluster.maxLat - cluster.minLat).coerceAtLeast(0.012)
        val lngSpan = (cluster.maxLng - cluster.minLng).coerceAtLeast(0.012)
        val box = BoundingBox(
            cluster.maxLat + latSpan * 0.45,
            cluster.maxLng + lngSpan * 0.45,
            cluster.minLat - latSpan * 0.45,
            cluster.minLng - lngSpan * 0.45
        )
        mapView.zoomToBoundingBox(box, true, 96)
        if (mapView.zoomLevelDouble < CivicEyeMarkerClusterer.OSM_EXPAND_ZOOM_THRESHOLD) {
            mapView.controller.setZoom(CivicEyeMarkerClusterer.OSM_EXPAND_ZOOM_THRESHOLD + 0.4)
            mapView.controller.animateTo(GeoPoint(cluster.centroidLat, cluster.centroidLng))
        }
    }
): List<CivicEyeClusterNode> {
    val nodes = CivicEyeMarkerClusterer.clusterForOsmZoom(
        reports = reports,
        zoomLevel = zoomLevel,
        clusteringEnabled = clusteringEnabled
    )

    nodes.forEach { node ->
        when (node) {
            is CivicEyeClusterNode.Single -> {
                val marker = buildCivicEyeOverlayMarker(
                    mapView = mapView,
                    context = context,
                    report = node.report,
                    language = language,
                    isSelected = node.report.id == selectedReportId,
                    onMarkerTapped = onSingleReportTapped
                )
                mapView.overlays.add(marker)
            }
            is CivicEyeClusterNode.Cluster -> {
                val clusterMarker = Marker(mapView).apply {
                    id = node.clusterId
                    position = GeoPoint(node.centroidLat, node.centroidLng)
                    title = if (language == AppLanguage.ODIA) {
                        "${node.count} ସିଭିକ୍ ଆଇ ଅଭିଯୋଗ (ଜୁମ୍ କରି ଦେଖନ୍ତୁ)"
                    } else {
                        "${node.count} Civic Eye Reports (Tap to expand)"
                    }
                    snippet = "Pending: ${node.pendingCount} • In-Progress: ${node.inProgressCount} • Resolved: ${node.resolvedCount}"
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = BalasoreCivicClusterIconFactory.createClusterDrawable(context, node)
                    setOnMarkerClickListener { _, _ ->
                        onClusterTapped(node)
                        true
                    }
                }
                mapView.overlays.add(clusterMarker)
            }
        }
    }

    return nodes
}

/**
 * Dedicated reusable OpenStreetMap (OSM) Tourism & Civic Eye Overlay Component.
 *
 * Overlays custom status pins for Pending, In-Progress, and Resolved infrastructure reports
 * directly on top of the Baleshwar OSMDroid tourism map, with independent multi-select status
 * toggles, automatic zoom-out marker clustering for high-density areas, and tap-to-inspect
 * report cards.
 */
@Composable
fun OsmCivicEyeOverlayComponent(
    tourismHotspots: List<HotspotEntity> = emptyList(),
    externalCivicReports: List<CivicReportEntity> = emptyList(),
    language: AppLanguage = AppLanguage.ENGLISH,
    initialZoom: Double = 11.4,
    isDarkMapStyle: Boolean = false,
    onHotspotSelected: ((HotspotEntity) -> Unit)? = null,
    onAdvanceReportStatus: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isOdia = language == AppLanguage.ODIA

    remember {
        BalasoreOfflineTileCacheManager.configureOsmDroidForUnstableNetwork(context)
    }
    val tileProvider = remember { BalasoreOsmOfflineTileProvider(context.applicationContext ?: context) }

    val (resolvedReports, handleAdvanceStatus) = rememberRoomCivicReportsState(
        externalReports = externalCivicReports,
        externalOnAdvanceStatus = onAdvanceReportStatus
    )

    var filterState by remember { mutableStateOf(CivicEyeMapFilterState()) }
    var clusteringEnabled by remember { mutableStateOf(true) }
    var showHeatmapLayer by remember { mutableStateOf(false) }
    var streetViewMode by remember { mutableStateOf(false) }
    var currentZoom by remember { mutableDoubleStateOf(initialZoom) }
    var viewportBounds by remember { mutableStateOf<CivicMapViewportBounds?>(null) }
    var selectedReport by remember { mutableStateOf<CivicReportEntity?>(null) }
    var mapViewInstance by remember { mutableStateOf<MapView?>(null) }
    val heatmapOverlay = remember { CivicEyeOsmHeatmapOverlay() }

    val statusCounts = remember(resolvedReports, filterState.categoryFilter) {
        filterState.computeStatusCounts(resolvedReports)
    }
    val visibleReports = remember(resolvedReports, filterState) {
        filterState.filterReports(resolvedReports)
    }
    val viewportStatusCounts = remember(visibleReports, viewportBounds) {
        CivicViewportLegendCalculator.countVisibleReports(
            reports = visibleReports,
            viewport = viewportBounds
        )
    }
    val heatCells = remember(visibleReports) {
        CivicEyeHeatmapEngine.computeDensityCellsForReports(visibleReports)
    }
    val hotspotZoneCount = remember(heatCells) {
        heatCells.count { it.band == CivicHeatBand.HOTSPOT || it.band == CivicHeatBand.HIGH }
    }
    val clusterNodes = remember(visibleReports, currentZoom, clusteringEnabled) {
        CivicEyeMarkerClusterer.clusterForOsmZoom(
            reports = visibleReports,
            zoomLevel = currentZoom,
            clusteringEnabled = clusteringEnabled
        )
    }
    val activeClusterCount = remember(clusterNodes) {
        clusterNodes.count { it is CivicEyeClusterNode.Cluster }
    }

    LaunchedEffect(resolvedReports) {
        selectedReport?.let { cur ->
            selectedReport = resolvedReports.find { it.id == cur.id }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapViewInstance?.onResume()
                Lifecycle.Event.ON_PAUSE -> mapViewInstance?.onPause()
                Lifecycle.Event.ON_DESTROY -> mapViewInstance?.onDetach()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching {
                mapViewInstance?.onPause()
                mapViewInstance?.onDetach()
                tileProvider.detach()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(20.dp))
            .testTag("osm_civic_eye_overlay_component")
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .testTag("osm_civic_eye_map_canvas"),
            factory = { ctx ->
                MapView(ctx, tileProvider).apply {
                    mapViewInstance = this
                    setTileSource(tileProvider.tileSource)
                    setMultiTouchControls(true)
                    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                    BalasoreOsmDarkStyleHelper.applyMapColorStyle(this, isDarkMapStyle)

                    controller.setZoom(initialZoom)
                    controller.setCenter(GeoPoint(21.4934, 86.9335))

                    val compassOverlay = CompassOverlay(ctx, InternalCompassOrientationProvider(ctx), this)
                    compassOverlay.enableCompass()
                    overlays.add(compassOverlay)

                    val scaleBarOverlay = ScaleBarOverlay(this)
                    scaleBarOverlay.setCentred(true)
                    overlays.add(scaleBarOverlay)

                    addMapListener(object : MapListener {
                        override fun onScroll(event: ScrollEvent?): Boolean {
                            CivicMapViewportBounds.fromOsmBoundingBox(boundingBox)?.let {
                                viewportBounds = it
                            }
                            return false
                        }

                        override fun onZoom(event: ZoomEvent?): Boolean {
                            val z = event?.zoomLevel ?: zoomLevelDouble
                            if (kotlin.math.abs(z - currentZoom) >= 0.15) {
                                currentZoom = z
                            }
                            CivicMapViewportBounds.fromOsmBoundingBox(boundingBox)?.let {
                                viewportBounds = it
                            }
                            return false
                        }
                    })

                    post {
                        CivicMapViewportBounds.fromOsmBoundingBox(boundingBox)?.let {
                            viewportBounds = it
                        }
                    }
                }
            },
            update = { mapView ->
                BalasoreOsmDarkStyleHelper.applyMapColorStyle(mapView, isDarkMapStyle)
                val staticOverlays = mapView.overlays.filter { it !is Marker && it !is CivicEyeOsmHeatmapOverlay }
                mapView.overlays.clear()
                mapView.overlays.addAll(staticOverlays)

                heatmapOverlay.heatCells = heatCells
                heatmapOverlay.isHeatmapEnabled = showHeatmapLayer && filterState.layerEnabled
                mapView.overlays.add(heatmapOverlay)

                // Overlay tourism hotspots first
                tourismHotspots.forEach { spot ->
                    val spotMarker = buildTourismHotspotMarker(
                        mapView = mapView,
                        context = context,
                        hotspot = spot,
                        language = language,
                        isSelected = false,
                        onMarkerTapped = { tapped ->
                            selectedReport = null
                            onHotspotSelected?.invoke(tapped)
                        },
                        onViewDetails = { tapped -> onHotspotSelected?.invoke(tapped) },
                        onNavigate = { tapped ->
                            TourismMapDirectionsHelper.launchDirections(
                                context = context,
                                spotName = tapped.name,
                                destLat = tapped.latitude,
                                destLng = tapped.longitude
                            )
                        }
                    )
                    mapView.overlays.add(spotMarker)
                }

                // Overlay custom Civic Eye status pins + aggregate clusters
                if (filterState.layerEnabled) {
                    applyOsmCivicEyeClusteredOverlays(
                        mapView = mapView,
                        context = context,
                        reports = visibleReports,
                        zoomLevel = currentZoom,
                        language = language,
                        selectedReportId = selectedReport?.id,
                        clusteringEnabled = clusteringEnabled,
                        onSingleReportTapped = { tapped ->
                            selectedReport = tapped
                        }
                    )
                }

                mapView.invalidate()
            }
        )

        // Top Floating Civic Eye Overlay Status Toggle & Clustering Bar
        Surface(
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 4.dp,
            shadowElevation = 4.dp,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(10.dp)
                .testTag("osm_civic_overlay_controls")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = "OSM Civic Eye Overlay",
                            tint = Color(0xFF0284C7),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isOdia) {
                                "OSM ସିଭିକ୍ ଆଇ ଓଭରଲେ (${visibleReports.size})"
                            } else {
                                "OSM Civic Eye Overlay (${visibleReports.size} pins)"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Street View, Heatmap & Clustering Toggle Chips
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val streetViewTarget = selectedReport ?: visibleReports.firstOrNull()
                        FilterChip(
                            selected = streetViewMode,
                            onClick = {
                                if (streetViewTarget != null) {
                                    if (selectedReport == null) selectedReport = streetViewTarget
                                    streetViewMode = !streetViewMode
                                }
                            },
                            enabled = streetViewTarget != null,
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .testTag("osm_civic_streetview_toggle"),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Streetview,
                                    contentDescription = "Toggle Google Maps Street View for selected road defect",
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (streetViewMode) "Street ON" else "Street View",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF7C3AED),
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color(0xFFE9D5FF)
                            )
                        )
                        FilterChip(
                            selected = showHeatmapLayer,
                            onClick = { showHeatmapLayer = !showHeatmapLayer },
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .testTag("osm_civic_heatmap_toggle"),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Whatshot,
                                    contentDescription = "Toggle Density Heatmap Layer",
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (showHeatmapLayer) "Heat ON" else "Heatmap",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFFDC2626),
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color(0xFFFDE68A)
                            )
                        )
                        FilterChip(
                            selected = clusteringEnabled,
                            onClick = { clusteringEnabled = !clusteringEnabled },
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .testTag("osm_civic_cluster_toggle"),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Hub,
                                    contentDescription = "Toggle Marker Clustering",
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (clusteringEnabled && activeClusterCount > 0) {
                                        "Clusters ($activeClusterCount)"
                                    } else if (clusteringEnabled) {
                                        "Cluster Auto"
                                    } else {
                                        "All Pins"
                                    },
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF0F172A),
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color(0xFF38BDF8)
                            )
                        )
                    }
                }

                // Multi-select Pending / In-Progress / Resolved Toggle Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OsmStatusCustomPinChip(
                        label = if (isOdia) "ବକେୟା (${statusCounts.pendingCount})" else "Pending (${statusCounts.pendingCount})",
                        selected = filterState.showPending,
                        activeColor = Color(0xFFD97706),
                        tintColor = Color(0xFFFFFBEB),
                        icon = Icons.Default.Schedule,
                        contentDesc = "Toggle Pending infrastructure markers",
                        tag = "osm_overlay_toggle_pending",
                        onClick = { filterState = filterState.togglePending() }
                    )
                    OsmStatusCustomPinChip(
                        label = if (isOdia) "କାର୍ଯ୍ୟ ଚାଲିଛି (${statusCounts.inProgressCount})" else "In-Progress (${statusCounts.inProgressCount})",
                        selected = filterState.showInProgress,
                        activeColor = Color(0xFF0284C7),
                        tintColor = Color(0xFFE0F2FE),
                        icon = Icons.Default.Engineering,
                        contentDesc = "Toggle In-Progress infrastructure markers",
                        tag = "osm_overlay_toggle_in_progress",
                        onClick = { filterState = filterState.toggleInProgress() }
                    )
                    OsmStatusCustomPinChip(
                        label = if (isOdia) "ସମାଧାନ (${statusCounts.resolvedCount})" else "Resolved (${statusCounts.resolvedCount})",
                        selected = filterState.showResolved,
                        activeColor = Color(0xFF15803D),
                        tintColor = Color(0xFFECFDF5),
                        icon = Icons.Default.CheckCircle,
                        contentDesc = "Toggle Resolved infrastructure markers",
                        tag = "osm_overlay_toggle_resolved",
                        onClick = { filterState = filterState.toggleResolved() }
                    )
                }
            }
        }

        // Floating Zoom Controls
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .size(48.dp)
                    .clickable {
                        mapViewInstance?.controller?.zoomIn()
                        currentZoom = (currentZoom + 1.0).coerceAtMost(18.0)
                    }
                    .testTag("osm_overlay_zoom_in")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in OSM map")
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .size(48.dp)
                    .clickable {
                        mapViewInstance?.controller?.zoomOut()
                        currentZoom = (currentZoom - 1.0).coerceAtLeast(8.0)
                    }
                    .testTag("osm_overlay_zoom_out")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out OSM map")
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .size(48.dp)
                    .clickable {
                        mapViewInstance?.controller?.setZoom(initialZoom)
                        mapViewInstance?.controller?.animateTo(GeoPoint(21.4934, 86.9335))
                        currentZoom = initialZoom
                    }
                    .testTag("osm_overlay_recenter")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.MyLocation, contentDescription = "Recenter on Baleshwar", tint = Color(0xFF0284C7))
                }
            }
        }

        // Floating Collapsible Viewport Status Legend (+ optional Heatmap Legend) when no report card is open
        AnimatedVisibility(
            visible = selectedReport == null && filterState.layerEnabled && visibleReports.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, end = 68.dp, bottom = 12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CivicEyeFloatingViewportLegend(
                    counts = viewportStatusCounts,
                    language = language,
                    onSelectStatus = { statusKey ->
                        filterState = when (statusKey) {
                            "PENDING" -> filterState.togglePending()
                            "IN_PROGRESS" -> filterState.toggleInProgress()
                            "RESOLVED" -> filterState.toggleResolved()
                            else -> filterState
                        }
                    }
                )
                if (showHeatmapLayer) {
                    CivicHeatmapLegendPill(
                        hotspotCount = hotspotZoneCount,
                        totalReports = visibleReports.size,
                        language = language
                    )
                }
            }
        }

        // Selected Civic Eye Report Detail Card
        AnimatedVisibility(
            visible = selectedReport != null && !streetViewMode,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            selectedReport?.let { report ->
                CivicReportDetailCard(
                    report = report,
                    language = language,
                    onAdvanceStatus = handleAdvanceStatus,
                    onNavigate = { lat, lng, name ->
                        val geoUri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(name)})")
                        val mapIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
                            setPackage("com.google.android.apps.maps")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching {
                            context.startActivity(mapIntent)
                        }.recoverCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com/?q=$lat,$lng"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    onDismiss = { selectedReport = null }
                )
            }
        }

        // Embedded Google Maps Street View API Overlay for the selected road defect marker
        val activeStreetViewReport = selectedReport ?: visibleReports.firstOrNull()
        AnimatedVisibility(
            visible = streetViewMode && activeStreetViewReport != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            activeStreetViewReport?.let { targetReport ->
                CivicDefectStreetViewOverlay(
                    selectedReport = targetReport,
                    allReports = visibleReports.ifEmpty { resolvedReports },
                    language = language,
                    onSelectReport = { picked -> selectedReport = picked },
                    onExitStreetView = { streetViewMode = false }
                )
            }
        }
    }
}

@Composable
private fun OsmStatusCustomPinChip(
    label: String,
    selected: Boolean,
    activeColor: Color,
    tintColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDesc: String,
    tag: String,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .semantics { contentDescription = contentDesc }
            .testTag(tag),
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else activeColor,
                modifier = Modifier.size(16.dp)
            )
        },
        label = {
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = activeColor,
            selectedLabelColor = Color.White,
            containerColor = tintColor,
            labelColor = activeColor
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = activeColor.copy(alpha = 0.45f),
            selectedBorderColor = activeColor
        ),
        shape = RoundedCornerShape(12.dp)
    )
}
