package com.example.ui.features.map

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Whatshot
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import com.example.core.R
import com.example.data.notification.HeritageGeofenceEvaluation
import com.example.data.notification.HeritageGeofenceManager
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.LatLng
import com.example.data.local.AppDatabase
import com.example.data.local.CivicReportEntity
import com.example.data.repository.DefaultData
import com.example.data.local.HotspotEntity
import com.example.data.local.ReviewEntity
import com.example.data.maps.AnimatedRadarFrameEngine
import com.example.data.maps.AnimatedRadarOsmHelper
import com.example.data.maps.AnimatedRadarOsmTileProvider
import com.example.data.maps.BalasoreOfflineTileCacheManager
import com.example.data.maps.BalasoreOsmDarkStyleHelper
import com.example.data.maps.BalasoreOsmOfflineTileProvider
import com.example.data.maps.HotspotPulseAnchor
import com.example.data.maps.HotspotRadarPulseOverlay
import com.example.data.maps.OpenWeatherRadarLayer
import com.example.data.maps.OpenWeatherRadarOsmHelper
import com.example.data.maps.OpenWeatherRadarOsmTileProvider
import com.example.data.maps.OpenWeatherRadarTileEngine
import com.example.data.model.AppLanguage
import com.example.data.model.FirestoreUserReport
import com.example.data.repository.TourismRepository
import com.example.ui.components.FloatingAnimatedRadarTogglePill
import com.example.ui.components.PrecipitationRadarOverlayCard
import androidx.compose.material.icons.filled.Radar
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.delay
import org.osmdroid.views.overlay.TilesOverlay
import com.example.ui.screens.CivicEyeLayersMapHelper
import com.example.ui.screens.HotspotDetailScreen
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.ScaleBarOverlay
import org.osmdroid.views.overlay.compass.CompassOverlay
import org.osmdroid.views.overlay.compass.InternalCompassOrientationProvider
import org.osmdroid.views.overlay.infowindow.InfoWindow
import java.util.Locale

private val BALASORE_CENTER = GeoPoint(21.4934, 86.9335)

