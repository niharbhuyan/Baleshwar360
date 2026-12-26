package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.maps.AnimatedRadarSnapshot
import com.example.data.maps.AnimatedRadarStatus
import com.example.data.maps.OpenWeatherRadarLayer
import com.example.data.maps.OpenWeatherRadarSnapshot
import com.example.data.maps.OpenWeatherRadarStatus
import com.example.data.maps.RadarAnimationFrame
import com.example.data.model.AppLanguage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Compact, expandable Material 3 floating HUD for controlling the live animated precipitation
 * radar (keyless RainViewer Doppler loop) and OpenWeatherMap weather tile layers.
 */
@Composable
fun PrecipitationRadarOverlayCard(
    snapshot: OpenWeatherRadarSnapshot,
    isKeyConfigured: Boolean,
    selectedLayer: OpenWeatherRadarLayer,
    opacity: Float,
    language: AppLanguage = AppLanguage.ENGLISH,
    onLayerSelected: (OpenWeatherRadarLayer) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onRefresh: () -> Unit,
    animatedSnapshot: AnimatedRadarSnapshot = AnimatedRadarSnapshot(),
    activeFrameIndex: Int = 0,
    isPlayingLoop: Boolean = true,
    onTogglePlayLoop: (() -> Unit)? = null,
    onSelectFrameIndex: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isOdia = language == AppLanguage.ODIA
    var expanded by remember { mutableStateOf(false) }

    val useAnimatedDoppler = selectedLayer == OpenWeatherRadarLayer.PRECIPITATION &&
        (animatedSnapshot.frames.isNotEmpty() || !isKeyConfigured)

    val safeFrameIdx = if (animatedSnapshot.frames.isNotEmpty()) {
        activeFrameIndex.coerceIn(0, animatedSnapshot.frames.lastIndex)
    } else 0
    val activeFrame: RadarAnimationFrame? = animatedSnapshot.frames.getOrNull(safeFrameIdx)

    val (statusLabel, statusColor) = when {
        useAnimatedDoppler -> when (animatedSnapshot.status) {
            AnimatedRadarStatus.LIVE -> {
                val rel = activeFrame?.relativeLabel ?: "LIVE"
                val tag = if (activeFrame?.isNowcast == true) "FCST $rel" else "LIVE $rel"
                tag to (if (activeFrame?.isNowcast == true) Color(0xFF7C3AED) else Color(0xFF059669))
            }
            AnimatedRadarStatus.LOADING -> (if (isOdia) "ଲୋଡ୍ ହେଉଛି" else "SYNCING") to Color(0xFF0284C7)
            AnimatedRadarStatus.OFFLINE -> (if (isOdia) "ଅଫଲାଇନ୍" else "OFFLINE") to Color(0xFF64748B)
            AnimatedRadarStatus.ERROR -> (if (isOdia) "ନେଟୱାର୍କ ତ୍ରୁଟି" else "RETRY") to Color(0xFFDC2626)
            AnimatedRadarStatus.IDLE -> (if (isOdia) "ପ୍ରସ୍ତୁତ" else "READY") to Color(0xFF0284C7)
        }
        !isKeyConfigured -> (if (isOdia) "API କି ଆବଶ୍ୟକ" else "KEY NEEDED") to Color(0xFFD97706)
        snapshot.status == OpenWeatherRadarStatus.LIVE -> (if (isOdia) "ଲାଇଭ୍ OWM" else "LIVE OWM") to Color(0xFF059669)
        snapshot.status == OpenWeatherRadarStatus.LOADING -> (if (isOdia) "ଲୋଡ୍ ହେଉଛି" else "LOADING") to Color(0xFF0284C7)
        snapshot.status == OpenWeatherRadarStatus.OFFLINE -> (if (isOdia) "ଅଫଲାଇନ୍" else "OFFLINE") to Color(0xFF64748B)
        snapshot.status == OpenWeatherRadarStatus.AUTH_ERROR -> (if (isOdia) "କି ତ୍ରୁଟି" else "AUTH ERROR") to Color(0xFFDC2626)
        snapshot.status == OpenWeatherRadarStatus.HTTP_ERROR -> (if (isOdia) "ନେଟୱାର୍କ ତ୍ରୁଟି" else "RETRY") to Color(0xFFDC2626)
        else -> (if (isOdia) "ରାଡାର୍ ପ୍ରସ୍ତୁତ" else "READY") to Color(0xFF0284C7)
    }

    val lastUpdatedLabel = remember(snapshot.lastUpdatedMs, animatedSnapshot.lastFetchedMs, useAnimatedDoppler) {
        val ts = if (useAnimatedDoppler) animatedSnapshot.lastFetchedMs else snapshot.lastUpdatedMs
        if (ts > 0L) SimpleDateFormat("h:mm a", Locale.US).format(Date(ts)) else null
    }

    val infiniteTransition = rememberInfiniteTransition(label = "radar_badge_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "radar_dot_scale"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("precip_radar_hud_card"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 4.dp,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            // Compact Header Bar with live Play/Pause loop control
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(statusColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (useAnimatedDoppler && isPlayingLoop && animatedSnapshot.frames.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .scale(pulseScale)
                                    .clip(CircleShape)
                                    .background(statusColor.copy(alpha = 0.22f))
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.Radar,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isOdia) selectedLayer.labelOr else selectedLayer.labelEn,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = statusColor.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = statusLabel,
                                    color = statusColor,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = when {
                                useAnimatedDoppler && activeFrame != null -> {
                                    val mode = if (isPlayingLoop) (if (isOdia) "ଚାଲୁ" else "Looping") else (if (isOdia) "ବିରାମ" else "Paused")
                                    val pct = (opacity * 100).roundToInt()
                                    "Doppler ${activeFrame.timeLabel} • $mode • ${pct}%"
                                }
                                useAnimatedDoppler && animatedSnapshot.status == AnimatedRadarStatus.LOADING ->
                                    if (isOdia) "ଲାଇଭ୍ ଡପ୍ଲର୍ ଫ୍ରେମ୍ ଲୋଡ୍ ହେଉଛି..." else "Loading live animated radar sweeps..."
                                useAnimatedDoppler && animatedSnapshot.status == AnimatedRadarStatus.OFFLINE ->
                                    if (isOdia) "ଅଫଲାଇନ୍ — କ୍ୟାଶ୍ ରାଡାର୍ ବ୍ୟବହୃତ" else "Offline — cached radar frames only"
                                !isKeyConfigured ->
                                    if (isOdia) "AI Studio Secrets ରେ OPENWEATHERMAP_API_KEY ଦିଅନ୍ତୁ"
                                    else "Add OPENWEATHERMAP_API_KEY in Secrets for this layer"
                                snapshot.status == OpenWeatherRadarStatus.AUTH_ERROR ->
                                    if (isOdia) "OpenWeatherMap କି ଯାଞ୍ଚ କରନ୍ତୁ (${snapshot.lastHttpCode ?: 401})"
                                    else "Verify OpenWeatherMap API key (HTTP ${snapshot.lastHttpCode ?: 401})"
                                snapshot.status == OpenWeatherRadarStatus.OFFLINE ->
                                    if (isOdia) "କ୍ୟାଶ୍ ହୋଇଥିବା ରାଡାର୍ ଟାଇଲ୍ ବ୍ୟବହୃତ ହେଉଛି"
                                    else "Offline — showing cached tiles when available"
                                else -> {
                                    val pct = (opacity * 100).roundToInt()
                                    val tsPart = if (lastUpdatedLabel != null) " • $lastUpdatedLabel" else ""
                                    "OpenWeatherMap • ${pct}% opacity$tsPart"
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (useAnimatedDoppler && onTogglePlayLoop != null && animatedSnapshot.frames.size > 1) {
                        IconButton(
                            onClick = onTogglePlayLoop,
                            modifier = Modifier.testTag("precip_radar_play_pause_btn")
                        ) {
                            Icon(
                                imageVector = if (isPlayingLoop) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlayingLoop) "Pause radar animation" else "Play radar animation",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("precip_radar_refresh_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh radar tiles",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.testTag("precip_radar_expand_btn")
                    ) {
                        Icon(
                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (expanded) "Collapse radar controls" else "Expand radar controls",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Compact inline Doppler frame timeline bar when animated radar is loaded
            if (useAnimatedDoppler && animatedSnapshot.frames.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    animatedSnapshot.frames.forEachIndexed { idx, frame ->
                        val isActive = idx == safeFrameIdx
                        val segColor = when {
                            isActive && frame.isNowcast -> Color(0xFF7C3AED)
                            isActive -> Color(0xFF0284C7)
                            frame.isNowcast -> Color(0xFF7C3AED).copy(alpha = 0.28f)
                            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(if (isActive) 6.dp else 4.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(segColor)
                                .then(
                                    if (onSelectFrameIndex != null) {
                                        Modifier.clickable { onSelectFrameIndex(idx) }
                                    } else Modifier
                                )
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = animatedSnapshot.frames.first().relativeLabel,
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = activeFrame?.let { "${it.timeLabel} (${it.relativeLabel})" }.orEmpty(),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                    Text(
                        text = animatedSnapshot.frames.last().relativeLabel,
                        fontSize = 9.sp,
                        color = if (animatedSnapshot.frames.last().isNowcast) Color(0xFF7C3AED) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Expandable Controls: Layer Selector, Frame Chips, Opacity Slider, Color Scale Legend
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp)
                    ) {
                        items(OpenWeatherRadarLayer.entries, key = { it.owmLayerId }) { layer ->
                            val isSelected = layer == selectedLayer
                            val layerIcon = when (layer) {
                                OpenWeatherRadarLayer.PRECIPITATION -> Icons.Default.WaterDrop
                                OpenWeatherRadarLayer.CLOUDS -> Icons.Default.Cloud
                                OpenWeatherRadarLayer.WIND -> Icons.Default.Air
                                OpenWeatherRadarLayer.TEMPERATURE -> Icons.Default.Thermostat
                            }
                            FilterChip(
                                selected = isSelected,
                                onClick = { onLayerSelected(layer) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = layerIcon,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = if (isOdia) layer.labelOr else layer.labelEn,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("precip_radar_layer_${layer.owmLayerId}")
                            )
                        }
                    }

                    // Opacity Slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Opacity,
                            contentDescription = "Radar opacity",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Slider(
                            value = opacity,
                            onValueChange = onOpacityChange,
                            valueRange = 0.25f..1.0f,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("precip_radar_opacity_slider")
                        )
                        Text(
                            text = "${(opacity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.width(36.dp)
                        )
                    }

                    // Meteorological Color Scale Legend
                    val (legendColors, startLabel, midLabel, endLabel) = when (selectedLayer) {
                        OpenWeatherRadarLayer.PRECIPITATION -> RadarLegendSpec(
                            colors = listOf(
                                Color(0xFF93C5FD),
                                Color(0xFF0EA5E9),
                                Color(0xFF22C55E),
                                Color(0xFFFACC15),
                                Color(0xFFEF4444),
                                Color(0xFF9333EA)
                            ),
                            start = "Light (0.1)",
                            mid = "Mod (4)",
                            end = "Heavy (20+ mm/h)"
                        )
                        OpenWeatherRadarLayer.CLOUDS -> RadarLegendSpec(
                            colors = listOf(
                                Color(0xFFF8FAFC),
                                Color(0xFFCBD5E1),
                                Color(0xFF64748B),
                                Color(0xFF334155)
                            ),
                            start = "0% Clear",
                            mid = "50% Scattered",
                            end = "100% Overcast"
                        )
                        OpenWeatherRadarLayer.WIND -> RadarLegendSpec(
                            colors = listOf(
                                Color(0xFFBAE6FD),
                                Color(0xFF38BDF8),
                                Color(0xFF818CF8),
                                Color(0xFFDB2777)
                            ),
                            start = "1 m/s",
                            mid = "15 m/s",
                            end = "30+ m/s"
                        )
                        OpenWeatherRadarLayer.TEMPERATURE -> RadarLegendSpec(
                            colors = listOf(
                                Color(0xFF2563EB),
                                Color(0xFF06B6D4),
                                Color(0xFF84CC16),
                                Color(0xFFF97316),
                                Color(0xFFDC2626)
                            ),
                            start = "10°C",
                            mid = "26°C",
                            end = "42°C+"
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Brush.horizontalGradient(legendColors))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(startLabel, fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(midLabel, fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(endLabel, fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    if (useAnimatedDoppler && animatedSnapshot.frames.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = if (isOdia) {
                                "ଲାଇଭ୍ ଡପ୍ଲର୍ ଆନିମେସନ୍ (${animatedSnapshot.frames.size} ଫ୍ରେମ୍) • RainViewer + ୫ ମି. ଅପଡେଟ୍"
                            } else {
                                "Live animated Doppler loop (${animatedSnapshot.frames.size} sweeps) • RainViewer public radar"
                            },
                            fontSize = 10.sp,
                            color = Color(0xFF059669),
                            fontWeight = FontWeight.Medium
                        )
                    } else if (snapshot.status == OpenWeatherRadarStatus.LIVE && snapshot.tilesLoadedCount > 0) {
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = if (isOdia) {
                                "ଲାଇଭ୍ ଟାଇଲ୍ କ୍ୟାଶ୍ ସକ୍ରିୟ (${snapshot.tilesLoadedCount} ଟାଇଲ୍) • ୧୦ ମି. ଅପଡେଟ୍"
                            } else {
                                "Live tile stream active (${snapshot.tilesLoadedCount} tiles) • 10 min refresh TTL"
                            },
                            fontSize = 10.sp,
                            color = Color(0xFF059669),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

/**
 * One-tap floating pill button mounted directly on Tourism, Civic, and Leaflet map canvases
 * to toggle the live animated precipitation radar overlay with a subtle pulsing live indicator.
 */
@Composable
fun FloatingAnimatedRadarTogglePill(
    isEnabled: Boolean,
    isPlaying: Boolean,
    activeFrameLabel: String?,
    language: AppLanguage = AppLanguage.ENGLISH,
    onToggle: () -> Unit,
    testTag: String = "floating_radar_toggle_pill",
    modifier: Modifier = Modifier
) {
    val isOdia = language == AppLanguage.ODIA
    val infinite = rememberInfiniteTransition(label = "floating_radar_pill_pulse")
    val ringScale by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "floating_ring_scale"
    )
    val ringAlpha by infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "floating_ring_alpha"
    )

    val containerColor = if (isEnabled) Color(0xFF0284C7) else MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
    val contentColor = if (isEnabled) Color.White else MaterialTheme.colorScheme.onSurface

    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        shadowElevation = 6.dp,
        tonalElevation = 4.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (isEnabled) Color(0xFF7DD3FC) else Color(0xFF0284C7).copy(alpha = 0.4f)
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier.size(18.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isEnabled && isPlaying) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .scale(ringScale)
                            .clip(CircleShape)
                            .background(Color(0xFFBAE6FD).copy(alpha = ringAlpha))
                    )
                }
                Icon(
                    imageVector = Icons.Default.Radar,
                    contentDescription = if (isEnabled) "Turn off live rain radar" else "Turn on live rain radar",
                    tint = if (isEnabled) Color(0xFFBAE6FD) else Color(0xFF0284C7),
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = when {
                    isEnabled && !activeFrameLabel.isNullOrBlank() ->
                        if (isOdia) "ରାଡାର୍ • $activeFrameLabel" else "Radar • $activeFrameLabel"
                    isEnabled ->
                        if (isOdia) "ବର୍ଷା ରାଡାର୍: ଚାଲୁ" else "Radar Live"
                    else ->
                        if (isOdia) "ବର୍ଷା ରାଡାର୍" else "Live Radar"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

private data class RadarLegendSpec(
    val colors: List<Color>,
    val start: String,
    val mid: String,
    val end: String
)
