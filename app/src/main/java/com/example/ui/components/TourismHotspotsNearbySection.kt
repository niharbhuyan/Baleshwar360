package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.emergency.EmergencySosManager
import com.example.data.model.AppLanguage
import com.example.data.model.Hotspot
import com.example.ui.features.map.BalasoreHotspotMediaResolver
import com.example.ui.theme.AmberGold
import java.util.Locale

/**
 * Tourism Hotspots Explorer section showcasing key Balasore destinations with
 * bundled photography, detailed historical & transit descriptions, live GPS distance
 * sorting, and integrated interactive map + Google Maps navigation.
 */
@Composable
fun TourismHotspotsNearbySection(
    hotspots: List<Hotspot> = emptyList(),
    language: AppLanguage = AppLanguage.ENGLISH,
    onOpenFullMap: () -> Unit = {},
    onAddToItinerary: (Hotspot) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isOdia = language == AppLanguage.ODIA

    // Live or Selected Reference Coordinates (Balasore Junction default)
    var userLat by remember { mutableDoubleStateOf(21.4934) }
    var userLng by remember { mutableDoubleStateOf(86.9135) }
    var locationName by remember { mutableStateOf("Balasore Junction") }
    var isLiveGpsActive by remember { mutableStateOf(false) }

    // Filter and Sort State
    var selectedCategory by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var showAllSpots by remember { mutableStateOf(false) }
    var selectedHotspotDetail by remember { mutableStateOf<TouristLocationItem?>(null) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            EmergencySosManager.getCurrentCoordinates(context) { lat, lng, _ ->
                userLat = lat
                userLng = lng
                locationName = "Your GPS Location"
                isLiveGpsActive = true
                Toast.makeText(
                    context,
                    "GPS distance updated (%.4f, %.4f)".format(Locale.US, lat, lng),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val categories = listOf(
        "All",
        "Beach & Coast",
        "Heritage & Spiritual",
        "Picnic Spots",
        "Nature & Wildlife",
        "Landmark"
    )

    val computedHotspots = remember(userLat, userLng, selectedCategory, searchQuery) {
        BALASORE_TOURIST_LOCATIONS.map { spot ->
            val distance = calculateHaversineDistanceKm(userLat, userLng, spot.latitude, spot.longitude)
            spot.copy(baseDistanceKm = distance)
        }.filter { spot ->
            val matchesCategory = when (selectedCategory) {
                "All" -> true
                "Beach & Coast" -> spot.categoryGroup == "BEACH"
                "Heritage & Spiritual" -> spot.categoryGroup == "TEMPLE"
                "Picnic Spots" -> spot.categoryGroup == "PICNIC"
                "Nature & Wildlife" -> spot.categoryGroup == "NATURE"
                "Landmark" -> spot.categoryGroup == "LANDMARK"
                else -> true
            }
            val matchesSearch = searchQuery.isBlank() ||
                spot.nameEn.contains(searchQuery, ignoreCase = true) ||
                spot.nameOr.contains(searchQuery, ignoreCase = true) ||
                spot.shortDescEn.contains(searchQuery, ignoreCase = true) ||
                spot.detailedDescEn.contains(searchQuery, ignoreCase = true)

            matchesCategory && matchesSearch
        }.sortedBy { it.baseDistanceKm }
    }

    val openDirections: (TouristLocationItem) -> Unit = { spot ->
        val uri = Uri.parse("google.navigation:q=${spot.latitude},${spot.longitude}&mode=d")
        val mapIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.apps.maps")
        }
        try {
            context.startActivity(mapIntent)
        } catch (_: Exception) {
            val browserUri = Uri.parse(
                "https://www.google.com/maps/dir/?api=1&destination=${spot.latitude},${spot.longitude}"
            )
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, browserUri)) }
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("tourism_hotspots_nearby_section"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header Row: Title & Live GPS Sync Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Explore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isOdia) "ବାଲେଶ୍ୱର ପ୍ରମୁଖ ପର୍ଯ୍ୟଟନ ସ୍ଥଳୀ" else "Balasore Tourism Hotspots",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isOdia) {
                                "ଫଟୋ, ବିବରଣୀ ଓ ମାନଚିତ୍ର • ${computedHotspots.size} ସ୍ଥାନ"
                            } else {
                                "Photos, guides & map pins • ${computedHotspots.size} destinations"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    onClick = {
                        val hasFine = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasFine) {
                            EmergencySosManager.getCurrentCoordinates(context) { lat, lng, _ ->
                                userLat = lat
                                userLng = lng
                                locationName = "Your GPS Location"
                                isLiveGpsActive = true
                                Toast.makeText(
                                    context,
                                    "Distance updated from current GPS",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        } else {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isLiveGpsActive) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isLiveGpsActive) {
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        }
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("hotspot_gps_sync_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isLiveGpsActive) Icons.Default.MyLocation else Icons.Default.LocationSearching,
                            contentDescription = "Use current GPS coordinates",
                            tint = if (isLiveGpsActive) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isLiveGpsActive) "Live GPS" else "Use GPS",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (isLiveGpsActive) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Reference Origin + Full Map Bar
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Place,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "$locationName (%.3f°N, %.3f°E)".format(Locale.US, userLat, userLng),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    TextButton(
                        onClick = onOpenFullMap,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("nearby_hotspots_open_map_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Map,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isOdia) "ସମ୍ପୂର୍ଣ୍ଣ ମାନଚିତ୍ର" else "Open Map",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Search Input
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = if (isOdia) "ଚାନ୍ଦିପୁର, ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର, କୁଳଡିହା ଖୋଜନ୍ତୁ..." else "Search Chandipur, Panchalingeswar, Kuldiha...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("hotspot_search_clear_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hotspot_search_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Category Filter Chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(categories) { cat ->
                    val isSelected = selectedCategory == cat
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedCategory = cat },
                        label = {
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("hotspot_category_chip_${cat.lowercase(Locale.US).replace(" ", "_")}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Hotspots List sorted by distance
            if (computedHotspots.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isOdia) "କୌଣସି ସ୍ଥାନ ମିଳିଲା ନାହିଁ" else "No matching Balasore hotspots",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = {
                                searchQuery = ""
                                selectedCategory = "All"
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(if (isOdia) "ଫିଲ୍ଟର ସଫା କରନ୍ତୁ" else "Reset filters")
                        }
                    }
                }
            } else {
                val visibleHotspots = if (showAllSpots) computedHotspots else computedHotspots.take(6)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    visibleHotspots.forEach { spot ->
                        HotspotNearbyListItem(
                            spot = spot,
                            language = language,
                            onViewDetails = { selectedHotspotDetail = spot },
                            onOpenMap = onOpenFullMap,
                            onNavigate = { openDirections(spot) }
                        )
                    }
                }
            }

            if (computedHotspots.size > 6) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showAllSpots = !showAllSpots },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("tourism_hotspots_toggle_all_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = if (showAllSpots) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (showAllSpots) {
                            if (isOdia) "କମ୍ ସ୍ଥାନ ଦେଖାନ୍ତୁ (Top 6)" else "Show Top 6 Nearest Attractions"
                        } else {
                            if (isOdia) "ସମସ୍ତ ${computedHotspots.size} ଆକର୍ଷଣ ଦେଖାନ୍ତୁ" else "Show All ${computedHotspots.size} Balasore Attractions"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onOpenFullMap,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("view_all_hotspots_on_map_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isOdia) {
                            "ମାନଚିତ୍ରରେ ସମସ୍ତ ${computedHotspots.size} ପର୍ଯ୍ୟଟନ ସ୍ଥଳୀ ଦେଖନ୍ତୁ"
                        } else {
                            "Explore All ${computedHotspots.size} Hotspots on Interactive Map"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }

    // Rich Destination Detail Dialog with Hero Photography, Heritage Notes, Transit & Map Integration
    if (selectedHotspotDetail != null) {
        val spot = selectedHotspotDetail!!
        val heroDrawable = remember(spot.id) {
            BalasoreHotspotMediaResolver.primaryDrawableFor(
                spotId = spot.id,
                category = spot.categoryGroup,
                name = spot.nameEn
            )
        }
        val matchedHotspot = remember(spot.id, hotspots) {
            hotspots.find {
                it.id.equals(spot.id, ignoreCase = true) ||
                    it.name.contains(spot.nameEn.substringBefore(" ("), ignoreCase = true)
            } ?: spot.toHotspotModel()
        }

        AlertDialog(
            onDismissRequest = { selectedHotspotDetail = null },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(14.dp))
                    ) {
                        Image(
                            painter = painterResource(id = heroDrawable),
                            contentDescription = spot.nameEn,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.7f)
                                        )
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Black.copy(alpha = 0.6f)
                            ) {
                                Text(
                                    text = "%.1f km • %.4f°N, %.4f°E".format(
                                        Locale.US,
                                        spot.baseDistanceKm,
                                        spot.latitude,
                                        spot.longitude
                                    ),
                                    color = Color.White,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = AmberGold
                            ) {
                                Text(
                                    text = "★ ${spot.rating}",
                                    color = Color(0xFF1E293B),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(spot.highlightEmoji, fontSize = 20.sp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (isOdia) spot.nameOr else spot.nameEn,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isOdia) spot.categoryOr else spot.categoryEn,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isOdia) spot.shortDescOr else spot.detailedDescEn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 18.sp
                    )

                    if (spot.historicalSignificance.isNotBlank() && !isOdia) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "🏛️ Heritage: ${spot.historicalSignificance}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(10.dp),
                                lineHeight = 17.sp
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "🕒 Timings: ${spot.timings}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "🎟️ Entry: ${spot.entryFee}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "🚌 Nearest Stop: ${spot.nearestTransitStop} (~${spot.transitTravelTimeMins} min)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "🛣️ Routes: ${spot.transitRoutes.joinToString(", ")}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "💰 Approx Fare: ${spot.estimatedTransitFare}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                selectedHotspotDetail = null
                                onOpenFullMap()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("hotspot_detail_open_map_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isOdia) "ମାନଚିତ୍ର" else "Map Pin")
                        }
                        OutlinedButton(
                            onClick = {
                                onAddToItinerary(matchedHotspot)
                                Toast.makeText(
                                    context,
                                    "Added ${spot.nameEn} to itinerary",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("hotspot_detail_add_trip_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isOdia) "ଯାତ୍ରା" else "Add Trip")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        openDirections(spot)
                        selectedHotspotDetail = null
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("hotspot_detail_navigate_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Directions,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isOdia) "ଦିଗନିର୍ଦ୍ଦେଶ" else "Navigate")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { selectedHotspotDetail = null },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(if (isOdia) "ବନ୍ଦ କରନ୍ତୁ" else "Close")
                }
            }
        )
    }
}

/**
 * Individual point-of-interest row featuring destination photography, description,
 * live distance badge, rating, and accessible navigation trigger.
 */
@Composable
fun HotspotNearbyListItem(
    spot: TouristLocationItem,
    language: AppLanguage,
    onViewDetails: () -> Unit,
    onOpenMap: () -> Unit = {},
    onNavigate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val thumbRes = remember(spot.id) {
        BalasoreHotspotMediaResolver.primaryDrawableFor(
            spotId = spot.id,
            category = spot.categoryGroup,
            name = spot.nameEn
        )
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onViewDetails() }
            .testTag("hotspot_item_${spot.id}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    Image(
                        painter = painterResource(id = thumbRes),
                        contentDescription = spot.nameEn,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp)
                    ) {
                        Text(
                            text = spot.highlightEmoji,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = if (language == AppLanguage.ODIA) spot.nameOr else spot.nameEn,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = if (language == AppLanguage.ODIA) spot.shortDescOr else spot.shortDescEn,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(5.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "%.1f km • %dm".format(Locale.US, spot.baseDistanceKm, spot.transitTravelTimeMins),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        Text(
                            text = "★ ${spot.rating} (${spot.reviewCount})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = "🕒 ${spot.timings} • ${spot.entryFee}",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FilledTonalIconButton(
                    onClick = onNavigate,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("navigate_hotspot_${spot.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Directions,
                        contentDescription = "Navigate to ${spot.nameEn}"
                    )
                }
                IconButton(
                    onClick = onOpenMap,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("map_hotspot_${spot.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = "View ${spot.nameEn} on Map",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private fun TouristLocationItem.toHotspotModel(): Hotspot {
    return Hotspot(
        id = id,
        name = nameEn,
        odiaName = nameOr,
        category = categoryEn,
        description = shortDescEn,
        location = nearestTransitStop,
        rating = rating,
        timing = timings,
        distanceKm = baseDistanceKm,
        detailedDescription = detailedDescEn,
        historicalSignificance = historicalSignificance,
        operatingHours = timings,
        reviewCount = reviewCount,
        latitude = latitude,
        longitude = longitude
    )
}

