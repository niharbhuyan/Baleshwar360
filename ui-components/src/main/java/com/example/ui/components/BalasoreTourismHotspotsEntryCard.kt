package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.R
import com.example.data.maps.BalasoreTourismHotspotsDataSource
import com.example.data.maps.BalasoreTourismHotspotsHelper
import com.example.data.model.AppLanguage
import com.example.ui.theme.AmberGold
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.OceanBlueDark

/**
 * Polished editorial entry card on the Balasore dashboard for opening the unified
 * Tourism Hotspots Hub (Local Attractions, Historical Sites & Restaurants + Interactive Map).
 */
@Composable
fun BalasoreTourismHotspotsEntryCard(
    language: AppLanguage,
    onOpenHotspotsHub: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isOdia = language == AppLanguage.ODIA
    val colorScheme = MaterialTheme.colorScheme
    val stats = remember {
        BalasoreTourismHotspotsHelper.computeStats(
            BalasoreTourismHotspotsDataSource.loadAllUnifiedSpots()
        )
    }

    val pulseTransition = rememberInfiniteTransition(label = "tourism_hub_entry_pulse")
    val pinScale by pulseTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tourism_hub_pin_scale"
    )

    val cardInteraction = remember { MutableInteractionSource() }
    val ctaInteraction = remember { MutableInteractionSource() }
    val isInspection = LocalInspectionMode.current

    ElevatedCard(
        onClick = onOpenHotspotsHub,
        interactionSource = cardInteraction,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 4.dp),
        modifier = modifier
            .fillMaxWidth()
            .dashboardPressFeedback(cardInteraction, pressedScale = 0.985f)
            .testTag("tourism_hotspots_entry_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Collage Banner Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = R.drawable.img_chandipur_beach,
                        contentDescription = if (isOdia) "ଚାନ୍ଦିପୁର ବେଳାଭୂମି" else "Chandipur Sea Beach Attraction",
                        placeholder = if (isInspection) painterResource(R.drawable.img_chandipur_beach) else null,
                        error = painterResource(R.drawable.img_chandipur_beach),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1.25f)
                            .fillMaxSize()
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    AsyncImage(
                        model = R.drawable.img_nilagiri_palace,
                        contentDescription = if (isOdia) "ନୀଳଗିରି ରାଜପ୍ରାସାଦ ଐତିହ୍ୟ" else "Nilagiri Royal Palace Heritage",
                        placeholder = if (isInspection) painterResource(R.drawable.img_nilagiri_palace) else null,
                        error = painterResource(R.drawable.img_nilagiri_palace),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    )
                }

                // Multi-stop coastal dusk scrim for crisp legibility
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color(0xFF04141F).copy(alpha = 0.30f),
                                    0.55f to Color(0xFF04141F).copy(alpha = 0.48f),
                                    1.0f to Color(0xFF04141F).copy(alpha = 0.90f)
                                )
                            )
                        )
                )

                // Top Live Map Badge
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF071B26).copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .scale(pinScale)
                                .clip(CircleShape)
                                .background(Color(0xFF38BDF8))
                        )
                        Text(
                            text = if (isOdia) "${stats.totalSpots}+ ସ୍ଥଳ • ଇଣ୍ଟରାକ୍ଟିଭ୍ ମ୍ୟାପ୍" else "${stats.totalSpots}+ SPOTS • INTERACTIVE MAP",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }

                // Bottom Overlay Headline
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (isOdia) "ବାଲେଶ୍ୱର ପର୍ଯ୍ୟଟନ ହବ୍" else "Balasore Tourism Hotspots",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isOdia) {
                            "ବେଳାଭୂମି, ଐତିହାସିକ ସ୍ଥଳ, ମନ୍ଦିର ଓ ପ୍ରସିଦ୍ଧ ରେଷ୍ଟୁରାଣ୍ଟ"
                        } else {
                            "Attractions, Historical Monuments & Local Dining"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Stats Pills + CTA Row
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TourismHubMiniStatChip(
                        icon = Icons.Default.BeachAccess,
                        label = if (isOdia) "${stats.attractionsCount} ପର୍ଯ୍ୟଟନ" else "${stats.attractionsCount} Attractions",
                        tint = OceanBlue
                    )
                    TourismHubMiniStatChip(
                        icon = Icons.Default.AccountBalance,
                        label = if (isOdia) "${stats.historicalCount} ଐତିହାସିକ" else "${stats.historicalCount} Historical",
                        tint = AmberGold
                    )
                    TourismHubMiniStatChip(
                        icon = Icons.Default.Restaurant,
                        label = if (isOdia) "${stats.restaurantsCount} ରେଷ୍ଟୁରାଣ୍ଟ" else "${stats.restaurantsCount} Restaurants",
                        tint = Color(0xFFE11D48)
                    )
                }

                Button(
                    onClick = onOpenHotspotsHub,
                    interactionSource = ctaInteraction,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OceanBlueDark,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .dashboardPressFeedback(ctaInteraction, pressedScale = 0.96f)
                        .testTag("open_tourism_hotspots_hub_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isOdia) "ମ୍ୟାପ୍ ଓ ସମସ୍ତ ସ୍ଥଳ ଦେଖନ୍ତୁ" else "Explore Map & Hotspots",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TourismHubMiniStatChip(
    icon: ImageVector,
    label: String,
    tint: Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = tint.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = tint,
                maxLines = 1
            )
        }
    }
}