/**
 * Interactive OSMDroid Tourism Map Screen backed directly by the Tourism Module Database
 * (Room [AppDatabase.hotspotDao] via [TourismRepository], enriched by Cloud Firestore
 * `/tourism_hotspots` when available).
 *
 * Marks hotspots like Chandipur Beach, Khirachora Gopinatha Temple (Remuna), Emami Jagannath,
 * Panchalingeswar, Kuldiha Sanctuary, and Talasari with custom category teardrop icons and
 * interactive database-driven info-callouts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BalasoreTourismOsmMapScreen(
    language: AppLanguage = AppLanguage.ENGLISH,
    initialSpotId: String? = null,
    civicReports: List<CivicReportEntity> = emptyList(),
    firestoreCivicReports: List<FirestoreUserReport> = emptyList(),
    onOpenCivicMap: (() -> Unit)? = null,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val isOdia = language == AppLanguage.ODIA

    // Configure OSMDroid tile cache and offline-resilient provider
    remember {
        BalasoreOfflineTileCacheManager.configureOsmDroidForUnstableNetwork(context)
    }
    val tileProvider = remember { BalasoreOsmOfflineTileProvider(context.applicationContext ?: context) }
    val isOfflineOnly by tileProvider.isOfflineOnlyMode.collectAsState()

    // Tourism Module Database repository (Room HotspotDao + CacheMetadataDao + ReviewDao + WeatherDao)
    val db = remember(context) { AppDatabase.getInstance(context.applicationContext) }
    val tourismRepository = remember(db) {
        TourismRepository(db.hotspotDao(), db.cacheMetadataDao())
    }
    val reviewDao = remember(db) { db.reviewDao() }
    val cachedWeather by remember(db) { db.weatherDao().getWeatherCache() }
        .collectAsStateWithLifecycle(initialValue = null)
    val dbHotspots by tourismRepository.allHotspots.collectAsStateWithLifecycle(initialValue = emptyList())

    // Ensure Room tourism_hotspots table is seeded and optionally sync public Firestore updates
    LaunchedEffect(tourismRepository) {
        withContext(Dispatchers.IO) {
            runCatching {
                tourismRepository.getUnifiedHotspotsFlow(forceRefresh = false).collect { _ -> }
            }
            syncCloudTourismHotspotsIntoRoom(context.applicationContext, tourismRepository)
        }
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var showCivicEyeLayer by remember { mutableStateOf(true) }
    var civicFilterState by remember { mutableStateOf(CivicEyeMapFilterState()) }
    var civicClusteringEnabled by remember { mutableStateOf(true) }
    var showCivicHeatmapLayer by remember { mutableStateOf(false) }
    var currentOsmZoom by remember { mutableDoubleStateOf(11.3) }
    val civicHeatmapOverlay = remember { CivicEyeOsmHeatmapOverlay() }
    var isDarkMapStyle by remember { mutableStateOf(false) }

    // Live Animated Doppler (RainViewer keyless) + OpenWeatherMap Precipitation Radar Tile Layer State
    var showPrecipitationRadar by remember { mutableStateOf(false) }
    var selectedRadarLayer by remember { mutableStateOf(OpenWeatherRadarLayer.PRECIPITATION) }
    var radarOpacity by remember { mutableFloatStateOf(0.75f) }
    var radarRefreshNonce by remember { mutableIntStateOf(0) }
    var isRadarPlaying by remember { mutableStateOf(true) }
    var radarFrameIndex by remember { mutableIntStateOf(0) }
    val radarSnapshot by OpenWeatherRadarTileEngine.snapshot.collectAsStateWithLifecycle()
    val animatedRadarSnapshot by AnimatedRadarFrameEngine.snapshot.collectAsStateWithLifecycle()
    val isOwmKeyConfigured = remember(context) { OpenWeatherRadarTileEngine.isApiKeyConfigured(context) }
    var radarOsmOverlay by remember { mutableStateOf<TilesOverlay?>(null) }
    var animatedRadarOsmOverlay by remember { mutableStateOf<TilesOverlay?>(null) }
    val hotspotPulseOverlay = remember { HotspotRadarPulseOverlay() }

    val activeRadarFrame = animatedRadarSnapshot.frames.getOrNull(
        if (animatedRadarSnapshot.frames.isNotEmpty()) {
            radarFrameIndex.coerceIn(0, animatedRadarSnapshot.frames.lastIndex)
        } else 0
    )

    var selectedHotspotId by remember { mutableStateOf(initialSpotId) }
    var selectedCivicReportId by remember { mutableStateOf<String?>(null) }
    var showBottomCard by remember { mutableStateOf(true) }
    var openCalloutSpotId by remember { mutableStateOf<String?>(initialSpotId) }
    var detailModalSpot by remember { mutableStateOf<HotspotEntity?>(null) }
    var reviewModalSpot by remember { mutableStateOf<HotspotEntity?>(null) }
    var mapViewInstance by remember { mutableStateOf<MapView?>(null) }

    LaunchedEffect(showPrecipitationRadar, radarRefreshNonce) {
        if (showPrecipitationRadar) {
            AnimatedRadarFrameEngine.ensureFramesLoaded(
                context = context,
                forceRefresh = radarRefreshNonce > 0
            )
        }
    }

    LaunchedEffect(showPrecipitationRadar, isRadarPlaying, selectedRadarLayer, animatedRadarSnapshot.frames.size) {
        if (showPrecipitationRadar &&
            isRadarPlaying &&
            selectedRadarLayer == OpenWeatherRadarLayer.PRECIPITATION &&
            animatedRadarSnapshot.frames.size > 1
        ) {
            while (true) {
                delay(950L)
                radarFrameIndex = (radarFrameIndex + 1) % animatedRadarSnapshot.frames.size
            }
        }
    }

    val radarOsmTileProvider = remember(context, selectedRadarLayer, radarRefreshNonce) {
        OpenWeatherRadarOsmTileProvider(
            rawContext = context.applicationContext ?: context,
            layer = selectedRadarLayer,
            onTileLoaded = { mapViewInstance?.invalidate() }
        )
    }
    val animatedRadarOsmTileProvider = remember(context, radarRefreshNonce) {
        AnimatedRadarOsmTileProvider(
            rawContext = context.applicationContext ?: context,
            onTileLoaded = { mapViewInstance?.invalidate() }
        )
    }
    DisposableEffect(radarOsmTileProvider, animatedRadarOsmTileProvider) {
        onDispose {
            runCatching {
                hotspotPulseOverlay.onDetach(mapViewInstance)
                radarOsmTileProvider.detach()
                animatedRadarOsmTileProvider.detach()
            }
        }
    }

    // Map Rendering Engine: Google Maps SDK / Interactive Leaflet WebView / Offline OSMDroid
    val hasGoogleMapsKey = remember(context) { hasValidGoogleMapsApiKey(context) }
    var preferGoogleMaps by remember(hasGoogleMapsKey) { mutableStateOf(hasGoogleMapsKey) }
    var useLeafletEngine by remember { mutableStateOf(false) }
    val useGoogleMapsEngine = !useLeafletEngine && hasGoogleMapsKey && preferGoogleMaps && !isOfflineOnly
    val activeLeafletEngine = useLeafletEngine && !isOfflineOnly
    var googleMapType by remember { mutableStateOf(GoogleMap.MAP_TYPE_NORMAL) }
    val googleMapController = remember { BalasoreGoogleMapController() }
    val leafletMapController = remember { BalasoreLeafletMapController() }

    // Heritage 500-meter Geofencing state & runtime permission launcher
    val heritageHotspots = remember(dbHotspots) {
        HeritageGeofenceManager.filterHeritageHotspots(dbHotspots)
    }
    var heritageGeofenceEnabled by remember(context) {
        mutableStateOf(
            HeritageGeofenceManager.isEnabled(context) &&
                HeritageGeofenceManager.hasLocationPermission(context)
        )
    }
    var heritageEvaluation by remember { mutableStateOf<HeritageGeofenceEvaluation?>(null) }

    val geofencePermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val locGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            HeritageGeofenceManager.hasLocationPermission(context)
        if (locGranted) {
            val count = HeritageGeofenceManager.registerHeritageGeofences(context, dbHotspots)
            heritageGeofenceEnabled = true
            Toast.makeText(
                context,
                if (isOdia) "୫୦୦ ମିଟର ଐତିହ୍ୟ ଜିଓଫେନ୍ସ ସକ୍ରିୟ ($count ସ୍ଥଳୀ)" else "Heritage 500m Geofence Active ($count sites armed)",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            heritageGeofenceEnabled = false
            Toast.makeText(
                context,
                context.getString(R.string.heritage_geofence_permission_needed),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val toggleHeritageGeofencing: () -> Unit = {
        if (heritageGeofenceEnabled) {
            HeritageGeofenceManager.unregisterHeritageGeofences(context, dbHotspots)
            heritageGeofenceEnabled = false
            heritageEvaluation = null
            Toast.makeText(
                context,
                if (isOdia) "ଐତିହ୍ୟ ୫୦୦ମି ସତର୍କତା ବନ୍ଦ କରାଗଲା" else "Heritage 500m Geofence Alerts Disabled",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            val neededPermissions = buildList {
                if (!HeritageGeofenceManager.hasLocationPermission(context)) {
                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !HeritageGeofenceManager.hasNotificationPermission(context)
                ) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            if (neededPermissions.isNotEmpty()) {
                geofencePermissionsLauncher.launch(neededPermissions.toTypedArray())
            } else {
                val count = HeritageGeofenceManager.registerHeritageGeofences(context, dbHotspots)
                heritageGeofenceEnabled = true
                Toast.makeText(
                    context,
                    if (isOdia) "୫୦୦ ମିଟର ଐତିହ୍ୟ ଜିଓଫେନ୍ସ ସକ୍ରିୟ ($count ସ୍ଥଳୀ)" else "Heritage 500m Geofence Active ($count sites armed)",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    // Keep hardware proximity alerts registered & listen to real foreground GPS updates while active
    DisposableEffect(heritageGeofenceEnabled, heritageHotspots, language) {
        if (!heritageGeofenceEnabled || heritageHotspots.isEmpty() || !HeritageGeofenceManager.hasLocationPermission(context)) {
            onDispose { }
        } else {
            HeritageGeofenceManager.registerHeritageGeofences(context, heritageHotspots)
            val listener = HeritageGeofenceManager.startForegroundLocationUpdates(context) { location ->
                val result = HeritageGeofenceManager.evaluateLocationAgainstHeritageGeofences(
                    context = context,
                    userLat = location.latitude,
                    userLng = location.longitude,
                    hotspots = heritageHotspots,
                    language = language
                )
                heritageEvaluation = result
            }
            onDispose {
                HeritageGeofenceManager.stopForegroundLocationUpdates(context, listener)
            }
        }
    }

    val mergedCivicReports = remember(civicReports, firestoreCivicReports) {
        val merged = CivicEyeLayersMapHelper.mergeCivicEyeReports(civicReports, firestoreCivicReports)
        merged.ifEmpty { DefaultData.getDefaultCivicReports() }
            .filter { it.latitude != null && it.longitude != null }
    }

    val filteredCivicReports = remember(mergedCivicReports, showCivicEyeLayer, civicFilterState, searchQuery) {
        if (!showCivicEyeLayer) return@remember emptyList()
        val query = searchQuery.trim().lowercase(Locale.US)
        civicFilterState.filterReports(mergedCivicReports).filter { rep ->
            query.isEmpty() ||
                rep.title.lowercase(Locale.US).contains(query) ||
                rep.category.lowercase(Locale.US).contains(query) ||
                rep.wardLocation.lowercase(Locale.US).contains(query) ||
                rep.description.lowercase(Locale.US).contains(query)
        }
    }

    val activeCivicClusterCount = remember(filteredCivicReports, currentOsmZoom, civicClusteringEnabled) {
        CivicEyeMarkerClusterer.clusterForOsmZoom(
            reports = filteredCivicReports,
            zoomLevel = currentOsmZoom,
            clusteringEnabled = civicClusteringEnabled
        ).count { it is CivicEyeClusterNode.Cluster }
    }

    val selectedCivicReport = remember(mergedCivicReports, selectedCivicReportId) {
        mergedCivicReports.find { it.id == selectedCivicReportId }
    }

    val filteredHotspots = remember(dbHotspots, selectedCategory, searchQuery) {
        val query = searchQuery.trim().lowercase(Locale.US)
        dbHotspots.filter { spot ->
            val matchesCategory = when (selectedCategory) {
                "ALL" -> true
                "SAVED" -> spot.isFavorite
                "BEACH" -> TourismPinCategory.resolve(spot.category, spot.name) == TourismPinCategory.BEACH
                "TEMPLE" -> TourismPinCategory.resolve(spot.category, spot.name) == TourismPinCategory.TEMPLE
                "PICNIC" -> TourismPinCategory.resolve(spot.category, spot.name) == TourismPinCategory.PICNIC
                "WILDLIFE" -> TourismPinCategory.resolve(spot.category, spot.name) == TourismPinCategory.WILDLIFE
                "HERITAGE" -> {
                    val cat = TourismPinCategory.resolve(spot.category, spot.name)
                    cat == TourismPinCategory.HERITAGE || cat == TourismPinCategory.PORT
                }
                else -> true
            }
            val matchesQuery = query.isEmpty() ||
                spot.name.lowercase(Locale.US).contains(query) ||
                spot.odiaName.lowercase(Locale.US).contains(query) ||
                spot.category.lowercase(Locale.US).contains(query) ||
                spot.shortDescription.lowercase(Locale.US).contains(query) ||
                spot.highlights.lowercase(Locale.US).contains(query)
            matchesCategory && matchesQuery
        }
    }

    val selectedHotspot = remember(dbHotspots, filteredHotspots, selectedHotspotId) {
        dbHotspots.find { it.id == selectedHotspotId }
            ?: filteredHotspots.firstOrNull { it.id.contains("chandipur", ignoreCase = true) }
            ?: filteredHotspots.firstOrNull()
    }
    var showRoutePlannerSheet by remember { mutableStateOf(false) }

    val focusHotspotOnMap: (HotspotEntity, Boolean) -> Unit = { spot, zoomIn ->
        selectedCivicReportId = null
        selectedHotspotId = spot.id
        showBottomCard = true
        openCalloutSpotId = spot.id
        if (useGoogleMapsEngine) {
            googleMapController.animateTo(
                lat = spot.latitude,
                lng = spot.longitude,
                zoom = if (zoomIn) 14.2f else null
            )
            googleMapController.showHotspotInfoWindow(spot.id)
        } else if (activeLeafletEngine) {
            leafletMapController.focusSpot(spot.latitude, spot.longitude, if (zoomIn) 14 else 12)
        } else {
            hotspotPulseOverlay.triggerBounce(spot.id)
            mapViewInstance?.let { mv ->
                if (zoomIn) {
                    mv.controller.setZoom(14.2)
                }
                mv.controller.animateTo(GeoPoint(spot.latitude, spot.longitude))
                val marker = mv.overlays.filterIsInstance<Marker>().find { it.id == spot.id }
                marker?.showInfoWindow()
                mv.invalidate()
            }
        }
    }

    val fitAllHotspots: () -> Unit = {
        val list = filteredHotspots.ifEmpty { dbHotspots }
        if (useGoogleMapsEngine) {
            googleMapController.fitBounds(
                points = list.map { LatLng(it.latitude, it.longitude) },
                fallbackCenter = LatLng(BALASORE_CENTER.latitude, BALASORE_CENTER.longitude),
                fallbackZoom = 11.4f
            )
        } else if (activeLeafletEngine) {
            leafletMapController.fitAll()
        } else {
            hotspotPulseOverlay.triggerAllBounce()
            mapViewInstance?.let { mv ->
                if (list.size >= 2) {
                    val north = list.maxOf { it.latitude } + 0.05
                    val south = list.minOf { it.latitude } - 0.05
                    val east = list.maxOf { it.longitude } + 0.05
                    val west = list.minOf { it.longitude } - 0.05
                    mv.zoomToBoundingBox(BoundingBox(north, east, south, west), true, 96)
                } else {
                    mv.controller.setZoom(11.6)
                    mv.controller.animateTo(BALASORE_CENTER)
                }
            }
        }
    }

    // Lifecycle management for OSMDroid MapView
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
                mapViewInstance?.let { InfoWindow.closeAllInfoWindowsOn(it) }
                mapViewInstance?.onPause()
                mapViewInstance?.onDetach()
                tileProvider.detach()
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.osm_tourism_map_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val engineBadge = when {
                            useGoogleMapsEngine -> stringResource(R.string.tourism_map_google_sdk_badge)
                            activeLeafletEngine -> "Leaflet Live"
                            else -> stringResource(R.string.tourism_map_offline_osm_badge)
                        }
                        Text(
                            text = if (showCivicEyeLayer) {
                                "$engineBadge • ${filteredHotspots.size} Spots • ${filteredCivicReports.size} Civic Eye"
                            } else {
                                "$engineBadge • ${filteredHotspots.size}/${dbHotspots.size} Spots"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("tourism_osm_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    if (onOpenCivicMap != null) {
                        IconButton(
                            onClick = onOpenCivicMap,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("tourism_osm_civic_switch_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ReportProblem,
                                contentDescription = "Open Civic Issues Map",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    IconButton(
                        onClick = { showRoutePlannerSheet = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("tourism_osm_route_planner_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Route,
                            contentDescription = "Plan Route Between Landmarks",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = fitAllHotspots,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("tourism_osm_fit_all_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FitScreen,
                            contentDescription = stringResource(R.string.osm_tourism_fit_all)
                        )
                    }
                    if (useGoogleMapsEngine) {
                        IconButton(
                            onClick = {
                                googleMapType = when (googleMapType) {
                                    GoogleMap.MAP_TYPE_NORMAL -> GoogleMap.MAP_TYPE_HYBRID
                                    GoogleMap.MAP_TYPE_HYBRID -> GoogleMap.MAP_TYPE_SATELLITE
                                    GoogleMap.MAP_TYPE_SATELLITE -> GoogleMap.MAP_TYPE_TERRAIN
                                    else -> GoogleMap.MAP_TYPE_NORMAL
                                }
                                val typeLabel = when (googleMapType) {
                                    GoogleMap.MAP_TYPE_HYBRID -> "Hybrid View"
                                    GoogleMap.MAP_TYPE_SATELLITE -> "Satellite View"
                                    GoogleMap.MAP_TYPE_TERRAIN -> "Terrain View"
                                    else -> "Normal Road View"
                                }
                                Toast.makeText(context, "Google Maps: $typeLabel", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("tourism_gmaps_type_toggle_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Public,
                                contentDescription = "Switch Google Maps Layer Type"
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                isDarkMapStyle = !isDarkMapStyle
                                mapViewInstance?.let { mv ->
                                    BalasoreOsmDarkStyleHelper.applyMapColorStyle(mv, isDarkMapStyle)
                                    mv.invalidate()
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("tourism_osm_theme_toggle_btn")
                        ) {
                            Icon(
                                imageVector = if (isDarkMapStyle) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = if (isDarkMapStyle) "Light Map Style" else "Dark Map Style"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Primary Interactive Google Maps SDK Renderer with automatic Offline OSM Fallback
            val triggeredHeritageIds = remember(heritageEvaluation) {
                heritageEvaluation?.insideMatches?.map { it.spot.id }?.toSet().orEmpty()
            }
            if (useGoogleMapsEngine) {
                BalasoreGoogleTourismMapView(
                    hotspots = filteredHotspots,
                    civicReports = if (showCivicEyeLayer) filteredCivicReports else emptyList(),
                    heritageGeofenceSpots = if (heritageGeofenceEnabled) heritageHotspots else emptyList(),
                    triggeredHeritageIds = triggeredHeritageIds,
                    heritageGeofenceRadiusMeters = HeritageGeofenceManager.HERITAGE_GEOFENCE_RADIUS_METERS.toDouble(),
                    selectedHotspotId = selectedHotspot?.id,
                    selectedCivicReportId = selectedCivicReportId,
                    language = language,
                    mapType = googleMapType,
                    showPrecipitationRadar = showPrecipitationRadar,
                    radarLayer = selectedRadarLayer,
                    radarOpacity = radarOpacity,
                    radarRefreshNonce = radarRefreshNonce,
                    animatedRadarFrame = activeRadarFrame,
                    initialCenter = LatLng(BALASORE_CENTER.latitude, BALASORE_CENTER.longitude),
                    initialZoom = 11.2f,
                    controller = googleMapController,
                    onHotspotSelected = { tapped ->
                        selectedCivicReportId = null
                        selectedHotspotId = tapped.id
                        openCalloutSpotId = tapped.id
                        showBottomCard = true
                    },
                    onHotspotInfoWindowClick = { tapped ->
                        selectedCivicReportId = null
                        selectedHotspotId = tapped.id
                        showBottomCard = true
                        detailModalSpot = tapped
                    },
                    onCivicReportSelected = { tappedReport ->
                        selectedCivicReportId = tappedReport.id
                        openCalloutSpotId = null
                        showBottomCard = true
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("tourism_google_map_view")
                )
            } else if (activeLeafletEngine) {
                BalasoreLeafletTourismMapView(
                    hotspots = filteredHotspots,
                    civicReports = if (showCivicEyeLayer) filteredCivicReports else emptyList(),
                    selectedHotspotId = if (selectedCivicReportId == null) selectedHotspot?.id else null,
                    isDarkStyle = isDarkMapStyle,
                    showRadar = showPrecipitationRadar,
                    radarTileTemplateUrl = if (selectedRadarLayer == OpenWeatherRadarLayer.PRECIPITATION) {
                        activeRadarFrame?.buildLeafletTemplateUrl()
                    } else if (isOwmKeyConfigured) {
                        val key = OpenWeatherRadarTileEngine.resolveApiKey(context)
                        "https://tile.openweathermap.org/map/${selectedRadarLayer.owmLayerId}/{z}/{x}/{y}.png?appid=$key"
                    } else {
                        activeRadarFrame?.buildLeafletTemplateUrl()
                    },
                    radarOpacity = radarOpacity,
                    language = language,
                    controller = leafletMapController,
                    onHotspotSelected = { spotId ->
                        selectedCivicReportId = null
                        selectedHotspotId = spotId
                        openCalloutSpotId = spotId
                        showBottomCard = true
                    },
                    onCivicReportSelected = { reportId ->
                        selectedCivicReportId = reportId
                        openCalloutSpotId = null
                        showBottomCard = true
                    },
                    onSwitchToOsmFallback = { useLeafletEngine = false },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
            // Interactive OSMDroid MapView Fallback
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("tourism_osmdroid_map_view"),
                factory = { ctx ->
                    MapView(ctx, tileProvider).apply {
                        mapViewInstance = this
                        setTileSource(tileProvider.tileSource)
                        setUseDataConnection(!isOfflineOnly)
                        setMultiTouchControls(true)
                        zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                        BalasoreOsmDarkStyleHelper.applyMapColorStyle(this, isDarkMapStyle)

                        controller.setZoom(11.3)
                        controller.setCenter(BALASORE_CENTER)

                        val compassOverlay = CompassOverlay(ctx, InternalCompassOrientationProvider(ctx), this)
                        compassOverlay.enableCompass()
                        overlays.add(compassOverlay)

                        val scaleBarOverlay = ScaleBarOverlay(this)
                        scaleBarOverlay.setCentred(true)
                        overlays.add(scaleBarOverlay)

                        addMapListener(object : MapListener {
                            override fun onScroll(event: ScrollEvent?): Boolean = false
                            override fun onZoom(event: ZoomEvent?): Boolean {
                                val z = event?.zoomLevel ?: zoomLevelDouble
                                if (kotlin.math.abs(z - currentOsmZoom) >= 0.15) {
                                    currentOsmZoom = z
                                }
                                return false
                            }
                        })
                    }
                },
                update = { mapView ->
                    mapView.setUseDataConnection(!isOfflineOnly)
                    BalasoreOsmDarkStyleHelper.applyMapColorStyle(mapView, isDarkMapStyle)

                    // Preserve non-marker/non-polygon/non-heatmap/non-pulse overlays (Compass, ScaleBar, Radar)
                    val nonDynamicOverlays = mapView.overlays.filter {
                        it !is Marker && it !is Polygon && it !is CivicEyeOsmHeatmapOverlay && it !is TilesOverlay && it !is HotspotRadarPulseOverlay
                    }
                    InfoWindow.closeAllInfoWindowsOn(mapView)
                    mapView.overlays.clear()
                    mapView.overlays.addAll(nonDynamicOverlays)

                    // Live Animated Doppler (RainViewer) or OpenWeatherMap Weather Radar Tile Overlay beneath markers
                    val useAnimatedDoppler = showPrecipitationRadar &&
                        selectedRadarLayer == OpenWeatherRadarLayer.PRECIPITATION &&
                        activeRadarFrame != null
                    if (useAnimatedDoppler) {
                        radarOsmOverlay = OpenWeatherRadarOsmHelper.syncOverlayOnMap(
                            mapView = mapView,
                            existingOverlay = radarOsmOverlay,
                            isEnabled = false,
                            opacity = radarOpacity,
                            isOfflineOnly = isOfflineOnly,
                            provider = radarOsmTileProvider
                        )
                        animatedRadarOsmOverlay = AnimatedRadarOsmHelper.syncOverlayOnMap(
                            mapView = mapView,
                            existingOverlay = if (radarRefreshNonce >= 0) animatedRadarOsmOverlay else null,
                            isEnabled = true,
                            frame = activeRadarFrame,
                            opacity = radarOpacity,
                            isOfflineOnly = isOfflineOnly,
                            provider = animatedRadarOsmTileProvider
                        )
                    } else {
                        animatedRadarOsmOverlay = AnimatedRadarOsmHelper.syncOverlayOnMap(
                            mapView = mapView,
                            existingOverlay = animatedRadarOsmOverlay,
                            isEnabled = false,
                            frame = null,
                            opacity = radarOpacity,
                            isOfflineOnly = isOfflineOnly,
                            provider = animatedRadarOsmTileProvider
                        )
                        radarOsmOverlay = OpenWeatherRadarOsmHelper.syncOverlayOnMap(
                            mapView = mapView,
                            existingOverlay = if (radarRefreshNonce >= 0) radarOsmOverlay else null,
                            isEnabled = showPrecipitationRadar,
                            opacity = radarOpacity,
                            isOfflineOnly = isOfflineOnly,
                            provider = radarOsmTileProvider
                        )
                    }

                    // Optional Civic Eye Density Heatmap Layer beneath markers
                    civicHeatmapOverlay.heatCells = CivicEyeHeatmapEngine.computeDensityCellsForReports(filteredCivicReports)
                    civicHeatmapOverlay.isHeatmapEnabled = showCivicEyeLayer && showCivicHeatmapLayer
                    mapView.overlays.add(civicHeatmapOverlay)

                    // Pulsing radar rings & subtle damped entry bounce anchors under tourist hotspot markers
                    hotspotPulseOverlay.setAnchors(
                        filteredHotspots.map { spot ->
                            val pinStyle = TourismPinCategory.resolve(spot.category, spot.name)
                            HotspotPulseAnchor(
                                id = spot.id,
                                geoPoint = GeoPoint(spot.latitude, spot.longitude),
                                colorArgb = pinStyle.primaryColor,
                                isSelected = selectedCivicReportId == null && spot.id == selectedHotspot?.id
                            )
                        }
                    )
                    mapView.overlays.add(hotspotPulseOverlay)

                    // Render 500-meter Heritage Geofence radius circles on OSMDroid fallback
                    if (heritageGeofenceEnabled) {
                        heritageHotspots.forEach { hSpot ->
                            val isTriggered = hSpot.id in triggeredHeritageIds
                            val geofenceRing = Polygon(mapView).apply {
                                points = Polygon.pointsAsCircle(
                                    GeoPoint(hSpot.latitude, hSpot.longitude),
                                    HeritageGeofenceManager.HERITAGE_GEOFENCE_RADIUS_METERS.toDouble()
                                )
                                fillPaint.color = if (isTriggered) {
                                    android.graphics.Color.argb(66, 16, 185, 129)
                                } else {
                                    android.graphics.Color.argb(42, 99, 102, 241)
                                }
                                outlinePaint.color = if (isTriggered) {
                                    android.graphics.Color.rgb(5, 150, 105)
                                } else {
                                    android.graphics.Color.rgb(79, 70, 229)
                                }
                                outlinePaint.strokeWidth = if (isTriggered) 5f else 3.5f
                                title = "500m Heritage Geofence • ${hSpot.name}"
                            }
                            mapView.overlays.add(geofenceRing)
                        }
                    }

                    var markerToOpen: Marker? = null
                    filteredHotspots.forEach { spot ->
                        val isSelected = selectedCivicReportId == null && spot.id == selectedHotspot?.id
                        val marker = buildTourismHotspotMarker(
                            mapView = mapView,
                            context = context,
                            hotspot = spot,
                            language = language,
                            isSelected = isSelected,
                            onMarkerTapped = { tapped ->
                                selectedCivicReportId = null
                                selectedHotspotId = tapped.id
                                openCalloutSpotId = tapped.id
                                showBottomCard = true
                            },
                            onViewDetails = { tapped ->
                                selectedCivicReportId = null
                                selectedHotspotId = tapped.id
                                showBottomCard = true
                                detailModalSpot = tapped
                            },
                            onNavigate = { tapped ->
                                TourismMapDirectionsHelper.launchDirections(
                                    context = context,
                                    spotName = tapped.name,
                                    destLat = tapped.latitude,
                                    destLng = tapped.longitude
                                )
                            }
                        )
                        mapView.overlays.add(marker)
                        if (selectedCivicReportId == null && spot.id == openCalloutSpotId) {
                            markerToOpen = marker
                        }
                    }

                    // Civic Eye Pin Layer with distinct Pending / In-Progress / Resolved custom markers + zoom-out clustering
                    if (showCivicEyeLayer) {
                        applyOsmCivicEyeClusteredOverlays(
                            mapView = mapView,
                            context = context,
                            reports = filteredCivicReports,
                            zoomLevel = currentOsmZoom,
                            language = language,
                            selectedReportId = selectedCivicReportId,
                            clusteringEnabled = civicClusteringEnabled,
                            onSingleReportTapped = { tappedReport ->
                                selectedCivicReportId = tappedReport.id
                                openCalloutSpotId = null
                                showBottomCard = true
                            }
                        )
                    }

                    markerToOpen?.showInfoWindow()
                    mapView.invalidate()
                }
            )
            }

            // Floating Top Search + Category Filters + Quick-Jump Hotspots Overlay
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 4.dp,
                    shadowElevation = 4.dp,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.osm_tourism_search_placeholder),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search hotspots",
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier.testTag("tourism_osm_clear_search_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Clear,
                                            contentDescription = "Clear search",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                focusedContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tourism_osm_search_input")
                        )

                        // Database Category Filter Chips
                        val categories = listOf(
                            "ALL" to (if (isOdia) "ସମସ୍ତ (${dbHotspots.size})" else "All (${dbHotspots.size})"),
                            "BEACH" to (if (isOdia) "ବେଳାଭୂମି" else "Beaches"),
                            "TEMPLE" to (if (isOdia) "ମନ୍ଦିର" else "Temples"),
                            "PICNIC" to (if (isOdia) "ପିକନିକ୍ ସ୍ଥଳ" else "Picnic Spots"),
                            "WILDLIFE" to (if (isOdia) "ବନ୍ୟପ୍ରାଣୀ" else "Wildlife"),
                            "HERITAGE" to (if (isOdia) "ଐତିହ୍ୟ" else "Heritage"),
                            "SAVED" to (if (isOdia) "ସାଇତା" else "Saved")
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp)
                        ) {
                            items(categories) { (key, label) ->
                                val active = selectedCategory == key
                                FilterChip(
                                    selected = active,
                                    onClick = { selectedCategory = key },
                                    label = {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("tourism_osm_filter_${key.lowercase(Locale.US)}")
                                )
                            }
                        }

                        // Civic Eye Pin Layer Toggle + Distinct Status Filters (Pending / In Progress / Resolved)
                        val pendingCount = remember(mergedCivicReports) {
                            mergedCivicReports.count { CivicPinStatusStyle.resolve(it.status) == CivicPinStatusStyle.PENDING }
                        }
                        val inProgressCount = remember(mergedCivicReports) {
                            mergedCivicReports.count { CivicPinStatusStyle.resolve(it.status) == CivicPinStatusStyle.IN_PROGRESS }
                        }
                        val resolvedCount = remember(mergedCivicReports) {
                            mergedCivicReports.count { CivicPinStatusStyle.resolve(it.status) == CivicPinStatusStyle.RESOLVED }
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = showPrecipitationRadar,
                                    onClick = { showPrecipitationRadar = !showPrecipitationRadar },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Radar,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = if (isOdia) {
                                                if (showPrecipitationRadar) "ବର୍ଷା ରାଡାର୍: ଚାଲୁ" else "ବର୍ଷା ରାଡାର୍"
                                            } else {
                                                if (showPrecipitationRadar) "Rain Radar: ON" else "Rain Radar"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFF0284C7),
                                        selectedLabelColor = Color.White,
                                        selectedLeadingIconColor = Color(0xFFBAE6FD)
                                    ),
                                    modifier = Modifier.testTag("tourism_map_precip_radar_toggle")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = heritageGeofenceEnabled,
                                    onClick = toggleHeritageGeofencing,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (heritageGeofenceEnabled) {
                                                Icons.Default.NotificationsActive
                                            } else {
                                                Icons.Default.NotificationsNone
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = if (isOdia) {
                                                "ଐତିହ୍ୟ ୫୦୦ମି (${heritageHotspots.size})"
                                            } else {
                                                "${stringResource(R.string.heritage_geofence_chip_label)} (${heritageHotspots.size})"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFF4F46E5),
                                        selectedLabelColor = Color.White,
                                        selectedLeadingIconColor = Color(0xFFFDE68A)
                                    ),
                                    modifier = Modifier.testTag("tourism_heritage_geofence_toggle")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = showCivicEyeLayer,
                                    onClick = {
                                        showCivicEyeLayer = !showCivicEyeLayer
                                        if (!showCivicEyeLayer) selectedCivicReportId = null
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Layers,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = if (isOdia) "ସିଭିକ୍ ଆଇ (${mergedCivicReports.size})" else "Civic Eye (${mergedCivicReports.size})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFF0F172A),
                                        selectedLabelColor = Color.White,
                                        selectedLeadingIconColor = Color(0xFFFBBF24)
                                    ),
                                    modifier = Modifier.testTag("tourism_osm_civic_layer_toggle")
                                )
                            }
                            if (showCivicEyeLayer) {
                                item {
                                    FilterChip(
                                        selected = civicFilterState.showPending,
                                        onClick = { civicFilterState = civicFilterState.togglePending() },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Schedule,
                                                contentDescription = null,
                                                tint = if (civicFilterState.showPending) Color.White else Color(0xFFD97706),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = if (isOdia) "ବିଚାରାଧୀନ ($pendingCount)" else "Pending ($pendingCount)",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFFD97706),
                                            selectedLabelColor = Color.White
                                        ),
                                        modifier = Modifier.testTag("tourism_osm_civic_status_pending")
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = civicFilterState.showInProgress,
                                        onClick = { civicFilterState = civicFilterState.toggleInProgress() },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Engineering,
                                                contentDescription = null,
                                                tint = if (civicFilterState.showInProgress) Color.White else Color(0xFF0284C7),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = if (isOdia) "କାର୍ଯ୍ୟ ଚାଲିଛି ($inProgressCount)" else "In Progress ($inProgressCount)",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFF0284C7),
                                            selectedLabelColor = Color.White
                                        ),
                                        modifier = Modifier.testTag("tourism_osm_civic_status_in_progress")
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = civicFilterState.showResolved,
                                        onClick = { civicFilterState = civicFilterState.toggleResolved() },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = if (civicFilterState.showResolved) Color.White else Color(0xFF15803D),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = if (isOdia) "ସମାଧାନ ($resolvedCount)" else "Resolved ($resolvedCount)",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFF15803D),
                                            selectedLabelColor = Color.White
                                        ),
                                        modifier = Modifier.testTag("tourism_osm_civic_status_resolved")
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = civicClusteringEnabled,
                                        onClick = { civicClusteringEnabled = !civicClusteringEnabled },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Hub,
                                                contentDescription = null,
                                                tint = if (civicClusteringEnabled) Color(0xFF38BDF8) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = if (civicClusteringEnabled && activeCivicClusterCount > 0) {
                                                    "Clusters ($activeCivicClusterCount)"
                                                } else if (civicClusteringEnabled) {
                                                    "Auto Cluster"
                                                } else {
                                                    "Unclustered"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFF0F172A),
                                            selectedLabelColor = Color.White
                                        ),
                                        modifier = Modifier.testTag("tourism_osm_civic_cluster_toggle")
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = showCivicHeatmapLayer,
                                        onClick = { showCivicHeatmapLayer = !showCivicHeatmapLayer },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Whatshot,
                                                contentDescription = null,
                                                tint = if (showCivicHeatmapLayer) Color(0xFFFDE68A) else Color(0xFFDC2626),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = if (isOdia) {
                                                    if (showCivicHeatmapLayer) "ହିଟମ୍ୟାପ୍: ଚାଲୁ" else "ହିଟମ୍ୟାପ୍"
                                                } else {
                                                    if (showCivicHeatmapLayer) "Heatmap: ON" else "Heatmap"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFFDC2626),
                                            selectedLabelColor = Color.White
                                        ),
                                        modifier = Modifier.testTag("tourism_osm_civic_heatmap_toggle")
                                    )
                                }
                            }
                        }

                        // Live 500m Heritage Geofence Proximity Alert Strip
                        if (heritageGeofenceEnabled) {
                            val insideSpot = heritageEvaluation?.insideMatches?.firstOrNull()
                            val nearestSpot = heritageEvaluation?.nearestMatch
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (insideSpot != null) {
                                    Color(0xFF059669).copy(alpha = 0.14f)
                                } else {
                                    Color(0xFF4F46E5).copy(alpha = 0.10f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (insideSpot != null) Color(0xFF059669).copy(alpha = 0.45f)
                                    else Color(0xFF4F46E5).copy(alpha = 0.30f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val target = insideSpot?.spot ?: nearestSpot?.spot ?: heritageHotspots.firstOrNull()
                                        if (target != null) focusHotspotOnMap(target, true)
                                    }
                                    .testTag("tourism_heritage_geofence_status_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.NotificationsActive,
                                        contentDescription = "Heritage Geofence Active",
                                        tint = if (insideSpot != null) Color(0xFF059669) else Color(0xFF4F46E5),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    val bannerText = when {
                                        insideSpot != null -> {
                                            val m = insideSpot.distanceMeters.toInt()
                                            if (isOdia) {
                                                "୫୦୦ମି ଐତିହ୍ୟ ଅଞ୍ଚଳରେ: ${insideSpot.spot.odiaName.ifBlank { insideSpot.spot.name }} (${m}ମି)"
                                            } else {
                                                "Within 500m Heritage Zone: ${insideSpot.spot.name} (${m}m away)"
                                            }
                                        }
                                        nearestSpot != null -> {
                                            val kmStr = String.format(Locale.US, "%.1f km", nearestSpot.distanceMeters / 1000.0)
                                            if (isOdia) {
                                                "୫୦୦ମି ଜିଓଫେନ୍ସ ସକ୍ରିୟ • ନିକଟତମ: ${nearestSpot.spot.name} ($kmStr)"
                                            } else {
                                                "500m Heritage Geofence Armed (${heritageHotspots.size} sites) • Nearest: ${nearestSpot.spot.name.substringBefore("(").trim()} ($kmStr)"
                                            }
                                        }
                                        else -> {
                                            if (isOdia) {
                                                "୫୦୦ମି ଐତିହ୍ୟ ଜିଓଫେନ୍ସ ସକ୍ରିୟ (${heritageHotspots.size} ସ୍ଥଳୀ)"
                                            } else {
                                                "500m Heritage Geofence Armed (${heritageHotspots.size} Heritage sites monitored)"
                                            }
                                        }
                                    }
                                    Text(
                                        text = bannerText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (insideSpot != null) Color(0xFF047857) else Color(0xFF3730A3),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // Quick-Jump Hotspot Spotlight Pills (Chandipur Beach, Remuna Temple, etc.)
                        if (filteredHotspots.isNotEmpty()) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(horizontal = 2.dp)
                            ) {
                                items(filteredHotspots, key = { it.id }) { spot ->
                                    val pinStyle = TourismPinCategory.resolve(spot.category, spot.name)
                                    val isCurrent = spot.id == selectedHotspot?.id
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (isCurrent) {
                                            Color(pinStyle.primaryColor)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                        },
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable { focusHotspotOnMap(spot, true) }
                                            .testTag("tourism_osm_quick_jump_${spot.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isCurrent) Color.White else Color(pinStyle.primaryColor)
                                                    )
                                            )
                                            Text(
                                                text = if (isOdia && spot.odiaName.isNotBlank()) {
                                                    spot.odiaName.substringBefore(",")
                                                } else {
                                                    spot.name.substringBefore("(").trim()
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isCurrent) Color.White else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.osm_tourism_empty_filter),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Live Animated Doppler & OpenWeatherMap Precipitation Radar HUD Card
                AnimatedVisibility(visible = showPrecipitationRadar) {
                    PrecipitationRadarOverlayCard(
                        snapshot = radarSnapshot,
                        isKeyConfigured = isOwmKeyConfigured,
                        selectedLayer = selectedRadarLayer,
                        opacity = radarOpacity,
                        language = language,
                        onLayerSelected = { layer ->
                            selectedRadarLayer = layer
                            radarOsmOverlay = null
                            animatedRadarOsmOverlay = null
                        },
                        onOpacityChange = { radarOpacity = it },
                        onRefresh = {
                            OpenWeatherRadarTileEngine.invalidateCache(context, selectedRadarLayer)
                            AnimatedRadarFrameEngine.invalidateCache(context)
                            radarOsmOverlay = null
                            animatedRadarOsmOverlay = null
                            radarRefreshNonce += 1
                            mapViewInstance?.invalidate()
                        },
                        animatedSnapshot = animatedRadarSnapshot,
                        activeFrameIndex = radarFrameIndex,
                        isPlayingLoop = isRadarPlaying,
                        onTogglePlayLoop = { isRadarPlaying = !isRadarPlaying },
                        onSelectFrameIndex = { idx ->
                            isRadarPlaying = false
                            radarFrameIndex = idx
                        }
                    )
                }
            }

            // Right-Edge Floating Map Controls (Zoom In, Zoom Out, Recenter, Leaflet/OSM/Google, Offline/Online)
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MapControlCircleButton(
                    icon = Icons.Default.ZoomIn,
                    contentDescription = "Zoom In",
                    testTag = "tourism_osm_zoom_in_btn",
                    onClick = {
                        when {
                            useGoogleMapsEngine -> googleMapController.zoomIn()
                            activeLeafletEngine -> leafletMapController.zoomIn()
                            else -> mapViewInstance?.controller?.zoomIn()
                        }
                    }
                )
                MapControlCircleButton(
                    icon = Icons.Default.ZoomOut,
                    contentDescription = "Zoom Out",
                    testTag = "tourism_osm_zoom_out_btn",
                    onClick = {
                        when {
                            useGoogleMapsEngine -> googleMapController.zoomOut()
                            activeLeafletEngine -> leafletMapController.zoomOut()
                            else -> mapViewInstance?.controller?.zoomOut()
                        }
                    }
                )
                MapControlCircleButton(
                    icon = Icons.Default.MyLocation,
                    contentDescription = stringResource(R.string.osm_tourism_recenter),
                    testTag = "tourism_osm_recenter_btn",
                    onClick = {
                        when {
                            useGoogleMapsEngine -> googleMapController.animateTo(BALASORE_CENTER.latitude, BALASORE_CENTER.longitude, 11.8f)
                            activeLeafletEngine -> leafletMapController.focusSpot(BALASORE_CENTER.latitude, BALASORE_CENTER.longitude, 12)
                            else -> mapViewInstance?.controller?.apply {
                                setZoom(11.8)
                                animateTo(BALASORE_CENTER)
                            }
                        }
                    }
                )
                MapControlCircleButton(
                    icon = Icons.Default.Public,
                    contentDescription = if (activeLeafletEngine) "Switch to OpenStreetMap Native View" else "Switch to Interactive Leaflet Map View",
                    containerColor = if (activeLeafletEngine) Color(0xFF059669) else MaterialTheme.colorScheme.surface,
                    tint = if (activeLeafletEngine) Color.White else MaterialTheme.colorScheme.onSurface,
                    testTag = "tourism_map_leaflet_toggle_btn",
                    onClick = {
                        if (isOfflineOnly && !useLeafletEngine) {
                            tileProvider.setOfflineOnly(false)
                        }
                        useLeafletEngine = !useLeafletEngine
                        if (useLeafletEngine) preferGoogleMaps = false
                        Toast.makeText(
                            context,
                            if (useLeafletEngine) "Interactive Leaflet Map Active (Pulsing Markers + Live Radar)" else "OpenStreetMap Native View Active",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
                if (hasGoogleMapsKey) {
                    MapControlCircleButton(
                        icon = Icons.Default.Map,
                        contentDescription = if (useGoogleMapsEngine) "Switch to Offline OSM Map" else "Switch to Google Maps SDK",
                        containerColor = if (useGoogleMapsEngine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        tint = if (useGoogleMapsEngine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        testTag = "tourism_map_engine_toggle_btn",
                        onClick = {
                            useLeafletEngine = false
                            if (isOfflineOnly) {
                                tileProvider.setOfflineOnly(false)
                                preferGoogleMaps = true
                            } else {
                                preferGoogleMaps = !preferGoogleMaps
                            }
                            Toast.makeText(
                                context,
                                if (preferGoogleMaps && !tileProvider.isOfflineOnlyMode.value) "Google Maps SDK Active" else "OpenStreetMap Mode Active",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                }

                // One-tap animated Rain Radar floating control pill icon on right edge
                MapControlCircleButton(
                    icon = Icons.Default.Radar,
                    contentDescription = if (showPrecipitationRadar) "Hide Live Rain Radar" else "Show Live Animated Rain Radar",
                    containerColor = if (showPrecipitationRadar) Color(0xFF0284C7) else MaterialTheme.colorScheme.surface,
                    tint = if (showPrecipitationRadar) Color.White else Color(0xFF0284C7),
                    testTag = "tourism_map_floating_radar_btn",
                    onClick = { showPrecipitationRadar = !showPrecipitationRadar }
                )
                MapControlCircleButton(
                    icon = if (isOfflineOnly) Icons.Default.WifiOff else Icons.Default.Wifi,
                    contentDescription = if (isOfflineOnly) "Offline Map Tiles Active" else "Live Online Map Tiles Active",
                    containerColor = if (isOfflineOnly) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    tint = if (isOfflineOnly) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    testTag = "tourism_osm_offline_toggle_btn",
                    onClick = {
                        val nextOffline = !isOfflineOnly
                        tileProvider.setOfflineOnly(nextOffline)
                        mapViewInstance?.setUseDataConnection(!nextOffline)
                        mapViewInstance?.invalidate()
                        Toast.makeText(
                            context,
                            if (nextOffline) "Cached Offline OSM Tiles Active" else if (hasGoogleMapsKey && preferGoogleMaps) "Google Maps SDK Live Mode Enabled" else "Live OSM Tile Streaming Enabled",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
            }

            // Floating one-tap live animated precipitation radar toggle directly on the map canvas
            FloatingAnimatedRadarTogglePill(
                isEnabled = showPrecipitationRadar,
                isPlaying = isRadarPlaying,
                activeFrameLabel = activeRadarFrame?.relativeLabel,
                language = language,
                onToggle = { showPrecipitationRadar = !showPrecipitationRadar },
                testTag = "tourism_map_floating_radar_pill",
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(
                        start = 12.dp,
                        bottom = if (showBottomCard && (selectedCivicReport != null || selectedHotspot != null)) 210.dp else 18.dp
                    )
            )

            // Bottom Pin Card: Civic Eye Issue Pin OR Tourism Hotspot Pin
            AnimatedVisibility(
                visible = showBottomCard && (selectedCivicReport != null || selectedHotspot != null),
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                val activeCivic = selectedCivicReport
                if (activeCivic != null) {
                    CivicEyeMapPinPreviewCard(
                        report = activeCivic,
                        isOdia = isOdia,
                        onNavigate = {
                            TourismMapDirectionsHelper.launchDirections(
                                context = context,
                                spotName = activeCivic.title,
                                destLat = activeCivic.latitude ?: 21.4934,
                                destLng = activeCivic.longitude ?: 86.9135
                            )
                        },
                        onOpenCivicMap = onOpenCivicMap,
                        onDismiss = { selectedCivicReportId = null }
                    )
                } else {
                    selectedHotspot?.let { spot ->
                        TourismHotspotPinCard(
                            spot = spot,
                            isOdia = isOdia,
                            onToggleFavorite = {
                                coroutineScope.launch {
                                    tourismRepository.toggleFavorite(spot.id, spot.isFavorite)
                                }
                            },
                            onViewMoreDetails = { detailModalSpot = spot },
                            onFocusCallout = { focusHotspotOnMap(spot, true) },
                            onOpenReviews = { reviewModalSpot = spot },
                            onDirections = {
                                TourismMapDirectionsHelper.launchDirections(
                                    context = context,
                                    spotName = spot.name,
                                    destLat = spot.latitude,
                                    destLng = spot.longitude
                                )
                            },
                            onDismiss = { showBottomCard = false }
                        )
                    }
                }
            }
        }
    }

    // Full-screen Hotspot Detail View launched from the Pin Card "View More Details" button or pin callout
    detailModalSpot?.let { activeSpot ->
        val liveSpot = dbHotspots.find { it.id == activeSpot.id } ?: activeSpot
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("tourism_map_hotspot_detail_overlay"),
            color = MaterialTheme.colorScheme.background
        ) {
            HotspotDetailScreen(
                hotspot = liveSpot,
                weather = cachedWeather,
                reviewsFlow = remember(liveSpot.id) {
                    reviewDao.getReviewsForTarget("HOTSPOT", liveSpot.id)
                },
                onSubmitReview = { rating, comment, guestName ->
                    coroutineScope.launch(Dispatchers.IO) {
                        reviewDao.insertReview(
                            ReviewEntity(
                                targetType = "HOTSPOT",
                                targetId = liveSpot.id,
                                targetTitle = liveSpot.name,
                                userId = "local_explorer",
                                userName = guestName?.takeIf { it.isNotBlank() } ?: "Balasore Explorer",
                                userLocality = "Balasore, Odisha",
                                rating = rating,
                                comment = comment
                            )
                        )
                    }
                },
                onNavigateBack = { detailModalSpot = null },
                onToggleFavorite = {
                    coroutineScope.launch {
                        tourismRepository.toggleFavorite(liveSpot.id, liveSpot.isFavorite)
                    }
                },
                onExploreWithMaps = {
                    TourismMapDirectionsHelper.launchDirections(
                        context = context,
                        spotName = liveSpot.name,
                        destLat = liveSpot.latitude,
                        destLng = liveSpot.longitude
                    )
                },
                selectedLanguage = language
            )
        }
    }

    reviewModalSpot?.let { spot ->
        TourismSpotReviewsAndDirectionsSheet(
            spotId = spot.id,
            spotName = if (isOdia && spot.odiaName.isNotBlank()) spot.odiaName else spot.name,
            spotCategory = spot.category,
            spotLocation = spot.highlights.ifBlank { "Balasore District, Odisha" },
            spotLatitude = spot.latitude,
            spotLongitude = spot.longitude,
            baselineRating = 4.8,
            language = language,
            onDismiss = { reviewModalSpot = null }
        )
    }

    if (showRoutePlannerSheet && dbHotspots.size >= 2) {
        BalasoreLandmarkRoutePlannerSheet(
            hotspots = dbHotspots,
            initialOriginId = selectedHotspot?.id,
            language = language,
            onDismiss = { showRoutePlannerSheet = false }
        )
    }
}

@Composable
private fun MapControlCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        shape = CircleShape,
        color = containerColor,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun CivicEyeMapPinPreviewCard(
    report: CivicReportEntity,
    isOdia: Boolean,
    onNavigate: () -> Unit,
    onOpenCivicMap: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val style = CivicPinStatusStyle.resolve(report.status)
    val accent = Color(style.primaryColor)
    val statusIcon = when (style) {
        CivicPinStatusStyle.PENDING -> Icons.Default.Schedule
        CivicPinStatusStyle.IN_PROGRESS -> Icons.Default.Engineering
        CivicPinStatusStyle.RESOLVED -> Icons.Default.CheckCircle
    }
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("tourism_osm_civic_pin_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accent.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Civic Eye • ${if (isOdia) style.labelOr else style.labelEn}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = report.category,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("tourism_osm_civic_card_close")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Civic Eye pin details"
                    )
                }
            }

            Text(
                text = report.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = report.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${report.wardLocation} • ${report.assignedDepartment}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ThumbUp,
                        contentDescription = "Upvotes",
                        tint = accent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "${report.upvotesCount}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onNavigate,
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tourism_osm_civic_navigate_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Navigation,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isOdia) "ସ୍ଥାନକୁ ଯାଆନ୍ତୁ" else "Navigate",
                        fontWeight = FontWeight.Bold
                    )
                }
                if (onOpenCivicMap != null) {
                    OutlinedButton(
                        onClick = onOpenCivicMap,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tourism_osm_open_civic_tracker_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ReportProblem,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isOdia) "ସିଭିକ୍ ଟ୍ରାକର" else "Civic Tracker",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

/**
 * Performs a non-blocking, public read sync from Cloud Firestore `/tourism_hotspots`
 * (aligned with the tourism schema) and merges updates into Room `tourism_hotspots` while
 * preserving local favorite flags. Silently falls back to Room cache when offline.
 */
