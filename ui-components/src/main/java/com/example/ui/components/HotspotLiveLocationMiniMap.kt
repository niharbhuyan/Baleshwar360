package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.maps.AnimatedRadarFrameEngine
import com.example.data.maps.AnimatedRadarOsmHelper
import com.example.data.maps.AnimatedRadarOsmTileProvider
import com.example.data.maps.BalasoreOfflineTileCacheManager
import com.example.data.maps.BalasoreOsmOfflineTileProvider
import com.example.data.maps.HotspotPulseAnchor
import com.example.data.maps.HotspotRadarPulseOverlay
import com.example.data.maps.OpenWeatherRadarLayer
import com.example.data.maps.OpenWeatherRadarOsmHelper
import com.example.data.maps.OpenWeatherRadarOsmTileProvider
import com.example.data.maps.OpenWeatherRadarTileEngine
import com.example.data.model.AppLanguage
import kotlinx.coroutines.delay
import org.osmdroid.config.Configuration
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.TilesOverlay
import java.util.Locale

/**
 * Interactive embedded OSMDroid location map for individual Balasore tourism attractions.
 * Supports pan/zoom, pulsing radar ring + subtle entry bounce on the attraction pin,
 * toggling the live animated precipitation radar overlay (RainViewer Doppler or OWM when keyed),
 * and expanding to the full Tourism & Civic map.
 */
@Composable
fun HotspotLiveLocationMiniMap(
    spotId: String,
    spotName: String,
    latitude: Double,
    longitude: Double,
    distanceKm: Double,
    language: AppLanguage = AppLanguage.ENGLISH,
    onOpenFullMap: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isOdia = language == AppLanguage.ODIA
    val targetPoint = remember(latitude, longitude) { GeoPoint(latitude, longitude) }

    remember(context) {
        BalasoreOfflineTileCacheManager.configureOsmDroidForUnstableNetwork(context)
        Configuration.getInstance().userAgentValue = context.packageName
    }

    val baseTileProvider = remember(context) {
        BalasoreOsmOfflineTileProvider(context.applicationContext ?: context)
    }
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var radarEnabled by remember { mutableStateOf(false) }
    var radarOverlayRef by remember { mutableStateOf<TilesOverlay?>(null) }
    var animatedRadarOverlayRef by remember { mutableStateOf<TilesOverlay?>(null) }
    val pulseOverlay = remember { HotspotRadarPulseOverlay() }

    val animatedSnapshot by AnimatedRadarFrameEngine.snapshot.collectAsStateWithLifecycle()
    var activeFrameIndex by remember { mutableIntStateOf(0) }
    val activeFrame = animatedSnapshot.frames.getOrNull(
        if (animatedSnapshot.frames.isNotEmpty()) activeFrameIndex.coerceIn(0, animatedSnapshot.frames.lastIndex) else 0
    )

    val radarProvider = remember(context) {
        OpenWeatherRadarOsmTileProvider(
            rawContext = context.applicationContext ?: context,
            layer = OpenWeatherRadarLayer.PRECIPITATION,
            onTileLoaded = { mapViewRef?.invalidate() }
        )
    }
    val animatedRadarProvider = remember(context) {
        AnimatedRadarOsmTileProvider(
            rawContext = context.applicationContext ?: context,
            onTileLoaded = { mapViewRef?.invalidate() }
        )
    }
    val hasOwmKey = remember(context) { OpenWeatherRadarTileEngine.isApiKeyConfigured(context) }

    LaunchedEffect(radarEnabled) {
        if (radarEnabled) {
            AnimatedRadarFrameEngine.ensureFramesLoaded(context)
        }
    }

    LaunchedEffect(radarEnabled, animatedSnapshot.frames.size) {
        if (radarEnabled && animatedSnapshot.frames.size > 1) {
            while (true) {
                delay(1050L)
                activeFrameIndex = (activeFrameIndex + 1) % animatedSnapshot.frames.size
            }
        }
    }

    DisposableEffect(lifecycleOwner, mapViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            val mv = mapViewRef ?: return@LifecycleEventObserver
            runCatching {
                when (event) {
                    Lifecycle.Event.ON_RESUME -> mv.onResume()
                    Lifecycle.Event.ON_PAUSE -> mv.onPause()
                    else -> Unit
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching {
                pulseOverlay.onDetach(mapViewRef)
                radarProvider.detach()
                animatedRadarProvider.detach()
                mapViewRef?.onDetach()
            }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("hotspot_mini_map_$spotId"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        MapView(ctx, baseTileProvider).apply {
                            mapViewRef = this
                            setTileSource(baseTileProvider.tileSource)
                            setMultiTouchControls(true)
                            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                            controller.setZoom(13.2)
                            controller.setCenter(targetPoint)
                        }
                    },
                    update = { map ->
                        val useAnimated = radarEnabled && activeFrame != null
                        if (useAnimated) {
                            radarOverlayRef = OpenWeatherRadarOsmHelper.syncOverlayOnMap(
                                mapView = map,
                                existingOverlay = radarOverlayRef,
                                isEnabled = false,
                                opacity = 0.72f,
                                isOfflineOnly = false,
                                provider = radarProvider
                            )
                            animatedRadarOverlayRef = AnimatedRadarOsmHelper.syncOverlayOnMap(
                                mapView = map,
                                existingOverlay = animatedRadarOverlayRef,
                                isEnabled = true,
                                frame = activeFrame,
                                opacity = 0.75f,
                                isOfflineOnly = false,
                                provider = animatedRadarProvider
                            )
                        } else {
                            animatedRadarOverlayRef = AnimatedRadarOsmHelper.syncOverlayOnMap(
                                mapView = map,
                                existingOverlay = animatedRadarOverlayRef,
                                isEnabled = false,
                                frame = null,
                                opacity = 0.75f,
                                isOfflineOnly = false,
                                provider = animatedRadarProvider
                            )
                            radarOverlayRef = OpenWeatherRadarOsmHelper.syncOverlayOnMap(
                                mapView = map,
                                existingOverlay = radarOverlayRef,
                                isEnabled = radarEnabled && hasOwmKey,
                                opacity = 0.72f,
                                isOfflineOnly = false,
                                provider = radarProvider
                            )
                        }

                        map.overlays.removeAll { it is Marker || it is HotspotRadarPulseOverlay }
                        pulseOverlay.setAnchors(
                            listOf(
                                HotspotPulseAnchor(
                                    id = spotId,
                                    geoPoint = targetPoint,
                                    colorArgb = android.graphics.Color.rgb(2, 132, 199),
                                    isSelected = true
                                )
                            )
                        )
                        map.overlays.add(pulseOverlay)

                        val marker = Marker(map).apply {
                            id = spotId
                            position = targetPoint
                            title = spotName
                            snippet = String.format(Locale.US, "%.4f°N, %.4f°E", latitude, longitude)
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        }
                        map.overlays.add(marker)
                        map.controller.setCenter(targetPoint)
                        map.invalidate()
                    }
                )

                // Top-left coordinate & distance badge
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f km • %.4f°N, %.4f°E", distanceKm, latitude, longitude),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Bottom-right quick controls: Radar toggle, Recenter, Expand Full Map
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (radarEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        shadowElevation = 2.dp
                    ) {
                        IconButton(
                            onClick = { radarEnabled = !radarEnabled },
                            modifier = Modifier.testTag("hotspot_mini_map_radar_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Radar,
                                contentDescription = if (radarEnabled) "Hide Rain Radar" else "Show Rain Radar",
                                tint = if (radarEnabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        shadowElevation = 2.dp
                    ) {
                        IconButton(
                            onClick = {
                                mapViewRef?.controller?.apply {
                                    setZoom(13.5)
                                    animateTo(targetPoint)
                                }
                            },
                            modifier = Modifier.testTag("hotspot_mini_map_recenter_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = "Recenter on attraction",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (onOpenFullMap != null) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            shadowElevation = 2.dp
                        ) {
                            IconButton(
                                onClick = onOpenFullMap,
                                modifier = Modifier.testTag("hotspot_mini_map_expand_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FitScreen,
                                    contentDescription = "Open full tourism map",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (radarEnabled && activeFrame != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0284C7).copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Radar,
                        contentDescription = null,
                        tint = Color(0xFF0284C7),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isOdia) {
                            "ଲାଇଭ୍ ଡପ୍ଲର୍ ରାଡାର୍ • ${activeFrame.timeLabel} (${activeFrame.relativeLabel})"
                        } else {
                            "Live animated Doppler radar • ${activeFrame.timeLabel} (${activeFrame.relativeLabel})"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            } else if (radarEnabled && !hasOwmKey) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0284C7).copy(alpha = 0.08f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Radar,
                        contentDescription = null,
                        tint = Color(0xFF0284C7),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isOdia) {
                            "ଲାଇଭ୍ ବର୍ଷା ରାଡାର୍ ଫ୍ରେମ୍ ଲୋଡ୍ ହେଉଛି..."
                        } else {
                            "Syncing live animated precipitation radar sweeps..."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
