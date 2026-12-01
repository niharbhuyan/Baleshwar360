package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shop
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AppLanguage
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LocalAppTheme
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.OceanBlueDark
import com.example.util.BalasoreHapticHelper
import com.example.util.PlayStoreReviewManager

/**
 * Polished Material 3 "Rate Us on Google Play" Card for Baleshwar 360.
 * Links directly to https://play.google.com/store/apps/details?id=com.niharsales.baleshwar360
 * and launches the Google Play In-App Review sheet (`ReviewManagerFactory`).
 */
@Composable
fun PlayStoreRateUsCard(
    language: AppLanguage,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val isOdia = language == AppLanguage.ODIA
    val isDark = LocalAppTheme.current.isDark

    var selectedStars by remember {
        mutableIntStateOf(PlayStoreReviewManager.getLastSelectedStars(context))
    }
    var hasRated by remember {
        mutableStateOf(PlayStoreReviewManager.hasRatedOnPlayStore(context))
    }

    val cardContainerBrush = if (isDark) {
        Brush.linearGradient(
            colors = listOf(Color(0xFF0F2537), Color(0xFF172554).copy(alpha = 0.85f))
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color(0xFFF0F9FF), Color(0xFFFFFBEB))
        )
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("play_store_rate_us_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(
            1.2.dp,
            if (isDark) OceanBlue.copy(alpha = 0.45f) else OceanBlue.copy(alpha = 0.25f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardContainerBrush)
                .padding(if (compact) 14.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp)
        ) {
            // Header with App Emblem + Play Store Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.5.dp, AmberGold.copy(alpha = 0.7f)),
                        modifier = Modifier.size(if (compact) 40.dp else 46.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_app_icon_circle),
                            contentDescription = stringResource(R.string.app_name),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (isOdia) "ବାଲେଶ୍ୱର ୩୬୦ ପସନ୍ଦ ଆସୁଛି କି?" else stringResource(R.string.rate_us_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = if (compact) 15.sp else 16.5.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isOdia) {
                                "ଗୁଗୁଲ୍ ପ୍ଲେ ଷ୍ଟୋରରେ ଆମକୁ ରେଟିଂ ଦେଇ ସହଯୋଗ କରନ୍ତୁ"
                            } else {
                                stringResource(R.string.rate_us_subtitle)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (hasRated) EmeraldGreen.copy(alpha = 0.16f) else AmberGold.copy(alpha = 0.18f),
                    border = BorderStroke(
                        1.dp,
                        if (hasRated) EmeraldGreen.copy(alpha = 0.45f) else AmberGold.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (hasRated) Icons.Default.CheckCircle else Icons.Default.Shop,
                            contentDescription = null,
                            tint = if (hasRated) EmeraldGreen else Color(0xFFB45309),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (hasRated) {
                                if (isOdia) "ଧନ୍ୟବାଦ" else "Rated"
                            } else {
                                "Google Play"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = if (hasRated) EmeraldGreen else if (isDark) AmberGold else Color(0xFF92400E)
                        )
                    }
                }
            }

            // Interactive 5-Star Visual Selector (Neutral, Play-policy compliant)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.72f else 0.9f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (star in 1..5) {
                        val isFilled = star <= selectedStars
                        val scale by animateFloatAsState(
                            targetValue = if (isFilled) 1.15f else 1f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                            label = "star_scale_$star"
                        )
                        val starColor by animateColorAsState(
                            targetValue = if (isFilled) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            label = "star_color_$star"
                        )
                        IconButton(
                            onClick = {
                                BalasoreHapticHelper.vibrateButtonClick(context)
                                selectedStars = star
                                PlayStoreReviewManager.launchInAppReview(
                                    activity = activity,
                                    context = context,
                                    stars = star,
                                    fallbackToPlayStore = true
                                ) {
                                    hasRated = true
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("rate_us_star_$star")
                        ) {
                            Icon(
                                imageVector = if (isFilled) Icons.Default.Star else Icons.Outlined.StarOutline,
                                contentDescription = if (isOdia) "$star ତାରା ରେଟିଂ" else "Rate $star out of 5 stars",
                                tint = starColor,
                                modifier = Modifier
                                    .size(if (compact) 26.dp else 30.dp)
                                    .scale(scale)
                            )
                        }
                    }
                }
            }

            if (hasRated) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = EmeraldGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isOdia) "ବାଲେଶ୍ୱର ୩୬୦ କୁ ସମର୍ଥନ କରିଥିବାରୁ ଧନ୍ୟବାଦ!" else stringResource(R.string.rate_us_thank_you),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = EmeraldGreen
                    )
                }
            }

            // Primary CTA: Direct Google Play Store Listing + Secondary Quick Review / Share
            Button(
                onClick = {
                    BalasoreHapticHelper.vibrateButtonClick(context)
                    PlayStoreReviewManager.openPlayStoreListing(context, markAsRated = true)
                    hasRated = true
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = OceanBlueDark,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("rate_us_play_store_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Shop,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isOdia) "ପ୍ଲେ ଷ୍ଟୋରରେ ରେଟିଂ ଦିଅନ୍ତୁ ★" else stringResource(R.string.rate_us_play_store_cta),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        BalasoreHapticHelper.vibrateButtonClick(context)
                        val stars = if (selectedStars > 0) selectedStars else 5
                        PlayStoreReviewManager.launchInAppReview(
                            activity = activity,
                            context = context,
                            stars = stars,
                            fallbackToPlayStore = true
                        ) {
                            hasRated = true
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("rate_us_in_app_review_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.RateReview,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isOdia) "ଶୀଘ୍ର ସମୀକ୍ଷା" else stringResource(R.string.rate_us_in_app_cta),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = {
                        BalasoreHapticHelper.vibrateButtonClick(context)
                        PlayStoreReviewManager.sharePlayStoreApp(context)
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("rate_us_share_app_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isOdia) "ଆପ୍ ସେୟାର୍" else stringResource(R.string.rate_us_share_cta),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
