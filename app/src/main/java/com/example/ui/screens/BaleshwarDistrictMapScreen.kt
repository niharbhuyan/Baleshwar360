package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.maps.BaleshwarBlockRegion
import com.example.data.maps.BaleshwarDistrictMapDataSource
import com.example.data.maps.BaleshwarGeoBounds
import com.example.data.maps.BaleshwarMapLayerFilter
import com.example.data.maps.BaleshwarMapPin
import com.example.data.maps.BalasoreOfflineRoutingEngine
import com.example.data.maps.BalasoreOfflineTileCacheManager
import com.example.data.maps.BalasoreOsmDarkStyleHelper
import com.example.data.maps.BalasoreOsmOfflineTileProvider
import com.example.data.model.AppLanguage
import com.example.ui.components.geoToCanvasOffset
import com.example.ui.components.openInGoogleMaps
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.OceanBlue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.ScaleBarOverlay
import org.osmdroid.views.overlay.compass.CompassOverlay
import org.osmdroid.views.overlay.compass.InternalCompassOrientationProvider
import java.util.Locale
import kotlin.math.hypot

@Composable
fun BaleshwarDistrictMapScreen(
    language: AppLanguage = AppLanguage.ENGLISH,
    initialLayer: BaleshwarMapLayerFilter = BaleshwarMapLayerFilter.ALL,
    initialPinId: String? = null,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isOdia = language == AppLanguage.ODIA

    remember {
        BalasoreOfflineTileCacheManager.configureOsmDroidForUnstableNetwork(context)
    }

    val tileProvider = remember { BalasoreOsmOfflineTileProvider(context.applicationContext ?: context) }
    val isOfflineOnly by tileProvider.isOfflineOnlyMode.collectAsState()

    var selectedLayer by remember(initialLayer) { mutableStateOf(initialLayer) }
    var selectedBlock by remember { mutableStateOf(BaleshwarDistrictMapDataSource.BALESHWAR_BLOCK_REGIONS.first()) }
    var searchQuery by remember { mutableStateOf("") }
    var useVectorAtlas by remember { mutableStateOf(false) }
    var showDetailCard by remember { mutableStateOf(true) }
    var mapViewInstance by remember { mutableStateOf<MapView?>(null) }

    val layerCounts = remember { BaleshwarDistrictMapDataSource.getLayerCounts() }
    val filteredPins = remember(selectedLayer, searchQuery, selectedBlock) {
        BaleshwarDistrictMapDataSource.filterPins(
            layer = selectedLayer,
            query = searchQuery,
            blockRegion = selectedBlock
        )
    }

    var selectedPin by remember(initialPinId, initialLayer) {
        mutableStateOf(
            if (initialPinId != null) {
                BaleshwarDistrictMapDataSource.allPins.find { it.id == initialPinId }
                    ?: filteredPins.firstOrNull()
            } else {
                filteredPins.firstOrNull()
            }
        )
    }

    // Keep selectedPin sensible when filters change
    LaunchedEffect(filteredPins) {
        val current = selectedPin
        if (current == null || filteredPins.none { it.id == current.id }) {
            selectedPin = filteredPins.firstOrNull()
        }
    }

    // Pre-warm Balasore coastal tiles asynchronously
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            tileProvider.prefetchAllTourismSpots {}
        }
        mapViewInstance?.invalidate()
    }

    // Pre-warm tiles around selected block/pin for crisp zoomed rendering
    LaunchedEffect(selectedPin?.id, selectedBlock.id) {
        val lat = selectedPin?.latitude ?: selectedBlock.centerLat
        val lng = selectedPin?.longitude ?: selectedBlock.centerLng
        val id = selectedPin?.id ?: selectedBlock.id
        tileProvider.preCacheHotspotNeighborhoodAsync(
            spotId = id,
            lat = lat,
            lon = lng,
            zoomLevels = listOf(12, 13, 14, 15),
            radiusTiles = 1
        ) {
            mapViewInstance?.invalidate()
        }
    }

    val activeRoute = remember(selectedPin?.id) {
        selectedPin?.let { pin ->
            BalasoreOfflineRoutingEngine.calculateOfflineHotspotRoute(
                destinationId = pin.id,
                destinationNameEn = pin.nameEn,
                destinationNameOr = pin.nameOd,
                destLat = pin.latitude,
                destLng = pin.longitude,
                originLat = BaleshwarGeoBounds.CENTER_LAT,
                originLng = BaleshwarGeoBounds.CENTER_LNG
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(0.95f)
            .background(MaterialTheme.colorScheme.background)
            .testTag("baleshwar_district_map_screen")
    ) {
        // 1. Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(OceanBlue.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Map,
                                contentDescription = "Baleshwar Map",
                                tint = OceanBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isOdia) "ବାଲେଶ୍ୱର ଜିଲ୍ଲା ମାନଚିତ୍ର" else "Baleshwar District Map",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isOdia) {
                                    "${filteredPins.size} ସ୍ଥାନ • ୧୨ ବ୍ଲକ ଓ ପୌରାଞ୍ଚଳ"
                                } else {
                                    "${filteredPins.size} places • All 12 Blocks & Town"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Switch between real OSM Map and Offline Vector District Atlas
                        Surface(
                            onClick = { useVectorAtlas = !useVectorAtlas },
                            shape = RoundedCornerShape(999.dp),
                            color = if (useVectorAtlas) OceanBlue.copy(alpha = 0.14f) else EmeraldGreen.copy(alpha = 0.14f),
                            border = BorderStroke(
                                1.dp,
                                if (useVectorAtlas) OceanBlue.copy(alpha = 0.4f) else EmeraldGreen.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("baleshwar_map_engine_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Layers,
                                    contentDescription = "Switch Map Engine",
                                    tint = if (useVectorAtlas) OceanBlue else EmeraldGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (useVectorAtlas) {
                                        if (isOdia) "ଭେକ୍ଟର ଆଟଲାସ୍" else "Vector Atlas"
                                    } else {
                                        if (isOdia) "OSM ମାନଚିତ୍ର" else "OSM Map"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (useVectorAtlas) OceanBlue else EmeraldGreen
                                )
                            }
                        }

                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("baleshwar_map_close_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close Map")
                        }
                    }
                }

                // 2. Bilingual Search Input
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = if (isOdia) {
                                "ବିଦ୍ୟାଳୟ, କଲେଜ, ମନ୍ଦିର, ହସ୍ପିଟାଲ, ବ୍ଲକ ଖୋଜନ୍ତୁ..."
                            } else {
                                "Search schools, colleges, temples, hospitals, blocks, PIN..."
                            },
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = "Search Baleshwar Map", modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear Search", modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("baleshwar_map_search_field")
                )

                // 3. Layer Filters Row
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    modifier = Modifier.testTag("baleshwar_map_layer_chips")
                ) {
                    items(BaleshwarMapLayerFilter.entries) { filter ->
                        val isSelected = selectedLayer == filter
                        val count = layerCounts[filter] ?: 0
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedLayer = filter },
                            label = {
                                Text(
                                    text = "${filter.emoji} ${filter.label(language)} ($count)",
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(filter.colorHex).copy(alpha = 0.16f),
                                selectedLabelColor = Color(filter.colorHex)
                            ),
                            modifier = Modifier.testTag("baleshwar_map_layer_${filter.id.lowercase()}")
                        )
                    }
                }

                // 4. All 12 C.D. Blocks & Town Quick-Jump Strip
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.testTag("baleshwar_map_block_chips")
                ) {
                    items(BaleshwarDistrictMapDataSource.BALESHWAR_BLOCK_REGIONS) { block ->
                        val isBlockSelected = selectedBlock.id == block.id
                        Surface(
                            onClick = {
                                selectedBlock = block
                                mapViewInstance?.controller?.animateTo(
                                    GeoPoint(block.centerLat, block.centerLng),
                                    block.recommendedZoom,
                                    700L
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isBlockSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isBlockSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("baleshwar_block_${block.id}")
                        ) {
                            Text(
                                text = if (isOdia) block.nameOd else block.nameEn,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isBlockSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isBlockSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // 5. Interactive Map Viewport + Overlay Controls + Selected Place Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (!useVectorAtlas) {
                BaleshwarOsmMapCanvas(
                    context = context,
                    lifecycleOwner = lifecycleOwner,
                    tileProvider = tileProvider,
                    pins = filteredPins,
                    selectedPin = selectedPin,
                    selectedBlock = selectedBlock,
                    routePoints = activeRoute?.polylinePoints ?: emptyList(),
                    isOfflineOnly = isOfflineOnly,
                    isDarkTheme = MaterialTheme.colorScheme.background.luminanceSafe() < 0.35f,
                    language = language,
                    onMapReady = { mapViewInstance = it },
                    onPinTapped = { pin ->
                        selectedPin = pin
                        showDetailCard = true
                    }
                )
            } else {
                BaleshwarOfflineVectorDistrictCanvas(
                    pins = filteredPins,
                    selectedPin = selectedPin,
                    selectedBlock = selectedBlock,
                    routePoints = activeRoute?.polylinePoints ?: emptyList(),
                    language = language,
                    onPinTapped = { pin ->
                        selectedPin = pin
                        showDetailCard = true
                    }
                )
            }

            // Floating Map Toolbar (Zoom +/- , Reset District View, Offline Mode Badge)
            if (!useVectorAtlas) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Surface(
                        onClick = { tileProvider.setOfflineOnly(!isOfflineOnly) },
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        border = BorderStroke(
                            1.dp,
                            if (isOfflineOnly) AmberGold else EmeraldGreen
                        ),
                        shadowElevation = 4.dp,
                        modifier = Modifier.testTag("baleshwar_map_offline_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = "Toggle Offline Tile Mode",
                                tint = if (isOfflineOnly) AmberGold else EmeraldGreen,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isOfflineOnly) "Offline Cache" else "Live OSM + Cache",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        shadowElevation = 4.dp
                    ) {
                        Column {
                            IconButton(
                                onClick = { mapViewInstance?.controller?.zoomIn() },
                                modifier = Modifier.testTag("baleshwar_map_zoom_in")
                            ) {
                                Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In")
                            }
                            IconButton(
                                onClick = { mapViewInstance?.controller?.zoomOut() },
                                modifier = Modifier.testTag("baleshwar_map_zoom_out")
                            ) {
                                Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out")
                            }
                            IconButton(
                                onClick = {
                                    val target = selectedBlock
                                    mapViewInstance?.controller?.animateTo(
                                        GeoPoint(target.centerLat, target.centerLng),
                                        target.recommendedZoom,
                                        600L
                                    )
                                },
                                modifier = Modifier.testTag("baleshwar_map_recenter")
                            ) {
                                Icon(Icons.Default.MyLocation, contentDescription = "Center on Block")
                            }
                        }
                    }
                }
            }

            // Top-Left Block Summary Pill
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                shadowElevation = 3.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Text(
                        text = "📍 ${if (isOdia) selectedBlock.nameOd else selectedBlock.nameEn} (PIN ${selectedBlock.primaryPin})",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = OceanBlue
                    )
                    Text(
                        text = if (isOdia) selectedBlock.highlightsOd else selectedBlock.highlightsEn,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(210.dp)
                    )
                }
            }

            // Quick Matching Place Chips + Bottom Detail Card
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredPins.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.testTag("baleshwar_map_quick_results_row")
                    ) {
                        items(filteredPins.take(18), key = { it.id }) { pin ->
                            val isSelected = selectedPin?.id == pin.id
                            Surface(
                                onClick = {
                                    selectedPin = pin
                                    showDetailCard = true
                                    mapViewInstance?.controller?.animateTo(
                                        GeoPoint(pin.latitude, pin.longitude),
                                        15.2,
                                        650L
                                    )
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = if (isSelected) Color(pin.layer.colorHex) else MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) Color(pin.layer.colorHex) else MaterialTheme.colorScheme.outlineVariant
                                ),
                                shadowElevation = 3.dp
                            ) {
                                Text(
                                    text = "${pin.layer.emoji} ${pin.localizedName(language)}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showDetailCard && selectedPin != null,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 })
                ) {
                    selectedPin?.let { pin ->
                        val distanceKm = remember(pin.id) {
                            BaleshwarDistrictMapDataSource.haversineDistanceKm(
                                BaleshwarGeoBounds.CENTER_LAT,
                                BaleshwarGeoBounds.CENTER_LNG,
                                pin.latitude,
                                pin.longitude
                            )
                        }
                        BaleshwarMapPlaceDetailCard(
                            pin = pin,
                            distanceFromStationKm = distanceKm,
                            carEtaMins = activeRoute?.estimatedMinutesCar ?: 10,
                            language = language,
                            onDismissCard = { showDetailCard = false },
                            onFocusMap = {
                                mapViewInstance?.controller?.animateTo(
                                    GeoPoint(pin.latitude, pin.longitude),
                                    16.0,
                                    550L
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BaleshwarOsmMapCanvas(
    context: Context,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    tileProvider: BalasoreOsmOfflineTileProvider,
    pins: List<BaleshwarMapPin>,
    selectedPin: BaleshwarMapPin?,
    selectedBlock: BaleshwarBlockRegion,
    routePoints: List<GeoPoint>,
    isOfflineOnly: Boolean,
    isDarkTheme: Boolean,
    language: AppLanguage,
    onMapReady: (MapView) -> Unit,
    onPinTapped: (BaleshwarMapPin) -> Unit
) {
    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setUseDataConnection(!isOfflineOnly)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 9.0
            maxZoomLevel = 18.0
            controller.setZoom(selectedBlock.recommendedZoom)
            controller.setCenter(GeoPoint(selectedBlock.centerLat, selectedBlock.centerLng))

            overlays.add(ScaleBarOverlay(this).apply {
                setCentred(true)
                setScaleBarOffset(resources.displayMetrics.widthPixels / 2, 24)
            })
            overlays.add(CompassOverlay(context, InternalCompassOrientationProvider(context), this).apply {
                enableCompass()
            })
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onMapReady(mapView)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    LaunchedEffect(isOfflineOnly) {
        mapView.setUseDataConnection(!isOfflineOnly)
    }

    LaunchedEffect(isDarkTheme) {
        BalasoreOsmDarkStyleHelper.applyMapColorStyle(mapView, isDarkStyle = isDarkTheme)
    }

    LaunchedEffect(pins, selectedPin?.id, routePoints, language) {
        val keepOverlays = mapView.overlays.filter { it !is Marker && it !is Polyline }
        mapView.overlays.clear()
        mapView.overlays.addAll(keepOverlays)

        if (routePoints.size >= 2) {
            val polyline = Polyline(mapView).apply {
                setPoints(routePoints)
                outlinePaint.color = android.graphics.Color.parseColor("#0284C7")
                outlinePaint.strokeWidth = 9f
                outlinePaint.strokeCap = Paint.Cap.ROUND
            }
            mapView.overlays.add(polyline)
        }

        pins.forEach { pin ->
            val isSelected = selectedPin?.id == pin.id
            val marker = Marker(mapView).apply {
                position = GeoPoint(pin.latitude, pin.longitude)
                title = pin.localizedName(language)
                snippet = "${pin.layer.label(language)} • ${pin.blockOrArea} • ${pin.timingsOrHours}"
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                icon = createBaleshwarPinDrawable(
                    context = context,
                    emoji = pin.layer.emoji,
                    colorInt = pin.layer.colorHex.toInt(),
                    isSelected = isSelected
                )
                setOnMarkerClickListener { _, _ ->
                    onPinTapped(pin)
                    mapView.controller.animateTo(position, 15.2, 500L)
                    true
                }
            }
            mapView.overlays.add(marker)
        }
        mapView.invalidate()
    }

    AndroidView(
        factory = { mapView },
        modifier = Modifier
            .fillMaxSize()
            .testTag("baleshwar_osm_map_view")
    )
}

@Composable
private fun BaleshwarOfflineVectorDistrictCanvas(
    pins: List<BaleshwarMapPin>,
    selectedPin: BaleshwarMapPin?,
    selectedBlock: BaleshwarBlockRegion,
    routePoints: List<GeoPoint>,
    language: AppLanguage,
    onPinTapped: (BaleshwarMapPin) -> Unit
) {
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, offsetChange, _ ->
        zoomScale = (zoomScale * zoomChange).coerceIn(0.8f, 4.5f)
        panOffset += offsetChange
    }

    val minLat = BaleshwarGeoBounds.MIN_LAT
    val maxLat = BaleshwarGeoBounds.MAX_LAT
    val minLng = BaleshwarGeoBounds.MIN_LNG
    val maxLng = BaleshwarGeoBounds.MAX_LNG

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
            .transformable(state = transformState)
            .testTag("baleshwar_vector_atlas_canvas")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(pins, zoomScale, panOffset) {
                    detectTapGestures { tap ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        if (w <= 0f || h <= 0f) return@detectTapGestures
                        val hit = pins.minByOrNull { pin ->
                            val pt = geoToCanvasOffset(
                                pin.latitude, pin.longitude,
                                minLat, maxLat, minLng, maxLng,
                                w, h, zoomScale, panOffset
                            )
                            hypot(tap.x - pt.x, tap.y - pt.y)
                        }
                        if (hit != null) {
                            val pt = geoToCanvasOffset(
                                hit.latitude, hit.longitude,
                                minLat, maxLat, minLng, maxLng,
                                w, h, zoomScale, panOffset
                            )
                            if (hypot(tap.x - pt.x, tap.y - pt.y) <= 36f) {
                                onPinTapped(hit)
                            }
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height

            // Subtle lat/lng grid lines
            for (i in 1..6) {
                val x = (w / 7f) * i * zoomScale + panOffset.x
                drawLine(Color(0xFF334155).copy(alpha = 0.35f), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                val y = (h / 7f) * i * zoomScale + panOffset.y
                drawLine(Color(0xFF334155).copy(alpha = 0.35f), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            }

            // Bay of Bengal Coastline & Sea polygon (East boundary of Baleshwar)
            val coastCoords = listOf(
                21.68 to 87.48, // Talasari / Bhograi NE
                21.62 to 87.34, // Baliapal / Subarnarekha Mouth
                21.53 to 87.12, // Kasafal coast
                21.48 to 87.05, // Balaramgadi harbor
                21.45 to 87.02, // Chandipur
                21.33 to 86.88, // Bahanaga coast
                21.18 to 86.78  // Soro / Simulia coast
            )
            val seaPath = Path()
            val firstCoast = geoToCanvasOffset(coastCoords.first().first, coastCoords.first().second, minLat, maxLat, minLng, maxLng, w, h, zoomScale, panOffset)
            seaPath.moveTo(firstCoast.x, -200f)
            seaPath.lineTo(firstCoast.x, firstCoast.y)
            coastCoords.drop(1).forEach { (lat, lng) ->
                val p = geoToCanvasOffset(lat, lng, minLat, maxLat, minLng, maxLng, w, h, zoomScale, panOffset)
                seaPath.lineTo(p.x, p.y)
            }
            val lastCoast = geoToCanvasOffset(21.05, 86.72, minLat, maxLat, minLng, maxLng, w, h, zoomScale, panOffset)
            seaPath.lineTo(lastCoast.x, h + 200f)
            seaPath.lineTo(w + 400f, h + 200f)
            seaPath.lineTo(w + 400f, -200f)
            seaPath.close()
            drawPath(seaPath, color = Color(0xFF0369A1).copy(alpha = 0.42f))

            // Coastline outline
            val coastStroke = Path()
            coastCoords.forEachIndexed { idx, (lat, lng) ->
                val p = geoToCanvasOffset(lat, lng, minLat, maxLat, minLng, maxLng, w, h, zoomScale, panOffset)
                if (idx == 0) coastStroke.moveTo(p.x, p.y) else coastStroke.lineTo(p.x, p.y)
            }
            drawPath(coastStroke, color = Color(0xFF38BDF8), style = Stroke(width = 3.5f, cap = StrokeCap.Round))

            // Subarnarekha River (North)
            val subarnarekha = Path()
            listOf(21.74 to 87.15, 21.67 to 87.24, 21.60 to 87.31, 21.56 to 87.35).forEachIndexed { i, (la, ln) ->
                val p = geoToCanvasOffset(la, ln, minLat, maxLat, minLng, maxLng, w, h, zoomScale, panOffset)
                if (i == 0) subarnarekha.moveTo(p.x, p.y) else subarnarekha.lineTo(p.x, p.y)
            }
            drawPath(subarnarekha, color = Color(0xFF0EA5E9), style = Stroke(width = 3f))

            // Budhabalanga River (Central)
            val budhabalanga = Path()
            listOf(21.58 to 86.75, 21.51 to 86.88, 21.48 to 86.95, 21.47 to 87.05).forEachIndexed { i, (la, ln) ->
                val p = geoToCanvasOffset(la, ln, minLat, maxLat, minLng, maxLng, w, h, zoomScale, panOffset)
                if (i == 0) budhabalanga.moveTo(p.x, p.y) else budhabalanga.lineTo(p.x, p.y)
            }
            drawPath(budhabalanga, color = Color(0xFF38BDF8), style = Stroke(width = 3.2f))

            // NH-16 Highway Corridor
            val nh16 = Path()
            listOf(21.18 to 86.65, 21.29 to 86.69, 21.49 to 86.89, 21.53 to 86.92, 21.68 to 87.06, 21.75 to 87.20).forEachIndexed { i, (la, ln) ->
                val p = geoToCanvasOffset(la, ln, minLat, maxLat, minLng, maxLng, w, h, zoomScale, panOffset)
                if (i == 0) nh16.moveTo(p.x, p.y) else nh16.lineTo(p.x, p.y)
            }
            drawPath(
                nh16,
                color = Color(0xFFF59E0B).copy(alpha = 0.8f),
                style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Active Route Polyline
            if (routePoints.size >= 2) {
                val routePath = Path()
                routePoints.forEachIndexed { i, pt ->
                    val p = geoToCanvasOffset(pt.latitude, pt.longitude, minLat, maxLat, minLng, maxLng, w, h, zoomScale, panOffset)
                    if (i == 0) routePath.moveTo(p.x, p.y) else routePath.lineTo(p.x, p.y)
                }
                drawPath(
                    routePath,
                    color = Color(0xFF22D3EE),
                    style = Stroke(width = 4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)))
                )
            }

            // 12 Block Nodes & Labels
            val labelPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.parseColor("#CBD5E1")
                textSize = 24f
                isAntiAlias = true
                isFakeBoldText = true
            }
            BaleshwarDistrictMapDataSource.BALESHWAR_BLOCK_REGIONS
                .filter { it.id != "blk_all" }
                .forEach { block ->
                    val pt = geoToCanvasOffset(block.centerLat, block.centerLng, minLat, maxLat, minLng, maxLng, w, h, zoomScale, panOffset)
                    val isSelBlock = selectedBlock.id == block.id
                    drawCircle(
                        color = if (isSelBlock) Color(0xFF38BDF8).copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
                        radius = if (isSelBlock) 34f else 20f,
                        center = pt
                    )
                    drawContext.canvas.nativeCanvas.drawText(
                        block.nameEn.substringBefore(" /"),
                        pt.x + 12f,
                        pt.y - 6f,
                        labelPaint
                    )
                }

            // Directory & Tourism Pins
            pins.forEach { pin ->
                val pt = geoToCanvasOffset(pin.latitude, pin.longitude, minLat, maxLat, minLng, maxLng, w, h, zoomScale, panOffset)
                val isSel = selectedPin?.id == pin.id
                val pinColor = Color(pin.layer.colorHex)
                if (isSel) {
                    drawCircle(color = pinColor.copy(alpha = 0.3f), radius = 26f, center = pt)
                }
                drawCircle(color = Color.White, radius = if (isSel) 13f else 9f, center = pt)
                drawCircle(color = pinColor, radius = if (isSel) 10f else 6.5f, center = pt)
            }
        }

        // Vector Atlas zoom controls
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
        ) {
            Column {
                IconButton(onClick = { zoomScale = (zoomScale * 1.25f).coerceAtMost(4.5f) }) {
                    Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In Vector Atlas")
                }
                IconButton(onClick = { zoomScale = (zoomScale / 1.25f).coerceAtLeast(0.8f) }) {
                    Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out Vector Atlas")
                }
                IconButton(onClick = { zoomScale = 1.0f; panOffset = Offset.Zero }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset Vector Atlas")
                }
            }
        }
    }
}

@Composable
private fun BaleshwarMapPlaceDetailCard(
    pin: BaleshwarMapPin,
    distanceFromStationKm: Double,
    carEtaMins: Int,
    language: AppLanguage,
    onDismissCard: () -> Unit,
    onFocusMap: () -> Unit
) {
    val context = LocalContext.current
    val isOdia = language == AppLanguage.ODIA
    val accent = Color(pin.layer.colorHex)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("baleshwar_map_selected_pin_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accent.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "${pin.layer.emoji} ${pin.layer.label(language)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.1f km • ~%d min", distanceFromStationKm, carEtaMins),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = pin.localizedName(language),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${pin.subType} • ${pin.blockOrArea}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row {
                    IconButton(onClick = onFocusMap, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.MyLocation, contentDescription = "Zoom to Place", tint = accent, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDismissCard, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Minimize Detail Card", modifier = Modifier.size(18.dp))
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${pin.address}, PIN-${pin.pinCode} (${String.format(Locale.US, "%.4f°N, %.4f°E", pin.latitude, pin.longitude)})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Schedule, contentDescription = null, tint = EmeraldGreen, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${pin.timingsOrHours} • ${pin.affiliationOrAuthority}",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldGreen,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = pin.highlights,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        openInGoogleMaps(
                            context = context,
                            latitude = pin.latitude,
                            longitude = pin.longitude,
                            label = pin.nameEn
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("baleshwar_map_directions_btn")
                ) {
                    Icon(Icons.Default.Directions, contentDescription = "Get Directions", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isOdia) "ଦିଗନିର୍ଦ୍ଦେଶ" else "Directions",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                val phoneVal = pin.phone
                if (!phoneVal.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val dialTarget = phoneVal.substringBefore("/").trim()
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$dialTarget")))
                            }.onFailure {
                                Toast.makeText(context, "Phone: $phoneVal", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("baleshwar_map_call_btn")
                    ) {
                        Icon(Icons.Default.Call, contentDescription = "Call", modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isOdia) "କଲ୍" else "Call", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                if (!pin.websiteUrl.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(pin.websiteUrl)))
                            }.onFailure {
                                Toast.makeText(context, pin.websiteUrl, Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("baleshwar_map_web_btn")
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = "Website", modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
    }
}

private fun createBaleshwarPinDrawable(
    context: Context,
    emoji: String,
    colorInt: Int,
    isSelected: Boolean
): BitmapDrawable {
    val size = if (isSelected) 92 else 70
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = size / 2f
    val cy = size / 2f
    val r = if (isSelected) 38f else 28f

    if (isSelected) {
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInt
            alpha = 80
        }
        canvas.drawCircle(cx, cy, r + 8f, glow)
    }

    val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, r, border)

    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorInt
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, r - 4f, fill)

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = if (isSelected) 32f else 24f
        textAlign = Paint.Align.CENTER
    }
    val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(emoji, cx, textY, textPaint)

    return BitmapDrawable(context.resources, bmp)
}

private fun Color.luminanceSafe(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue
