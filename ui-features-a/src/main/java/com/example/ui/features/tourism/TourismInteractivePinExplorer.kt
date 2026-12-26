package com.example.ui.features.tourism

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Museum
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TempleHindu
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BalasoreMappingDirectionsHelper
import com.example.data.model.Hotspot
import com.example.data.model.TourismCategoryType
import com.example.data.model.TourismHotspotSchema
import com.example.ui.components.BALASORE_TOURIST_LOCATIONS
import com.example.ui.features.map.BalasoreHotspotMediaResolver
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.OceanBlueDark
import java.util.Locale
import kotlin.math.roundToInt

private const val MIN_LAT = 21.22
private const val MAX_LAT = 21.84
private const val MIN_LON = 86.60
private const val MAX_LON = 87.48

/**
 * Interactive Balasore Tourism Location Pin Map & Quick Hotspot Previewer.
 *
 * Allows users to:
 * - Visually browse Balasore district tourism hotspots plotted accurately by GPS latitude/longitude
 * - Tap any category-color-coded Location Pin to inspect details, hours, distance, and coordinates
 * - Launch turn-by-turn routing immediately via the prominent "Get Directions" Mapping API button
 * - Open the full interactive OSM/Google Maps sheet with one tap
 */
@Composable
fun BalasoreTourismInteractivePinExplorer(
    hotspots: List<Hotspot>,
    isOdia: Boolean,
    onOpenSpotDetails: (Hotspot) -> Unit,
    onOpenFullMap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val mappedSchemas = remember(hotspots) {
        hotspots.take(12).map { spot ->
            val fallback = BALASORE_TOURIST_LOCATIONS.firstOrNull {
                it.id == spot.id || it.nameEn.contains(spot.name.take(8), ignoreCase = true)
            }
            spot to BalasoreMappingDirectionsHelper.fromHotspot(
                spot = spot,
                fallbackLat = fallback?.latitude,
                fallbackLng = fallback?.longitude
            )
        }
    }

    if (mappedSchemas.isEmpty()) return

    var selectedSpotId by remember { mutableStateOf(mappedSchemas.first().second.spotId) }
    LaunchedEffect(mappedSchemas) {
        if (mappedSchemas.none { it.second.spotId == selectedSpotId }) {
            selectedSpotId = mappedSchemas.first().second.spotId
        }
    }

    val activePair = remember(mappedSchemas, selectedSpotId) {
        mappedSchemas.firstOrNull { it.second.spotId == selectedSpotId } ?: mappedSchemas.first()
    }
    val activeHotspot = activePair.first
    val activeSchema = activePair.second

    val pulseTransition = rememberInfiniteTransition(label = "pin_halo_pulse")
    val haloScale by pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_scale"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("tourism_interactive_pin_explorer"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.24f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Section Title + Full Map Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = OceanBlue.copy(alpha = 0.14f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = OceanBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = if (isOdia) "ବାଲେଶ୍ୱର ପର୍ଯ୍ୟଟନ ପିନ୍ ମାନଚିତ୍ର" else "Balasore Hotspot Pin Map",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isOdia) {
                                "${mappedSchemas.size} ଟି ସ୍ଥାନ • ପିନ୍ ଟାପ୍ କରି ଦିଗନିର୍ଦ୍ଦେଶ ପାଆନ୍ତୁ"
                            } else {
                                "${mappedSchemas.size} GPS Pins • Tap a pin to inspect & get directions"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = onOpenFullMap,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("tourism_pin_explorer_full_map_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = "Open Full Tourism Map",
                        tint = OceanBlue,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isOdia) "ପୂର୍ଣ୍ଣ ମ୍ୟାପ୍" else "Full Map",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = OceanBlue
                    )
                }
            }

            // Interactive Coastal Topographic Pin Canvas
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(215.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, OceanBlue.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
                    .testTag("tourism_pin_map_canvas")
            ) {
                val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Coastal land & Bay of Bengal gradient background
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFECFDF5),
                                Color(0xFFE0F2FE),
                                Color(0xFFBAE6FD)
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height)
                        )
                    )

                    // Subtle geographic grid lines
                    val gridColor = Color(0xFF0369A1).copy(alpha = 0.08f)
                    for (i in 1..4) {
                        val x = size.width * (i / 5f)
                        val y = size.height * (i / 5f)
                        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    }

                    // Bay of Bengal shoreline polygon (south-east corner)
                    val bayPath = Path().apply {
                        moveTo(size.width * 0.56f, size.height)
                        cubicTo(
                            size.width * 0.66f, size.height * 0.78f,
                            size.width * 0.80f, size.height * 0.52f,
                            size.width, size.height * 0.30f
                        )
                        lineTo(size.width, size.height)
                        close()
                    }
                    drawPath(
                        path = bayPath,
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.42f), Color(0xFF0284C7).copy(alpha = 0.65f)),
                            start = Offset(size.width * 0.56f, size.height * 0.3f),
                            end = Offset(size.width, size.height)
                        )
                    )

                    // Budhabalanga River arc
                    val riverPath = Path().apply {
                        moveTo(size.width * 0.14f, size.height * 0.44f)
                        cubicTo(
                            size.width * 0.38f, size.height * 0.52f,
                            size.width * 0.56f, size.height * 0.58f,
                            size.width * 0.74f, size.height * 0.66f
                        )
                    }
                    drawPath(
                        path = riverPath,
                        color = Color(0xFF0EA5E9).copy(alpha = 0.55f),
                        style = Stroke(width = 4f, cap = StrokeCap.Round)
                    )

                    // NH-16 Highway dashed corridor
                    val nhPath = Path().apply {
                        moveTo(size.width * 0.10f, size.height * 0.90f)
                        cubicTo(
                            size.width * 0.34f, size.height * 0.60f,
                            size.width * 0.52f, size.height * 0.36f,
                            size.width * 0.74f, size.height * 0.08f
                        )
                    }
                    drawPath(
                        path = nhPath,
                        color = Color(0xFF475569).copy(alpha = 0.35f),
                        style = Stroke(
                            width = 2.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )
                    )

                    // Route line from Balasore Station to Active Selected Pin
                    val originOffset = projectToCanvas(
                        BalasoreMappingDirectionsHelper.BALASORE_STATION_LAT,
                        BalasoreMappingDirectionsHelper.BALASORE_STATION_LNG,
                        size.width,
                        size.height
                    )
                    val destOffset = projectToCanvas(
                        activeSchema.pin.latitude,
                        activeSchema.pin.longitude,
                        size.width,
                        size.height
                    )
                    drawLine(
                        color = Color(activeSchema.category.pinHexColor),
                        start = originOffset,
                        end = destOffset,
                        strokeWidth = 3.5f,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                    )
                    // Balasore Station origin dot
                    drawCircle(
                        color = Color(0xFF0F172A),
                        radius = 6f,
                        center = originOffset
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 2.5f,
                        center = originOffset
                    )
                }

                // Watermark / Legend labels inside canvas
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF0F172A).copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = if (isOdia) "● ବାଲେଶ୍ୱର ଷ୍ଟେସନ କେନ୍ଦ୍ର" else "● Balasore Center • NH-16",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = OceanBlueDark.copy(alpha = 0.80f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                ) {
                    Text(
                        text = if (isOdia) "ବଙ୍ଗୋପସାଗର" else "Bay of Bengal",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                // Tappable GPS Location Pins
                mappedSchemas.forEach { (_, schema) ->
                    val isSelected = schema.spotId == activeSchema.spotId
                    val pinColor = Color(schema.category.pinHexColor)
                    val pos = projectToCanvas(schema.pin.latitude, schema.pin.longitude, widthPx, heightPx)

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = (pos.x - 24.dp.toPx()).roundToInt(),
                                    y = (pos.y - 24.dp.toPx()).roundToInt()
                                )
                            }
                            .size(48.dp)
                            .semantics {
                                contentDescription = "Location pin for ${schema.nameEn}"
                            }
                            .clickable { selectedSpotId = schema.spotId }
                            .testTag("tourism_map_pin_${schema.spotId}")
                    ) {
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size((34 * haloScale).dp)
                                    .clip(CircleShape)
                                    .background(pinColor.copy(alpha = 0.26f))
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) pinColor else Color.White,
                            border = BorderStroke(if (isSelected) 2.5.dp else 1.8.dp, if (isSelected) Color.White else pinColor),
                            shadowElevation = if (isSelected) 6.dp else 2.dp,
                            modifier = Modifier.size(if (isSelected) 30.dp else 24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = iconForTourismCategory(schema.category),
                                    contentDescription = null,
                                    tint = if (isSelected) Color.White else pinColor,
                                    modifier = Modifier.size(if (isSelected) 16.dp else 13.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Quick Horizontal Pin Selector Chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(mappedSchemas, key = { it.second.spotId }) { (_, schema) ->
                    val selected = schema.spotId == activeSchema.spotId
                    val accent = Color(schema.category.pinHexColor)
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) accent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, if (selected) accent else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .clickable { selectedSpotId = schema.spotId }
                            .testTag("tourism_pin_chip_${schema.spotId}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = iconForTourismCategory(schema.category),
                                contentDescription = null,
                                tint = if (selected) Color.White else accent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (isOdia) schema.nameOd else schema.nameEn,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Active Selected Hotspot Pin Preview Card with "Get Directions" Mapping API CTA
            AnimatedContent(
                targetState = activePair,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "selected_pin_preview"
            ) { (spot, schema) ->
                SelectedTourismPinCard(
                    spot = spot,
                    schema = schema,
                    isOdia = isOdia,
                    onOpenDetails = { onOpenSpotDetails(spot) },
                    onGetDirections = {
                        BalasoreMappingDirectionsHelper.launchGetDirections(
                            context = context,
                            name = schema.nameEn,
                            latitude = schema.pin.latitude,
                            longitude = schema.pin.longitude
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun SelectedTourismPinCard(
    spot: Hotspot,
    schema: TourismHotspotSchema,
    isOdia: Boolean,
    onOpenDetails: () -> Unit,
    onGetDirections: () -> Unit
) {
    val accent = Color(schema.category.pinHexColor)
    val thumbRes = remember(schema.spotId, schema.category, schema.nameEn) {
        BalasoreHotspotMediaResolver.primaryDrawableFor(
            spotId = schema.spotId,
            category = schema.category.name,
            name = schema.nameEn
        )
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tourism_selected_pin_preview_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = thumbRes),
                    contentDescription = schema.nameEn,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accent.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (isOdia) schema.category.labelOd else schema.category.labelEn,
                                color = accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = "Rating",
                                tint = AmberGold,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f", schema.rating),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = if (isOdia) schema.nameOd else schema.nameEn,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = schema.shortSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Pin Coordinate + Distance/ETA + Operating Hours Telemetry Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = "GPS Coordinates",
                            tint = accent,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = schema.pin.formattedLatLng(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = EmeraldGreen.copy(alpha = 0.14f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DirectionsCar,
                            contentDescription = "Estimated Drive Time",
                            tint = EmeraldGreen,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "${schema.distanceFromBlsCenterKm} km • ~${schema.estimatedDriveMinutes}m",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldGreen
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = "Visiting Hours",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "${if (isOdia) "ସମୟ" else "Hours"}: ${schema.logistics.operatingHours} • ${schema.logistics.entryFee}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Primary Mapping API Actions: Get Directions + Details
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onGetDirections,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = OceanBlue),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .minimumInteractiveComponentSize()
                        .testTag("tourism_pin_get_directions_btn_${spot.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Directions,
                        contentDescription = "Get Directions",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isOdia) "ଦିଗନିର୍ଦ୍ଦେଶ ପାଆନ୍ତୁ" else "Get Directions",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onOpenDetails,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(0.75f)
                        .minimumInteractiveComponentSize()
                        .testTag("tourism_pin_view_details_btn_${spot.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Spot Details",
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isOdia) "ବିବରଣୀ" else "Details",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

private fun projectToCanvas(lat: Double, lon: Double, width: Float, height: Float): Offset {
    val normX = ((lon - MIN_LON) / (MAX_LON - MIN_LON)).toFloat().coerceIn(0.08f, 0.92f)
    val normY = (1f - ((lat - MIN_LAT) / (MAX_LAT - MIN_LAT)).toFloat()).coerceIn(0.12f, 0.88f)
    return Offset(x = normX * width, y = normY * height)
}

private fun iconForTourismCategory(category: TourismCategoryType): ImageVector = when (category) {
    TourismCategoryType.BEACH -> Icons.Default.BeachAccess
    TourismCategoryType.TEMPLE -> Icons.Default.TempleHindu
    TourismCategoryType.WILDLIFE -> Icons.Default.Forest
    TourismCategoryType.HERITAGE -> Icons.Default.Museum
    TourismCategoryType.PICNIC_SPOT -> Icons.Default.Landscape
}
