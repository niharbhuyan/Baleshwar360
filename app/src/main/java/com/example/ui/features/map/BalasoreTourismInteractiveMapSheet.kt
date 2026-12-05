package com.example.ui.features.map

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.CivicReportEntity
import com.example.data.repository.DefaultData
import com.example.data.maps.BalasoreGeoNewsLocation
import com.example.data.maps.BalasoreInteractiveMapDataSource
import com.example.data.maps.BalasoreWeatherAlertZone
import com.example.data.model.AppLanguage
import com.example.data.model.CycloneShelter
import com.example.data.model.FirestoreUserReport
import com.example.data.model.Hotspot
import com.example.data.notification.HeritageGeofenceEvaluation
import com.example.data.notification.HeritageGeofenceManager
import com.example.data.repository.BalasoreRepository
import com.example.data.repository.toEntity
import com.example.ui.screens.CivicEyeLayersMapHelper
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.LatLng
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import kotlin.math.*

enum class BalasoreMapLayer(val label: String) {
    ALL("All Layers"),
    CIVIC_EYE("Civic Eye Issues"),
    NEWS_LOCATIONS("News Locations"),
    WEATHER_ALERTS("Weather Alert Areas"),
    HOTSPOTS("Tourism Hotspots"),
    CYCLONE_SHELTERS("Cyclone Shelters"),
    POLICE_STATIONS("Police Stations"),
    HOSPITALS("Hospitals")
}

data class BalasoreCivicPoi(
    val id: String,
    val name: String,
    val layer: BalasoreMapLayer,
    val latitude: Double,
    val longitude: Double,
    val subtitle: String,
    val contactPhone: String
)

