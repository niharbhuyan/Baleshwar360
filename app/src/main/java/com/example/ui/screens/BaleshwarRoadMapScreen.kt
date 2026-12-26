package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TwoWheeler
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
import com.example.data.maps.BalasoreOfflineTileCacheManager
import com.example.data.maps.BalasoreOsmDarkStyleHelper
import com.example.data.maps.BalasoreOsmOfflineTileProvider
import com.example.data.maps.BaleshwarGeoBounds
import com.example.data.maps.BaleshwarRoadCategory
import com.example.data.maps.BaleshwarRoadCorridor
import com.example.data.maps.BaleshwarRoadJunction
import com.example.data.maps.BaleshwarRoadMapDataSource
import com.example.data.maps.BaleshwarRoadMapHelper
import com.example.data.model.AppLanguage
import com.example.ui.components.dashboardPressFeedback
import com.example.ui.components.geoToCanvasOffset
import com.example.ui.components.openInGoogleMaps
import com.example.ui.theme.AmberGold
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.MonoFontFamily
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
import kotlin.math.roundToInt

/**
 * Interactive Baleshwar Road Map featuring:
 * - Dual Map Engine (Live OSM Road Map + Offline Vector Road Atlas Canvas)
 * - 12 real-coordinate highways, coastal marine drives, town arterials & inter-block roads
 * - 14 major junctions, toll plazas, bridges & bus hubs
 * - Interactive From -> To route distance & multi-mode ETA estimator
 */
