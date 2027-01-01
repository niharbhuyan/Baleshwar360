package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Water
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.R
import com.example.data.model.AppLanguage
import com.example.data.model.WeatherInfo
import com.example.ui.theme.CoralOrange
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.OceanBlueDark
import com.example.ui.util.AppStrings

/**
 * Spring-animated expandable Speed-Dial FAB replacing the old 3 stacked pulsing FABs.
 * Keeps the screen unobstructed while giving 1-tap access to Civic Report Camera, 112 SOS, and Ask AI.
 */
@Composable
fun CoastalSpeedDialFab(
    language: AppLanguage,
    showEmergencyAction: Boolean,
    onReportCivicIssue: () -> Unit,
    onCallEmergency112: () -> Unit,
    onAskAi: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "speed_dial_rotation"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(180)) + expandVertically(
                expandFrom = Alignment.Bottom,
                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
            ) + scaleIn(
                initialScale = 0.90f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
            ),
            exit = fadeOut(tween(130)) + shrinkVertically(shrinkTowards = Alignment.Bottom) + scaleOut(targetScale = 0.92f)
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SpeedDialActionPill(
                    label = if (language == AppLanguage.ODIA) "ସମସ୍ୟା ଜଣାନ୍ତୁ" else "Report Civic Issue",
                    icon = Icons.Default.CameraAlt,
                    containerColor = CoralOrange,
                    testTag = "fab_report_civic_issue",
                    onClick = {
                        expanded = false
                        onReportCivicIssue()
                    }
                )

                if (showEmergencyAction) {
                    SpeedDialActionPill(
                        label = when (language) {
                            AppLanguage.ODIA -> "୧୧୨ ଜରୁରୀକାଳୀନ କଲ୍"
                            AppLanguage.HINDI -> "११२ आपातकालीन कॉल"
                            AppLanguage.BENGALI -> "১১২ জরুরি কল"
                            else -> "Emergency 112"
                        },
                        icon = Icons.Default.Call,
                        containerColor = Color(0xFFC62828),
                        testTag = "fab_emergency_call_112",
                        onClick = {
                            expanded = false
                            onCallEmergency112()
                        }
                    )
                }

                SpeedDialActionPill(
                    label = AppStrings.askAiButton(language),
                    icon = Icons.Default.AutoAwesome,
                    containerColor = OceanBlue,
                    testTag = "fab_ask_balasore_ai",
                    onClick = {
                        expanded = false
                        onAskAi()
                    }
                )
            }
        }

        val fabInteractionSource = remember { MutableInteractionSource() }
        val fabContainerColor by animateColorAsState(
            targetValue = if (expanded) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.primary,
            animationSpec = tween(200),
            label = "speed_dial_fab_bg"
        )
        val fabContentColor by animateColorAsState(
            targetValue = if (expanded) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary,
            animationSpec = tween(200),
            label = "speed_dial_fab_fg"
        )
        FloatingActionButton(
            onClick = { expanded = !expanded },
            interactionSource = fabInteractionSource,
            containerColor = fabContainerColor,
            contentColor = fabContentColor,
            shape = RoundedCornerShape(18.dp),
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 6.dp,
                pressedElevation = 10.dp
            ),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .dashboardPressFeedback(fabInteractionSource, pressedScale = 0.91f)
                .testTag("fab_speed_dial_toggle")
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = if (expanded) "Close Quick Actions" else "Open Quick Actions",
                modifier = Modifier
                    .size(26.dp)
                    .rotate(rotation)
            )
        }
    }
}

