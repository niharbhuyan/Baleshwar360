package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import com.example.data.maps.BalasoreMapsApiKeyManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.AppLanguage
import com.example.data.model.BalasoreTransitDataSource
import com.example.data.model.BusRouteOverlay
import com.example.data.model.RailwayStationNode
import com.example.data.model.TrainStatusMarker
import com.example.ui.components.BALASORE_TOURIST_LOCATIONS
import com.example.ui.components.BALASORE_TRANSIT_ORIGINS
import com.example.ui.components.TouristLocationItem
import com.example.ui.components.calculateHaversineDistanceKm
import com.example.ui.theme.AmberGold
import com.example.ui.theme.BentoSlate100
import com.example.ui.theme.BentoSlate200
import com.example.ui.theme.BentoSlate600
import com.example.ui.theme.BentoSlate700
import com.example.ui.theme.BentoSlate800
import com.example.ui.theme.BentoSlate900
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.OceanBlue
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.Polyline
import com.google.android.gms.maps.model.PolylineOptions
import com.google.android.gms.maps.model.TileOverlayOptions
import com.example.BuildConfig
import com.example.data.local.CivicReportEntity
import com.example.ui.components.BalasoreDistrictVectorMap
import com.example.data.maps.BalasoreOfflineTileProvider
import com.example.data.maps.OpenWeatherRadarLayer
import com.example.data.maps.OpenWeatherRadarTileEngine
import com.example.ui.components.PrecipitationRadarOverlayCard
import com.example.ui.features.map.BalasoreHotspotMediaResolver
import com.example.ui.features.map.CivicEyeMapFilterState
import com.example.ui.features.map.CivicEyeStatusFilterBar
import com.example.ui.features.map.rememberRoomCivicReportsState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale

/**
 * Dedicated Full-Featured Tourism Hotspots Sheet & Interactive Transit Map Explorer.
 *
 * Integrates:
 *  - Google Maps API MapView with markers for all Balasore tourist locations, temples, and landmarks
 *  - Interactive local bus route overlays (Mo Bus 101, 102, 103, OSRTC) with clickable polylines for schedules
 *  - Live train status markers and railway corridor overlay along the Howrah-Bhubaneswar line
 *  - Dynamic category & layer filter chips
 *  - Direct turn-by-turn Google Maps navigation intents
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TourismHotspotsSheet(
    language: AppLanguage = AppLanguage.ENGLISH,
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Active Map Mode: "ALL_OVERLAYS", "BUS_ROUTES", "TRAIN_STATUS", "HOTSPOTS"
    var activeMode by remember { mutableStateOf("ALL_OVERLAYS") }

    // Sub-category filter for Hotspots: "ALL", "TEMPLE", "BEACH", "LANDMARK", "NATURE"
    var selectedCategoryFilter by remember { mutableStateOf("ALL") }

    // Origin selector for live distance calculations
    var selectedOrigin by remember { mutableStateOf(BALASORE_TRANSIT_ORIGINS.first()) }

    var googleMapInstance by remember { mutableStateOf<GoogleMap?>(null) }
    var currentMapType by remember { mutableIntStateOf(GoogleMap.MAP_TYPE_NORMAL) }

    // Live OpenWeatherMap Precipitation Radar Tile Layer State
    var showPrecipitationRadar by remember { mutableStateOf(false) }
    var selectedRadarLayer by remember { mutableStateOf(OpenWeatherRadarLayer.PRECIPITATION) }
    var radarOpacity by remember { mutableFloatStateOf(0.75f) }
    var radarRefreshNonce by remember { mutableIntStateOf(0) }
    val radarSnapshot by OpenWeatherRadarTileEngine.snapshot.collectAsStateWithLifecycle()
    val isOwmKeyConfigured = remember(context) { OpenWeatherRadarTileEngine.isApiKeyConfigured(context) }
    val radarTileProvider = remember(context, selectedRadarLayer, radarRefreshNonce) {
        OpenWeatherRadarTileEngine.buildGoogleTileProvider(
            context = context.applicationContext ?: context,
            layer = selectedRadarLayer
        )
    }

    // Selections
    var selectedBusRoute by remember { mutableStateOf<BusRouteOverlay?>(null) }
    var selectedTrain by remember { mutableStateOf<TrainStatusMarker?>(null) }
    var selectedStation by remember { mutableStateOf<RailwayStationNode?>(null) }
    var selectedCivicReport by remember { mutableStateOf<CivicReportEntity?>(null) }
    var selectedHotspot by remember {
        mutableStateOf<TouristLocationItem?>(BALASORE_TOURIST_LOCATIONS.firstOrNull())
    }

    // Civic Eye Infrastructure Issues Layer (backed by Room with Pending / In-Progress / Resolved toggles)
    val (allCivicReports, handleAdvanceCivicStatus) = rememberRoomCivicReportsState()
    var civicFilterState by remember { mutableStateOf(CivicEyeMapFilterState()) }
    val civicStatusCounts = remember(allCivicReports, civicFilterState.categoryFilter) {
        civicFilterState.computeStatusCounts(allCivicReports)
    }
    val filteredCivicReports = remember(allCivicReports, civicFilterState) {
        civicFilterState.filterReports(allCivicReports, ignoreLayerToggle = true)
    }
    val isCivicEyeVisibleOnMap = civicFilterState.layerEnabled || activeMode == "CIVIC_EYE"

    LaunchedEffect(allCivicReports) {
        selectedCivicReport?.let { current ->
            selectedCivicReport = allCivicReports.find { it.id == current.id }
        }
    }

    var showBusTimetableDialog by remember { mutableStateOf<BusRouteOverlay?>(null) }

    val hotspotMarkersMap = remember { mutableMapOf<String, Marker>() }
    val civicReportMarkersMap = remember { mutableMapOf<String, Marker>() }
    val busStopMarkersMap = remember { mutableMapOf<String, Marker>() }
    val trainMarkersMap = remember { mutableMapOf<String, Marker>() }
    val stationMarkersMap = remember { mutableMapOf<String, Marker>() }
    val busPolylinesMap = remember { mutableMapOf<String, Polyline>() }
    var railPolylineInstance by remember { mutableStateOf<Polyline?>(null) }

    // Filtered list of locations
    val filteredHotspots = remember(selectedCategoryFilter) {
        if (selectedCategoryFilter == "ALL") {
            BALASORE_TOURIST_LOCATIONS
        } else {
            BALASORE_TOURIST_LOCATIONS.filter { it.categoryGroup == selectedCategoryFilter }
        }
    }

    // Default center coordinates: Balasore District (21.4934° N, 86.9135° E)
    val defaultCenter = LatLng(21.4934, 86.9135)

    // Map Engine configuration: Default to 100% offline vector map
    val autoResolvedMapsKey = remember {
        BalasoreMapsApiKeyManager.autoPopulateMapsApiKey(context)
    }
    val isMapsKeyConfigured = remember(autoResolvedMapsKey) {
        autoResolvedMapsKey.isNotBlank() || BuildConfig.MAPS_API_KEY.isNotBlank()
    }
    var useVectorEngine by remember { mutableStateOf(true) }

    // Lazy MapView instance: Only created if user explicitly selects Google Maps and key is configured
    val mapView = remember(useVectorEngine) {
        if (!useVectorEngine && isMapsKeyConfigured) {
            MapView(context).apply {
                onCreate(Bundle())
            }
        } else {
            null
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            mapView?.let { mv ->
                when (event) {
                    Lifecycle.Event.ON_START -> mv.onStart()
                    Lifecycle.Event.ON_RESUME -> mv.onResume()
                    Lifecycle.Event.ON_PAUSE -> mv.onPause()
                    Lifecycle.Event.ON_STOP -> mv.onStop()
                    Lifecycle.Event.ON_DESTROY -> mv.onDestroy()
                    else -> {}
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            try {
                mapView?.onDestroy()
            } catch (_: Exception) {}
        }
    }

    fun syncMapOverlays(map: GoogleMap) {
        map.clear()
        hotspotMarkersMap.clear()
        civicReportMarkersMap.clear()
        busStopMarkersMap.clear()
        trainMarkersMap.clear()
        stationMarkersMap.clear()
        busPolylinesMap.clear()
        railPolylineInstance = null

        val showHotspots = activeMode == "ALL_OVERLAYS" || activeMode == "HOTSPOTS"
        val showBusRoutes = activeMode == "ALL_OVERLAYS" || activeMode == "BUS_ROUTES"
        val showTrains = activeMode == "ALL_OVERLAYS" || activeMode == "TRAIN_STATUS"
        val showCivicReports = isCivicEyeVisibleOnMap

        // 0. Base raster tile overlay for seamless rendering without server authorization dependence
        try {
            map.addTileOverlay(
                TileOverlayOptions()
                    .tileProvider(BalasoreOfflineTileProvider(context))
                    .zIndex(1f)
            )
        } catch (_: Exception) {}

        // 0b. Live OpenWeatherMap Precipitation / Weather Radar Tile Overlay
        if (showPrecipitationRadar) {
            try {
                map.addTileOverlay(
                    TileOverlayOptions()
                        .tileProvider(radarTileProvider)
                        .transparency((1.0f - radarOpacity).coerceIn(0f, 0.9f))
                        .zIndex(2f)
                )
            } catch (_: Exception) {}
        }

        // 1. Railway corridor & live train markers
        if (showTrains) {
            val railOptions = PolylineOptions()
                .addAll(BalasoreTransitDataSource.BALASORE_RAIL_CORRIDOR_POINTS)
                .color(0xFF475569.toInt())
                .width(9f)
                .zIndex(4f)
                .clickable(true)

            railPolylineInstance = map.addPolyline(railOptions)

            BalasoreTransitDataSource.BALASORE_RAILWAY_STATIONS.forEach { stn ->
                val marker = map.addMarker(
                    MarkerOptions()
                        .position(LatLng(stn.lat, stn.lng))
                        .title("${stn.nameEn} (${stn.stationCode})")
                        .snippet("${stn.platformsCount} Platforms • ${stn.upcomingTrainsCount} Trains")
                        .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
                )
                if (marker != null) stationMarkersMap[stn.id] = marker
            }

            BalasoreTransitDataSource.LIVE_TRAIN_STATUSES.forEach { train ->
                val marker = map.addMarker(
                    MarkerOptions()
                        .position(LatLng(train.currentLat, train.currentLng))
                        .title("🚆 ${train.trainNumber} ${train.trainNameEn}")
                        .snippet("${train.statusText} • Speed: ${train.speedKmh} km/h")
                        .icon(
                            BitmapDescriptorFactory.defaultMarker(
                                if (train.statusType == "DELAYED") BitmapDescriptorFactory.HUE_YELLOW
                                else BitmapDescriptorFactory.HUE_ROSE
                            )
                        )
                )
                if (marker != null) trainMarkersMap[train.id] = marker
            }
        }

        // 2. Bus Routes Polylines & Stops
        if (showBusRoutes) {
            BalasoreTransitDataSource.BALASORE_BUS_ROUTES.forEach { route ->
                val isSelected = selectedBusRoute?.id == route.id
                val polylineOptions = PolylineOptions()
                    .addAll(route.pathPoints)
                    .color(if (isSelected) 0xFF0284C7.toInt() else route.colorArgb)
                    .width(if (isSelected) 14f else 8f)
                    .zIndex(if (isSelected) 12f else 6f)
                    .clickable(true)

                val polyline = map.addPolyline(polylineOptions)
                busPolylinesMap[route.id] = polyline

                if (isSelected || activeMode == "BUS_ROUTES") {
                    route.stops.filter { it.isTransferHub || isSelected }.forEach { stop ->
                        val stopMarker = map.addMarker(
                            MarkerOptions()
                                .position(LatLng(stop.lat, stop.lng))
                                .title("🚏 ${stop.nameEn} (${route.routeNumber})")
                                .snippet("+${stop.scheduledDepartureOffsetMins}m from origin • ${stop.landmarkInfo}")
                                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_CYAN))
                        )
                        if (stopMarker != null) busStopMarkersMap[stop.id] = stopMarker
                    }
                }
            }
        }

        // 3. Tourism Hotspots
        if (showHotspots) {
            filteredHotspots.forEach { spot ->
                val markerHue = when (spot.categoryGroup) {
                    "TEMPLE" -> BitmapDescriptorFactory.HUE_ORANGE
                    "BEACH" -> BitmapDescriptorFactory.HUE_AZURE
                    "PICNIC" -> BitmapDescriptorFactory.HUE_GREEN
                    "LANDMARK" -> BitmapDescriptorFactory.HUE_VIOLET
                    "NATURE" -> BitmapDescriptorFactory.HUE_GREEN
                    else -> BitmapDescriptorFactory.HUE_RED
                }

                val marker = map.addMarker(
                    MarkerOptions()
                        .position(LatLng(spot.latitude, spot.longitude))
                        .title(if (language == AppLanguage.ODIA) spot.nameOr else spot.nameEn)
                        .snippet("${spot.categoryEn} • ${spot.nearestTransitStop}")
                        .icon(BitmapDescriptorFactory.defaultMarker(markerHue))
                )
                if (marker != null) hotspotMarkersMap[spot.id] = marker
            }
        }

        // 4. Civic Eye Infrastructure Reports (Pending / In-Progress / Resolved)
        if (showCivicReports) {
            filteredCivicReports.forEach { report ->
                val bucket = CivicEyeMapFilterState.bucketForStatus(report.status)
                val statusLabel = if (language == AppLanguage.ODIA) bucket.labelOr else bucket.labelEn
                val lat = report.latitude ?: 21.4934
                val lng = report.longitude ?: 86.9135
                val marker = map.addMarker(
                    MarkerOptions()
                        .position(LatLng(lat, lng))
                        .title("${CivicEyeMapFilterState.categoryEmoji(report.category)} ${report.title}")
                        .snippet("$statusLabel • ${report.category} (${report.wardLocation})")
                        .icon(BitmapDescriptorFactory.defaultMarker(bucket.googleMapHue))
                )
                if (marker != null) civicReportMarkersMap[report.id] = marker
            }
        }
    }

    LaunchedEffect(
        activeMode,
        selectedCategoryFilter,
        selectedBusRoute,
        selectedTrain,
        selectedCivicReport,
        filteredCivicReports,
        civicFilterState,
        showPrecipitationRadar,
        selectedRadarLayer,
        radarOpacity,
        radarRefreshNonce,
        googleMapInstance
    ) {
        googleMapInstance?.let { map ->
            syncMapOverlays(map)
        }
    }

    val sheetColorScheme = MaterialTheme.colorScheme

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("tourism_hotspots_sheet"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = "🗺️", fontSize = 18.sp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (language == AppLanguage.ODIA) "ବାଲେଶ୍ୱର ପର୍ଯ୍ୟଟନ ଓ ଯାତାୟାତ ମ୍ୟାପ୍" else "Baleshwar Transit & Explore Map",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    color = sheetColorScheme.onSurface
                                )
                            )
                        }
                        Text(
                            text = if (language == AppLanguage.ODIA)
                                "ବସ୍ ରୁଟ୍, ଟ୍ରେନ୍ ଓ ପର୍ଯ୍ୟଟନ ସ୍ଥଳୀ ଇଣ୍ଟରାକ୍ଟିଭ୍ ମ୍ୟାପ୍"
                            else
                                "Tap bus lines, hotspots & train pins for details",
                            fontSize = 11.sp,
                            color = sheetColorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("hotspots_sheet_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = sheetColorScheme.onSurface
                        )
                    }
                },
                actions = {
                    // Map Engine Switcher Button (Vector Map vs Google Maps)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (useVectorEngine) sheetColorScheme.primaryContainer else sheetColorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, if (useVectorEngine) sheetColorScheme.primary else sheetColorScheme.outlineVariant),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { useVectorEngine = !useVectorEngine }
                            .padding(end = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (useVectorEngine) "🗺️ Vector" else "🌐 Google Maps",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (useVectorEngine) sheetColorScheme.onPrimaryContainer else sheetColorScheme.onSurface
                            )
                        }
                    }

                    // Map Type Toggle (When Google Maps is active)
                    if (!useVectorEngine) {
                        IconButton(
                            onClick = {
                                currentMapType = if (currentMapType == GoogleMap.MAP_TYPE_NORMAL) {
                                    GoogleMap.MAP_TYPE_HYBRID
                                } else {
                                    GoogleMap.MAP_TYPE_NORMAL
                                }
                                googleMapInstance?.mapType = currentMapType
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Layers,
                                contentDescription = "Map Layers",
                                tint = sheetColorScheme.onSurface
                            )
                        }
                    }

                    // Recenter on Balasore button
                    IconButton(
                        onClick = {
                            googleMapInstance?.animateCamera(
                                CameraUpdateFactory.newLatLngZoom(defaultCenter, 10.5f)
                            )
                        },
                        modifier = Modifier.testTag("recenter_map_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = "Recenter",
                            tint = sheetColorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = sheetColorScheme.surface
                )
            )
        },
        containerColor = sheetColorScheme.background
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (useVectorEngine) {
                // Offline 2D Vector Canvas Map (Zero network/API key requirement, 100% resilient)
                BalasoreDistrictVectorMap(
                    activeExploreMode = activeMode,
                    selectedHotspotCategory = selectedCategoryFilter,
                    selectedHotspot = selectedHotspot,
                    onSelectHotspot = { spot ->
                        selectedHotspot = spot
                        selectedBusRoute = null
                        selectedTrain = null
                        selectedCivicReport = null
                    },
                    selectedBusRoute = selectedBusRoute,
                    onSelectBusRoute = { route ->
                        selectedBusRoute = route
                        selectedTrain = null
                        selectedHotspot = null
                        selectedCivicReport = null
                    },
                    selectedTrain = selectedTrain,
                    onSelectTrain = { train ->
                        selectedTrain = train
                        selectedBusRoute = null
                        selectedHotspot = null
                        selectedCivicReport = null
                    },
                    selectedStation = selectedStation,
                    onSelectStation = { stn ->
                        selectedStation = stn
                        selectedTrain = BalasoreTransitDataSource.LIVE_TRAIN_STATUSES.firstOrNull { it.platform.isNotEmpty() }
                        selectedBusRoute = null
                        selectedHotspot = null
                        selectedCivicReport = null
                    },
                    language = language,
                    modifier = Modifier.fillMaxSize(),
                    civicReports = filteredCivicReports,
                    showCivicEyeLayer = isCivicEyeVisibleOnMap,
                    selectedCivicReport = selectedCivicReport,
                    onSelectCivicReport = { report ->
                        selectedCivicReport = report
                        selectedBusRoute = null
                        selectedTrain = null
                        selectedHotspot = null
                    }
                )
            } else if (mapView != null) {
                // 1. Google Maps View
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("tourism_hotspots_google_map"),
                    factory = { _ ->
                        mapView.apply {
                            getMapAsync { map ->
                                googleMapInstance = map
                                map.uiSettings.isZoomControlsEnabled = false
                                map.uiSettings.isCompassEnabled = true
                                map.uiSettings.isMapToolbarEnabled = true
                                map.mapType = currentMapType
                                map.moveCamera(CameraUpdateFactory.newLatLngZoom(defaultCenter, 10.5f))

                                syncMapOverlays(map)

                                // Polyline click listener for bus routes
                                map.setOnPolylineClickListener { polyline ->
                                    val matchedRoute = BalasoreTransitDataSource.BALASORE_BUS_ROUTES.find { route ->
                                        busPolylinesMap[route.id]?.id == polyline.id
                                    }
                                    if (matchedRoute != null) {
                                        selectedBusRoute = matchedRoute
                                        selectedTrain = null
                                        selectedHotspot = null

                                        val builder = LatLngBounds.Builder()
                                        matchedRoute.pathPoints.forEach { builder.include(it) }
                                        map.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 70))
                                    }
                                }

                                // Marker click listener
                                map.setOnMarkerClickListener { marker ->
                                    val matchedCivic = filteredCivicReports.find {
                                        civicReportMarkersMap[it.id]?.id == marker.id
                                    }
                                    if (matchedCivic != null) {
                                        selectedCivicReport = matchedCivic
                                        selectedTrain = null
                                        selectedBusRoute = null
                                        selectedHotspot = null
                                        marker.showInfoWindow()
                                        return@setOnMarkerClickListener true
                                    }

                                    val matchedTrain = BalasoreTransitDataSource.LIVE_TRAIN_STATUSES.find {
                                        trainMarkersMap[it.id]?.id == marker.id
                                    }
                                    if (matchedTrain != null) {
                                        selectedTrain = matchedTrain
                                        selectedBusRoute = null
                                        selectedHotspot = null
                                        selectedCivicReport = null
                                        marker.showInfoWindow()
                                        return@setOnMarkerClickListener true
                                    }

                                    val matchedStop = BalasoreTransitDataSource.BALASORE_BUS_ROUTES.flatMap { it.stops }.find {
                                        busStopMarkersMap[it.id]?.id == marker.id
                                    }
                                    if (matchedStop != null) {
                                        val parent = BalasoreTransitDataSource.BALASORE_BUS_ROUTES.find { route ->
                                            route.stops.any { it.id == matchedStop.id }
                                        }
                                        if (parent != null) {
                                            selectedBusRoute = parent
                                            selectedTrain = null
                                            selectedHotspot = null
                                        }
                                        marker.showInfoWindow()
                                        return@setOnMarkerClickListener true
                                    }

                                    val matchedSpot = BALASORE_TOURIST_LOCATIONS.find {
                                        hotspotMarkersMap[it.id]?.id == marker.id
                                    }
                                    if (matchedSpot != null) {
                                        selectedHotspot = matchedSpot
                                        selectedBusRoute = null
                                        selectedTrain = null
                                        marker.showInfoWindow()
                                        return@setOnMarkerClickListener true
                                    }

                                    false
                                }
                            }
                        }
                    }
                )

                // Key guidance banner if Google Maps API key is not configured
                if (!isMapsKeyConfigured) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(top = 64.dp, start = 12.dp, end = 12.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFFEF3C7).copy(alpha = 0.96f),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                        shadowElevation = 3.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Google Maps API Key not set in Secrets. Offline Vector Map is available.",
                                fontSize = 10.5.sp,
                                color = Color(0xFF92400E),
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { useVectorEngine = true },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Use Vector",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFB45309)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Top Segmented Mode Bar (All, Civic Eye, Bus Routes, Train Status, Hotspots) + Civic Status Toggles
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(8.dp),
                shape = RoundedCornerShape(16.dp),
                color = sheetColorScheme.surface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, sheetColorScheme.outlineVariant),
                shadowElevation = 3.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val modes = listOf(
                            Triple("ALL_OVERLAYS", "All Overlays", "🗺️"),
                            Triple("CIVIC_EYE", "Civic Eye (${filteredCivicReports.size})", "📸"),
                            Triple("BUS_ROUTES", "Bus Routes (4)", "🚌"),
                            Triple("TRAIN_STATUS", "Train Status (5)", "🚆"),
                            Triple("HOTSPOTS", "Places & Temples (${BALASORE_TOURIST_LOCATIONS.size})", "🛕")
                        )

                        modes.forEach { (modeKey, label, emoji) ->
                            val isSelected = activeMode == modeKey
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    activeMode = modeKey
                                    when (modeKey) {
                                        "CIVIC_EYE" -> {
                                            if (!civicFilterState.layerEnabled) {
                                                civicFilterState = civicFilterState.copy(layerEnabled = true)
                                            }
                                            if (selectedCivicReport == null) {
                                                selectedCivicReport = filteredCivicReports.firstOrNull()
                                            }
                                            selectedBusRoute = null
                                            selectedTrain = null
                                            selectedHotspot = null
                                        }
                                        "BUS_ROUTES" -> {
                                            if (selectedBusRoute == null) {
                                                selectedBusRoute = BalasoreTransitDataSource.BALASORE_BUS_ROUTES.first()
                                            }
                                            selectedCivicReport = null
                                        }
                                        "TRAIN_STATUS" -> {
                                            if (selectedTrain == null) {
                                                selectedTrain = BalasoreTransitDataSource.LIVE_TRAIN_STATUSES.first()
                                            }
                                            selectedCivicReport = null
                                        }
                                        "HOTSPOTS" -> {
                                            if (selectedHotspot == null) {
                                                selectedHotspot = BALASORE_TOURIST_LOCATIONS.firstOrNull()
                                            }
                                            selectedCivicReport = null
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("tourism_sheet_mode_${modeKey.lowercase()}"),
                                label = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(text = emoji, fontSize = 11.sp)
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(text = label, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium)
                                    }
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = when (modeKey) {
                                        "CIVIC_EYE" -> Color(0xFFDC2626)
                                        "BUS_ROUTES" -> Color(0xFF0284C7)
                                        "TRAIN_STATUS" -> Color(0xFFDC2626)
                                        "HOTSPOTS" -> Color(0xFFD97706)
                                        else -> OceanBlue
                                    },
                                    selectedLabelColor = Color.White,
                                    containerColor = BentoSlate100,
                                    labelColor = BentoSlate800
                                ),
                                shape = RoundedCornerShape(10.dp)
                            )
                        }

                        // Independent Civic Eye layer visibility toggle for All Overlays / Hotspots
                        FilterChip(
                            selected = civicFilterState.layerEnabled,
                            onClick = { civicFilterState = civicFilterState.toggleLayer() },
                            modifier = Modifier.testTag("tourism_sheet_civic_layer_toggle"),
                            label = {
                                Text(
                                    text = if (civicFilterState.layerEnabled) "👁️ Issues ON" else "👁️ Issues OFF",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFFFEF2F2),
                                selectedLabelColor = Color(0xFF991B1B),
                                containerColor = BentoSlate100,
                                labelColor = BentoSlate700
                            ),
                            shape = RoundedCornerShape(10.dp)
                        )
                        // Live OpenWeatherMap Precipitation Radar Toggle
                        FilterChip(
                            selected = showPrecipitationRadar,
                            onClick = {
                                showPrecipitationRadar = !showPrecipitationRadar
                                if (showPrecipitationRadar && useVectorEngine && isMapsKeyConfigured) {
                                    useVectorEngine = false
                                }
                            },
                            modifier = Modifier.testTag("tourism_sheet_precip_radar_toggle"),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Radar,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (showPrecipitationRadar) "Radar ON" else "Rain Radar",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF0284C7),
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color(0xFFBAE6FD),
                                containerColor = BentoSlate100,
                                labelColor = BentoSlate700
                            ),
                            shape = RoundedCornerShape(10.dp)
                        )
                    }

                    AnimatedVisibility(visible = isCivicEyeVisibleOnMap) {
                        CivicEyeStatusFilterBar(
                            filterState = civicFilterState,
                            statusCounts = civicStatusCounts,
                            language = language,
                            onTogglePending = { civicFilterState = civicFilterState.togglePending() },
                            onToggleInProgress = { civicFilterState = civicFilterState.toggleInProgress() },
                            onToggleResolved = { civicFilterState = civicFilterState.toggleResolved() },
                            tagPrefix = "tourism_sheet_civic_toggle",
                            showHeaderPill = false
                        )
                    }

                    AnimatedVisibility(visible = showPrecipitationRadar) {
                        PrecipitationRadarOverlayCard(
                            snapshot = radarSnapshot,
                            isKeyConfigured = isOwmKeyConfigured,
                            selectedLayer = selectedRadarLayer,
                            opacity = radarOpacity,
                            language = language,
                            onLayerSelected = { selectedRadarLayer = it },
                            onOpacityChange = { radarOpacity = it },
                            onRefresh = {
                                OpenWeatherRadarTileEngine.invalidateCache(context, selectedRadarLayer)
                                radarRefreshNonce += 1
                            }
                        )
                    }
                }
            }

            // 3. Floating Zoom Controls
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = { googleMapInstance?.animateCamera(CameraUpdateFactory.zoomIn()) },
                    shape = CircleShape,
                    color = sheetColorScheme.surface.copy(alpha = 0.95f),
                    border = BorderStroke(1.dp, sheetColorScheme.outlineVariant),
                    shadowElevation = 4.dp,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Box(
                        modifier = Modifier.size(42.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = Icons.Default.ZoomIn, contentDescription = "Zoom In", tint = sheetColorScheme.onSurface)
                    }
                }

                Surface(
                    onClick = { googleMapInstance?.animateCamera(CameraUpdateFactory.zoomOut()) },
                    shape = CircleShape,
                    color = sheetColorScheme.surface.copy(alpha = 0.95f),
                    border = BorderStroke(1.dp, sheetColorScheme.outlineVariant),
                    shadowElevation = 4.dp,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Box(
                        modifier = Modifier.size(42.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = Icons.Default.ZoomOut, contentDescription = "Zoom Out", tint = sheetColorScheme.onSurface)
                    }
                }
            }

            // 4. Bottom Interactive Dossier Sheet
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        sheetColorScheme.surface.copy(alpha = 0.98f),
                        RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                    )
                    .border(1.dp, sheetColorScheme.outlineVariant, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .padding(top = 8.dp, bottom = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(sheetColorScheme.outlineVariant)
                        .align(Alignment.CenterHorizontally)
                )

                Spacer(modifier = Modifier.height(6.dp))

                if (selectedCivicReport != null) {
                    // === CIVIC EYE INFRASTRUCTURE REPORT DOSSIER ===
                    val report = selectedCivicReport!!
                    val bucket = CivicEyeMapFilterState.bucketForStatus(report.status)
                    val statusText = if (language == AppLanguage.ODIA) bucket.labelOr else bucket.labelEn
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("tourism_sheet_civic_dossier")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Text(text = CivicEyeMapFilterState.categoryEmoji(report.category), fontSize = 20.sp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = report.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = BentoSlate900),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(shape = RoundedCornerShape(6.dp), color = bucket.containerTint) {
                                            Text(
                                                text = statusText,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = bucket.color,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "📍 ${report.wardLocation}",
                                            fontSize = 10.5.sp,
                                            color = BentoSlate600,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (report.status != "RESOLVED") {
                                    OutlinedButton(
                                        onClick = { handleAdvanceCivicStatus(report.id) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.testTag("tourism_sheet_civic_advance_btn")
                                    ) {
                                        Text(
                                            text = if (language == AppLanguage.ODIA) "ଅଗ୍ରଗତି" else "Advance",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = OceanBlue,
                                    modifier = Modifier.clickable {
                                        val lat = report.latitude ?: 21.4934
                                        val lng = report.longitude ?: 86.9135
                                        val navUri = Uri.parse("google.navigation:q=$lat,$lng&mode=d")
                                        val navIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
                                            setPackage("com.google.android.apps.maps")
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        runCatching {
                                            context.startActivity(navIntent)
                                        }.recoverCatching {
                                            val fallbackUri = Uri.parse("https://maps.google.com/?q=$lat,$lng")
                                            context.startActivity(Intent(Intent.ACTION_VIEW, fallbackUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                        }
                                    }
                                ) {
                                    Text(
                                        text = if (language == AppLanguage.ODIA) "🧭 ଦିଗ" else "🧭 Go",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = report.description, fontSize = 11.sp, color = BentoSlate800, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (report.resolutionNotes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(text = "📋 ${report.resolutionNotes}", fontSize = 10.5.sp, color = BentoSlate700, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                } else if (selectedBusRoute != null) {
                    // === BUS ROUTE SCHEDULE DETAILS ===
                    val route = selectedBusRoute!!
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Text(text = "🚌", fontSize = 20.sp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = route.routeNameEn,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = BentoSlate900),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${route.distanceKm} km • Fare: ${route.fareStandard} • Every 20 mins",
                                        fontSize = 11.sp,
                                        color = BentoSlate600
                                    )
                                }
                            }

                            Button(
                                onClick = { showBusTimetableDialog = route },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(route.colorArgb)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(text = "Timetable", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Stop Pills
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(route.stops) { s ->
                                Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFF1F5F9)) {
                                    Text(
                                        text = "🚏 ${s.nameEn} (+${s.scheduledDepartureOffsetMins}m)",
                                        fontSize = 10.5.sp,
                                        color = BentoSlate800,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                } else if (selectedTrain != null) {
                    // === LIVE TRAIN STATUS ===
                    val train = selectedTrain!!
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Text(text = "🚆", fontSize = 20.sp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "${train.trainNumber} ${train.trainNameEn}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = BentoSlate900),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${train.statusText} • ${train.platform}",
                                        fontSize = 11.sp,
                                        color = if (train.statusType == "DELAYED") Color(0xFFB45309) else Color(0xFF166534),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFDC2626)) {
                                Text(
                                    text = "${train.speedKmh} km/h",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${train.origin} ➔ ${train.destination} • Baleshwar: ${train.scheduledTimeAtBalasore}",
                            fontSize = 11.sp,
                            color = BentoSlate700
                        )
                    }
                } else if (selectedHotspot != null) {
                    // === HOTSPOT INFO WITH IMAGE & MAP DIRECTIONS ===
                    val spot = selectedHotspot!!
                    val liveDistanceKm = calculateHaversineDistanceKm(
                        selectedOrigin.latitude,
                        selectedOrigin.longitude,
                        spot.latitude,
                        spot.longitude
                    )
                    val spotThumbRes = remember(spot.id) {
                        BalasoreHotspotMediaResolver.primaryDrawableFor(
                            spotId = spot.id,
                            category = spot.categoryGroup,
                            name = spot.nameEn
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Image(
                                    painter = painterResource(id = spotThumbRes),
                                    contentDescription = spot.nameEn,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (language == AppLanguage.ODIA) spot.nameOr else spot.nameEn,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = sheetColorScheme.onSurface),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${spot.categoryEn} • ⭐ ${spot.rating} (${spot.reviewCount}) • 🕒 ${spot.timings}",
                                        fontSize = 10.5.sp,
                                        color = sheetColorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        val shareText = buildString {
                                            append("${spot.highlightEmoji} ${spot.nameEn} (${spot.categoryEn})\n")
                                            append("${spot.detailedDescEn}\n")
                                            append("🏛️ History: ${spot.historicalSignificance}\n")
                                            append("🕒 Hours: ${spot.timings}\n")
                                            append("📍 Distance: ${String.format(Locale.US, "%.1f km", liveDistanceKm)} | Transit: ${spot.transitRoutes.joinToString(", ")}")
                                        }
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, spot.nameEn)
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        context.startActivity(
                                            Intent.createChooser(sendIntent, "Share ${spot.nameEn}")
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("tourism_sheet_share_hotspot_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Share Hotspot Name and Description",
                                        tint = sheetColorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Surface(
                                    onClick = {
                                        val navUri = Uri.parse("google.navigation:q=${spot.latitude},${spot.longitude}&mode=d")
                                        val navIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
                                            setPackage("com.google.android.apps.maps")
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        runCatching {
                                            context.startActivity(navIntent)
                                        }.recoverCatching {
                                            val fallbackUri = Uri.parse("https://maps.google.com/?q=${spot.latitude},${spot.longitude}")
                                            context.startActivity(Intent(Intent.ACTION_VIEW, fallbackUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = sheetColorScheme.primary,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "🧭 %.1f km", liveDistanceKm),
                                        color = sheetColorScheme.onPrimary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (language == AppLanguage.ODIA) spot.shortDescOr else spot.detailedDescEn,
                            fontSize = 11.5.sp,
                            color = sheetColorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "🏛️ ${spot.historicalSignificance}",
                            fontSize = 10.5.sp,
                            color = sheetColorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Transit: ${spot.transitRoutes.joinToString(" • ")} • Fare: ${spot.estimatedTransitFare}",
                            fontSize = 10.5.sp,
                            color = sheetColorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Bottom Quick Selector Row (Civic Eye Reports + Bus Routes + Hotspots)
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isCivicEyeVisibleOnMap) {
                        items(filteredCivicReports, key = { "civic_${it.id}" }) { report ->
                            val isSelected = selectedCivicReport?.id == report.id
                            val bucket = CivicEyeMapFilterState.bucketForStatus(report.status)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) bucket.color else bucket.containerTint,
                                border = BorderStroke(1.dp, bucket.color.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .clickable {
                                        selectedCivicReport = report
                                        selectedBusRoute = null
                                        selectedTrain = null
                                        selectedHotspot = null
                                    }
                                    .testTag("tourism_sheet_civic_pill_${report.id}")
                            ) {
                                Text(
                                    text = "${bucket.badgeEmoji} ${report.title.take(16)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else bucket.textOnTint,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    items(BalasoreTransitDataSource.BALASORE_BUS_ROUTES) { route ->
                        val isSelected = selectedBusRoute?.id == route.id
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) Color(route.colorArgb) else BentoSlate100,
                            modifier = Modifier.clickable {
                                selectedBusRoute = route
                                selectedTrain = null
                                selectedHotspot = null
                                selectedCivicReport = null
                            }
                        ) {
                            Text(
                                text = "🚌 ${route.routeNumber}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else BentoSlate800,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    items(filteredHotspots) { spot ->
                        val isSelected = selectedHotspot?.id == spot.id
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) Color(0xFFEFF6FF) else BentoSlate100,
                            modifier = Modifier.clickable {
                                selectedHotspot = spot
                                selectedBusRoute = null
                                selectedTrain = null
                            }
                        ) {
                            Text(
                                text = "${spot.highlightEmoji} ${spot.nameEn.take(16)}",
                                fontSize = 11.sp,
                                color = if (isSelected) OceanBlue else BentoSlate800,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Full Schedule Dialog
    if (showBusTimetableDialog != null) {
        val route = showBusTimetableDialog!!
        AlertDialog(
            onDismissRequest = { showBusTimetableDialog = null },
            title = {
                Text(text = "🚌 ${route.routeNumber}: ${route.originName} ⇄ ${route.destinationName}", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth().height(340.dp).verticalScroll(rememberScrollState())) {
                    Text(text = "Frequency: ${route.frequency} • Fare: ${route.fareStandard} (AC: ${route.fareAc})", fontSize = 11.sp, color = BentoSlate700)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = "Departures from ${route.originName}:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(text = route.departuresSummary.joinToString(", "), fontSize = 11.sp, color = Color(0xFF0369A1))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(text = "Stops Sequence:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    route.stops.forEach { s ->
                        Text(text = "• ${s.nameEn} (+${s.scheduledDepartureOffsetMins}m)", fontSize = 11.sp, color = BentoSlate800)
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showBusTimetableDialog = null }) { Text("Close") }
            }
        )
    }
}
