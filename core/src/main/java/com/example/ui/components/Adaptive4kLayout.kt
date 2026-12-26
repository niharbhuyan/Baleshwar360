package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppLanguage
import com.example.ui.navigation.HashRoute
import com.example.util.ResolutionQualityTier
import com.example.util.UltraHd4kState
import com.example.util.Viewport4kWindowClass

val LocalUltraHd4kState = staticCompositionLocalOf { UltraHd4kState() }
val LocalViewport4kWindowClass = staticCompositionLocalOf { Viewport4kWindowClass.COMPACT }

/**
 * Adaptive 4K NavigationRail shown automatically on Medium/Expanded/4K Ultra-Wide displays
 * (>= 600.dp), replacing bottom bar clutter on tablets, foldables, ChromeOS & 4K TVs.
 */
@Composable
fun Adaptive4kNavigationRail(
    selectedTab: Int,
    language: AppLanguage,
    onSelectRoute: (HashRoute) -> Unit,
    onSelectSmartHub: () -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationRail(
        modifier = modifier
            .fillMaxHeight()
            .testTag("adaptive_4k_navigation_rail"),
        containerColor = MaterialTheme.colorScheme.surface,
        header = {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
            ) {
                Text(
                    text = "4K",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    ) {
        HashRoute.bottomNavRoutes.forEach { route ->
            val isSelected = selectedTab == route.tabIndex
            NavigationRailItem(
                selected = isSelected,
                onClick = { onSelectRoute(route) },
                icon = {
                    Icon(
                        imageVector = if (isSelected) route.selectedIcon else route.unselectedIcon,
                        contentDescription = route.titleEnglish
                    )
                },
                label = {
                    Text(
                        text = route.localizedTitle(language),
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        }

        val isHubSelected = selectedTab == 1
        NavigationRailItem(
            selected = isHubSelected,
            onClick = onSelectSmartHub,
            icon = {
                Icon(
                    imageVector = if (isHubSelected) Icons.Default.AutoAwesome else Icons.Outlined.AutoAwesome,
                    contentDescription = "360 Hub"
                )
            },
            label = {
                Text(
                    text = if (language == AppLanguage.ODIA) "୩୬୦° ହବ୍" else "360° Hub",
                    fontSize = 10.5.sp,
                    maxLines = 1
                )
            },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer
            )
        )
    }
}

/**
 * Centers and scales app content cleanly across Compact phones up to 4K Ultra-Wide monitors
 * so cards never stretch unreadably across 3840px displays.
 */
@Composable
fun Adaptive4kContentContainer(
    windowClass: Viewport4kWindowClass,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val maxWidthDp = windowClass.maxContentWidthDp
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = if (maxWidthDp == Int.MAX_VALUE) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth()
                    .widthIn(max = maxWidthDp.dp)
            }
        ) {
            content()
        }
    }
}

/**
 * Settings card allowing live switching across 4K UHD (3840x2160), 2K QHD (2560x1440),
 * and HD Data Saver (1280x720) pipelines across the entire app.
 */
@Composable
fun UltraHd4kSettingsCard(
    state: UltraHd4kState,
    language: AppLanguage,
    onSelectTier: (ResolutionQualityTier) -> Unit,
    modifier: Modifier = Modifier
) {
    val isOdia = language == AppLanguage.ODIA
    val is4kActive = state.activeTier == ResolutionQualityTier.ULTRA_HD_4K

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_4k_uhd_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (is4kActive) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            }
        ),
        border = BorderStroke(
            1.2.dp,
            if (is4kActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                    Icon(
                        imageVector = Icons.Default.HighQuality,
                        contentDescription = "4K Ultra HD Pipeline",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = if (isOdia) "୪K UHD ଡିସପ୍ଲେ ଓ ଫଟୋ ଇଞ୍ଜିନ୍" else "4K UHD Display & Image Engine",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isOdia) {
                                "୩୮୪୦×୨୧୬୦ ପିକ୍ସେଲ୍ • ୩୨-ବିଟ୍ ARGB_8888 • ୱାଇଡ୍ କଲର୍"
                            } else {
                                "3840×2160 UHD rendering, Wide Color P3 & 250MB image cache"
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = state.activeTier.shortBadge,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ResolutionQualityTier.entries.forEach { tier ->
                    val selected = tier == state.activeTier
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectTier(tier) }
                            .testTag("settings_4k_tier_${tier.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = tier.shortBadge,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${tier.targetHeightPx}p",
                                fontSize = 9.5.sp,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                val gamutLabel = if (state.wideColorGamutActive) "Wide Gamut P3" else "sRGB 32-bit"
                val nativeTag = if (state.capabilities.isNative4kDisplay) "Native 4K Panel" else state.capabilities.resolutionSummary
                Text(
                    text = "Display: $nativeTag • $gamutLabel • Target ${state.activeTier.targetWidthPx}×${state.activeTier.targetHeightPx} • Cache ${state.diskCacheMaxMb}MB",
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}