@Composable
private fun SpeedDialActionPill(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val pillInteraction = remember { MutableInteractionSource() }
    val buttonInteraction = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            onClick = onClick,
            interactionSource = pillInteraction,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 4.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.dashboardPressFeedback(pillInteraction, pressedScale = 0.94f)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }

        SmallFloatingActionButton(
            onClick = onClick,
            interactionSource = buttonInteraction,
            containerColor = containerColor,
            contentColor = Color.White,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .dashboardPressFeedback(buttonInteraction, pressedScale = 0.90f)
                .testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private data class HeroQuickActionItem(
    val tag: String,
    val label: String,
    val icon: ImageVector,
    val tint: Color,
    val onClick: () -> Unit
)

/**
 * Magazine-grade full-bleed photographic Coastal Editorial Hero Card for Baleshwar 360 Home.
 * Replaces the cluttered 12-button white box with atmospheric photography, live telemetry chips,
 * 2 primary CTAs, and a sleek scrollable icon quick-action rail.
 */
@Composable
fun TourismEditorialHeroCard(
    isOdia: Boolean,
    weather: WeatherInfo,
    visitedCount: Int,
    totalSpots: Int,
    activeUserName: String,
    isSignedIn: Boolean,
    onOpenMap: () -> Unit,
    onOpenWeather: () -> Unit,
    onOpenAr: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenCivicEye: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenOffline: () -> Unit,
    onOpenForum: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenMyCivicReports: () -> Unit,
    onOpenPushAlerts: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onShareApp: () -> Unit,
    onOpenRoadMap: () -> Unit = {},
    onOpenTourismHub: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Full-Bleed Coastal Photography Hero Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(238.dp),
            shape = RoundedCornerShape(26.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    painter = painterResource(id = R.drawable.img_balasore_hero_coastal),
                    contentDescription = "Chandipur Golden Hour Vanishing Beach, Balasore",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Atmospheric multi-stop maritime dusk scrim
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color(0xFF04141F).copy(alpha = 0.45f),
                                    0.45f to Color(0xFF04141F).copy(alpha = 0.28f),
                                    1.0f to Color(0xFF04141F).copy(alpha = 0.90f)
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top Row: Live Weather Glass Chip + Visited Progress Pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val heroWeatherChipInteraction = remember { MutableInteractionSource() }
                        Surface(
                            onClick = onOpenWeather,
                            interactionSource = heroWeatherChipInteraction,
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFF071B26).copy(alpha = 0.62f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                            modifier = Modifier.dashboardPressFeedback(heroWeatherChipInteraction, pressedScale = 0.94f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PulsingConditionVectorIcon(
                                    imageVector = Icons.Default.WbSunny,
                                    contentDescription = "Current Weather",
                                    tint = Color(0xFFFCD34D),
                                    iconSize = 15.dp,
                                    floatAmplitudeDp = 1.6f,
                                    cycleDurationMs = 2100
                                )
                                Text(
                                    text = "${weather.tempCelsius}°C",
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Color.White
                                )
                                Text(
                                    text = "• ${weather.condition}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = EmeraldGreen.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Visited Hotspots Count",
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "$visitedCount/$totalSpots",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // Bottom Editorial Headline + 2 Prominent Hero CTAs
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = if (isOdia) "ଓଡ଼ିଶାର ଉପକୂଳ ସ୍ମାର୍ଟ ସାଥୀ" else "BAY OF BENGAL COASTAL GUIDE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 1.4.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color(0xFF7DD3FC)
                            )
                            Text(
                                text = if (isOdia) "ବାଲେଶ୍ୱର ୩୬୦ ପର୍ଯ୍ୟଟନ ଓ ଐତିହ୍ୟ" else "Explore Baleshwar 360",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                lineHeight = 28.sp,
                                color = Color.White
                            )
                            Text(
                                text = weather.tideStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.86f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val heroMapCtaInteraction = remember { MutableInteractionSource() }
                            val heroWeatherCtaInteraction = remember { MutableInteractionSource() }
                            Button(
                                onClick = onOpenMap,
                                interactionSource = heroMapCtaInteraction,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .dashboardPressFeedback(heroMapCtaInteraction, pressedScale = 0.95f)
                                    .testTag("open_osm_map_sheet_btn"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = OceanBlueDark
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Map,
                                    contentDescription = "Open Interactive Map",
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isOdia) "ଇଣ୍ଟରାକ୍ଟିଭ୍ ମ୍ୟାପ୍" else "Interactive Map",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Surface(
                                onClick = onOpenWeather,
                                interactionSource = heroWeatherCtaInteraction,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .dashboardPressFeedback(heroWeatherCtaInteraction, pressedScale = 0.95f)
                                    .testTag("navigate_weather_tab_btn"),
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Water,
                                        contentDescription = "Tide & Weather",
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isOdia) "ଜୁଆର ଓ ପାଣିପାଗ" else "Tide & Weather",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Clean Horizontally Scrollable Material Icon Quick-Action Rail
        val quickActions = remember(isOdia, isSignedIn, activeUserName) {
            listOf(
                HeroQuickActionItem("hero_open_tourism_hub_btn", if (isOdia) "ପର୍ଯ୍ୟଟନ ହବ୍" else "Hotspots", Icons.Default.Explore, OceanBlue, onOpenTourismHub),
                HeroQuickActionItem("hero_open_road_map_btn", if (isOdia) "ସଡ଼କ ମ୍ୟାପ୍" else "Road Map", Icons.Default.Route, Color(0xFFD97706), onOpenRoadMap),
                HeroQuickActionItem("hero_open_civic_eye_btn", if (isOdia) "ସିଭିକ୍ ଆଇ" else "Civic Eye", Icons.Default.ReportProblem, CoralOrange, onOpenCivicEye),
                HeroQuickActionItem("hero_open_push_notifications_btn", if (isOdia) "ଆଲର୍ଟ" else "Tide Alerts", Icons.Default.NotificationsActive, OceanBlue, onOpenPushAlerts),
                HeroQuickActionItem("hero_open_ar_landmark_btn", if (isOdia) "AR ଐତିହ୍ୟ" else "AR View", Icons.Default.Explore, Color(0xFF0077A3), onOpenAr),
                HeroQuickActionItem("hero_open_event_calendar_btn", if (isOdia) "ପର୍ବ" else "Festivals", Icons.Default.Event, Color(0xFFB76E13), onOpenCalendar),
                HeroQuickActionItem("hero_open_qr_scanner_btn", if (isOdia) "QR ସ୍କାନ୍" else "Scan QR", Icons.Default.QrCodeScanner, EmeraldGreen, onOpenQrScanner),
                HeroQuickActionItem("hero_open_community_forum_btn", if (isOdia) "ଫୋରମ୍" else "Forum", Icons.Default.Forum, Color(0xFF6D28D9), onOpenForum),
                HeroQuickActionItem("hero_open_my_civic_reports_btn", if (isOdia) "ଗ୍ୟାଲେରୀ" else "Reports", Icons.Default.PhotoLibrary, Color(0xFFC2410C), onOpenMyCivicReports),
                HeroQuickActionItem("hero_open_offline_manager_btn", if (isOdia) "ଅଫଲାଇନ୍" else "Offline", Icons.Default.CloudDownload, Color(0xFF0F766E), onOpenOffline),
                HeroQuickActionItem("open_user_profile_hub_btn", if (isSignedIn) activeUserName.take(9) else (if (isOdia) "ପ୍ରୋଫାଇଲ୍" else "Profile"), Icons.Default.Person, OceanBlueDark, onOpenProfile),
                HeroQuickActionItem("hero_share_baleshwar_app_btn", if (isOdia) "ସେୟାର୍" else "Share", Icons.Default.Share, Color(0xFF334155), onShareApp)
            ) + if (com.example.core.BuildConfig.DEBUG) {
                listOf(
                    HeroQuickActionItem("hero_open_admin_panel_btn", if (isOdia) "ଆଡମିନ୍" else "Moderator", Icons.Default.AdminPanelSettings, Color(0xFF4F46E5), onOpenAdminPanel)
                )
            } else {
                emptyList()
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            quickActions.forEach { action ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(70.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .bouncyDashboardClickable(pressedScale = 0.90f, onClick = action.onClick)
                        .padding(vertical = 4.dp)
                        .testTag(action.tag)
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = action.tint.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, action.tint.copy(alpha = 0.28f)),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = action.label,
                                tint = action.tint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = action.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

enum class TourismSectionMode(
    val labelEn: String,
    val labelOd: String
) {
    DISCOVER("Discover", "ଆବିଷ୍କାର"),
    LIVE_PULSE("Live Weather & Tide", "ପାଣିପାଗ ଓ ଜୁଆର"),
    TRANSIT_MAP("Transit & Map", "ଯାତାୟାତ ଓ ମ୍ୟାପ୍"),
    COMMUNITY("Community & AI", "ଗୋଷ୍ଠୀ ଓ AI")
}

/**
 * Segmented Pill Bar allowing instant switching between core Tourism Discovery
 * and deeper District Pulse, Transit/Itinerary, and Community sections without endless scrolling.
 */
@Composable
fun TourismSectionSwitcher(
    selectedMode: TourismSectionMode,
    isOdia: Boolean,
    onSelectMode: (TourismSectionMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("tourism_section_switcher")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TourismSectionMode.entries.forEach { mode ->
                val active = mode == selectedMode
                val tabInteraction = remember(mode) { MutableInteractionSource() }
                val containerColor by animateColorAsState(
                    targetValue = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                    animationSpec = tween(durationMillis = 220),
                    label = "tourism_mode_bg_${mode.name}"
                )
                val labelColor by animateColorAsState(
                    targetValue = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(durationMillis = 200),
                    label = "tourism_mode_fg_${mode.name}"
                )
                val tonalElev by animateDpAsState(
                    targetValue = if (active) 3.dp else 0.dp,
                    animationSpec = tween(durationMillis = 200),
                    label = "tourism_mode_elev_${mode.name}"
                )
                Surface(
                    onClick = { onSelectMode(mode) },
                    interactionSource = tabInteraction,
                    shape = RoundedCornerShape(14.dp),
                    color = containerColor,
                    tonalElevation = tonalElev,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .dashboardPressFeedback(tabInteraction, pressedScale = 0.93f)
                        .testTag("tourism_mode_tab_${mode.name.lowercase()}")
                ) {
                    Text(
                        text = if (isOdia) mode.labelOd else mode.labelEn,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = labelColor,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }
    }
}

/**
 * Glanceable one-line Coastal Pulse Bar summarizing Weather, Tide Safe-Walk, and Live Bus ETA
 * so users immediately see real-time context without cluttering the Discovery feed.
 */
@Composable
fun LiveCoastalPulseStrip(
    isOdia: Boolean,
    weather: WeatherInfo,
    onOpenWeather: () -> Unit,
    onOpenBusTracker: () -> Unit,
    onOpenSos: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val weatherPillInteraction = remember { MutableInteractionSource() }
        val tidePillInteraction = remember { MutableInteractionSource() }
        val busPillInteraction = remember { MutableInteractionSource() }
        val sosPillInteraction = remember { MutableInteractionSource() }

        Surface(
            onClick = onOpenWeather,
            interactionSource = weatherPillInteraction,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .dashboardPressFeedback(weatherPillInteraction, pressedScale = 0.94f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PulsingConditionVectorIcon(
                    imageVector = Icons.Default.WbSunny,
                    contentDescription = "Live Temperature",
                    tint = MaterialTheme.colorScheme.primary,
                    iconSize = 16.dp,
                    floatAmplitudeDp = 1.6f,
                    cycleDurationMs = 2000
                )
                Text(
                    text = "${weather.tempCelsius}°C • ${weather.humidity} • ${weather.condition}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1
                )
            }
        }

        Surface(
            onClick = onOpenWeather,
            interactionSource = tidePillInteraction,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, EmeraldGreen.copy(alpha = 0.3f)),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .dashboardPressFeedback(tidePillInteraction, pressedScale = 0.94f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PulsingConditionVectorIcon(
                    imageVector = Icons.Default.Water,
                    contentDescription = "Chandipur Tide Status",
                    tint = EmeraldGreen,
                    iconSize = 16.dp,
                    floatAmplitudeDp = 1.8f,
                    cycleDurationMs = 2450
                )
                Text(
                    text = weather.tideStatus,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Surface(
            onClick = onOpenBusTracker,
            interactionSource = busPillInteraction,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .dashboardPressFeedback(busPillInteraction, pressedScale = 0.94f)
        ) {
            Text(
                text = if (isOdia) "🚌 ବସ୍ ETA ଦେଖନ୍ତୁ" else "🚌 Live Bus ETA",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
            )
        }

        Surface(
            onClick = onOpenSos,
            interactionSource = sosPillInteraction,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .dashboardPressFeedback(sosPillInteraction, pressedScale = 0.94f)
        ) {
            Text(
                text = if (isOdia) "🆘 112 ଜରୁରୀ SOS" else "🆘 112 Coastal SOS",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
            )
        }
    }
}

/**
 * Illustrated Empty State for Tourism Hotspot filtering/search.
 */
@Composable
fun HotspotsEmptyStateCard(
    isOdia: Boolean,
    searchQuery: String,
    selectedCategory: String,
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("tourism_empty_state_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_search),
                contentDescription = "No matching Balasore hotspots found",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(104.dp)
                    .clip(RoundedCornerShape(20.dp))
            )
            Text(
                text = if (isOdia) "କୌଣସି ପର୍ଯ୍ୟଟନ ସ୍ଥଳୀ ମିଳିଲା ନାହିଁ" else "No matching Balasore spots found",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (isOdia) {
                    "\"$searchQuery\" ($selectedCategory) ପାଇଁ କୌଣସି ଫଳାଫଳ ନାହିଁ। ଫିଲ୍ଟର୍ ପୁନଃସେଟ୍ କରନ୍ତୁ।"
                } else {
                    "Nothing matched \"${searchQuery.ifBlank { selectedCategory }}\". Reset filters to explore all coastal & heritage spots."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            val resetFiltersInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = onResetFilters,
                interactionSource = resetFiltersInteraction,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .dashboardPressFeedback(resetFiltersInteraction, pressedScale = 0.94f)
                    .testTag("tourism_reset_filters_btn")
            ) {
                Text(if (isOdia) "ସମସ୍ତ ସ୍ଥଳୀ ଦେଖନ୍ତୁ" else "Show All Hotspots")
            }
        }
    }
}

/**
 * Editorial Coastal Atmosphere Header for Weather & Tide Screen.
 */
@Composable
fun WeatherAtmosphereHeaderCard(
    weather: WeatherInfo,
    isFahrenheit: Boolean,
    isOdia: Boolean,
    onOpenTideAlerts: () -> Unit,
    modifier: Modifier = Modifier
) {
    val displayTemp = if (isFahrenheit) {
        "${((weather.tempCelsius * 9 / 5) + 32)}°F"
    } else {
        "${weather.tempCelsius}°C"
    }
    val numericTemp = if (isFahrenheit) {
        (weather.tempCelsius * 9.0 / 5.0) + 32.0
    } else {
        weather.tempCelsius.toDouble()
    }

    WeatherCardEntrance {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .height(168.dp),
            shape = RoundedCornerShape(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    painter = painterResource(id = R.drawable.img_kuldiha_heritage_banner),
                    contentDescription = "Balasore Coastal & Hills Atmosphere",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF041C2C).copy(alpha = 0.88f),
                                    Color(0xFF004B66).copy(alpha = 0.68f),
                                    Color(0xFF0E8A6D).copy(alpha = 0.55f)
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PulsingConditionVectorIcon(
                                imageVector = Icons.Default.WbSunny,
                                contentDescription = weather.condition,
                                tint = Color(0xFFFDE68A),
                                iconSize = 16.dp
                            )
                            Text(
                                text = if (isOdia) "ବାଲେଶ୍ୱର ଉପକୂଳ ପାଣିପାଗ ଓ ଜୁଆର" else "BALASORE COASTAL TELEMETRY",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 1.2.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color(0xFF7DD3FC)
                            )
                        }
                        AnimatedLiveTemperatureText(
                            formattedTemperature = displayTemp,
                            numericTemperature = numericTemp,
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp),
                            color = Color.White
                        )
                        Text(
                            text = "${weather.condition} • ${weather.tideStatus}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        onClick = onOpenTideAlerts,
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("weather_header_tide_alerts_btn")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = "30-Min Chandipur Tide Alerts",
                                tint = Color(0xFFFDE68A),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (isOdia) "୩୦ମି ଜୁଆର\nଆଲର୍ଟ" else "30m Tide\nAlerts",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