@Composable
fun BaleshwarRoadMapScreen(
    language: AppLanguage = AppLanguage.ENGLISH,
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

    var selectedCategory by remember { mutableStateOf(BaleshwarRoadCategory.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var useVectorAtlas by remember { mutableStateOf(false) }
    var showRouteEstimator by remember { mutableStateOf(false) }
    var showDetailCard by remember { mutableStateOf(true) }
    var mapViewInstance by remember { mutableStateOf<MapView?>(null) }

    val filteredCorridors = remember(selectedCategory, searchQuery) {
        BaleshwarRoadMapHelper.filterCorridors(selectedCategory, searchQuery)
    }
    val filteredJunctions = remember(selectedCategory, searchQuery) {
        BaleshwarRoadMapHelper.filterJunctions(selectedCategory, searchQuery)
    }
    val stats = remember(filteredCorridors, filteredJunctions) {
        BaleshwarRoadMapHelper.computeNetworkStats(filteredCorridors, filteredJunctions)
    }

    var selectedCorridor by remember(filteredCorridors) {
        mutableStateOf(filteredCorridors.firstOrNull())
    }
    var selectedJunction by remember(filteredJunctions) {
        mutableStateOf(filteredJunctions.firstOrNull())
    }
    var activeInspectionMode by remember { mutableStateOf("CORRIDOR") } // "CORRIDOR" or "JUNCTION"

    val allJunctions = remember { BaleshwarRoadMapDataSource.ROAD_JUNCTIONS }
    var originJunction by remember { mutableStateOf(allJunctions.first()) }
    var destinationJunction by remember {
        mutableStateOf(allJunctions.getOrElse(5) { allJunctions.last() })
    }
    val routeEstimate = remember(originJunction.id, destinationJunction.id) {
        BaleshwarRoadMapHelper.estimateRouteBetweenJunctions(originJunction, destinationJunction)
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            tileProvider.prefetchAllTourismSpots {}
        }
        mapViewInstance?.invalidate()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(0.95f)
            .background(MaterialTheme.colorScheme.background)
            .testTag("baleshwar_road_map_screen")
    ) {
        // 1. Header & Controls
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
                                .background(AmberGold.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Route,
                                contentDescription = "Baleshwar Road Map",
                                tint = AmberGold,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isOdia) "ବାଲେଶ୍ୱର ସଡ଼କ ମାନଚିତ୍ର" else "Baleshwar Road Map",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isOdia) {
                                    "${stats.corridorCount} ସଡ଼କ (${stats.totalMappedKm.roundToInt()} କି.ମି.) • ${stats.junctionCount} ଛକ"
                                } else {
                                    "${stats.corridorCount} Corridors (${stats.totalMappedKm.roundToInt()} km) • ${stats.junctionCount} Junctions"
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
                        val routeBtnInteraction = remember { MutableInteractionSource() }
                        Surface(
                            onClick = { showRouteEstimator = !showRouteEstimator },
                            interactionSource = routeBtnInteraction,
                            shape = RoundedCornerShape(999.dp),
                            color = if (showRouteEstimator) OceanBlue else OceanBlue.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .dashboardPressFeedback(routeBtnInteraction, pressedScale = 0.94f)
                                .testTag("road_map_route_planner_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AltRoute,
                                    contentDescription = "Route Planner",
                                    tint = if (showRouteEstimator) Color.White else OceanBlue,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (isOdia) "ରୁଟ୍" else "Route",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (showRouteEstimator) Color.White else OceanBlue
                                )
                            }
                        }

                        val engineInteraction = remember { MutableInteractionSource() }
                        Surface(
                            onClick = { useVectorAtlas = !useVectorAtlas },
                            interactionSource = engineInteraction,
                            shape = RoundedCornerShape(999.dp),
                            color = if (useVectorAtlas) OceanBlue.copy(alpha = 0.14f) else EmeraldGreen.copy(alpha = 0.14f),
                            border = BorderStroke(
                                1.dp,
                                if (useVectorAtlas) OceanBlue.copy(alpha = 0.4f) else EmeraldGreen.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .dashboardPressFeedback(engineInteraction, pressedScale = 0.94f)
                                .testTag("baleshwar_road_map_engine_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Layers,
                                    contentDescription = "Switch Road Map Engine",
                                    tint = if (useVectorAtlas) OceanBlue else EmeraldGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (useVectorAtlas) {
                                        if (isOdia) "ଭେକ୍ଟର" else "Vector"
                                    } else {
                                        if (isOdia) "OSM" else "Live OSM"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (useVectorAtlas) OceanBlue else EmeraldGreen
                                )
                            }
                        }

                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("baleshwar_road_map_close_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close Road Map")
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
                                "NH-16, SH-57, ଚାନ୍ଦିପୁର, ରେମୁଣା ଗୋଲେଇ, ସୋରୋ ଖୋଜନ୍ତୁ..."
                            } else {
                                "Search NH-16, SH-57, Chandipur, Remuna Golei, Soro..."
                            },
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = "Search Roads", modifier = Modifier.size(18.dp))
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
                        .testTag("baleshwar_road_map_search_field")
                )

                // 3. Road Category Filter Chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    modifier = Modifier.testTag("baleshwar_road_map_category_chips")
                ) {
                    items(BaleshwarRoadCategory.entries) { cat ->
                        val isSelected = selectedCategory == cat
                        val count = if (cat == BaleshwarRoadCategory.ALL) {
                            BaleshwarRoadMapDataSource.ROAD_CORRIDORS.size
                        } else {
                            BaleshwarRoadMapDataSource.ROAD_CORRIDORS.count { it.category == cat }
                        }
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCategory = cat },
                            label = {
                                Text(
                                    text = "${cat.label(language)} ($count)",
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(cat.colorHex).copy(alpha = 0.16f),
                                selectedLabelColor = Color(cat.colorHex)
                            ),
                            modifier = Modifier.testTag("road_map_category_${cat.id.lowercase()}")
                        )
                    }
                }

                // 4. Collapsible Quick Route Distance & ETA Estimator
                AnimatedVisibility(
                    visible = showRouteEstimator,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = OceanBlue.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("road_map_route_estimator_panel")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = {
                                        val nextIdx = (allJunctions.indexOfFirst { it.id == originJunction.id } + 1) % allJunctions.size
                                        originJunction = allJunctions[nextIdx]
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("road_route_origin_cycle_btn")
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                        Text(
                                            text = if (isOdia) "ଆରମ୍ଭ (ଟ୍ୟାପ୍)" else "FROM (Tap)",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            color = EmeraldGreen,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${originJunction.emoji} ${originJunction.localizedName(language)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        val old = originJunction
                                        originJunction = destinationJunction
                                        destinationJunction = old
                                    },
                                    modifier = Modifier.testTag("road_route_swap_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SwapHoriz,
                                        contentDescription = "Swap Origin and Destination",
                                        tint = OceanBlue
                                    )
                                }

                                Surface(
                                    onClick = {
                                        val nextIdx = (allJunctions.indexOfFirst { it.id == destinationJunction.id } + 1) % allJunctions.size
                                        destinationJunction = allJunctions[nextIdx]
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("road_route_dest_cycle_btn")
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                        Text(
                                            text = if (isOdia) "ଗନ୍ତବ୍ୟ (ଟ୍ୟାପ୍)" else "TO (Tap)",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            color = AmberGold,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${destinationJunction.emoji} ${destinationJunction.localizedName(language)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", routeEstimate.roadDistanceKm)} km via ${routeEstimate.recommendedCorridor}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = OceanBlue,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    EtaMiniTag(Icons.Default.DirectionsCar, "${routeEstimate.carMins}m")
                                    EtaMiniTag(Icons.Default.TwoWheeler, "${routeEstimate.bikeMins}m")
                                    EtaMiniTag(Icons.Default.DirectionsBus, "${routeEstimate.busMins}m")
                                }
                            }
                            Text(
                                text = routeEstimate.bridgeOrTollNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 5. Interactive Road Map Viewport + Overlay Controls + Corridor/Junction Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val activeRoutePoints = if (showRouteEstimator && originJunction.id != destinationJunction.id) {
                listOf(
                    GeoPoint(originJunction.latitude, originJunction.longitude),
                    GeoPoint(destinationJunction.latitude, destinationJunction.longitude)
                )
            } else {
                emptyList()
            }

            if (!useVectorAtlas) {
                BaleshwarOsmRoadMapCanvas(
                    context = context,
                    lifecycleOwner = lifecycleOwner,
                    tileProvider = tileProvider,
                    corridors = filteredCorridors,
                    junctions = filteredJunctions,
                    selectedCorridor = selectedCorridor,
                    selectedJunction = selectedJunction,
                    routePoints = activeRoutePoints,
                    isOfflineOnly = isOfflineOnly,
                    isDarkTheme = MaterialTheme.colorScheme.background.roadLuminance() < 0.35f,
                    language = language,
                    onMapReady = { mapViewInstance = it },
                    onJunctionTapped = { jnc ->
                        selectedJunction = jnc
                        activeInspectionMode = "JUNCTION"
                        showDetailCard = true
                    }
                )
            } else {
                BaleshwarOfflineVectorRoadCanvas(
                    corridors = filteredCorridors,
                    junctions = filteredJunctions,
                    selectedCorridor = selectedCorridor,
                    selectedJunction = selectedJunction,
                    routePoints = activeRoutePoints,
                    language = language,
                    onJunctionTapped = { jnc ->
                        selectedJunction = jnc
                        activeInspectionMode = "JUNCTION"
                        showDetailCard = true
                    }
                )
            }

            // Floating OSM Controls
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
                        border = BorderStroke(1.dp, if (isOfflineOnly) AmberGold else EmeraldGreen),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("road_map_offline_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = "Toggle Offline Cache",
                                tint = if (isOfflineOnly) AmberGold else EmeraldGreen,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isOfflineOnly) "Offline Cache" else "Live OSM Roads",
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
                                modifier = Modifier.testTag("road_map_zoom_in")
                            ) {
                                Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In Road Map")
                            }
                            IconButton(
                                onClick = { mapViewInstance?.controller?.zoomOut() },
                                modifier = Modifier.testTag("road_map_zoom_out")
                            ) {
                                Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out Road Map")
                            }
                            IconButton(
                                onClick = {
                                    mapViewInstance?.controller?.animateTo(
                                        GeoPoint(BaleshwarGeoBounds.CENTER_LAT, BaleshwarGeoBounds.CENTER_LNG),
                                        10.6,
                                        600L
                                    )
                                },
                                modifier = Modifier.testTag("road_map_recenter")
                            ) {
                                Icon(Icons.Default.MyLocation, contentDescription = "Center Baleshwar Roads")
                            }
                        }
                    }
                }
            }

            // Bottom Corridor Switcher + Active Detail Card
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredCorridors.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.testTag("road_map_corridor_chips")
                    ) {
                        items(filteredCorridors, key = { it.id }) { corridor ->
                            val isSel = activeInspectionMode == "CORRIDOR" && selectedCorridor?.id == corridor.id
                            val accent = Color(corridor.colorHex)
                            Surface(
                                onClick = {
                                    selectedCorridor = corridor
                                    activeInspectionMode = "CORRIDOR"
                                    showDetailCard = true
                                    val mid = corridor.polylinePoints[corridor.polylinePoints.size / 2]
                                    mapViewInstance?.controller?.animateTo(
                                        GeoPoint(mid.first, mid.second),
                                        11.5,
                                        650L
                                    )
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = if (isSel) accent else MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                                border = BorderStroke(1.dp, if (isSel) accent else accent.copy(alpha = 0.45f)),
                                shadowElevation = 3.dp,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (isSel) Color.White else Color(corridor.status.colorHex))
                                    )
                                    Text(
                                        text = "${corridor.code} • ${corridor.lengthKm.roundToInt()} km",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (isSel) Color.White else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showDetailCard && (selectedCorridor != null || selectedJunction != null),
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 })
                ) {
                    if (activeInspectionMode == "JUNCTION" && selectedJunction != null) {
                        val jnc = selectedJunction!!
                        RoadJunctionDetailCard(
                            junction = jnc,
                            language = language,
                            onDismiss = { showDetailCard = false },
                            onFocusMap = {
                                mapViewInstance?.controller?.animateTo(
                                    GeoPoint(jnc.latitude, jnc.longitude),
                                    14.8,
                                    550L
                                )
                            },
                            onNavigate = {
                                openInGoogleMaps(
                                    context = context,
                                    latitude = jnc.latitude,
                                    longitude = jnc.longitude,
                                    label = jnc.nameEn
                                )
                            }
                        )
                    } else if (selectedCorridor != null) {
                        val road = selectedCorridor!!
                        RoadCorridorDetailCard(
                            corridor = road,
                            language = language,
                            onDismiss = { showDetailCard = false },
                            onFocusMap = {
                                val mid = road.polylinePoints[road.polylinePoints.size / 2]
                                mapViewInstance?.controller?.animateTo(
                                    GeoPoint(mid.first, mid.second),
                                    11.8,
                                    550L
                                )
                            },
                            onNavigate = {
                                val dest = road.polylinePoints.last()
                                openInGoogleMaps(
                                    context = context,
                                    latitude = dest.first,
                                    longitude = dest.second,
                                    label = road.nameEn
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
private fun EtaMiniTag(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun BaleshwarOsmRoadMapCanvas(
    context: Context,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    tileProvider: BalasoreOsmOfflineTileProvider,
    corridors: List<BaleshwarRoadCorridor>,
    junctions: List<BaleshwarRoadJunction>,
    selectedCorridor: BaleshwarRoadCorridor?,
    selectedJunction: BaleshwarRoadJunction?,
    routePoints: List<GeoPoint>,
    isOfflineOnly: Boolean,
    isDarkTheme: Boolean,
    language: AppLanguage,
    onMapReady: (MapView) -> Unit,
    onJunctionTapped: (BaleshwarRoadJunction) -> Unit
) {
    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setUseDataConnection(!isOfflineOnly)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 9.0
            maxZoomLevel = 18.0
            controller.setZoom(10.6)
            controller.setCenter(GeoPoint(BaleshwarGeoBounds.CENTER_LAT, BaleshwarGeoBounds.CENTER_LNG))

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

    LaunchedEffect(corridors, junctions, selectedCorridor?.id, selectedJunction?.id, routePoints, language) {
        val keepOverlays = mapView.overlays.filter { it !is Marker && it !is Polyline }
        mapView.overlays.clear()
        mapView.overlays.addAll(keepOverlays)

        // Draw Road Corridor Polylines
        corridors.forEach { road ->
            if (road.polylinePoints.size >= 2) {
                val isSelectedRoad = selectedCorridor?.id == road.id
                val poly = Polyline(mapView).apply {
                    setPoints(road.polylinePoints.map { GeoPoint(it.first, it.second) })
                    outlinePaint.color = road.colorHex.toInt()
                    outlinePaint.strokeWidth = when {
                        isSelectedRoad -> 13f
                        road.category == BaleshwarRoadCategory.NATIONAL_HIGHWAY -> 9f
                        road.category == BaleshwarRoadCategory.STATE_HIGHWAY -> 7f
                        else -> 5.5f
                    }
                    outlinePaint.strokeCap = Paint.Cap.ROUND
                    outlinePaint.strokeJoin = Paint.Join.ROUND
                }
                mapView.overlays.add(poly)
            }
        }

        // Draw Active Route Estimator Overlay
        if (routePoints.size >= 2) {
            val routePoly = Polyline(mapView).apply {
                setPoints(routePoints)
                outlinePaint.color = android.graphics.Color.parseColor("#22D3EE")
                outlinePaint.strokeWidth = 11f
                outlinePaint.strokeCap = Paint.Cap.ROUND
            }
            mapView.overlays.add(routePoly)
        }

        // Draw Major Road Junctions
        junctions.forEach { jnc ->
            val isSel = selectedJunction?.id == jnc.id
            val marker = Marker(mapView).apply {
                position = GeoPoint(jnc.latitude, jnc.longitude)
                title = jnc.localizedName(language)
                snippet = "${jnc.corridors.joinToString(" • ")} • ${jnc.blockName}"
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                icon = createRoadJunctionDrawable(
                    context = context,
                    emoji = jnc.emoji,
                    isSelected = isSel
                )
                setOnMarkerClickListener { _, _ ->
                    onJunctionTapped(jnc)
                    mapView.controller.animateTo(position, 14.0, 500L)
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
            .testTag("baleshwar_road_osm_map_view")
    )
}

@Composable
private fun BaleshwarOfflineVectorRoadCanvas(
    corridors: List<BaleshwarRoadCorridor>,
    junctions: List<BaleshwarRoadJunction>,
    selectedCorridor: BaleshwarRoadCorridor?,
    selectedJunction: BaleshwarRoadJunction?,
    routePoints: List<GeoPoint>,
    language: AppLanguage,
    onJunctionTapped: (BaleshwarRoadJunction) -> Unit
) {
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, offsetChange, _ ->
        zoomScale = (zoomScale * zoomChange).coerceIn(0.8f, 4.5f)
        panOffset += offsetChange
    }

    val minLat = BaleshwarGeoBounds.MIN_LAT
    val maxLat = BaleshwarGeoBounds.MAX_LAT + 0.10
    val minLng = BaleshwarGeoBounds.MIN_LNG
    val maxLng = BaleshwarGeoBounds.MAX_LNG + 0.02

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B1528))
            .transformable(state = transformState)
            .testTag("baleshwar_vector_road_atlas_canvas")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(junctions, zoomScale, panOffset) {
                    detectTapGestures { tap ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        if (w <= 0f || h <= 0f) return@detectTapGestures
                        val hit = junctions.minByOrNull { jnc ->
                            val pt = geoToCanvasOffset(
                                jnc.latitude, jnc.longitude,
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
                            if (hypot(tap.x - pt.x, tap.y - pt.y) <= 44f) {
                                onJunctionTapped(hit)
                            }
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height

            // Grid
            for (i in 1..6) {
                val x = (w / 7f) * i * zoomScale + panOffset.x
                drawLine(Color(0xFF334155).copy(alpha = 0.32f), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                val y = (h / 7f) * i * zoomScale + panOffset.y
                drawLine(Color(0xFF334155).copy(alpha = 0.32f), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            }

            // Bay of Bengal Coastline
            val coastCoords = listOf(
                21.68 to 87.48, 21.62 to 87.34, 21.53 to 87.12,
                21.48 to 87.05, 21.45 to 87.02, 21.33 to 86.88, 21.18 to 86.78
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
            drawPath(seaPath, color = Color(0xFF0369A1).copy(alpha = 0.36f))

            // Draw Road Corridors
            val shieldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = 22f
                isFakeBoldText = true
            }
            corridors.forEach { road ->
                if (road.polylinePoints.size >= 2) {
                    val isSel = selectedCorridor?.id == road.id
                    val path = Path()
                    road.polylinePoints.forEachIndexed { idx, (la, ln) ->
                        val p = geoToCanvasOffset(la, ln, minLat, maxLat, minLng, maxLng, w, h, zoomScale, panOffset)
                        if (idx == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                    }
                    val baseWidth = when (road.category) {
                        BaleshwarRoadCategory.NATIONAL_HIGHWAY -> 7.5f
                        BaleshwarRoadCategory.STATE_HIGHWAY -> 5.5f
                        else -> 4.0f
                    }
                    drawPath(
                        path = path,
                        color = Color(road.colorHex).copy(alpha = if (isSel) 1f else 0.78f),
                        style = Stroke(
                            width = if (isSel) baseWidth * 1.45f else baseWidth,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                    val midCoord = road.polylinePoints[road.polylinePoints.size / 2]
                    val midPt = geoToCanvasOffset(midCoord.first, midCoord.second, minLat, maxLat, minLng, maxLng, w, h, zoomScale, panOffset)
                    drawContext.canvas.nativeCanvas.drawText(road.code, midPt.x + 8f, midPt.y - 6f, shieldPaint)
                }
            }

            // Route Estimator Line
            if (routePoints.size >= 2) {
                val rPath = Path()
                routePoints.forEachIndexed { i, pt ->
                    val p = geoToCanvasOffset(pt.latitude, pt.longitude, minLat, maxLat, minLng, maxLng, w, h, zoomScale, panOffset)
                    if (i == 0) rPath.moveTo(p.x, p.y) else rPath.lineTo(p.x, p.y)
                }
                drawPath(
                    rPath,
                    color = Color(0xFF22D3EE),
                    style = Stroke(width = 5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f)))
                )
            }

            // Junction Nodes & Labels
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor("#E2E8F0")
                textSize = 22f
                isFakeBoldText = true
            }
            junctions.forEach { jnc ->
                val pt = geoToCanvasOffset(jnc.latitude, jnc.longitude, minLat, maxLat, minLng, maxLng, w, h, zoomScale, panOffset)
                val isSel = selectedJunction?.id == jnc.id
                if (isSel) {
                    drawCircle(color = Color(0xFF38BDF8).copy(alpha = 0.35f), radius = 26f, center = pt)
                }
                drawCircle(color = Color.White, radius = if (isSel) 12f else 8.5f, center = pt)
                drawCircle(
                    color = if (isSel) AmberGold else OceanBlue,
                    radius = if (isSel) 9f else 6f,
                    center = pt
                )
                drawContext.canvas.nativeCanvas.drawText(
                    jnc.localizedName(language).substringBefore(" ("),
                    pt.x + 12f,
                    pt.y + 6f,
                    labelPaint
                )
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
                    Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In Vector Road Atlas")
                }
                IconButton(onClick = { zoomScale = (zoomScale / 1.25f).coerceAtLeast(0.8f) }) {
                    Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out Vector Road Atlas")
                }
                IconButton(onClick = { zoomScale = 1.0f; panOffset = Offset.Zero }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset Vector Road Atlas")
                }
            }
        }
    }
}

@Composable
private fun RoadCorridorDetailCard(
    corridor: BaleshwarRoadCorridor,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onFocusMap: () -> Unit,
    onNavigate: () -> Unit
) {
    val isOdia = language == AppLanguage.ODIA
    val accent = Color(corridor.colorHex)
    val statusColor = Color(corridor.status.colorHex)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("road_map_corridor_detail_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.4f)),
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
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = RoundedCornerShape(8.dp), color = accent) {
                            Text(
                                text = corridor.code,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(shape = RoundedCornerShape(8.dp), color = statusColor.copy(alpha = 0.14f)) {
                            Text(
                                text = if (isOdia) corridor.status.labelOd else corridor.status.labelEn,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = "${String.format(Locale.US, "%.1f", corridor.lengthKm)} km • ~${corridor.avgDriveMins}m",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = corridor.localizedName(language),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${corridor.surfaceType} • ${corridor.tollOrBridgeInfo}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row {
                    IconButton(onClick = onFocusMap) {
                        Icon(Icons.Default.MyLocation, contentDescription = "Center Road", tint = accent)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Minimize Detail Card")
                    }
                }
            }

            Text(
                text = corridor.localizedStatusNote(language),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = (if (isOdia) "ପ୍ରମୁଖ ଛକ: " else "Key Junctions: ") + corridor.keyJunctions.joinToString(" → "),
                style = MaterialTheme.typography.labelSmall,
                color = OceanBlue,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Button(
                onClick = onNavigate,
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("road_map_corridor_directions_btn")
            ) {
                Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isOdia) "ଗୁଗଲ୍ ମ୍ୟାପ୍ସରେ ଦିଗନିର୍ଦ୍ଦେଶ" else "Navigate Corridor in Google Maps",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun RoadJunctionDetailCard(
    junction: BaleshwarRoadJunction,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onFocusMap: () -> Unit,
    onNavigate: () -> Unit
) {
    val isOdia = language == AppLanguage.ODIA
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("road_map_junction_detail_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, OceanBlue.copy(alpha = 0.4f)),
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
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = RoundedCornerShape(8.dp), color = OceanBlue.copy(alpha = 0.14f)) {
                            Text(
                                text = "${junction.emoji} ${if (isOdia) junction.typeLabelOd else junction.typeLabelEn}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = OceanBlue,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = junction.corridors.joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = AmberGold
                        )
                    }
                    Text(
                        text = junction.localizedName(language),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${junction.blockName} • ${junction.facilitiesEn}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row {
                    IconButton(onClick = onFocusMap) {
                        Icon(Icons.Default.MyLocation, contentDescription = "Center Junction", tint = OceanBlue)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Minimize Detail Card")
                    }
                }
            }

            OutlinedButton(
                onClick = onNavigate,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("road_map_junction_directions_btn")
            ) {
                Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isOdia) "ଏହି ଛକକୁ ଦିଗନିର୍ଦ୍ଦେଶ" else "Directions to Junction",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun createRoadJunctionDrawable(
    context: Context,
    emoji: String,
    isSelected: Boolean
): BitmapDrawable {
    val size = if (isSelected) 88 else 66
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = size / 2f
    val cy = size / 2f
    val r = if (isSelected) 34f else 25f

    if (isSelected) {
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#0284C7")
            alpha = 85
        }
        canvas.drawCircle(cx, cy, r + 8f, glow)
    }

    val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, r, border)

    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor(if (isSelected) "#F59E0B" else "#0F172A")
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, r - 4f, fill)

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = if (isSelected) 30f else 22f
        textAlign = Paint.Align.CENTER
    }
    val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(emoji, cx, textY, textPaint)

    return BitmapDrawable(context.resources, bmp)
}

private fun Color.roadLuminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue
