package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.R
import com.example.core.R as CoreR
import com.example.data.maps.BalasoreOfflineTileCacheManager
import com.example.data.maps.BalasoreOsmDarkStyleHelper
import com.example.data.maps.BalasoreOsmOfflineTileProvider
import com.example.data.maps.BalasoreTourismCategory
import com.example.data.maps.BalasoreTourismHotspotsDataSource
import com.example.data.maps.BalasoreTourismHotspotsHelper
import com.example.data.maps.BalasoreTourismPhotoKey
import com.example.data.maps.BalasoreTourismSortOrder
import com.example.data.maps.BalasoreTourismSpot
import com.example.data.maps.BaleshwarGeoBounds
import com.example.data.model.AppLanguage
import com.example.ui.components.dashboardPressFeedback
import com.example.ui.components.geoToCanvasOffset
import com.example.ui.components.openInGoogleMaps
import com.example.ui.theme.AmberGold
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.OceanBlueDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.ScaleBarOverlay
import org.osmdroid.views.overlay.compass.CompassOverlay
import org.osmdroid.views.overlay.compass.InternalCompassOrientationProvider
import java.util.Locale
import kotlin.math.hypot

/**
 * Unified Balasore Tourism Hotspots Hub featuring:
 * - Local attractions (beaches, waterfalls, wildlife sanctuary, scenic spots)
 * - Historical & heritage sites (forts, colonial loge, freedom memorials, ancient temples)
 * - Verified restaurants, coastal seafood shacks, cafes & iconic Odia sweet hubs
 * - Interactive Dual-Engine Map View (Live OSMDroid Map + Offline Vector Atlas Canvas)
 * - Bilingual search, category filters, Nearest/Top-Rated sorting, persistent Saved favorites,
 *   and rich Spot Detail dialog with Google Maps directions, call, and share actions.
 */
@Composable
fun BalasoreTourismHotspotsScreen(
    language: AppLanguage = AppLanguage.ENGLISH,
    initialCategory: BalasoreTourismCategory = BalasoreTourismCategory.ALL,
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

    val allSpots = remember { BalasoreTourismHotspotsDataSource.loadAllUnifiedSpots() }
    val stats = remember(allSpots) { BalasoreTourismHotspotsHelper.computeStats(allSpots) }

    var selectedCategory by remember { mutableStateOf(initialCategory) }
    var searchQuery by remember { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf(BalasoreTourismSortOrder.DISTANCE) }
    var isMapMode by remember { mutableStateOf(true) }
    var useVectorFallback by remember { mutableStateOf(false) }
    var favoriteIds by remember { mutableStateOf(BalasoreTourismHotspotsHelper.loadFavoriteIds(context)) }
    var selectedMapSpot by remember { mutableStateOf<BalasoreTourismSpot?>(allSpots.firstOrNull()) }
    var detailDialogSpot by remember { mutableStateOf<BalasoreTourismSpot?>(null) }
    var mapViewInstance by remember { mutableStateOf<MapView?>(null) }

    val filteredSpots = remember(allSpots, selectedCategory, searchQuery, favoriteIds, sortOrder) {
        BalasoreTourismHotspotsHelper.filterAndSort(
            spots = allSpots,
            category = selectedCategory,
            query = searchQuery,
            favoriteIds = favoriteIds,
            sortOrder = sortOrder
        )
    }

    LaunchedEffect(filteredSpots) {
        if (selectedMapSpot == null || filteredSpots.none { it.id == selectedMapSpot?.id }) {
            selectedMapSpot = filteredSpots.firstOrNull()
        }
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
            .testTag("balasore_tourism_hotspots_screen")
    ) {
        // 1. Header, View Switch & Controls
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
                                imageVector = Icons.Default.Explore,
                                contentDescription = "Balasore Tourism Hotspots",
                                tint = OceanBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isOdia) "ବାଲେଶ୍ୱର ପର୍ଯ୍ୟଟନ ହବ୍" else "Balasore Tourism Hub",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isOdia) {
                                    "${stats.attractionsCount} ପର୍ଯ୍ୟଟନ • ${stats.historicalCount} ଐତିହାସିକ • ${stats.restaurantsCount} ରେଷ୍ଟୁରାଣ୍ଟ"
                                } else {
                                    "${stats.attractionsCount} Attractions • ${stats.historicalCount} Historical • ${stats.restaurantsCount} Dining"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                sortOrder = if (sortOrder == BalasoreTourismSortOrder.DISTANCE) {
                                    BalasoreTourismSortOrder.RATING
                                } else {
                                    BalasoreTourismSortOrder.DISTANCE
                                }
                            },
                            modifier = Modifier.testTag("tourism_hub_sort_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Sort,
                                contentDescription = sortOrder.label(language),
                                tint = if (sortOrder == BalasoreTourismSortOrder.RATING) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("tourism_hub_close_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close Tourism Hub")
                        }
                    }
                }

                // Search Field + Map/List Segmented Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = if (isOdia) {
                                    "ଚାନ୍ଦିପୁର, ରାଇବଣିଆ, ଖାଦ୍ୟ ଖୋଜନ୍ତୁ..."
                                } else {
                                    "Search beaches, forts, restaurants..."
                                },
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = "Search", modifier = Modifier.size(18.dp))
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
                            .weight(1f)
                            .testTag("tourism_hub_search_input")
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    ) {
                        Row(modifier = Modifier.padding(3.dp)) {
                            val mapActive = isMapMode
                            Surface(
                                onClick = { isMapMode = true },
                                shape = RoundedCornerShape(11.dp),
                                color = if (mapActive) OceanBlueDark else Color.Transparent,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("tourism_hub_mode_map_btn")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Map,
                                        contentDescription = "Map View",
                                        tint = if (mapActive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Surface(
                                onClick = { isMapMode = false },
                                shape = RoundedCornerShape(11.dp),
                                color = if (!mapActive) OceanBlueDark else Color.Transparent,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("tourism_hub_mode_list_btn")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.GridView,
                                        contentDescription = "List View",
                                        tint = if (!mapActive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Category Chips: All, Attractions, Historical Sites, Restaurants, Saved
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    modifier = Modifier.testTag("tourism_hub_category_chips")
                ) {
                    items(BalasoreTourismCategory.entries) { cat ->
                        val isSelected = selectedCategory == cat
                        val count = when (cat) {
                            BalasoreTourismCategory.ALL -> allSpots.size
                            BalasoreTourismCategory.ATTRACTION -> stats.attractionsCount
                            BalasoreTourismCategory.HISTORICAL -> stats.historicalCount
                            BalasoreTourismCategory.RESTAURANT -> stats.restaurantsCount
                            BalasoreTourismCategory.SAVED -> favoriteIds.size
                        }
                        val accent = Color(cat.markerColorHex)
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCategory = cat },
                            leadingIcon = {
                                Icon(
                                    imageVector = categoryIcon(cat),
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = "${cat.label(language)} ($count)",
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.copy(alpha = 0.16f),
                                selectedLabelColor = accent,
                                selectedLeadingIconColor = accent
                            ),
                            modifier = Modifier.testTag("tourism_hub_cat_${cat.id.lowercase(Locale.ROOT)}")
                        )
                    }
                }
            }
        }

        // 2. Main Animated Content: Interactive Map OR Editorial List
        AnimatedContent(
            targetState = isMapMode,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "tourism_hub_view_switch",
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { showingMap ->
            if (showingMap) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (!useVectorFallback) {
                        TourismHubOsmMapView(
                            context = context,
                            lifecycleOwner = lifecycleOwner,
                            spots = filteredSpots,
                            selectedSpot = selectedMapSpot,
                            isOfflineOnly = isOfflineOnly,
                            isDarkTheme = MaterialTheme.colorScheme.background.spotLuminance() < 0.35f,
                            language = language,
                            onMapReady = { mapViewInstance = it },
                            onSpotSelected = { selectedMapSpot = it }
                        )
                    } else {
                        TourismHubVectorAtlasCanvas(
                            spots = filteredSpots,
                            selectedSpot = selectedMapSpot,
                            language = language,
                            onSpotSelected = { selectedMapSpot = it }
                        )
                    }

                    // Top-End Map Controls (Engine Toggle, Offline Cache, Zoom/Recenter)
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Surface(
                            onClick = { useVectorFallback = !useVectorFallback },
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.45f)),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("tourism_hub_engine_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Layers,
                                    contentDescription = "Switch Map Engine",
                                    tint = OceanBlue,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (useVectorFallback) {
                                        if (isOdia) "ଭେକ୍ଟର" else "Vector Atlas"
                                    } else {
                                        if (isOdia) "ଲାଇଭ୍ OSM" else "Live OSM"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }

                        if (!useVectorFallback) {
                            Surface(
                                onClick = { tileProvider.setOfflineOnly(!isOfflineOnly) },
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                border = BorderStroke(1.dp, if (isOfflineOnly) AmberGold else EmeraldGreen),
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("tourism_hub_offline_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDownload,
                                        contentDescription = "Toggle Offline Tile Cache",
                                        tint = if (isOfflineOnly) AmberGold else EmeraldGreen,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (isOfflineOnly) "Offline Cache" else "Online Tiles",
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
                                    IconButton(onClick = { mapViewInstance?.controller?.zoomIn() }) {
                                        Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In")
                                    }
                                    IconButton(onClick = { mapViewInstance?.controller?.zoomOut() }) {
                                        Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out")
                                    }
                                    IconButton(
                                        onClick = {
                                            mapViewInstance?.controller?.animateTo(
                                                GeoPoint(BaleshwarGeoBounds.CENTER_LAT, BaleshwarGeoBounds.CENTER_LNG),
                                                11.0,
                                                600L
                                            )
                                        }
                                    ) {
                                        Icon(Icons.Default.MyLocation, contentDescription = "Recenter Balasore")
                                    }
                                }
                            }
                        }
                    }

                    // Legend Strip (Top-Start)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            LegendDotRow(Color(BalasoreTourismCategory.ATTRACTION.markerColorHex), if (isOdia) "ପର୍ଯ୍ୟଟନ" else "Attractions")
                            LegendDotRow(Color(BalasoreTourismCategory.HISTORICAL.markerColorHex), if (isOdia) "ଐତିହାସିକ" else "Historical")
                            LegendDotRow(Color(BalasoreTourismCategory.RESTAURANT.markerColorHex), if (isOdia) "ରେଷ୍ଟୁରାଣ୍ଟ" else "Restaurants")
                        }
                    }

                    // Selected Spot Interactive Preview Card at Bottom
                    androidx.compose.animation.AnimatedVisibility(
                        visible = selectedMapSpot != null && filteredSpots.isNotEmpty(),
                        enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
                        exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 }),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(12.dp)
                    ) {
                        selectedMapSpot?.let { spot ->
                            TourismHubSpotCard(
                                spot = spot,
                                language = language,
                                isFavorite = spot.id in favoriteIds,
                                compact = true,
                                onToggleFavorite = {
                                    favoriteIds = BalasoreTourismHotspotsHelper.toggleFavoriteId(context, spot.id)
                                },
                                onOpenDetails = { detailDialogSpot = spot },
                                onDirections = {
                                    openInGoogleMaps(context, spot.latitude, spot.longitude, spot.nameEn)
                                },
                                onCall = spot.phone?.let { phone ->
                                    { dialPhone(context, phone) }
                                }
                            )
                        }
                    }

                    if (filteredSpots.isEmpty()) {
                        TourismHubEmptyState(
                            isOdia = isOdia,
                            isSavedFilter = selectedCategory == BalasoreTourismCategory.SAVED,
                            onReset = {
                                selectedCategory = BalasoreTourismCategory.ALL
                                searchQuery = ""
                            },
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp)
                        )
                    }
                }
            } else {
                if (filteredSpots.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        TourismHubEmptyState(
                            isOdia = isOdia,
                            isSavedFilter = selectedCategory == BalasoreTourismCategory.SAVED,
                            onReset = {
                                selectedCategory = BalasoreTourismCategory.ALL
                                searchQuery = ""
                            },
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("tourism_hub_spots_list")
                    ) {
                        items(filteredSpots, key = { it.id }) { spot ->
                            TourismHubSpotCard(
                                spot = spot,
                                language = language,
                                isFavorite = spot.id in favoriteIds,
                                compact = false,
                                onToggleFavorite = {
                                    favoriteIds = BalasoreTourismHotspotsHelper.toggleFavoriteId(context, spot.id)
                                },
                                onOpenDetails = { detailDialogSpot = spot },
                                onDirections = {
                                    openInGoogleMaps(context, spot.latitude, spot.longitude, spot.nameEn)
                                },
                                onCall = spot.phone?.let { phone ->
                                    { dialPhone(context, phone) }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Rich Spot Detail Modal Dialog
    detailDialogSpot?.let { activeSpot ->
        TourismSpotDetailDialog(
            spot = activeSpot,
            language = language,
            isFavorite = activeSpot.id in favoriteIds,
            onDismiss = { detailDialogSpot = null },
            onToggleFavorite = {
                favoriteIds = BalasoreTourismHotspotsHelper.toggleFavoriteId(context, activeSpot.id)
            },
            onDirections = {
                openInGoogleMaps(context, activeSpot.latitude, activeSpot.longitude, activeSpot.nameEn)
            },
            onCall = activeSpot.phone?.let { phone ->
                { dialPhone(context, phone) }
            },
            onShare = {
                shareTourismSpot(context, activeSpot, language)
            }
        )
    }
}

@Composable
private fun TourismHubOsmMapView(
    context: Context,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    spots: List<BalasoreTourismSpot>,
    selectedSpot: BalasoreTourismSpot?,
    isOfflineOnly: Boolean,
    isDarkTheme: Boolean,
    language: AppLanguage,
    onMapReady: (MapView) -> Unit,
    onSpotSelected: (BalasoreTourismSpot) -> Unit
) {
    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setUseDataConnection(!isOfflineOnly)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 9.0
            maxZoomLevel = 18.0
            controller.setZoom(11.0)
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

    LaunchedEffect(spots, selectedSpot?.id, language) {
        val nonMarkers = mapView.overlays.filter { it !is Marker }
        mapView.overlays.clear()
        mapView.overlays.addAll(nonMarkers)

        spots.forEach { spot ->
            val isSel = selectedSpot?.id == spot.id
            val marker = Marker(mapView).apply {
                position = GeoPoint(spot.latitude, spot.longitude)
                title = spot.localizedName(language)
                snippet = "${spot.category.label(language)} • ${spot.formattedDistance()}"
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                icon = createTourismPinDrawable(
                    context = context,
                    emoji = spot.category.emoji,
                    colorInt = spot.category.markerColorHex.toInt(),
                    isSelected = isSel
                )
                setOnMarkerClickListener { _, _ ->
                    onSpotSelected(spot)
                    mapView.controller.animateTo(position, 13.8, 500L)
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
            .testTag("tourism_hub_osm_map")
    )
}

@Composable
private fun TourismHubVectorAtlasCanvas(
    spots: List<BalasoreTourismSpot>,
    selectedSpot: BalasoreTourismSpot?,
    language: AppLanguage,
    onSpotSelected: (BalasoreTourismSpot) -> Unit
) {
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, offsetChange, _ ->
        zoomScale = (zoomScale * zoomChange).coerceIn(0.85f, 4.5f)
        panOffset += offsetChange
    }

    val minLat = BaleshwarGeoBounds.MIN_LAT
    val maxLat = BaleshwarGeoBounds.MAX_LAT + 0.08
    val minLng = BaleshwarGeoBounds.MIN_LNG
    val maxLng = BaleshwarGeoBounds.MAX_LNG + 0.02

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A192F))
            .transformable(state = transformState)
            .testTag("tourism_hub_vector_canvas")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(spots, zoomScale, panOffset) {
                    detectTapGestures { tap ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        if (w <= 0f || h <= 0f) return@detectTapGestures
                        val hit = spots.minByOrNull { spot ->
                            val pt = geoToCanvasOffset(
                                spot.latitude, spot.longitude,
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
                            if (hypot(tap.x - pt.x, tap.y - pt.y) <= 46f) {
                                onSpotSelected(hit)
                            }
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height

            // Subtle maritime coordinate grid
            for (i in 1..6) {
                val x = (w / 7f) * i * zoomScale + panOffset.x
                drawLine(Color(0xFF334155).copy(alpha = 0.30f), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                val y = (h / 7f) * i * zoomScale + panOffset.y
                drawLine(Color(0xFF334155).copy(alpha = 0.30f), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            }

            // Bay of Bengal Coastline tint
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
            drawPath(seaPath, color = Color(0xFF0369A1).copy(alpha = 0.38f))

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor("#E2E8F0")
                textSize = 22f
                isFakeBoldText = true
            }

            spots.forEach { spot ->
                val pt = geoToCanvasOffset(spot.latitude, spot.longitude, minLat, maxLat, minLng, maxLng, w, h, zoomScale, panOffset)
                val isSel = selectedSpot?.id == spot.id
                val pinColor = Color(spot.category.markerColorHex)
                if (isSel) {
                    drawCircle(pinColor.copy(alpha = 0.35f), radius = 26f, center = pt)
                }
                drawCircle(Color.White, radius = if (isSel) 12.5f else 9f, center = pt)
                drawCircle(pinColor, radius = if (isSel) 9.5f else 6.5f, center = pt)
                if (isSel || zoomScale >= 1.45f || spot.isFeatured) {
                    drawContext.canvas.nativeCanvas.drawText(
                        spot.localizedName(language).substringBefore(" (").take(18),
                        pt.x + 12f,
                        pt.y + 6f,
                        labelPaint
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 180.dp)
        ) {
            Column {
                IconButton(onClick = { zoomScale = (zoomScale * 1.25f).coerceAtMost(4.5f) }) {
                    Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In Vector Map")
                }
                IconButton(onClick = { zoomScale = (zoomScale / 1.25f).coerceAtLeast(0.85f) }) {
                    Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out Vector Map")
                }
                IconButton(onClick = { zoomScale = 1.0f; panOffset = Offset.Zero }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset Vector Map")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TourismHubSpotCard(
    spot: BalasoreTourismSpot,
    language: AppLanguage,
    isFavorite: Boolean,
    compact: Boolean,
    onToggleFavorite: () -> Unit,
    onOpenDetails: () -> Unit,
    onDirections: () -> Unit,
    onCall: (() -> Unit)?
) {
    val isOdia = language == AppLanguage.ODIA
    val accent = Color(spot.category.markerColorHex)
    val photoRes = resolveSpotDrawable(spot.photoKey)
    val isInspection = LocalInspectionMode.current
    val cardInteraction = remember { MutableInteractionSource() }

    Card(
        onClick = onOpenDetails,
        interactionSource = cardInteraction,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        elevation = CardDefaults.cardElevation(defaultElevation = if (compact) 8.dp else 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .dashboardPressFeedback(cardInteraction, pressedScale = 0.985f)
            .testTag("tourism_spot_card_${spot.id}")
    ) {
        if (compact) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = photoRes,
                    contentDescription = spot.localizedName(language),
                    placeholder = if (isInspection) painterResource(photoRes) else null,
                    error = painterResource(photoRes),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accent.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "${spot.category.emoji} ${spot.localizedSubCategory(language)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = AmberGold, modifier = Modifier.size(13.dp))
                            Text(
                                text = String.format(Locale.US, "%.1f", spot.rating),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                    Text(
                        text = spot.localizedName(language),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${spot.formattedDistance()} • ${spot.areaLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onDirections,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("tourism_spot_directions_${spot.id}")
                        ) {
                            Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isOdia) "ଦିଗ" else "Directions", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onOpenDetails,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(if (isOdia) "ବିବରଣୀ" else "Details", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.testTag("tourism_spot_save_${spot.id}")
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = if (isFavorite) "Remove Saved" else "Save Spot",
                                tint = if (isFavorite) Color(0xFFE11D48) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                ) {
                    AsyncImage(
                        model = photoRes,
                        contentDescription = spot.localizedName(language),
                        placeholder = if (isInspection) painterResource(photoRes) else null,
                        error = painterResource(photoRes),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f))
                                )
                            )
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accent,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "${spot.category.emoji} ${spot.eraOrCuisineBadge.ifBlank { spot.category.label(language) }}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = if (isFavorite) "Remove Saved" else "Save Spot",
                                tint = if (isFavorite) Color(0xFFFB7185) else Color.White
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = spot.localizedName(language),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Black.copy(alpha = 0.6f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Default.Star, contentDescription = null, tint = AmberGold, modifier = Modifier.size(13.dp))
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", spot.rating)} (${spot.reviewCount})",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = spot.localizedDescription(language),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        spot.highlights.take(3).forEach { chip ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = chip,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                            Text(
                                text = "${spot.formattedDistance()} • ${spot.timings}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onDirections,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isOdia) "ଦିଗନିର୍ଦ୍ଦେଶ" else "Get Directions", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                        if (onCall != null) {
                            OutlinedButton(
                                onClick = onCall,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Call, contentDescription = "Call", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isOdia) "କଲ୍" else "Call", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            }
                        } else {
                            OutlinedButton(
                                onClick = onOpenDetails,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(if (isOdia) "ବିବରଣୀ" else "View Guide", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TourismSpotDetailDialog(
    spot: BalasoreTourismSpot,
    language: AppLanguage,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDirections: () -> Unit,
    onCall: (() -> Unit)?,
    onShare: () -> Unit
) {
    val isOdia = language == AppLanguage.ODIA
    val accent = Color(spot.category.markerColorHex)
    val photoRes = resolveSpotDrawable(spot.photoKey)
    val isInspection = LocalInspectionMode.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .testTag("tourism_spot_detail_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                ) {
                    AsyncImage(
                        model = photoRes,
                        contentDescription = spot.localizedName(language),
                        placeholder = if (isInspection) painterResource(photoRes) else null,
                        error = painterResource(photoRes),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Black.copy(alpha = 0.2f), Color.Black.copy(alpha = 0.72f))
                                )
                            )
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close Details", tint = Color.White)
                        }
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(shape = RoundedCornerShape(8.dp), color = accent) {
                            Text(
                                text = "${spot.category.emoji} ${spot.eraOrCuisineBadge.ifBlank { spot.category.label(language) }}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = spot.localizedName(language),
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = Color.White
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                            Text(
                                text = "${String.format(Locale.US, "%.1f", spot.rating)} (${spot.reviewCount} reviews)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Text(
                            text = "${spot.formattedDistance()} from town",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = OceanBlue
                        )
                    }

                    Text(
                        text = spot.localizedDescription(language),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = accent.copy(alpha = 0.09f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = when (spot.category) {
                                    BalasoreTourismCategory.HISTORICAL -> if (isOdia) "ଐତିହାସିକ ମହତ୍ତ୍ୱ" else "Historical Significance"
                                    BalasoreTourismCategory.RESTAURANT -> if (isOdia) "ବିଶେଷ ଖାଦ୍ୟ ଓ ମେନୁ" else "Signature Specialties"
                                    else -> if (isOdia) "ବିଶେଷ ଆକର୍ଷଣ" else "Local Highlights"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = accent
                            )
                            Text(
                                text = spot.localizedSpecialty(language),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        spot.highlights.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = item,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Text(spot.timings, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Text(
                            text = "${spot.address}\nGPS: ${String.format(Locale.US, "%.4f°N, %.4f°E", spot.latitude, spot.longitude)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onDirections,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isOdia) "ଦିଗନିର୍ଦ୍ଦେଶ" else "Navigate", fontWeight = FontWeight.Bold)
                        }
                        if (onCall != null) {
                            OutlinedButton(
                                onClick = onCall,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Call, contentDescription = "Call", modifier = Modifier.size(16.dp))
                            }
                        }
                        OutlinedButton(
                            onClick = onToggleFavorite,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Save Spot",
                                tint = if (isFavorite) Color(0xFFE11D48) else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        OutlinedButton(
                            onClick = onShare,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share Spot", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDotRow(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun TourismHubEmptyState(
    isOdia: Boolean,
    isSavedFilter: Boolean,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 4.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isSavedFilter) Icons.Default.FavoriteBorder else Icons.Default.Explore,
                contentDescription = null,
                tint = OceanBlue,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = if (isSavedFilter) {
                    if (isOdia) "କୌଣସି ସଂରକ୍ଷିତ ସ୍ଥଳ ନାହିଁ" else "No saved spots yet"
                } else {
                    if (isOdia) "କୌଣସି ସ୍ଥଳ ମିଳିଲା ନାହିଁ" else "No matching spots found"
                },
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = if (isSavedFilter) {
                    if (isOdia) "ପସନ୍ଦର ସ୍ଥଳ ସଂରକ୍ଷଣ କରିବାକୁ ହୃଦୟ ଚିହ୍ନରେ ଟ୍ୟାପ୍ କରନ୍ତୁ।" else "Tap the heart icon on any attraction, monument, or restaurant to bookmark it."
                } else {
                    if (isOdia) "ଭିନ୍ନ ଖୋଜ ଶବ୍ଦ କିମ୍ବା ବର୍ଗ ଚେଷ୍ଟା କରନ୍ତୁ।" else "Try clearing your search or switching category filters."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onReset,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(if (isOdia) "ସମସ୍ତ ସ୍ଥଳ ଦେଖନ୍ତୁ" else "Show All Spots")
            }
        }
    }
}

private fun categoryIcon(category: BalasoreTourismCategory): ImageVector = when (category) {
    BalasoreTourismCategory.ALL -> Icons.Default.Explore
    BalasoreTourismCategory.ATTRACTION -> Icons.Default.BeachAccess
    BalasoreTourismCategory.HISTORICAL -> Icons.Default.AccountBalance
    BalasoreTourismCategory.RESTAURANT -> Icons.Default.Restaurant
    BalasoreTourismCategory.SAVED -> Icons.Default.Favorite
}

@DrawableRes
private fun resolveSpotDrawable(key: BalasoreTourismPhotoKey): Int = when (key) {
    BalasoreTourismPhotoKey.CHANDIPUR_BEACH -> CoreR.drawable.img_chandipur_beach
    BalasoreTourismPhotoKey.TALASARI_BEACH -> CoreR.drawable.img_talasari_beach
    BalasoreTourismPhotoKey.PANCHALINGESWAR -> CoreR.drawable.img_panchalingeswar_shrine
    BalasoreTourismPhotoKey.KULDIHA_WILDLIFE -> CoreR.drawable.img_kuldiha_wildlife
    BalasoreTourismPhotoKey.NILAGIRI_PALACE -> CoreR.drawable.img_nilagiri_palace
    BalasoreTourismPhotoKey.TEMPLE_HERITAGE -> CoreR.drawable.img_temple_balasore
    BalasoreTourismPhotoKey.COASTAL_HERO -> CoreR.drawable.img_balasore_hero_coastal
    BalasoreTourismPhotoKey.CUISINE_DINING -> R.drawable.balasore_coastal_cuisine_1798631718751
}

private fun createTourismPinDrawable(
    context: Context,
    emoji: String,
    colorInt: Int,
    isSelected: Boolean
): BitmapDrawable {
    val size = if (isSelected) 90 else 68
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = size / 2f
    val cy = size / 2f
    val r = if (isSelected) 34f else 25f

    if (isSelected) {
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInt
            alpha = 85
        }
        canvas.drawCircle(cx, cy, r + 9f, glow)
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
        textSize = if (isSelected) 30f else 22f
        textAlign = Paint.Align.CENTER
    }
    val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(emoji, cx, textY, textPaint)

    return BitmapDrawable(context.resources, bmp)
}

private fun dialPhone(context: Context, rawPhone: String) {
    val cleaned = rawPhone.filter { it.isDigit() || it == '+' }
    if (cleaned.isNotBlank()) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")))
        }
    }
}

private fun shareTourismSpot(context: Context, spot: BalasoreTourismSpot, language: AppLanguage) {
    val text = buildString {
        append(spot.localizedName(language))
        append(" — ")
        append(spot.category.label(language))
        append("\n")
        append(spot.address)
        append("\n")
        append("Hours: ${spot.timings}")
        append("\nhttps://maps.google.com/?q=${spot.latitude},${spot.longitude}")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, spot.nameEn)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Share ${spot.nameEn}"))
    }
}

private fun Color.spotLuminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue
