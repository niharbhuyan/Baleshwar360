package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.example.data.firebase.FirestoreService
import com.example.data.local.AppDatabase
import com.example.data.local.ReviewEntity
import com.example.data.model.AppLanguage
import com.example.data.model.TourismReviewCloudEntity
import com.example.ui.features.map.BalasoreHotspotMediaResolver
import com.example.ui.theme.AmberGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Aggregated rating snapshot combining an attraction's baseline score with user-submitted reviews.
 */
data class ComputedHotspotRating(
    val averageRating: Double,
    val totalCount: Int,
    val userReviewCount: Int
)

fun computeHotspotRating(
    spot: TouristLocationItem,
    userReviews: List<ReviewEntity>
): ComputedHotspotRating {
    if (userReviews.isEmpty()) {
        return ComputedHotspotRating(
            averageRating = spot.rating,
            totalCount = spot.reviewCount,
            userReviewCount = 0
        )
    }
    val userSum = userReviews.sumOf { it.rating.coerceIn(1, 5) }.toDouble()
    val baselineWeight = spot.reviewCount.coerceAtLeast(1)
    val weightedAvg = ((spot.rating * baselineWeight) + userSum) / (baselineWeight + userReviews.size)
    return ComputedHotspotRating(
        averageRating = ((weightedAvg * 10.0).toInt() / 10.0),
        totalCount = spot.reviewCount + userReviews.size,
        userReviewCount = userReviews.size
    )
}

/**
 * Full-featured attraction detail modal sheet displaying hero photography, full English/Odia
 * descriptions, heritage highlights, an interactive embedded OSMDroid location map (with live
 * OpenWeatherMap rain radar toggle), transit guide, and a persistent user rating & review system.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TourismHotspotDetailAndRatingSheet(
    spot: TouristLocationItem,
    userReviews: List<ReviewEntity>,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onOpenFullMap: () -> Unit,
    onAddToTrip: () -> Unit,
    onNavigate: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOdia = language == AppLanguage.ODIA
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val heroDrawable = remember(spot.id) {
        BalasoreHotspotMediaResolver.primaryDrawableFor(
            spotId = spot.id,
            category = spot.categoryGroup,
            name = spot.nameEn
        )
    }

    val ratingSummary = remember(spot, userReviews) {
        computeHotspotRating(spot, userReviews)
    }
    val starBreakdown = remember(userReviews) {
        (5 downTo 1).associateWith { star -> userReviews.count { it.rating == star } }
    }

    var selectedStars by remember { mutableIntStateOf(5) }
    var reviewerName by remember { mutableStateOf("") }
    var reviewComment by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("hotspot_detail_rating_sheet_${spot.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header with close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(spot.highlightEmoji, fontSize = 22.sp)
                    Column {
                        Text(
                            text = if (isOdia) spot.nameOr else spot.nameEn,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isOdia) spot.categoryOr else spot.categoryEn,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("hotspot_sheet_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close attraction details"
                    )
                }
            }

            // Hero Photo Banner with live rating & distance overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(16.dp))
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
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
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
                        color = Color.Black.copy(alpha = 0.62f)
                    ) {
                        Text(
                            text = String.format(
                                Locale.US,
                                "%.1f km • ~%d min",
                                spot.baseDistanceKm,
                                spot.transitTravelTimeMins
                            ),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AmberGold
                    ) {
                        Text(
                            text = "★ ${ratingSummary.averageRating} (${ratingSummary.totalCount})",
                            color = Color(0xFF1E293B),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Description & Heritage Highlights
            Text(
                text = if (isOdia) spot.shortDescOr else spot.detailedDescEn,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 20.sp
            )

            if (spot.historicalSignificance.isNotBlank() && !isOdia) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "🏛️ Heritage: ${spot.historicalSignificance}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp),
                        lineHeight = 18.sp
                    )
                }
            }

            // Embedded Interactive Location Map with live OpenWeatherMap radar toggle
            Text(
                text = if (isOdia) "ସ୍ଥାନ ମାନଚିତ୍ର ଓ ବର୍ଷା ରାଡାର୍" else "Location Map & Rain Radar",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            HotspotLiveLocationMiniMap(
                spotId = spot.id,
                spotName = if (isOdia) spot.nameOr else spot.nameEn,
                latitude = spot.latitude,
                longitude = spot.longitude,
                distanceKm = spot.baseDistanceKm,
                language = language,
                onOpenFullMap = {
                    onDismiss()
                    onOpenFullMap()
                }
            )

            // Transit & Visit Information Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = if (isOdia) "ଭ୍ରମଣ ଓ ଯାତାୟାତ ସୂଚନା" else "Visitor & Transit Info",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text("🕒 Timings: ${spot.timings}", style = MaterialTheme.typography.bodySmall)
                    Text("🎟️ Entry: ${spot.entryFee}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "🚌 Nearest Stop: ${spot.nearestTransitStop} (~${spot.transitTravelTimeMins} min)",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "🛣️ Routes: ${spot.transitRoutes.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "💰 Approx Fare: ${spot.estimatedTransitFare}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Primary Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onAddToTrip()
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
                OutlinedButton(
                    onClick = {
                        onDismiss()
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
                    Text(if (isOdia) "ମାନଚିତ୍ର" else "Full Map")
                }
            }
            Button(
                onClick = {
                    onNavigate()
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("hotspot_detail_navigate_btn"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isOdia) "ଗୁଗଲ୍ ମ୍ୟାପ୍ସରେ ଦିଗନିର୍ଦ୍ଦେଶ" else "Navigate with Google Maps")
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            // User Rating & Review System
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.RateReview,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (isOdia) "ରେଟିଂ ଓ ମତାମତ ଦିଅନ୍ତୁ" else "Ratings & Visitor Reviews",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Summary Rating Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = String.format(Locale.US, "%.1f", ratingSummary.averageRating),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row {
                            repeat(5) { idx ->
                                Icon(
                                    imageVector = if (idx < ratingSummary.averageRating.toInt()) {
                                        Icons.Default.Star
                                    } else {
                                        Icons.Default.StarBorder
                                    },
                                    contentDescription = null,
                                    tint = AmberGold,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Text(
                            text = "${ratingSummary.totalCount} ratings",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val denom = userReviews.size.coerceAtLeast(1)
                        (5 downTo 1).forEach { star ->
                            val count = starBreakdown[star] ?: 0
                            val fraction = if (userReviews.isEmpty()) 0f else count.toFloat() / denom.toFloat()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "$star★",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(20.dp)
                                )
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = AmberGold,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                                Text(
                                    text = "$count",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Rate This Attraction Form
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isOdia) "ଆପଣଙ୍କ ଅଭିଜ୍ଞତା ରେଟ୍ କରନ୍ତୁ" else "Rate this attraction",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        (1..5).forEach { starValue ->
                            IconButton(
                                onClick = { selectedStars = starValue },
                                modifier = Modifier.testTag("hotspot_rate_star_$starValue")
                            ) {
                                Icon(
                                    imageVector = if (starValue <= selectedStars) {
                                        Icons.Default.Star
                                    } else {
                                        Icons.Default.StarBorder
                                    },
                                    contentDescription = "Rate $starValue stars",
                                    tint = if (starValue <= selectedStars) AmberGold else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = reviewerName,
                        onValueChange = { reviewerName = it },
                        label = {
                            Text(if (isOdia) "ଆପଣଙ୍କ ନାମ (ଇଚ୍ଛାଧୀନ)" else "Your name (optional)")
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hotspot_review_name_input")
                    )
                    OutlinedTextField(
                        value = reviewComment,
                        onValueChange = { reviewComment = it },
                        label = {
                            Text(if (isOdia) "ମତାମତ ଓ ପରାମର୍ଶ ଲେଖନ୍ତୁ" else "Share your experience or travel tip")
                        },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hotspot_review_comment_input")
                    )
                    Button(
                        onClick = {
                            val trimmedComment = reviewComment.trim()
                            val finalAuthor = reviewerName.trim().ifBlank {
                                if (isOdia) "ବାଲେଶ୍ୱର ଯାତ୍ରୀ" else "Balasore Visitor"
                            }
                            if (trimmedComment.isEmpty()) {
                                Toast.makeText(
                                    context,
                                    if (isOdia) "ଦୟାକରି ଏକ ସଂକ୍ଷିପ୍ତ ମତାମତ ଲେଖନ୍ତୁ" else "Please add a short review comment",
                                    Toast.LENGTH_SHORT
                                ).show()
                                return@Button
                            }
                            isSubmitting = true
                            scope.launch {
                                val db = AppDatabase.getInstance(context.applicationContext)
                                val now = System.currentTimeMillis()
                                val localUser = runCatching {
                                    Firebase.auth.currentUser
                                }.getOrNull()
                                val entity = ReviewEntity(
                                    targetType = "HOTSPOT",
                                    targetId = spot.id,
                                    targetTitle = spot.nameEn,
                                    userId = localUser?.uid ?: "local_visitor",
                                    userName = finalAuthor,
                                    userLocality = "Balasore",
                                    rating = selectedStars,
                                    comment = trimmedComment,
                                    timestamp = now
                                )
                                val localSaved = withContext(Dispatchers.IO) {
                                    runCatching { db.reviewDao().insertReview(entity) }.isSuccess
                                }
                                var cloudSynced = false
                                if (localUser != null) {
                                    val cloudEntity = TourismReviewCloudEntity(
                                        reviewId = UUID.randomUUID().toString(),
                                        spotId = spot.id,
                                        spotName = spot.nameEn,
                                        userId = localUser.uid,
                                        userDisplayName = finalAuthor,
                                        userPhotoUrl = localUser.photoUrl?.toString(),
                                        rating = selectedStars,
                                        reviewText = trimmedComment,
                                        createdAt = now
                                    )
                                    cloudSynced = runCatching {
                                        FirestoreService(context.applicationContext)
                                            .submitTourismReview(cloudEntity)
                                            .isSuccess
                                    }.getOrDefault(false)
                                }
                                isSubmitting = false
                                if (localSaved) {
                                    reviewComment = ""
                                    reviewerName = ""
                                    Toast.makeText(
                                        context,
                                        when {
                                            cloudSynced -> "Rating saved & synced to cloud!"
                                            else -> "Rating saved to Balasore guide!"
                                        },
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    Toast.makeText(
                                        context,
                                        "Could not save rating. Please try again.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        enabled = !isSubmitting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("hotspot_review_submit_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(if (isOdia) "ରେଟିଂ ଦାଖଲ କରନ୍ତୁ" else "Submit Rating & Review")
                    }
                }
            }

            // Recent User Reviews List
            if (userReviews.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isOdia) {
                            "ଏହି ସ୍ଥାନ ପାଇଁ ପ୍ରଥମ ମତାମତ ଦିଅନ୍ତୁ!"
                        } else {
                            "No user reviews yet — be the first to rate ${spot.nameEn.substringBefore(" (")}!"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isOdia) "ଯାତ୍ରୀଙ୍କ ମତାମତ (${userReviews.size})" else "Recent Visitor Reviews (${userReviews.size})",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    userReviews.take(15).forEach { review ->
                        val dateLabel = remember(review.timestamp) {
                            SimpleDateFormat("d MMM yyyy", Locale.US).format(Date(review.timestamp))
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = review.userName.take(1).uppercase(Locale.US),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = review.userName,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = dateLabel,
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = AmberGold.copy(alpha = 0.22f)
                                    ) {
                                        Text(
                                            text = "★ ${review.rating}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = review.comment,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
