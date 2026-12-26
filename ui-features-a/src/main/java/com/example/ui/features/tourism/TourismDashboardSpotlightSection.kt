package com.example.ui.features.tourism

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.AppLanguage
import com.example.data.model.Hotspot
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.OceanBlue
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Modular Balasore Tourism Spotlight Dashboard displaying iconic destinations
 * (Chandipur Beach, Remuna Khirachora Gopinath Temple, Talasari, Panchalingeswar, etc.)
 * with instant access to descriptions, swipeable photos, and turn-by-turn directions.
 */
@Composable
fun BalasoreTourismSpotlightDashboard(
    language: AppLanguage,
    favoriteIds: Set<String>,
    onToggleFavorite: (String) -> Unit,
    onOpenFullDetails: (Hotspot) -> Unit,
    modifier: Modifier = Modifier,
    dashboardViewModel: TourismDashboardViewModel = viewModel(
        factory = TourismDashboardViewModel.Factory(LocalContext.current)
    )
) {
    val context = LocalContext.current
    val uiState by dashboardViewModel.uiState.collectAsStateWithLifecycle()
    val isOdia = language == AppLanguage.ODIA

    LaunchedEffect(favoriteIds) {
        dashboardViewModel.onIntent(TourismDashboardIntent.SyncFavorites(favoriteIds))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("tourism_spotlight_dashboard"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Section Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Explore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (isOdia) "ବାଲେଶ୍ୱର ପ୍ରମୁଖ ପର୍ଯ୍ୟଟନ ସ୍ଥଳୀ" else "Balasore Landmark Spotlight",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isOdia) {
                            "ଚାନ୍ଦିପୁର, ରେମୁଣା ଓ ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର — ଫଟୋ, ବିବରଣୀ ଓ ଦିଗନିର୍ଦ୍ଦେଶ"
                        } else {
                            "Chandipur Beach, Remuna & more • Photos, guides & directions"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = { dashboardViewModel.onIntent(TourismDashboardIntent.RefreshPlaces(true)) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("tourism_spotlight_refresh_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh Balasore Attractions",
                    tint = OceanBlue
                )
            }
        }

        // Featured Horizontal Rail (Chandipur Beach, Remuna, Talasari, etc.)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.testTag("tourism_spotlight_carousel")
        ) {
            items(uiState.featuredSpotlights, key = { it.id }) { spot ->
                FeaturedLandmarkSpotlightCard(
                    spot = spot,
                    isOdia = isOdia,
                    isFavorite = uiState.favoriteIds.contains(spot.id),
                    onToggleFavorite = { onToggleFavorite(spot.id) },
                    onOpenPhotos = {
                        dashboardViewModel.onIntent(TourismDashboardIntent.OpenPhotoLightbox(spot, 0))
                    },
                    onOpenDescription = {
                        dashboardViewModel.onIntent(TourismDashboardIntent.OpenSpotDetails(spot))
                    },
                    onGetDirections = {
                        TourismDashboardViewModel.launchDirectionsToSpot(context, spot)
                    }
                )
            }
        }
    }

    // Quick Description & Directions Sheet
    uiState.activeDetailSpot?.let { spot ->
        TourismSpotQuickDetailSheet(
            spot = spot,
            isOdia = isOdia,
            isFavorite = uiState.favoriteIds.contains(spot.id),
            onToggleFavorite = { onToggleFavorite(spot.id) },
            onOpenPhotoLightbox = { page ->
                dashboardViewModel.onIntent(TourismDashboardIntent.OpenPhotoLightbox(spot, page))
            },
            onOpenFullScreenDetail = {
                dashboardViewModel.onIntent(TourismDashboardIntent.DismissSpotDetails)
                onOpenFullDetails(spot)
            },
            onGetDirections = {
                TourismDashboardViewModel.launchDirectionsToSpot(context, spot)
            },
            onDismiss = {
                dashboardViewModel.onIntent(TourismDashboardIntent.DismissSpotDetails)
            }
        )
    }

    // Fullscreen Swipeable & Zoomable Photo Gallery Lightbox
    uiState.lightboxSpot?.let { spot ->
        TourismPhotoLightboxDialog(
            spot = spot,
            initialPage = uiState.lightboxInitialPage,
            isOdia = isOdia,
            onGetDirections = {
                TourismDashboardViewModel.launchDirectionsToSpot(context, spot)
            },
            onDismiss = {
                dashboardViewModel.onIntent(TourismDashboardIntent.DismissPhotoLightbox)
            }
        )
    }
}

