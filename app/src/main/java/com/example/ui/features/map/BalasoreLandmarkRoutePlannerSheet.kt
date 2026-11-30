package com.example.ui.features.map

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.HotspotEntity
import com.example.data.model.AppLanguage
import com.example.ui.theme.OceanBlue
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class LandmarkTravelMode(
    val label: String,
    val avgSpeedKmh: Double,
    val googleMapsMode: String,
    val icon: ImageVector,
    val costPerKmInr: Double
) {
    CAR("Car / SUV", 44.0, "driving", Icons.Default.DirectionsCar, 9.0),
    TWO_WHEELER("Two-Wheeler", 38.0, "two-wheeler", Icons.Default.TwoWheeler, 3.2),
    BUS_AUTO("Auto / Bus", 30.0, "transit", Icons.Default.DirectionsBus, 4.5),
    CYCLING("Cycling", 15.5, "bicycling", Icons.Default.DirectionsBike, 0.0)
}

data class LandmarkRouteEstimate(
    val straightLineKm: Double,
    val roadDistanceKm: Double,
    val optimalMinutes: Int,
    val corridorNote: String,
    val estimatedCostLabel: String
)

object BalasoreRouteCalculator {
    private const val EARTH_RADIUS_KM = 6371.0
    private const val BALASORE_ROAD_CIRCUITY_FACTOR = 1.28

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_KM * c
    }

    fun calculateOptimalRoute(
        origin: HotspotEntity,
        destination: HotspotEntity,
        mode: LandmarkTravelMode
    ): LandmarkRouteEstimate {
        if (origin.id == destination.id) {
            return LandmarkRouteEstimate(
                straightLineKm = 0.0,
                roadDistanceKm = 0.0,
                optimalMinutes = 0,
                corridorNote = "Origin and destination are the same landmark.",
                estimatedCostLabel = "₹0"
            )
        }
        val straight = haversineKm(origin.latitude, origin.longitude, destination.latitude, destination.longitude)
        val roadKm = (straight * BALASORE_ROAD_CIRCUITY_FACTOR).coerceAtLeast(0.8)

        val pairText = "${origin.id} ${destination.id} ${origin.name} ${destination.name}".lowercase(Locale.US)
        val terrainFactor = when {
            pairText.contains("kuldiha") || pairText.contains("panchalingeswar") -> 1.18
            pairText.contains("talasari") || pairText.contains("bhusandeswar") -> 1.12
            else -> 1.04
        }
        val effectiveSpeed = (mode.avgSpeedKmh / terrainFactor).coerceAtLeast(10.0)
        val minutes = max(4, ((roadKm / effectiveSpeed) * 60.0).roundToInt() + 4)

        val corridor = when {
            pairText.contains("chandipur") && (pairText.contains("remuna") || pairText.contains("emami")) ->
                "Optimal corridor: Chandipur Rd → Balasore Town Bypass → Remuna Golei"
            pairText.contains("kuldiha") || pairText.contains("panchalingeswar") || pairText.contains("nilagiri") ->
                "Optimal corridor: NH-16 → Seragarh / Nilagiri Foothills Eco-Road"
            pairText.contains("talasari") || pairText.contains("bhusandeswar") ->
                "Optimal corridor: NH-16 North → Jaleswar → Chandaneshwar Coastal SH-57"
            else ->
                "Optimal corridor: Balasore Sadar Ring Road & District Arterial Highway"
        }

        val costLabel = if (mode.costPerKmInr <= 0.0) {
            "Zero fuel • Eco ride"
        } else {
            val low = (roadKm * mode.costPerKmInr * 0.85).roundToInt().coerceAtLeast(20)
            val high = (roadKm * mode.costPerKmInr * 1.15).roundToInt().coerceAtLeast(low + 15)
            "Est. ₹$low – ₹$high"
        }

        return LandmarkRouteEstimate(
            straightLineKm = (straight * 10.0).roundToInt() / 10.0,
            roadDistanceKm = (roadKm * 10.0).roundToInt() / 10.0,
            optimalMinutes = minutes,
            corridorNote = corridor,
            estimatedCostLabel = costLabel
        )
    }

    fun formatDuration(minutes: Int): String {
        if (minutes <= 0) return "0 min"
        val hrs = minutes / 60
        val mins = minutes % 60
        return when {
            hrs == 0 -> "$mins min"
            mins == 0 -> "${hrs}h"
            else -> "${hrs}h ${mins}m"
        }
    }
}

/**
 * Interactive Route Planning Bottom Sheet calculating optimal travel time & road distance
 * between any two tourist landmarks in Balasore with turn-by-turn navigation launch.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BalasoreLandmarkRoutePlannerSheet(
    hotspots: List<HotspotEntity>,
    initialOriginId: String? = null,
    language: AppLanguage = AppLanguage.ENGLISH,
    onDismiss: () -> Unit
) {
    if (hotspots.size < 2) return
    val context = LocalContext.current
    val isOdia = language == AppLanguage.ODIA
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var originId by remember(hotspots, initialOriginId) {
        mutableStateOf(
            hotspots.find { it.id == initialOriginId }?.id ?: hotspots.first().id
        )
    }
    var destinationId by remember(hotspots, initialOriginId) {
        mutableStateOf(
            hotspots.firstOrNull { it.id != originId }?.id ?: hotspots.last().id
        )
    }
    var selectedMode by remember { mutableStateOf(LandmarkTravelMode.CAR) }
    var originMenuExpanded by remember { mutableStateOf(false) }
    var destMenuExpanded by remember { mutableStateOf(false) }

    val origin = remember(hotspots, originId) { hotspots.find { it.id == originId } ?: hotspots.first() }
    val destination = remember(hotspots, destinationId) { hotspots.find { it.id == destinationId } ?: hotspots.last() }
    val estimate = remember(origin, destination, selectedMode) {
        BalasoreRouteCalculator.calculateOptimalRoute(origin, destination, selectedMode)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp)
                .testTag("balasore_route_planner_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(OceanBlue.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Route,
                            contentDescription = "Route Planner",
                            tint = OceanBlue
                        )
                    }
                    Column {
                        Text(
                            text = if (isOdia) "ବାଲେଶ୍ୱର ପର୍ଯ୍ୟଟନ ରୁଟ୍ ପ୍ଲାନର୍" else "Balasore Landmark Route Planner",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (isOdia) "ଦୁଇଟି ସ୍ଥାନ ମଧ୍ୟରେ ସର୍ବୋତ୍ତମ ଯାତ୍ରା ସମୟ ଗଣନା କରନ୍ତୁ" else "Calculate optimal travel time between two tourist landmarks",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("route_planner_close_btn")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close Route Planner")
                }
            }

            // Origin Selector + Swap + Destination Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExposedDropdownMenuBox(
                    expanded = originMenuExpanded,
                    onExpandedChange = { originMenuExpanded = !originMenuExpanded }
                ) {
                    OutlinedTextField(
                        value = origin.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(if (isOdia) "ଆରମ୍ଭ ସ୍ଥାନ (Origin)" else "Starting Landmark") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = originMenuExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .testTag("route_planner_origin_selector"),
                        shape = RoundedCornerShape(14.dp)
                    )
                    ExposedDropdownMenu(
                        expanded = originMenuExpanded,
                        onDismissRequest = { originMenuExpanded = false }
                    ) {
                        hotspots.forEach { spot ->
                            DropdownMenuItem(
                                text = { Text(spot.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                onClick = {
                                    originId = spot.id
                                    originMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Surface(
                        onClick = {
                            val oldOrigin = originId
                            originId = destinationId
                            destinationId = oldOrigin
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = OceanBlue.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("route_planner_swap_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapVert,
                                contentDescription = "Swap Origin and Destination",
                                tint = OceanBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Swap Landmarks",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = OceanBlue
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = destMenuExpanded,
                    onExpandedChange = { destMenuExpanded = !destMenuExpanded }
                ) {
                    OutlinedTextField(
                        value = destination.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(if (isOdia) "ଗନ୍ତବ୍ୟ ସ୍ଥାନ (Destination)" else "Destination Landmark") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = destMenuExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .testTag("route_planner_dest_selector"),
                        shape = RoundedCornerShape(14.dp)
                    )
                    ExposedDropdownMenu(
                        expanded = destMenuExpanded,
                        onDismissRequest = { destMenuExpanded = false }
                    ) {
                        hotspots.forEach { spot ->
                            DropdownMenuItem(
                                text = { Text(spot.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                onClick = {
                                    destinationId = spot.id
                                    destMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // Travel Mode Selector
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LandmarkTravelMode.entries) { mode ->
                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = { selectedMode = mode },
                        label = { Text(mode.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                        leadingIcon = {
                            Icon(
                                imageVector = mode.icon,
                                contentDescription = mode.label,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = OceanBlue,
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color.White
                        ),
                        modifier = Modifier.testTag("route_mode_${mode.name.lowercase(Locale.US)}")
                    )
                }
            }

            // Optimal Travel Time Result Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF0F9FF)),
                border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("route_planner_result_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "OPTIMAL TRAVEL TIME",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = OceanBlue
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = Color(0xFF0F172A),
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = BalasoreRouteCalculator.formatDuration(estimate.optimalMinutes),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF0F172A)
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${estimate.roadDistanceKm} km road",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = OceanBlue
                            )
                            Text(
                                text = estimate.estimatedCostLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF475569)
                            )
                        }
                    }

                    HorizontalDivider(color = OceanBlue.copy(alpha = 0.18f))

                    Text(
                        text = estimate.corridorNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF334155),
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Button(
                onClick = {
                    val uri = Uri.parse(
                        "https://www.google.com/maps/dir/?api=1" +
                            "&origin=${origin.latitude},${origin.longitude}" +
                            "&destination=${destination.latitude},${destination.longitude}" +
                            "&travelmode=${selectedMode.googleMapsMode}"
                    )
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                    }.onFailure {
                        Toast.makeText(context, "Unable to open Maps navigation", Toast.LENGTH_SHORT).show()
                    }
                },
                enabled = origin.id != destination.id,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("route_planner_start_navigation_btn"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = OceanBlue)
            ) {
                Icon(Icons.Default.Navigation, contentDescription = "Start Turn-by-Turn Navigation", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isOdia) "ଗୁଗୁଲ୍ ମ୍ୟାପ୍ସରେ ରୁଟ୍ ଖୋଲନ୍ତୁ" else "Start Turn-by-Turn Navigation",
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}