private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2.0) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
    return 2 * r * asin(sqrt(a))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BalasoreTourismInteractiveMapSheet(
    language: AppLanguage = AppLanguage.ENGLISH,
    onClose: () -> Unit = {},
    hotspots: List<Hotspot> = BalasoreRepository.hotspots,
    cycloneShelters: List<CycloneShelter> = BalasoreRepository.cycloneShelters,
    civicReports: List<CivicReportEntity> = emptyList(),
    firestoreCivicReports: List<FirestoreUserReport> = emptyList(),
    isOdia: Boolean = (language == AppLanguage.ODIA),
    initialSelectedHotspot: Hotspot? = null,
    onSelectHotspotForDetail: (Hotspot) -> Unit = {},
    onDismiss: () -> Unit = onClose
) {
    var activeLayer by remember { mutableStateOf(BalasoreMapLayer.ALL) }
    var selectedCivicStatus by remember { mutableStateOf<CivicPinStatusStyle?>(null) }
    var userLat by remember { mutableStateOf(21.4934) }
    var userLon by remember { mutableStateOf(86.9325) }
    var selectedHotspotModal by remember(hotspots, initialSelectedHotspot) {
        mutableStateOf<Hotspot?>(initialSelectedHotspot ?: hotspots.firstOrNull())
    }
    var reviewModalHotspot by remember { mutableStateOf<Hotspot?>(null) }
    var selectedCivicModal by remember { mutableStateOf<CivicReportEntity?>(null) }
    var selectedNewsModal by remember { mutableStateOf<BalasoreGeoNewsLocation?>(null) }
    var selectedWeatherZoneModal by remember { mutableStateOf<BalasoreWeatherAlertZone?>(null) }
    var selectedPoiSummary by remember {
        mutableStateOf<String?>(
            initialSelectedHotspot?.let { "${it.name} • ${it.location}" }
        )
    }

    val geoNewsList = remember { BalasoreInteractiveMapDataSource.BALASORE_GEO_NEWS_LOCATIONS }
    val weatherZonesList = remember { BalasoreInteractiveMapDataSource.BALASORE_WEATHER_ALERT_ZONES }
    val mergedCivicReports = remember(civicReports, firestoreCivicReports) {
        val merged = CivicEyeLayersMapHelper.mergeCivicEyeReports(civicReports, firestoreCivicReports)
        merged.ifEmpty { DefaultData.getDefaultCivicReports() }
            .filter { it.latitude != null && it.longitude != null }
    }

    val civicPois = remember(cycloneShelters, hotspots, geoNewsList, weatherZonesList, isOdia) {
        val list = mutableListOf(
            BalasoreCivicPoi("cs_1", "Chandipur Multipurpose Cyclone Shelter", BalasoreMapLayer.CYCLONE_SHELTERS, 21.4450, 87.0155, "Capacity: 1200 • OSDMA Coastal Shelter", "06782-270012"),
            BalasoreCivicPoi("cs_2", "Balaramgadi Coastal Cyclone Shelter", BalasoreMapLayer.CYCLONE_SHELTERS, 21.4712, 87.0398, "Capacity: 950 • Harbor Evacuation Point", "06782-270108"),
            BalasoreCivicPoi("cs_3", "Talsari-Udayapur Cyclone Shelter", BalasoreMapLayer.CYCLONE_SHELTERS, 21.6085, 87.4520, "Capacity: 1100 • Bhograi Coastal Block", "06781-253210"),
            BalasoreCivicPoi("ps_1", "Chandipur Marine Police Station", BalasoreMapLayer.POLICE_STATIONS, 21.4510, 87.0220, "24x7 Coastal Patrol & Tourist Safety", "112 / 06782-270033"),
            BalasoreCivicPoi("ps_2", "Sahadevkhunta Model Police Station", BalasoreMapLayer.POLICE_STATIONS, 21.4988, 86.9310, "Balasore Town HQ & Railway Corridor", "06782-262040"),
            BalasoreCivicPoi("ps_3", "Town Police Station Balasore", BalasoreMapLayer.POLICE_STATIONS, 21.4895, 86.9380, "City Emergency Response Unit", "06782-262223"),
            BalasoreCivicPoi("hp_1", "Fakir Mohan Medical College & Hospital (FMMCH)", BalasoreMapLayer.HOSPITALS, 21.4922, 86.9248, "24x7 Trauma, Anti-Venom & ICU Center", "108 / 06782-262007"),
            BalasoreCivicPoi("hp_2", "CHC Chandipur Coastal Health Center", BalasoreMapLayer.HOSPITALS, 21.4480, 87.0090, "Primary Emergency & Marine First Aid", "06782-270045"),
            BalasoreCivicPoi("hp_3", "Jyoti Hospital Kuruda", BalasoreMapLayer.HOSPITALS, 21.4640, 86.8980, "NH-16 Highway Multi-Specialty Care", "06782-255890")
        )
        cycloneShelters.forEachIndexed { idx, shelter ->
            val latOffset = (idx + 1) * 0.011
            val lonOffset = (idx + 1) * 0.009
            list.add(
                BalasoreCivicPoi(
                    id = "shelter_dyn_$idx",
                    name = shelter.name,
                    layer = BalasoreMapLayer.CYCLONE_SHELTERS,
                    latitude = 21.4550 + latOffset,
                    longitude = 87.0050 + lonOffset,
                    subtitle = "${shelter.block} • Capacity: ${shelter.capacityPeople}",
                    contactPhone = shelter.phone
                )
            )
        }
        hotspots.forEachIndexed { idx, h ->
            val lat = if (h.latitude > 1.0) h.latitude else 21.4446 + (idx * 0.018)
            val lon = if (h.longitude > 1.0) h.longitude else 87.0149 - (idx * 0.022)
            list.add(
                BalasoreCivicPoi(
                    id = "hotspot_${h.id}",
                    name = if (isOdia && h.odiaName.isNotBlank()) h.odiaName else h.name,
                    layer = BalasoreMapLayer.HOTSPOTS,
                    latitude = lat,
                    longitude = lon,
                    subtitle = "${h.category} • ${h.location}",
                    contactPhone = h.timing
                )
            )
        }
        geoNewsList.forEach { news ->
            list.add(
                BalasoreCivicPoi(
                    id = "news_${news.id}",
                    name = "📰 ${if (isOdia) news.headlineOr else news.headlineEn}",
                    layer = BalasoreMapLayer.NEWS_LOCATIONS,
                    latitude = news.latitude,
                    longitude = news.longitude,
                    subtitle = "${news.locationNameEn} • ${news.category} (${news.publishedTimeAgo})",
                    contactPhone = news.sourceReporter
                )
            )
        }
        weatherZonesList.forEach { wx ->
            list.add(
                BalasoreCivicPoi(
                    id = "wx_${wx.id}",
                    name = "${wx.emoji} [${wx.severity}] ${if (isOdia) wx.alertTitleOr else wx.alertTitleEn}",
                    layer = BalasoreMapLayer.WEATHER_ALERTS,
                    latitude = wx.centerLat,
                    longitude = wx.centerLng,
                    subtitle = "${wx.zoneNameEn} • Wind ${wx.windSpeedKmh} km/h • Rain ${wx.expectedRainfallMm} mm",
                    contactPhone = wx.nearestShelterPhone
                )
            )
        }
        list
    }

    val sheetContext = LocalContext.current
    val hasGoogleMapsKey = remember(sheetContext) { hasValidGoogleMapsApiKey(sheetContext) }
    val sheetGoogleController = remember { BalasoreGoogleMapController() }
    var isCachedOfflineMode by remember {
        mutableStateOf(
            com.example.data.maps.BalasoreOfflineTileCacheManager.isCachedOfflineMapMode(
                context = sheetContext,
                defaultOffline = false
            )
        )
    }
    val useGoogleMapsSheet = hasGoogleMapsKey && !isCachedOfflineMode
    // Radius-based proximity filtering (null = All, 5.0 = Within 5km, 10.0 = Within 10km, 25.0 = Within 25km)
    var selectedRadiusKm by remember { mutableStateOf<Double?>(null) }

    // 500-meter Heritage Geofencing state & permission launcher
    val sheetHeritageEntities = remember(hotspots) {
        HeritageGeofenceManager.filterHeritageHotspots(hotspots.map { it.toEntity() })
    }
    var sheetHeritageGeofenceEnabled by remember(sheetContext) {
        mutableStateOf(
            HeritageGeofenceManager.isEnabled(sheetContext) &&
                HeritageGeofenceManager.hasLocationPermission(sheetContext)
        )
    }
    var sheetHeritageEval by remember { mutableStateOf<HeritageGeofenceEvaluation?>(null) }
    val sheetGeofencePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val locGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            HeritageGeofenceManager.hasLocationPermission(sheetContext)
        if (locGranted) {
            val count = HeritageGeofenceManager.registerHeritageGeofences(sheetContext, sheetHeritageEntities)
            sheetHeritageGeofenceEnabled = true
            Toast.makeText(sheetContext, "Heritage 500m Geofence Active ($count sites)", Toast.LENGTH_SHORT).show()
        } else {
            sheetHeritageGeofenceEnabled = false
            Toast.makeText(sheetContext, "Allow Location & Notifications for 500m Heritage alerts", Toast.LENGTH_LONG).show()
        }
    }

    DisposableEffect(sheetHeritageGeofenceEnabled, sheetHeritageEntities, language) {
        if (!sheetHeritageGeofenceEnabled || sheetHeritageEntities.isEmpty() || !HeritageGeofenceManager.hasLocationPermission(sheetContext)) {
            onDispose { }
        } else {
            HeritageGeofenceManager.registerHeritageGeofences(sheetContext, sheetHeritageEntities)
            val listener = HeritageGeofenceManager.startForegroundLocationUpdates(sheetContext) { loc ->
                userLat = loc.latitude
                userLon = loc.longitude
                sheetHeritageEval = HeritageGeofenceManager.evaluateLocationAgainstHeritageGeofences(
                    context = sheetContext,
                    userLat = loc.latitude,
                    userLng = loc.longitude,
                    hotspots = sheetHeritageEntities,
                    language = language
                )
            }
            onDispose {
                HeritageGeofenceManager.stopForegroundLocationUpdates(sheetContext, listener)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isOdia) "ବାଲେଶ୍ୱର ଇଣ୍ଟରାକ୍ଟିଭ୍ ମାନଚିତ୍ର (ଖବର, ପାଣିପାଗ ଓ ପର୍ଯ୍ୟଟନ)" else "Balasore Interactive Map (News, Weather & Hotspots)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isOdia) "ଖବର ସ୍ଥାନ, ପାଣିପାଗ ସତର୍କତା ଅଞ୍ଚଳ ଓ ପର୍ଯ୍ୟଟନ ସ୍ଥଳୀ ମାର୍କର" else "Clickable News Locations (${geoNewsList.size}), Weather Alert Zones (${weatherZonesList.size}) & Hotspots (${hotspots.size})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close Map")
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // MapView Settings Toggle Switch: 'Live Online Map' vs 'Cached Offline Map'
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isCachedOfflineMode) {
                                "Cached Offline Map Mode (OSM)"
                            } else if (useGoogleMapsSheet) {
                                "Google Maps SDK • Live Interactive Mode"
                            } else {
                                "Live Online Map Mode"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isCachedOfflineMode) {
                                "Using cached offline tiles • Saves data & works without connectivity"
                            } else if (useGoogleMapsSheet) {
                                "Tap any pin for description, entry fee & timings • Switch on for Offline OSM"
                            } else {
                                "Streaming live online tiles • Switch to Cached Offline Map to save data"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isCachedOfflineMode,
                        onCheckedChange = { checked ->
                            isCachedOfflineMode = checked
                            com.example.data.maps.BalasoreOfflineTileCacheManager.setCachedOfflineMapMode(sheetContext, checked)
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = activeLayer == BalasoreMapLayer.ALL,
                    onClick = { activeLayer = BalasoreMapLayer.ALL },
                    label = { Text("All") }
                )
                FilterChip(
                    selected = activeLayer == BalasoreMapLayer.CIVIC_EYE,
                    onClick = {
                        activeLayer = BalasoreMapLayer.CIVIC_EYE
                        selectedCivicModal = mergedCivicReports.firstOrNull()
                        selectedNewsModal = null
                        selectedWeatherZoneModal = null
                        selectedHotspotModal = null
                    },
                    leadingIcon = { Icon(Icons.Default.ReportProblem, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(if (isOdia) "ସିଭିକ୍ ଆଇ (${mergedCivicReports.size})" else "Civic Eye (${mergedCivicReports.size})") },
                    modifier = Modifier.testTag("map_filter_civic_eye_chip")
                )
                FilterChip(
                    selected = activeLayer == BalasoreMapLayer.NEWS_LOCATIONS,
                    onClick = {
                        activeLayer = BalasoreMapLayer.NEWS_LOCATIONS
                        selectedNewsModal = geoNewsList.firstOrNull()
                        selectedWeatherZoneModal = null
                        selectedHotspotModal = null
                    },
                    label = { Text("📰 News (${geoNewsList.size})") },
                    modifier = Modifier.testTag("map_filter_news_locations_chip")
                )
                FilterChip(
                    selected = activeLayer == BalasoreMapLayer.WEATHER_ALERTS,
                    onClick = {
                        activeLayer = BalasoreMapLayer.WEATHER_ALERTS
                        selectedWeatherZoneModal = weatherZonesList.firstOrNull()
                        selectedNewsModal = null
                        selectedHotspotModal = null
                    },
                    label = { Text("⛈️ Weather Alerts (${weatherZonesList.size})") },
                    modifier = Modifier.testTag("map_filter_weather_alerts_chip")
                )
                FilterChip(
                    selected = activeLayer == BalasoreMapLayer.HOTSPOTS,
                    onClick = {
                        activeLayer = BalasoreMapLayer.HOTSPOTS
                        selectedHotspotModal = hotspots.firstOrNull()
                        selectedNewsModal = null
                        selectedWeatherZoneModal = null
                    },
                    leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Hotspots (${hotspots.size})") },
                    modifier = Modifier.testTag("map_filter_hotspots_chip")
                )
                FilterChip(
                    selected = activeLayer == BalasoreMapLayer.CYCLONE_SHELTERS,
                    onClick = { activeLayer = BalasoreMapLayer.CYCLONE_SHELTERS },
                    leadingIcon = { Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Shelters") }
                )
                FilterChip(
                    selected = activeLayer == BalasoreMapLayer.POLICE_STATIONS,
                    onClick = { activeLayer = BalasoreMapLayer.POLICE_STATIONS },
                    leadingIcon = { Icon(Icons.Default.LocalPolice, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Police") }
                )
                FilterChip(
                    selected = activeLayer == BalasoreMapLayer.HOSPITALS,
                    onClick = { activeLayer = BalasoreMapLayer.HOSPITALS },
                    leadingIcon = { Icon(Icons.Default.LocalHospital, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Hospitals") }
                )
            }

            // Radius-Based Proximity Filter Bar (Within 5km, 10km, 25km, All)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isOdia) "📍 ଦୂରତା ଫିଲ୍ଟର:" else "📍 Radius Filter:",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                val radiusOptions = listOf(
                    null to (if (isOdia) "ସମସ୍ତ (All)" else "All Distances"),
                    5.0 to "Within 5 km",
                    10.0 to "Within 10 km",
                    25.0 to "Within 25 km"
                )
                radiusOptions.forEach { (radiusVal, label) ->
                    val tagSuffix = radiusVal?.toInt()?.let { "${it}km" } ?: "all"
                    FilterChip(
                        selected = selectedRadiusKm == radiusVal,
                        onClick = { selectedRadiusKm = radiusVal },
                        label = {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (selectedRadiusKm == radiusVal) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier.testTag("map_radius_filter_$tagSuffix")
                    )
                }
                FilterChip(
                    selected = sheetHeritageGeofenceEnabled,
                    onClick = {
                        if (sheetHeritageGeofenceEnabled) {
                            HeritageGeofenceManager.unregisterHeritageGeofences(sheetContext, sheetHeritageEntities)
                            sheetHeritageGeofenceEnabled = false
                            sheetHeritageEval = null
                        } else {
                            val needed = buildList {
                                if (!HeritageGeofenceManager.hasLocationPermission(sheetContext)) {
                                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !HeritageGeofenceManager.hasNotificationPermission(sheetContext)
                                ) {
                                    add(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                            if (needed.isNotEmpty()) {
                                sheetGeofencePermLauncher.launch(needed.toTypedArray())
                            } else {
                                HeritageGeofenceManager.registerHeritageGeofences(sheetContext, sheetHeritageEntities)
                                sheetHeritageGeofenceEnabled = true
                            }
                        }
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (sheetHeritageGeofenceEnabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsNone,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (isOdia) "ଐତିହ୍ୟ ୫୦୦ମି" else "Heritage 500m Alert",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFF4F46E5),
                        selectedLabelColor = Color.White,
                        selectedLeadingIconColor = Color(0xFFFDE68A)
                    ),
                    modifier = Modifier.testTag("interactive_sheet_heritage_geofence_chip")
                )
            }

            // Civic Eye Pin Status Sub-Filter (Pending, In Progress, Resolved) when Civic Eye pins are visible
            if (activeLayer == BalasoreMapLayer.ALL || activeLayer == BalasoreMapLayer.CIVIC_EYE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isOdia) "ସିଭିକ୍ ପିନ୍:" else "Civic Pins:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilterChip(
                        selected = selectedCivicStatus == null,
                        onClick = { selectedCivicStatus = null },
                        label = { Text("All (${mergedCivicReports.size})", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = selectedCivicStatus == CivicPinStatusStyle.PENDING,
                        onClick = {
                            selectedCivicStatus = if (selectedCivicStatus == CivicPinStatusStyle.PENDING) null else CivicPinStatusStyle.PENDING
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(14.dp))
                        },
                        label = { Text("Pending", fontSize = 11.sp) },
                        modifier = Modifier.testTag("interactive_map_civic_pending_chip")
                    )
                    FilterChip(
                        selected = selectedCivicStatus == CivicPinStatusStyle.IN_PROGRESS,
                        onClick = {
                            selectedCivicStatus = if (selectedCivicStatus == CivicPinStatusStyle.IN_PROGRESS) null else CivicPinStatusStyle.IN_PROGRESS
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Engineering, contentDescription = null, tint = Color(0xFF0284C7), modifier = Modifier.size(14.dp))
                        },
                        label = { Text("In Progress", fontSize = 11.sp) },
                        modifier = Modifier.testTag("interactive_map_civic_in_progress_chip")
                    )
                    FilterChip(
                        selected = selectedCivicStatus == CivicPinStatusStyle.RESOLVED,
                        onClick = {
                            selectedCivicStatus = if (selectedCivicStatus == CivicPinStatusStyle.RESOLVED) null else CivicPinStatusStyle.RESOLVED
                        },
                        leadingIcon = {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF15803D), modifier = Modifier.size(14.dp))
                        },
                        label = { Text("Resolved", fontSize = 11.sp) },
                        modifier = Modifier.testTag("interactive_map_civic_resolved_chip")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (useGoogleMapsSheet) {
                    val visibleHotspotEntities = remember(hotspots, activeLayer, userLat, userLon, selectedRadiusKm) {
                        if (activeLayer != BalasoreMapLayer.ALL && activeLayer != BalasoreMapLayer.HOTSPOTS) {
                            emptyList()
                        } else {
                            hotspots.mapIndexedNotNull { idx, h ->
                                val lat = if (h.latitude > 1.0) h.latitude else 21.4446 + (idx * 0.018)
                                val lon = if (h.longitude > 1.0) h.longitude else 87.0149 - (idx * 0.022)
                                val distKm = haversineKm(userLat, userLon, lat, lon)
                                if (selectedRadiusKm != null && distKm > selectedRadiusKm!!) {
                                    null
                                } else {
                                    h.toEntity().copy(
                                        latitude = lat,
                                        longitude = lon,
                                        distanceKmFromBls = distKm.roundToInt()
                                    )
                                }
                            }
                        }
                    }
                    val visibleCivicEntities = remember(mergedCivicReports, activeLayer, selectedCivicStatus, userLat, userLon, selectedRadiusKm) {
                        if (activeLayer != BalasoreMapLayer.ALL && activeLayer != BalasoreMapLayer.CIVIC_EYE) {
                            emptyList()
                        } else {
                            mergedCivicReports.filter { rep ->
                                val rLat = rep.latitude ?: return@filter false
                                val rLon = rep.longitude ?: return@filter false
                                val style = CivicPinStatusStyle.resolve(rep.status)
                                val matchesStatus = selectedCivicStatus == null || selectedCivicStatus == style
                                val distKm = haversineKm(userLat, userLon, rLat, rLon)
                                matchesStatus && (selectedRadiusKm == null || distKm <= selectedRadiusKm!!)
                            }
                        }
                    }
                    val visibleWeatherZones = remember(weatherZonesList, activeLayer, userLat, userLon, selectedRadiusKm) {
                        if (activeLayer != BalasoreMapLayer.ALL && activeLayer != BalasoreMapLayer.WEATHER_ALERTS) {
                            emptyList()
                        } else {
                            weatherZonesList.filter { wx ->
                                val distKm = haversineKm(userLat, userLon, wx.centerLat, wx.centerLng)
                                selectedRadiusKm == null || distKm <= selectedRadiusKm!!
                            }
                        }
                    }
                    val visibleExtraPois = remember(civicPois, activeLayer, userLat, userLon, selectedRadiusKm) {
                        civicPois.filter { poi ->
                            poi.layer != BalasoreMapLayer.HOTSPOTS &&
                                (activeLayer == BalasoreMapLayer.ALL || poi.layer == activeLayer) &&
                                (selectedRadiusKm == null || haversineKm(userLat, userLon, poi.latitude, poi.longitude) <= selectedRadiusKm!!)
                        }
                    }

                    BalasoreGoogleTourismMapView(
                        hotspots = visibleHotspotEntities,
                        civicReports = visibleCivicEntities,
                        extraPois = visibleExtraPois,
                        weatherZones = visibleWeatherZones,
                        heritageGeofenceSpots = if (sheetHeritageGeofenceEnabled) sheetHeritageEntities else emptyList(),
                        triggeredHeritageIds = sheetHeritageEval?.insideMatches?.map { it.spot.id }?.toSet().orEmpty(),
                        heritageGeofenceRadiusMeters = HeritageGeofenceManager.HERITAGE_GEOFENCE_RADIUS_METERS.toDouble(),
                        radiusCenter = LatLng(userLat, userLon),
                        radiusKm = selectedRadiusKm,
                        selectedHotspotId = selectedHotspotModal?.id,
                        selectedCivicReportId = selectedCivicModal?.id,
                        language = language,
                        mapType = GoogleMap.MAP_TYPE_NORMAL,
                        initialCenter = LatLng(userLat, userLon),
                        initialZoom = 11.4f,
                        controller = sheetGoogleController,
                        onHotspotSelected = { tappedEntity ->
                            val matched = hotspots.find { it.id == tappedEntity.id }
                            if (matched != null) {
                                selectedHotspotModal = matched
                                selectedCivicModal = null
                                selectedNewsModal = null
                                selectedWeatherZoneModal = null
                                selectedPoiSummary = "${matched.name} • ${matched.location} • ${matched.timing}"
                            }
                        },
                        onHotspotInfoWindowClick = { tappedEntity ->
                            val matched = hotspots.find { it.id == tappedEntity.id }
                            if (matched != null) {
                                selectedHotspotModal = matched
                                onSelectHotspotForDetail(matched)
                            }
                        },
                        onCivicReportSelected = { tappedCivic ->
                            val style = CivicPinStatusStyle.resolve(tappedCivic.status)
                            selectedCivicModal = tappedCivic
                            selectedHotspotModal = null
                            selectedNewsModal = null
                            selectedWeatherZoneModal = null
                            selectedPoiSummary = "[${style.labelEn}] ${tappedCivic.title} • ${tappedCivic.wardLocation}"
                        },
                        onExtraPoiSelected = { poi ->
                            val matchedNews = geoNewsList.find { "news_${it.id}" == poi.id }
                            val matchedWx = weatherZonesList.find { "wx_${it.id}" == poi.id }
                            selectedPoiSummary = "${poi.name} • ${poi.subtitle} (${poi.contactPhone})"
                            when {
                                matchedNews != null -> {
                                    selectedNewsModal = matchedNews
                                    selectedCivicModal = null
                                    selectedWeatherZoneModal = null
                                    selectedHotspotModal = null
                                }
                                matchedWx != null -> {
                                    selectedWeatherZoneModal = matchedWx
                                    selectedCivicModal = null
                                    selectedNewsModal = null
                                    selectedHotspotModal = null
                                }
                            }
                        },
                        onWeatherZoneClick = { wxZone ->
                            selectedWeatherZoneModal = wxZone
                            selectedCivicModal = null
                            selectedNewsModal = null
                            selectedHotspotModal = null
                            selectedPoiSummary = "${wxZone.emoji} ${wxZone.alertTitleEn} • Wind ${wxZone.windSpeedKmh} km/h • Rain ${wxZone.expectedRainfallMm} mm"
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("interactive_sheet_google_map_view")
                    )
                } else {
                val sheetTileProvider = remember {
                    com.example.data.maps.BalasoreOsmOfflineTileProvider(sheetContext.applicationContext ?: sheetContext)
                }
                var sheetMapView by remember { mutableStateOf<MapView?>(null) }

                DisposableEffect(Unit) {
                    onDispose {
                        try {
                            sheetMapView?.onPause()
                            sheetMapView?.onDetach()
                            sheetTileProvider.detach()
                        } catch (_: Exception) {}
                    }
                }

                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        Configuration.getInstance().userAgentValue = ctx.packageName
                        MapView(ctx, sheetTileProvider).apply {
                            sheetMapView = this
                            setTileSource(TileSourceFactory.MAPNIK)
                            setUseDataConnection(!isCachedOfflineMode)
                            setMultiTouchControls(true)
                            com.example.data.maps.BalasoreOsmDarkStyleHelper.applyMapColorStyle(this, true)
                            controller.setZoom(11.4)
                            controller.setCenter(GeoPoint(userLat, userLon))
                        }
                    },
                    update = { mapView ->
                        mapView.setUseDataConnection(!isCachedOfflineMode)
                        com.example.data.maps.BalasoreOsmDarkStyleHelper.applyMapColorStyle(mapView, true)
                        mapView.overlays.clear()

                        // Draw 500-meter Heritage Geofence circles on OSMDroid fallback
                        if (sheetHeritageGeofenceEnabled) {
                            val triggeredIds = sheetHeritageEval?.insideMatches?.map { it.spot.id }?.toSet().orEmpty()
                            sheetHeritageEntities.forEach { hSpot ->
                                val isTriggered = hSpot.id in triggeredIds
                                val geofencePolygon = Polygon(mapView).apply {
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
                                    outlinePaint.strokeWidth = 4f
                                    title = "500m Heritage Geofence • ${hSpot.name}"
                                }
                                mapView.overlays.add(geofencePolygon)
                            }
                        }

                        // Draw Weather Alert Area circular polygons when All or Weather Alerts layer is active
                        if (activeLayer == BalasoreMapLayer.ALL || activeLayer == BalasoreMapLayer.WEATHER_ALERTS) {
                            weatherZonesList.forEach { wxZone ->
                                val distKm = haversineKm(userLat, userLon, wxZone.centerLat, wxZone.centerLng)
                                if (selectedRadiusKm == null || distKm <= selectedRadiusKm!!) {
                                    val circlePoints = Polygon.pointsAsCircle(
                                        GeoPoint(wxZone.centerLat, wxZone.centerLng),
                                        wxZone.radiusMeters
                                    )
                                    val strokeColor = when (wxZone.severity) {
                                        "CRITICAL" -> android.graphics.Color.rgb(220, 38, 38)
                                        "SEVERE" -> android.graphics.Color.rgb(234, 88, 12)
                                        else -> android.graphics.Color.rgb(217, 119, 6)
                                    }
                                    val fillColor = when (wxZone.severity) {
                                        "CRITICAL" -> android.graphics.Color.argb(58, 220, 38, 38)
                                        "SEVERE" -> android.graphics.Color.argb(52, 234, 88, 12)
                                        else -> android.graphics.Color.argb(45, 217, 119, 6)
                                    }
                                    val polygon = Polygon(mapView).apply {
                                        points = circlePoints
                                        fillPaint.color = fillColor
                                        outlinePaint.color = strokeColor
                                        outlinePaint.strokeWidth = 4f
                                        title = "${wxZone.emoji} [${wxZone.severity}] ${wxZone.alertTitleEn}"
                                        setOnClickListener { _, _, _ ->
                                            selectedWeatherZoneModal = wxZone
                                            selectedNewsModal = null
                                            selectedHotspotModal = null
                                            selectedPoiSummary = "${wxZone.emoji} ${wxZone.alertTitleEn} • Wind ${wxZone.windSpeedKmh} km/h • Rain ${wxZone.expectedRainfallMm} mm"
                                            true
                                        }
                                    }
                                    mapView.overlays.add(polygon)
                                }
                            }
                        }

                        val userMarker = Marker(mapView).apply {
                            position = GeoPoint(userLat, userLon)
                            title = "Your Current Location (Balasore)"
                            snippet = "GPS: ${String.format("%.4f", userLat)}, ${String.format("%.4f", userLon)}"
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        }
                        mapView.overlays.add(userMarker)

                        val filtered = civicPois.filter { poi ->
                            val matchesLayer = activeLayer == BalasoreMapLayer.ALL || poi.layer == activeLayer
                            val distKm = haversineKm(userLat, userLon, poi.latitude, poi.longitude)
                            val matchesRadius = selectedRadiusKm == null || distKm <= selectedRadiusKm!!
                            matchesLayer && matchesRadius
                        }

                        filtered.forEach { poi ->
                            val distKm = haversineKm(userLat, userLon, poi.latitude, poi.longitude)
                            val matchedSpot = hotspots.find { "hotspot_${it.id}" == poi.id }
                            val marker = Marker(mapView).apply {
                                position = GeoPoint(poi.latitude, poi.longitude)
                                title = "${poi.name} (${String.format("%.1f km", distKm)})"
                                snippet = "${poi.subtitle} • ${poi.contactPhone}"
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                if (matchedSpot != null) {
                                    val spotEntity = matchedSpot.toEntity()
                                    icon = BalasoreTourismMarkerIconFactory.createDrawable(
                                        context = sheetContext,
                                        category = matchedSpot.category,
                                        spotName = matchedSpot.name,
                                        isSelected = selectedHotspotModal?.id == matchedSpot.id,
                                        isFavorite = matchedSpot.isFeatured
                                    )
                                    setInfoWindowAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_TOP)
                                    infoWindow = TourismHotspotInfoWindow(
                                        mapView = mapView,
                                        hotspot = spotEntity,
                                        language = language,
                                        onViewDetails = {
                                            selectedHotspotModal = matchedSpot
                                            selectedNewsModal = null
                                            selectedWeatherZoneModal = null
                                            onSelectHotspotForDetail(matchedSpot)
                                        },
                                        onNavigate = {
                                            TourismMapDirectionsHelper.launchDirections(
                                                context = sheetContext,
                                                spotName = matchedSpot.name,
                                                destLat = poi.latitude,
                                                destLng = poi.longitude
                                            )
                                        }
                                    )
                                }
                                setOnMarkerClickListener { m, _ ->
                                    m.showInfoWindow()
                                    selectedPoiSummary = "${poi.name} • ${String.format("%.1f km away", distKm)} • ${poi.subtitle} (${poi.contactPhone})"
                                    val matchedNews = geoNewsList.find { "news_${it.id}" == poi.id }
                                    val matchedWx = weatherZonesList.find { "wx_${it.id}" == poi.id }
                                    when {
                                        matchedNews != null -> {
                                            selectedNewsModal = matchedNews
                                            selectedWeatherZoneModal = null
                                            selectedHotspotModal = null
                                        }
                                        matchedWx != null -> {
                                            selectedWeatherZoneModal = matchedWx
                                            selectedNewsModal = null
                                            selectedHotspotModal = null
                                        }
                                        matchedSpot != null -> {
                                            selectedHotspotModal = matchedSpot
                                            selectedNewsModal = null
                                            selectedWeatherZoneModal = null
                                            onSelectHotspotForDetail(matchedSpot)
                                        }
                                    }
                                    true
                                }
                            }
                            mapView.overlays.add(marker)
                        }

                        // Render Civic Eye reported issue pins with distinct Pending / In-Progress / Resolved icons
                        if (activeLayer == BalasoreMapLayer.ALL || activeLayer == BalasoreMapLayer.CIVIC_EYE) {
                            mergedCivicReports.forEach { report ->
                                val repLat = report.latitude ?: return@forEach
                                val repLon = report.longitude ?: return@forEach
                                val statusStyle = CivicPinStatusStyle.resolve(report.status)
                                val matchesStatus = selectedCivicStatus == null || selectedCivicStatus == statusStyle
                                val distKm = haversineKm(userLat, userLon, repLat, repLon)
                                val matchesRadius = selectedRadiusKm == null || distKm <= selectedRadiusKm!!
                                if (matchesStatus && matchesRadius) {
                                    val civicMarker = buildCivicEyeOverlayMarker(
                                        mapView = mapView,
                                        context = sheetContext,
                                        report = report,
                                        language = language,
                                        isSelected = selectedCivicModal?.id == report.id,
                                        onMarkerTapped = { tapped ->
                                            selectedCivicModal = tapped
                                            selectedNewsModal = null
                                            selectedWeatherZoneModal = null
                                            selectedHotspotModal = null
                                            selectedPoiSummary = "[${statusStyle.labelEn}] ${tapped.title} • ${tapped.wardLocation}"
                                        }
                                    )
                                    mapView.overlays.add(civicMarker)
                                }
                            }
                        }
                        mapView.invalidate()
                    }
                )
                }

                SmallFloatingActionButton(
                    onClick = {
                        userLat = 21.4446
                        userLon = 87.0149
                        if (useGoogleMapsSheet) {
                            sheetGoogleController.animateTo(21.4446, 87.0149, 12.2f)
                        }
                        selectedPoiSummary = "Centered on Chandipur Coastline (21.4446° N, 87.0149° E)"
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp),
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(Icons.Default.MyLocation, contentDescription = "Recenter on User Location")
                }
            }

            // Tapped Marker Detail Modal: Civic Eye OR News Location OR Weather Alert Area OR Tourist Hotspot
            val activeCivic = selectedCivicModal
            val activeNews = selectedNewsModal
            val activeWx = selectedWeatherZoneModal
            val spot = selectedHotspotModal
            if (activeCivic != null) {
                val cStyle = CivicPinStatusStyle.resolve(activeCivic.status)
                val cAccent = Color(cStyle.primaryColor)
                val cIcon = when (cStyle) {
                    CivicPinStatusStyle.PENDING -> Icons.Default.Schedule
                    CivicPinStatusStyle.IN_PROGRESS -> Icons.Default.Engineering
                    CivicPinStatusStyle.RESOLVED -> Icons.Default.CheckCircle
                }
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, cAccent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("interactive_map_civic_modal")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = cAccent.copy(alpha = 0.14f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(cIcon, contentDescription = null, tint = cAccent, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = "Civic Eye • ${if (isOdia) cStyle.labelOr else cStyle.labelEn}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = cAccent
                                        )
                                    }
                                }
                                Text(
                                    text = activeCivic.category,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { selectedCivicModal = null }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Close Civic Eye Modal")
                            }
                        }
                        Text(
                            text = activeCivic.title,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.5.sp
                        )
                        Text(
                            text = activeCivic.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${activeCivic.wardLocation} • ▲ ${activeCivic.upvotesCount} upvotes",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    TourismMapDirectionsHelper.launchDirections(
                                        context = sheetContext,
                                        spotName = activeCivic.title,
                                        destLat = activeCivic.latitude ?: 21.4934,
                                        destLng = activeCivic.longitude ?: 86.9135
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = cAccent),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isOdia) "ସ୍ଥାନକୁ ଯାଆନ୍ତୁ" else "Navigate", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else if (activeNews != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEEF2FF)),
                    border = BorderStroke(1.dp, Color(0xFF4F46E5).copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("interactive_map_news_modal")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${activeNews.emoji} ${if (isOdia) activeNews.headlineOr else activeNews.headlineEn}",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.5.sp,
                                    color = Color(0xFF1E1B4B)
                                )
                                Text(
                                    text = "📍 ${activeNews.locationNameEn} (${activeNews.wardOrBlock}) • ${activeNews.publishedTimeAgo}",
                                    fontSize = 11.sp,
                                    color = Color(0xFF4338CA)
                                )
                            }
                            IconButton(onClick = { selectedNewsModal = null }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Close News Modal")
                            }
                        }
                        Text(
                            text = if (isOdia) activeNews.summaryOr else activeNews.summaryEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF312E81)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Source: ${activeNews.sourceReporter}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF4338CA)
                            )
                            Button(
                                onClick = {
                                    sheetContext.startActivity(
                                        Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("geo:${activeNews.latitude},${activeNews.longitude}?q=${Uri.encode(activeNews.locationNameEn)}")
                                        )
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isOdia) "ସ୍ଥାନକୁ ଯାଆନ୍ତୁ" else "Navigate", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else if (activeWx != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                    border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("interactive_map_weather_alert_modal")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${activeWx.emoji} [${activeWx.severity}] ${if (isOdia) activeWx.alertTitleOr else activeWx.alertTitleEn}",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.5.sp,
                                    color = Color(0xFF7F1D1D)
                                )
                                Text(
                                    text = "${activeWx.zoneNameEn} • Wind ${activeWx.windSpeedKmh} km/h • Rain ${activeWx.expectedRainfallMm} mm",
                                    fontSize = 11.sp,
                                    color = Color(0xFFB91C1C)
                                )
                            }
                            IconButton(onClick = { selectedWeatherZoneModal = null }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Close Weather Alert Modal")
                            }
                        }
                        Text(
                            text = if (isOdia) activeWx.imdAdvisoryOr else activeWx.imdAdvisoryEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF991B1B)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "🛡️ Shelter: ${activeWx.nearestShelterName}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF047857),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    runCatching {
                                        sheetContext.startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse("geo:${activeWx.nearestShelterLat},${activeWx.nearestShelterLng}?q=${Uri.encode(activeWx.nearestShelterName)}")
                                            )
                                        )
                                    }.recoverCatching {
                                        sheetContext.startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${activeWx.nearestShelterLat},${activeWx.nearestShelterLng}")
                                            )
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isOdia) "ଆଶ୍ରୟସ୍ଥଳୀ" else "Shelter Nav", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else if (spot != null) {
                val spotIdx = hotspots.indexOfFirst { it.id == spot.id }.coerceAtLeast(0)
                val spotLat = if (spot.latitude > 1.0) spot.latitude else 21.4446 + (spotIdx * 0.018)
                val spotLon = if (spot.longitude > 1.0) spot.longitude else 87.0149 - (spotIdx * 0.022)

                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("interactive_map_hotspot_modal")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Visual Preview Banner Header
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF0C4A6E), Color(0xFF0284C7), Color(0xFF38BDF8))
                                    )
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isOdia && spot.odiaName.isNotBlank()) spot.odiaName else spot.name,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${spot.category} • ⭐ ${spot.rating} (Verified Rating) • ${spot.location}",
                                        fontSize = 11.sp,
                                        color = Color(0xFFBAE6FD),
                                        maxLines = 1
                                    )
                                }
                                IconButton(
                                    onClick = { selectedHotspotModal = null },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Close Hotspot Modal", tint = Color.White)
                                }
                            }
                        }

                        // Swipeable High-Resolution Offline Image Gallery Carousel
                        com.example.ui.components.HotspotOfflineHighResGalleryCarousel(
                            spotName = spot.name,
                            spotCategory = spot.category,
                            isOdia = isOdia
                        )

                        Text(
                            text = spot.description,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 3
                        )

                        val resolvedEntity = remember(spot.id) { spot.toEntity() }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.weight(1.1f)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                    Text(
                                        text = if (isOdia) "ସମୟ" else "Timings",
                                        fontSize = 9.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = spot.effectiveOperatingHours,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                modifier = Modifier.weight(0.9f)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                    Text(
                                        text = if (isOdia) "ପ୍ରବେଶ ଶୁଳ୍କ" else "Entry Fee",
                                        fontSize = 9.5.sp,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        text = resolvedEntity.entryFee.ifBlank { "Free Entry" },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { reviewModalHotspot = spot },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("interactive_map_reviews_btn")
                            ) {
                                Icon(Icons.Default.RateReview, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isOdia) "ରିଭ୍ୟୁ ଓ ରେଟିଂ" else "Reviews & Rate",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Button(
                                onClick = {
                                    TourismMapDirectionsHelper.launchDirections(
                                        context = sheetContext,
                                        spotName = spot.name,
                                        destLat = spotLat,
                                        destLng = spotLon
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("interactive_map_get_directions_btn")
                            ) {
                                Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(if (isOdia) "ଦିଗନିର୍ଦ୍ଦେଶ" else "Get Directions", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                selectedPoiSummary?.let { summary ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(12.dp),
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
    }

    reviewModalHotspot?.let { spot ->
        val spotIdx = hotspots.indexOfFirst { it.id == spot.id }.coerceAtLeast(0)
        val spotLat = if (spot.latitude > 1.0) spot.latitude else 21.4446 + (spotIdx * 0.018)
        val spotLon = if (spot.longitude > 1.0) spot.longitude else 87.0149 - (spotIdx * 0.022)
        TourismSpotReviewsAndDirectionsSheet(
            spotId = spot.id,
            spotName = if (isOdia && spot.odiaName.isNotBlank()) spot.odiaName else spot.name,
            spotCategory = spot.category,
            spotLocation = spot.location,
            spotLatitude = spotLat,
            spotLongitude = spotLon,
            baselineRating = spot.rating.toDouble(),
            language = language,
            originLat = userLat,
            originLng = userLon,
            onDismiss = { reviewModalHotspot = null }
        )
    }
}