@Composable
private fun FeaturedLandmarkSpotlightCard(
    spot: Hotspot,
    isOdia: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onOpenPhotos: () -> Unit,
    onOpenDescription: () -> Unit,
    onGetDirections: () -> Unit
) {
    val context = LocalContext.current
    val photos = remember(spot.id, spot.imageUrl, spot.galleryImageUrls) {
        TourismDashboardViewModel.resolveSpotPhotos(spot)
    }
    val primaryPhoto = photos.first()

    Card(
        modifier = Modifier
            .width(288.dp)
            .clickable(onClick = onOpenDescription)
            .testTag("spotlight_card_${spot.id}"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            // Hero Photo Box with Category + Rating + Photo Count + Favorite Toggle
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .clickable(onClick = onOpenPhotos)
                    .testTag("spotlight_photo_${spot.id}")
            ) {
                if (primaryPhoto.url != null) {
                    val tier = com.example.ui.components.LocalUltraHd4kState.current.activeTier
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(com.example.util.UltraHd4kEngine.upgradeImageUrlForQuality(primaryPhoto.url, tier))
                            .size(tier.targetWidthPx, tier.targetHeightPx)
                            .crossfade(true)
                            .error(primaryPhoto.fallbackDrawableRes)
                            .placeholder(primaryPhoto.fallbackDrawableRes)
                            .build(),
                        contentDescription = spot.name,
                        contentScale = ContentScale.Crop,
                        filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = primaryPhoto.fallbackDrawableRes),
                        contentDescription = spot.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.15f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.72f)
                                )
                            )
                        )
                )

                // Top-left Category & Photo Count Chips
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = OceanBlue
                    ) {
                        Text(
                            text = spot.category,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.58f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoLibrary,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "${photos.size}",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Top-right Favorite Icon
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("spotlight_fav_btn_${spot.id}")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = if (isFavorite) "Remove favorite" else "Save landmark",
                                tint = if (isFavorite) Color(0xFFFB7185) else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Bottom-left Title & Distance Overlay
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                ) {
                    Text(
                        text = if (isOdia) spot.odiaName else spot.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "★ ${String.format(Locale.US, "%.1f", spot.rating)} • ${spot.distanceKm.toInt()} km from Balasore",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFE0F2FE),
                        maxLines = 1
                    )
                }
            }

            // Description + Actions Footer
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = spot.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 17.sp
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.testTag("spotlight_coords_${spot.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Map Coordinates",
                        tint = OceanBlue,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = String.format(Locale.US, "%.4f°N, %.4f°E", spot.latitude, spot.longitude),
                        style = MaterialTheme.typography.labelSmall,
                        color = OceanBlue,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenDescription,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("spotlight_details_btn_${spot.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isOdia) "ବିବରଣୀ" else "Explore",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    Button(
                        onClick = onGetDirections,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = OceanBlue),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("spotlight_directions_btn_${spot.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Directions,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isOdia) "ଦିଗ" else "Directions",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Bottom sheet showing full descriptions, swipeable photos, timings, coordinates,
 * and one-tap turn-by-turn directions for any selected Balasore landmark.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TourismSpotQuickDetailSheet(
    spot: Hotspot,
    isOdia: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onOpenPhotoLightbox: (Int) -> Unit,
    onOpenFullScreenDetail: () -> Unit,
    onGetDirections: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val photos = remember(spot.id, spot.imageUrl, spot.galleryImageUrls) {
        TourismDashboardViewModel.resolveSpotPhotos(spot)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("tourism_spot_detail_sheet_${spot.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isOdia) spot.odiaName else spot.name,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${spot.category} • ${spot.location}",
                        style = MaterialTheme.typography.bodySmall,
                        color = OceanBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("detail_sheet_fav_btn_${spot.id}")
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Toggle Favorite",
                        tint = if (isFavorite) Color(0xFFE11D48) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Photo Strip (tap any photo to launch fullscreen lightbox)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.testTag("detail_sheet_photo_strip")
            ) {
                itemsIndexed(photos) { idx, photo ->
                    Box(
                        modifier = Modifier
                            .width(if (idx == 0) 244.dp else 164.dp)
                            .height(148.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenPhotoLightbox(idx) }
                            .testTag("detail_sheet_photo_$idx")
                    ) {
                        if (photo.url != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(photo.url)
                                    .crossfade(true)
                                    .error(photo.fallbackDrawableRes)
                                    .build(),
                                contentDescription = photo.caption,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Image(
                                painter = painterResource(id = photo.fallbackDrawableRes),
                                contentDescription = photo.caption,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                                    )
                                )
                        )
                        Text(
                            text = photo.caption,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp)
                        )
                    }
                }
            }

            // Quick Metadata Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AmberGold.copy(alpha = 0.14f),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                        Text(
                            text = "${spot.rating} (${spot.reviewCount})",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.weight(1.3f)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.AccessTime, contentDescription = null, tint = OceanBlue, modifier = Modifier.size(16.dp))
                        Text(
                            text = spot.effectiveOperatingHours,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Description Section
            Text(
                text = spot.effectiveDetailedDescription,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 21.sp
            )

            if (spot.historicalSignificance.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldGreen.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, EmeraldGreen.copy(alpha = 0.25f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = if (isOdia) "ଐତିହାସିକ ମହତ୍ତ୍ୱ" else "Cultural & Historical Heritage",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldGreen
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = spot.historicalSignificance,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = OceanBlue, modifier = Modifier.size(16.dp))
                Text(
                    text = "GPS: ${String.format(Locale.US, "%.4f°N, %.4f°E", spot.latitude, spot.longitude)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenFullScreenDetail,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_sheet_full_guide_btn")
                ) {
                    Text(
                        text = if (isOdia) "ସମ୍ପୂର୍ଣ୍ଣ ଗାଇଡ୍" else "Full Guide & Reviews",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = onGetDirections,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = OceanBlue),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_sheet_directions_btn")
                ) {
                    Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isOdia) "ଦିଗ ନିର୍ଣ୍ଣୟ" else "Get Directions",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Fullscreen pinch-to-zoom & swipeable photo gallery dialog with direct Directions CTA.
 */
@Composable
fun TourismPhotoLightboxDialog(
    spot: Hotspot,
    initialPage: Int = 0,
    isOdia: Boolean,
    onGetDirections: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val photos = remember(spot.id, spot.imageUrl, spot.galleryImageUrls) {
        TourismDashboardViewModel.resolveSpotPhotos(spot)
    }
    val pagerState = rememberPagerState(
        initialPage = initialPage.coerceIn(0, (photos.size - 1).coerceAtLeast(0)),
        pageCount = { photos.size }
    )
    val coroutineScope = rememberCoroutineScope()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF040911))
                .testTag("tourism_photo_lightbox_${spot.id}")
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val photo = photos[page]
                var scale by remember(page) { mutableFloatStateOf(1f) }
                var panOffset by remember(page) { androidx.compose.runtime.mutableStateOf(Offset.Zero) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(page) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (scale * zoom).coerceIn(1f, 3.5f)
                                scale = nextScale
                                panOffset = if (nextScale > 1f) {
                                    Offset(
                                        x = (panOffset.x + pan.x).coerceIn(-500f, 500f),
                                        y = (panOffset.y + pan.y).coerceIn(-650f, 650f)
                                    )
                                } else {
                                    Offset.Zero
                                }
                            }
                        }
                        .pointerInput(page) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.1f) {
                                        scale = 1f
                                        panOffset = Offset.Zero
                                    } else {
                                        scale = 2.2f
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (photo.url != null) {
                        val tier = com.example.ui.components.LocalUltraHd4kState.current.activeTier
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(com.example.util.UltraHd4kEngine.upgradeImageUrlForQuality(photo.url, tier))
                                .size(tier.targetWidthPx, tier.targetHeightPx)
                                .crossfade(true)
                                .error(photo.fallbackDrawableRes)
                                .build(),
                            contentDescription = photo.caption,
                            contentScale = ContentScale.Fit,
                            filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = panOffset.x,
                                    translationY = panOffset.y
                                )
                        )
                    } else {
                        Image(
                            painter = painterResource(id = photo.fallbackDrawableRes),
                            contentDescription = photo.caption,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = panOffset.x,
                                    translationY = panOffset.y
                                )
                        )
                    }
                }
            }

            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isOdia) spot.odiaName else spot.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${pagerState.currentPage + 1} / ${photos.size} • ${photos[pagerState.currentPage].caption}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF93C5FD),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                        .testTag("lightbox_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Photo Viewer",
                        tint = Color.White
                    )
                }
            }

            // Bottom Thumbnail Strip + Direct Get Directions CTA
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                        )
                    )
                    .navigationBarsPadding()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(photos) { idx, photo ->
                        val selected = idx == pagerState.currentPage
                        Box(
                            modifier = Modifier
                                .size(width = 64.dp, height = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    coroutineScope.launch { pagerState.animateScrollToPage(idx) }
                                }
                        ) {
                            Image(
                                painter = painterResource(id = photo.fallbackDrawableRes),
                                contentDescription = photo.caption,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                Button(
                    onClick = onGetDirections,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = OceanBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("lightbox_directions_btn")
                ) {
                    Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isOdia) "ଏହି ସ୍ଥାନକୁ ଦିଗ ନିର୍ଣ୍ଣୟ କରନ୍ତୁ" else "Get Directions to ${spot.name}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