private suspend fun syncCloudTourismHotspotsIntoRoom(
    appContext: android.content.Context,
    repository: TourismRepository
) {
    runCatching {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            return
        }
        val dbId = com.example.data.firebase.getFirestoreDatabaseId(appContext)
        val snapshot = FirebaseFirestore.getInstance(dbId)
            .collection("tourism_hotspots")
            .limit(30)
            .get()
            .await()

        if (snapshot.isEmpty) return

        val cloudEntities = snapshot.documents.mapNotNull { doc ->
            val lat = doc.getDouble("latitude") ?: return@mapNotNull null
            val lon = doc.getDouble("longitude") ?: return@mapNotNull null
            val nameEn = doc.getString("nameEn")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val spotId = doc.getString("spotId")?.takeIf { it.isNotBlank() } ?: doc.id
            val existing = repository.getHotspotByIdSync(spotId)

            HotspotEntity(
                id = spotId,
                name = nameEn,
                odiaName = doc.getString("nameOr").orEmpty(),
                hindiName = nameEn,
                category = doc.getString("category").orEmpty().ifBlank { "Heritage" },
                shortDescription = doc.getString("shortDescription").orEmpty(),
                fullDescription = doc.getString("description").orEmpty(),
                highlights = doc.getString("address").orEmpty(),
                distanceKmFromBls = (doc.getDouble("distanceFromBlsKm") ?: 0.0).toInt(),
                bestTimeToVisit = doc.getString("bestSeason").orEmpty().ifBlank { "October to March" },
                timings = doc.getString("visitingHours").orEmpty().ifBlank { "6:00 AM - 6:00 PM" },
                entryFee = doc.getLong("entryFeeInr")?.let { fee -> if (fee <= 0L) "Free Entry" else "₹$fee" } ?: "Free Entry",
                specialty = doc.getString("address").orEmpty(),
                localTip = "Synced from Balasore Tourism Module Database.",
                latitude = lat,
                longitude = lon,
                isFavorite = existing?.isFavorite ?: false,
                timestamp = System.currentTimeMillis()
            )
        }

        if (cloudEntities.isNotEmpty()) {
            repository.insertHotspots(cloudEntities)
        }
    }
}
