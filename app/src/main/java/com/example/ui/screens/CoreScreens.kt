package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import com.example.util.ShareHelper
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.StarBorder
import com.example.ui.components.HotspotsEmptyStateCard
import com.example.ui.components.LiveCoastalPulseStrip
import com.example.ui.components.TourismEditorialHeroCard
import com.example.ui.components.TourismSectionMode
import com.example.ui.components.TourismSectionSwitcher
import com.example.ui.components.WeatherAtmosphereHeaderCard
import com.example.ui.components.OdiaCalendarPanjikaDashboardCard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.daily.DailyBalasorePulse
import com.example.data.daily.DailyUpdateEngine
import com.example.data.firebase.FirebaseAuthManager
import com.example.data.firebase.FirestoreService
import com.example.data.local.AppDatabase
import com.example.data.local.ChandipurTideEntity
import com.example.data.local.HotspotEntity
import com.example.data.local.ItineraryItemEntity
import com.example.ui.components.CityEssentialsRechartsWidget
import com.example.ui.components.CulturalInsightsRoomCard
import com.example.ui.components.EmergencySosDashboardBanner
import com.example.ui.components.HotspotOfflineHighResGalleryCarousel
import com.example.ui.components.BalasoreOpenWeatherDashboard
import com.example.ui.components.HotspotEmbeddedMap
import com.example.ui.components.LocalWeather
import com.example.ui.components.PersonalizedDragDropItineraryCard
import com.example.ui.components.PersonalizedRecommendationsCard
import com.example.data.recommendation.BalasoreRecommendationEngine
import com.example.ui.features.admin.ContentModerationRepository
import com.example.ui.features.admin.ReviewModerationBadgeAndFlagButton
import com.example.ui.features.tourism.BalasoreTourismSpotlightDashboard
import com.example.ui.features.tourism.TourismDashboardViewModel
import com.example.ui.features.tourism.TourismPhotoLightboxDialog
import com.example.data.local.NewsArticleEntity
import com.example.data.local.ReviewEntity
import com.example.data.local.UserEntity
import com.example.data.model.AppLanguage
import com.example.data.model.BalasoreForecastDay
import com.example.data.model.BalasoreForecastHour
import com.example.data.model.BalasoreWeatherAlert
import com.example.data.model.DailyBalasoreIdiom
import com.example.data.model.DrdoAdvisory
import com.example.data.model.FavoriteNewsCloudItem
import com.example.data.model.FeedbackReport
import com.example.data.model.Hotspot
import com.example.data.model.LiteraryTrailPoint
import com.example.data.model.NewsArticle
import com.example.data.model.TempleRitualInfo
import com.example.data.model.TidalClockData
import com.example.data.model.TourismBookmarkCloudItem
import com.example.data.model.TourismReviewCloudEntity
import com.example.data.model.UserWeatherPreferences
import com.example.data.model.WeatherInfo
import com.example.data.remote.EmergencyAlertDto
import com.example.data.remote.OpenWeatherCurrentResponse
import com.example.data.remote.OpenWeatherDailyForecast
import com.example.data.remote.OpenWeatherThreeDayForecast
import com.example.util.BalasoreHapticHelper
import com.example.data.repository.BalasoreRepository
import com.example.ui.components.BALASORE_TOURIST_LOCATIONS
import com.example.ui.components.BalasoreExploreMapSection
import com.example.ui.components.BalasoreFiveDayForecastWeatherWidget
import com.example.ui.components.BalasoreAqi24hTrendRechartsCard
import com.example.ui.components.BalasoreAqiThresholdAlertCard
import com.example.ui.components.BalasoreAqiTrendAndParticulateSection
import com.example.ui.components.BalasoreLiveAqiDashboardWidget
import com.example.ui.components.BalasoreLiveAqiEstimator
import com.example.ui.components.BalasoreOpenWeatherSummaryWidget
import com.example.ui.components.BalasoreSevenDayWeatherTrendsRechartsCard
import com.example.ui.components.CompactWeatherForecastWidget
import com.example.ui.components.DashboardAnimatedCardContainer
import com.example.ui.components.DashboardSevenDayWeatherWidget
import com.example.ui.components.DashboardSpringSpecs
import com.example.ui.components.bouncyDashboardClickable
import com.example.ui.components.dashboardPressFeedback
import com.example.ui.components.BaleshwarEventCalendarCard
import com.example.ui.components.ChandipurTidalAnalyticsDashboard
import com.example.ui.components.ChandipurTideScheduleCard
import com.example.ui.components.UpcomingTideAlertsListView
import com.example.ui.components.CoastalWellnessAndCommunityPulseCard
import com.example.ui.components.FeedbackFormCard
import com.example.ui.components.HotspotSwipeablePhotoGallery
import com.example.ui.components.OfflineModeStorageDashboardCard
import com.example.ui.components.OpenWeatherMapDashboardCardComponent
import com.example.ui.components.SAMPLE_BALASORE_BUS_ARRIVALS
import com.example.ui.components.SafeWalkTideCountdownAndProactiveAlertCard
import com.example.ui.components.VoiceSearchControls
import com.example.ui.components.VoiceSearchLanguage
import com.example.ui.components.VoiceSearchSection
import com.example.ui.components.matchesBilingualSearchQuery
import com.example.ui.features.coastal.DailyCoastalCleanupTrackerCard
import com.example.ui.theme.AmberGold
import com.example.ui.theme.BentoSlate600
import com.example.ui.theme.BentoSlate700
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LocalBentoPalette
import com.example.ui.theme.OceanBlue
import com.example.ui.viewmodel.UniqueFeatureSheetType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TourismScreen(
    hotspots: List<Hotspot> = BalasoreRepository.hotspots,
    templeRitualInfo: TempleRitualInfo = BalasoreRepository.templeRitualInfo,
    literaryTrailPoints: List<LiteraryTrailPoint> = BalasoreRepository.literaryTrailPoints,
    dailyIdiom: DailyBalasoreIdiom = BalasoreRepository.dailyIdiom,
    selectedCategory: String = "All",
    searchQuery: String = "",
    language: AppLanguage = com.example.ui.components.LocalAppLanguage.current.currentLanguage,
    favoriteIds: Set<String> = emptySet(),
    weather: WeatherInfo = BalasoreRepository.weather,
    forecastDays: List<BalasoreForecastDay> = BalasoreRepository.forecast3Days,
    hourlyForecast: List<BalasoreForecastHour> = emptyList(),
    weatherAlerts: List<BalasoreWeatherAlert> = emptyList(),
    isFahrenheit: Boolean = false,
    selectedForecastIndex: Int = 0,
    onCategorySelected: (String) -> Unit = {},
    onSearchChanged: (String) -> Unit = {},
    onToggleFavorite: (String) -> Unit = {},
    onToggleTempUnit: () -> Unit = {},
    onSelectForecastDay: (Int) -> Unit = {},
    onAcknowledgeAlert: (String) -> Unit = {},
    onNavigateToWeather: () -> Unit = {},
    onNavigateToSpecialFeatures: () -> Unit = {},
    onOpenFeatureSheet: (UniqueFeatureSheetType) -> Unit = {},
    onOpenSmartCitizenHub: (com.example.data.model.SmartCitizenHubTab) -> Unit = {},
    onOpenAllFeaturesSuite: (com.example.data.sync.BalasoreSuiteTab) -> Unit = {},
    onOpenCitizenPlusHub: (com.example.data.model.CitizenPlusTab) -> Unit = {},
    itineraryItems: List<ItineraryItemEntity> = emptyList(),
    liveEmergencyAlerts: List<EmergencyAlertDto> = emptyList(),
    dismissedAlertIds: Set<String> = emptySet(),
    onDismissAlert: (String) -> Unit = {},
    onAddToItinerary: (Hotspot, Int, String, String) -> Unit = { _, _, _, _ -> },
    onRemoveFromItinerary: (Long) -> Unit = {},
    onClearItinerary: () -> Unit = {},
    dailyPulse: DailyBalasorePulse = DailyUpdateEngine.getDailyPulse(),
    onRefreshDailyPulse: () -> Unit = {},
    onRefreshWeather: () -> Unit = {},
    openWeatherCurrent: OpenWeatherCurrentResponse? = null,
    openWeatherThreeDayForecast: List<OpenWeatherThreeDayForecast> = emptyList(),
    openWeatherSevenDayForecast: List<OpenWeatherDailyForecast> = emptyList(),
    isOpenWeatherLoading: Boolean = false,
    onRefreshOpenWeather: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val firestoreService = remember { FirestoreService(context) }
    val authManager = remember { FirebaseAuthManager(context) }
    val reviewDao = remember { AppDatabase.getInstance(context).reviewDao() }

    val activeSessionUser by authManager.activeSessionUser.collectAsStateWithLifecycle()
    val currentUser by authManager.currentUser.collectAsStateWithLifecycle()
    val activeUid = currentUser?.uid ?: activeSessionUser?.id
    val activeUserName = activeSessionUser?.fullName ?: currentUser?.displayName ?: "Baleshwar Explorer"

    var visitedSpotIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var ratingDialogSpot by remember { mutableStateOf<Hotspot?>(null) }
    var selectedDetailHotspot by remember { mutableStateOf<Hotspot?>(null) }
    var lightboxHotspotState by remember { mutableStateOf<Pair<Hotspot, Int>?>(null) }

    val allStoredReviews by reviewDao.getAllReviews().collectAsStateWithLifecycle(initialValue = emptyList())
    val isOdia = language == AppLanguage.ODIA || com.example.ui.components.LocalAppLanguage.current.isOdia

    var localSearchQuery by remember(searchQuery) { mutableStateOf(searchQuery) }
    var activeSectionMode by remember { mutableStateOf(TourismSectionMode.DISCOVER) }
    var voiceSearchLanguage by remember(isOdia) {
        mutableStateOf(if (isOdia) VoiceSearchLanguage.ODIA else VoiceSearchLanguage.ENGLISH)
    }

    val osmPreCacheStats by com.example.data.maps.BalasoreOfflineTileCacheManager.preCacheStats.collectAsStateWithLifecycle()
    val downloadedHotspotIds by com.example.ui.components.BalasoreOfflineAccessManager.downloadedHotspotIdsFlow.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        com.example.ui.components.BalasoreOfflineAccessManager.ensureInitialized(context)
        val loadedVisited = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            firestoreService.getVisitedSpotIds()
        }
        visitedSpotIds = loadedVisited
        kotlinx.coroutines.delay(1800L)
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.example.data.maps.BalasoreOfflineTileCacheManager.preWarmBalasoreCoastalTiles(context.applicationContext ?: context)
        }
    }

    val roomCachedHotspots by remember(context) {
        AppDatabase.getInstance(context).hotspotDao().getAllHotspots()
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val effectiveHotspots = remember(hotspots, roomCachedHotspots) {
        val offlineConverted = roomCachedHotspots.map { entity ->
            Hotspot(
                id = entity.id,
                name = entity.name,
                odiaName = entity.odiaName.ifBlank { entity.name },
                category = entity.category,
                description = entity.shortDescription,
                location = "Baleshwar (${entity.distanceKmFromBls} km)",
                rating = 4.6,
                timing = entity.timings.ifBlank { "6:00 AM - 6:00 PM" },
                distanceKm = entity.distanceKmFromBls.toDouble(),
                detailedDescription = entity.fullDescription.ifBlank { entity.shortDescription },
                historicalSignificance = entity.specialty,
                operatingHours = entity.timings,
                latitude = entity.latitude,
                longitude = entity.longitude,
                imageUrl = entity.imageUrl,
                galleryImageUrls = entity.galleryImageUrls
                    .split("|")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
            )
        }
        (hotspots + offlineConverted).distinctBy { it.id.ifBlank { it.name.lowercase() } }
    }

    var socialShareHotspot by remember { mutableStateOf<Hotspot?>(null) }

    val filteredHotspots = remember(effectiveHotspots, selectedCategory, localSearchQuery) {
        effectiveHotspots.filter { spot ->
            val categoryMatch = selectedCategory.equals("All", ignoreCase = true) ||
                selectedCategory.isBlank() ||
                spot.category.contains(selectedCategory, ignoreCase = true)
            val searchMatch = matchesBilingualSearchQuery(
                localSearchQuery,
                spot.name,
                spot.odiaName,
                spot.category,
                spot.location,
                spot.description
            )
            categoryMatch && searchMatch
        }
    }

    var isDashboardPullRefreshing by remember { mutableStateOf(false) }
    var liveAqiRefreshTrigger by remember { mutableIntStateOf(0) }
    var showSevenDayForecastPanel by remember { mutableStateOf(false) }
    val effectiveDashboardRefreshing = isOpenWeatherLoading || isDashboardPullRefreshing
    val dashboardPullRefreshState = rememberPullToRefreshState()
    val triggerDashboardPullRefresh: () -> Unit = {
        if (!isDashboardPullRefreshing) {
            isDashboardPullRefreshing = true
            liveAqiRefreshTrigger++
            onRefreshOpenWeather()
            onRefreshWeather()
            onRefreshDailyPulse()
            coroutineScope.launch {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        com.example.data.sync.HourlyMultiSourceNewsSyndicator.pullAndAutoPublishAllSections(
                            context = context,
                            forceNetworkRss = true
                        )
                    }
                    try {
                        com.example.ui.components.BalasoreCommunityForumRepository.syncPendingForumPostsWithCloud(context)
                    } catch (_: Throwable) {}
                    try {
                        com.example.data.sync.SyncManager.triggerImmediateEssentialSync(context)
                    } catch (_: Throwable) {}
                    try {
                        com.example.data.sync.BalasoreSmartHubAutoUpdateEngine.refreshAllModules(context, forceNetwork = true)
                    } catch (_: Throwable) {}
                    try {
                        com.example.data.sync.BalasoreCitizenPlusAutoUpdateEngine.refreshAllModules(context, forceNetwork = true)
                    } catch (_: Throwable) {}
                    try {
                        com.example.data.sync.BalasoreDynamicBackendSyncEngine.syncNow(context, forceNetwork = true)
                    } catch (_: Throwable) {}
                    try {
                        com.example.data.sync.OdiaCalendarPanjikaAutoUpdateEngine.refreshNow(context, forceNetwork = true)
                    } catch (_: Throwable) {}
                    try {
                        com.example.data.sync.EnglishHindiCalendarAutoUpdateEngine.refreshNow(context, forceNetwork = true)
                    } catch (_: Throwable) {}
                }
                kotlinx.coroutines.delay(650L)
                isDashboardPullRefreshing = false
                BalasoreHapticHelper.vibrateSuccess(context)
                Toast.makeText(
                    context,
                    if (isOdia) "✓ ସଦ୍ୟତମ ଖବର, ପାଣିପାଗ ଓ କମ୍ୟୁନିଟି ତଥ୍ୟ ଅପଡେଟ୍ ହୋଇଛି"
                    else "✓ Pulled latest news, weather & community updates from network",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    PullToRefreshBox(
        isRefreshing = effectiveDashboardRefreshing,
        onRefresh = triggerDashboardPullRefresh,
        state = dashboardPullRefreshState,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = dashboardPullRefreshState,
                isRefreshing = effectiveDashboardRefreshing,
                containerColor = MaterialTheme.colorScheme.surface,
                color = OceanBlue,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .testTag("home_dashboard_pull_to_refresh_indicator")
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("home_dashboard_pull_to_refresh_box")
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tourism_main_lazy_column"),
        contentPadding = PaddingValues(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Editorial Full-Bleed Coastal Hero Card & Material Icon Quick-Action Rail
        item {
            TourismEditorialHeroCard(
                isOdia = isOdia,
                weather = weather,
                visitedCount = visitedSpotIds.size,
                totalSpots = hotspots.size,
                activeUserName = activeUserName,
                isSignedIn = activeUid != null,
                onOpenMap = { onOpenFeatureSheet(UniqueFeatureSheetType.OSM_OFFLINE_TOURISM_MAP) },
                onOpenWeather = onNavigateToWeather,
                onOpenAr = {
                    BalasoreHapticHelper.vibrateButtonClick(context)
                    onOpenFeatureSheet(UniqueFeatureSheetType.AR_LANDMARK_CAMERA)
                },
                onOpenCalendar = {
                    BalasoreHapticHelper.vibrateButtonClick(context)
                    onOpenFeatureSheet(UniqueFeatureSheetType.ODIA_FESTIVALS)
                },
                onOpenCivicEye = {
                    BalasoreHapticHelper.vibrateButtonClick(context)
                    onOpenFeatureSheet(UniqueFeatureSheetType.CITIZEN_CIVIC_EYE)
                },
                onOpenQrScanner = {
                    BalasoreHapticHelper.vibrateButtonClick(context)
                    onOpenFeatureSheet(UniqueFeatureSheetType.OFFICIAL_TOURISM_EVENT_POSTER_SCANNER)
                },
                onOpenOffline = {
                    BalasoreHapticHelper.vibrateButtonClick(context)
                    onOpenFeatureSheet(UniqueFeatureSheetType.OFFLINE_MODE_MANAGER)
                },
                onOpenForum = {
                    BalasoreHapticHelper.vibrateButtonClick(context)
                    onOpenFeatureSheet(UniqueFeatureSheetType.COMMUNITY_FORUM)
                },
                onOpenProfile = {
                    BalasoreHapticHelper.vibrateButtonClick(context)
                    onOpenFeatureSheet(UniqueFeatureSheetType.USER_PROFILE_AUTH)
                },
                onOpenMyCivicReports = {
                    BalasoreHapticHelper.vibrateButtonClick(context)
                    onOpenFeatureSheet(UniqueFeatureSheetType.MY_CIVIC_REPORTS)
                },
                onOpenPushAlerts = {
                    BalasoreHapticHelper.vibrateButtonClick(context)
                    onOpenFeatureSheet(UniqueFeatureSheetType.CHANDIPUR_TIDE_REMINDER_SETTINGS)
                },
                onOpenAdminPanel = {
                    BalasoreHapticHelper.vibrateButtonClick(context)
                    onOpenFeatureSheet(UniqueFeatureSheetType.ADMIN_MODERATOR_PANEL)
                },
                onShareApp = {
                    val playStoreUrl = "https://play.google.com/store/apps/details?id=com.niharsales.baleshwar360"
                    val shareBody = "Explore Baleshwar 360 — Odisha's Smart Coastal, Tide, Weather, Transit & Heritage Companion! Download on Google Play: $playStoreUrl"
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Share Baleshwar 360")
                        putExtra(Intent.EXTRA_TEXT, shareBody)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(sendIntent, "Share Baleshwar 360"))
                    }
                },
                onOpenRoadMap = {
                    BalasoreHapticHelper.vibrateButtonClick(context)
                    onOpenFeatureSheet(UniqueFeatureSheetType.BALESHWAR_ROAD_MAP)
                },
                onOpenTourismHub = {
                    BalasoreHapticHelper.vibrateButtonClick(context)
                    onOpenFeatureSheet(UniqueFeatureSheetType.BALASORE_TOURISM_HOTSPOTS_HUB)
                }
            )
        }

        // 1-Pulse. Glanceable Coastal Status Bar (Weather, Tide, Live Bus ETA, SOS)
        item {
            LiveCoastalPulseStrip(
                isOdia = isOdia,
                weather = weather,
                onOpenWeather = onNavigateToWeather,
                onOpenBusTracker = { onOpenFeatureSheet(UniqueFeatureSheetType.LOCAL_BUS_TRACKER) },
                onOpenSos = { onOpenFeatureSheet(UniqueFeatureSheetType.OFFLINE_CYCLONE_SOS_BEACON) }
            )
        }

        // 1-WeatherAlert. Interactive IMD / OpenWeatherMap Severe Advisory Banner (#weatherAlert)
        item {
            com.example.ui.components.BalasoreWeatherAlertBanner(
                weather = weather,
                weatherAlerts = weatherAlerts,
                isOdia = isOdia,
                onOpenDetails = onNavigateToWeather,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // 1-WeatherSwitcher. Animated Crossfade & Slide Toggle: Current Metrics <-> 7-Day Forecast
        item {
            val metricsInteraction = remember { MutableInteractionSource() }
            val sevenDayInteraction = remember { MutableInteractionSource() }
            val metricsBg by animateColorAsState(
                targetValue = if (!showSevenDayForecastPanel) OceanBlue else Color.Transparent,
                animationSpec = tween(durationMillis = 240),
                label = "weather_mode_metrics_bg"
            )
            val metricsFg by animateColorAsState(
                targetValue = if (!showSevenDayForecastPanel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(durationMillis = 240),
                label = "weather_mode_metrics_fg"
            )
            val sevenDayBg by animateColorAsState(
                targetValue = if (showSevenDayForecastPanel) OceanBlue else Color.Transparent,
                animationSpec = tween(durationMillis = 240),
                label = "weather_mode_seven_day_bg"
            )
            val sevenDayFg by animateColorAsState(
                targetValue = if (showSevenDayForecastPanel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(durationMillis = 240),
                label = "weather_mode_seven_day_fg"
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("weather_dashboard_view_switcher")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = {
                            if (showSevenDayForecastPanel) {
                                BalasoreHapticHelper.vibrateButtonClick(context)
                                showSevenDayForecastPanel = false
                            }
                        },
                        interactionSource = metricsInteraction,
                        shape = RoundedCornerShape(12.dp),
                        color = metricsBg,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .dashboardPressFeedback(metricsInteraction, pressedScale = 0.96f)
                            .testTag("weather_view_mode_metrics_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.WbSunny,
                                contentDescription = if (isOdia) "ବର୍ତ୍ତମାନର ପାଣିପାଗ" else "Current Weather Metrics",
                                tint = metricsFg,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isOdia) "ବର୍ତ୍ତମାନ ମେଟ୍ରିକ୍ସ" else "Current Metrics",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = metricsFg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            if (!showSevenDayForecastPanel) {
                                BalasoreHapticHelper.vibrateButtonClick(context)
                                showSevenDayForecastPanel = true
                            }
                        },
                        interactionSource = sevenDayInteraction,
                        shape = RoundedCornerShape(12.dp),
                        color = sevenDayBg,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .dashboardPressFeedback(sevenDayInteraction, pressedScale = 0.96f)
                            .testTag("weather_view_mode_seven_day_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = if (isOdia) "୭-ଦିନର ପୂର୍ବାନୁମାନ" else "7-Day Weather Forecast",
                                tint = sevenDayFg,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isOdia) "୭-ଦିନ ପୂର୍ବାନୁମାନ" else "7-Day Forecast",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = sevenDayFg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 1-WeatherAnimatedPanel. Smooth Crossfade + Directional Slide between Current Metrics and 7-Day Forecast
        item {
            AnimatedContent(
                targetState = showSevenDayForecastPanel,
                transitionSpec = {
                    val forward = targetState && !initialState
                    val slideIn = slideInHorizontally(
                        animationSpec = tween(durationMillis = 360)
                    ) { fullWidth -> if (forward) fullWidth / 3 else -fullWidth / 3 }
                    val slideOut = slideOutHorizontally(
                        animationSpec = tween(durationMillis = 300)
                    ) { fullWidth -> if (forward) -fullWidth / 3 else fullWidth / 3 }
                    (slideIn + fadeIn(animationSpec = tween(durationMillis = 320)))
                        .togetherWith(slideOut + fadeOut(animationSpec = tween(durationMillis = 240)))
                        .using(SizeTransform(clip = false))
                },
                label = "weather_metrics_vs_seven_day_transition",
                modifier = Modifier.fillMaxWidth()
            ) { showingSevenDay ->
                if (showingSevenDay) {
                    DashboardSevenDayWeatherWidget(
                        currentWeather = weather,
                        openWeatherForecast = openWeatherSevenDayForecast,
                        fallbackForecastDays = forecastDays,
                        language = language,
                        isFahrenheit = isFahrenheit,
                        isLoading = isOpenWeatherLoading,
                        onToggleTempUnit = onToggleTempUnit,
                        onRefresh = {
                            onRefreshOpenWeather()
                            onRefreshWeather()
                        },
                        onOpenFullWeather = onNavigateToWeather,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .testTag("home_standalone_seven_day_forecast_widget")
                    )
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        com.example.ui.components.BalasoreRealtimeWeatherWidget(
                            weather = weather,
                            language = language,
                            isFahrenheit = isFahrenheit,
                            isRefreshingExternal = isOpenWeatherLoading,
                            onToggleTempUnit = onToggleTempUnit,
                            onRefreshWeather = {
                                onRefreshWeather()
                                onRefreshOpenWeather()
                            },
                            onOpenFullWeather = onNavigateToWeather,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .testTag("home_realtime_weather_widget")
                        )

                        CompactWeatherForecastWidget(
                            currentWeather = weather,
                            openWeatherForecast = openWeatherSevenDayForecast,
                            fallbackForecastDays = forecastDays,
                            hourlyForecast = hourlyForecast,
                            language = language,
                            isFahrenheit = isFahrenheit,
                            isLoading = isOpenWeatherLoading,
                            selectedDayIndex = selectedForecastIndex,
                            onSelectDay = onSelectForecastDay,
                            onToggleTempUnit = onToggleTempUnit,
                            onRefresh = {
                                onRefreshOpenWeather()
                                onRefreshWeather()
                            },
                            onOpenFullWeather = onNavigateToWeather,
                            onOpenWidgetStudio = {
                                onOpenFeatureSheet(UniqueFeatureSheetType.TIDE_WEATHER_GLANCE_WIDGET_HUB)
                            },
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .testTag("home_compact_weather_forecast_widget")
                        )
                    }
                }
            }
        }

        // 1-LiveAqi. Real-Time Air Quality Index (AQI) Monitoring Dashboard Widget
        item {
            DashboardAnimatedCardContainer(delayMillis = 90) {
                BalasoreLiveAqiDashboardWidget(
                    language = language,
                    refreshKey = liveAqiRefreshTrigger,
                    onOpenFullWeather = onNavigateToWeather,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .testTag("home_live_aqi_dashboard_widget")
                )
            }
        }

        // 1-Aqi24hTrend. Paired 24-Hour Historical AQI Recharts AreaChart & PM2.5/PM10 Breakdown Card
        item {
            DashboardAnimatedCardContainer(delayMillis = 105) {
                BalasoreAqiTrendAndParticulateSection(
                    language = language,
                    refreshKey = liveAqiRefreshTrigger,
                    chartTestTag = "home_aqi_24h_recharts_card",
                    breakdownTestTag = "home_particulate_breakdown_card",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        // 1-SmartMorningBrief. 6:30 AM Audio & Digest Card + 11 Auto-Updating Smart Suite Launcher
        item {
            DashboardAnimatedCardContainer(delayMillis = 100) {
                com.example.ui.components.SmartMorningBriefCard(
                    language = language,
                    onOpenFeatureSheet = { targetSheet ->
                        BalasoreHapticHelper.vibrateButtonClick(context)
                        onOpenFeatureSheet(targetSheet)
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        // 1-Panjika. Live Auto-Updating Odia Calendar & Multi-Edition Panjika Card
        item {
            DashboardAnimatedCardContainer(delayMillis = 120) {
                OdiaCalendarPanjikaDashboardCard(
                    language = language,
                    onOpenFullPanjikaHub = {
                        BalasoreHapticHelper.vibrateButtonClick(context)
                        onOpenFeatureSheet(UniqueFeatureSheetType.ODIA_PANJIKA_CALENDAR)
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        // 1-Switcher. Clean 4-Mode Discovery Switcher preventing 24-card scroll fatigue
        item {
            TourismSectionSwitcher(
                selectedMode = activeSectionMode,
                isOdia = isOdia,
                onSelectMode = {
                    BalasoreHapticHelper.vibrateToggle(context)
                    activeSectionMode = it
                }
            )
        }

        if (activeSectionMode == TourismSectionMode.DISCOVER) {
            // Unified Balasore Tourism Hotspots Entry Card (Attractions, Historical Sites & Restaurants + Interactive Map)
            item {
                com.example.ui.components.BalasoreTourismHotspotsEntryCard(
                    language = language,
                    onOpenHotspotsHub = {
                        BalasoreHapticHelper.vibrateButtonClick(context)
                        onOpenFeatureSheet(UniqueFeatureSheetType.BALASORE_TOURISM_HOTSPOTS_HUB)
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Interactive Balasore Tourism Location Pin Map & Get Directions Explorer
            item {
                com.example.ui.features.tourism.BalasoreTourismInteractivePinExplorer(
                    hotspots = filteredHotspots.ifEmpty { effectiveHotspots },
                    isOdia = isOdia,
                    onOpenSpotDetails = { selectedDetailHotspot = it },
                    onOpenFullMap = { onOpenFeatureSheet(UniqueFeatureSheetType.BALASORE_TOURISM_HOTSPOTS_HUB) }
                )
            }

            // Unified Live Hub: Real-Time Weather Alerts, Local News & Public API Tourism Hotspots
            item {
                com.example.ui.components.BalasoreUnifiedDailyHubCard(
                    language = language,
                    onOpenFullWeather = onNavigateToWeather,
                    onOpenAllNews = {
                        onOpenFeatureSheet(UniqueFeatureSheetType.BALASORE_AUTO_UPDATE_CENTER)
                    },
                    onOpenTourismHub = {
                        BalasoreHapticHelper.vibrateButtonClick(context)
                        onOpenFeatureSheet(UniqueFeatureSheetType.BALASORE_TOURISM_HOTSPOTS_HUB)
                    }
                )
            }

            // All 8 Auto-Updating Balasore Innovation Features (Floods, Seabed, Voice, Tours, Mandi, Trips, Blood/L&F, Cyclone Kit)
            item {
                com.example.ui.components.BalasoreAllFeaturesEntryCard(
                    language = language,
                    onOpenModule = { tab ->
                        BalasoreHapticHelper.vibrateButtonClick(context)
                        onOpenAllFeaturesSuite(tab)
                    }
                )
            }

            // Baleshwar Smart Citizen Hub (7 Auto-Updating Hyper-Local Modules)
            item {
                com.example.ui.features.smarthub.BalasoreSmartCitizenHubLauncherCard(
                    isOdia = isOdia,
                    onOpenTab = { tab ->
                        BalasoreHapticHelper.vibrateButtonClick(context)
                        onOpenSmartCitizenHub(tab)
                    }
                )
            }

            // Baleshwar Citizen Plus (7 Auto-Updating Civic, Flood, OPD, Bus, Schemes, Krishi & Community Tools)
            item {
                com.example.ui.features.citizenplus.BalasoreCitizenPlusLauncherCard(
                    isOdia = isOdia,
                    onOpenTab = { tab ->
                        BalasoreHapticHelper.vibrateButtonClick(context)
                        onOpenCitizenPlusHub(tab)
                    }
                )
            }

            // Tourism Highlights Section (Interactive Map Markers, 4K Image Gallery, Historical Context & User Reviews)
            item {
                com.example.ui.features.tourism.TourismHighlightsSection(
                    language = language
                )
            }

            // GPS-Sorted Nearby Balasore Tourism Hotspots with Photos, Detailed Guides & Map Integration
            item {
                com.example.ui.components.TourismHotspotsNearbySection(
                    hotspots = effectiveHotspots,
                    language = language,
                    onOpenFullMap = { onOpenFeatureSheet(UniqueFeatureSheetType.OSM_OFFLINE_TOURISM_MAP) },
                    onAddToItinerary = { spot ->
                        onAddToItinerary(spot, 1, spot.timing, "Tourism Hotspot")
                    }
                )
            }

            // Spotlight Rail
            item {
                BalasoreTourismSpotlightDashboard(
                    language = language,
                    favoriteIds = favoriteIds,
                    onToggleFavorite = onToggleFavorite,
                    onOpenFullDetails = { selectedDetailHotspot = it }
                )
            }

            // Search & Bilingual Voice-to-Text Filter Section right in the core Discover flow
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isOdia) "ପର୍ଯ୍ୟଟନ ସ୍ଥଳୀ (ଭ୍ରମଣ, ରେଟିଂ ଓ ସେୟାର୍)" else "Explore Tourism Hotspots",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier.testTag("tourism_osm_precache_badge")
                        ) {
                            Text(
                                text = "${filteredHotspots.size}/${hotspots.size} • ${osmPreCacheStats.memoryCachedTiles} Tiles",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = localSearchQuery,
                        onValueChange = { updated ->
                            localSearchQuery = updated
                            onSearchChanged(updated)
                        },
                        placeholder = {
                            Text(
                                text = if (isOdia) {
                                    "ଇଂରାଜୀ କିମ୍ବା ଓଡ଼ିଆରେ ପର୍ଯ୍ୟଟନ ସ୍ଥଳୀ ଖୋଜନ୍ତୁ..."
                                } else {
                                    "Search Chandipur, Panchalingeswar, Kuldiha..."
                                },
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search Tourism Hotspots",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingIcon = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(end = 4.dp)
                            ) {
                                if (localSearchQuery.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            localSearchQuery = ""
                                            onSearchChanged("")
                                        },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("tourism_clear_search_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Clear Tourism Search",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                VoiceSearchControls(
                                    section = VoiceSearchSection.TOURISM,
                                    isOdiaUi = isOdia,
                                    selectedVoiceLang = voiceSearchLanguage,
                                    onVoiceLangChanged = { voiceSearchLanguage = it },
                                    onVoiceResult = { spokenText ->
                                        localSearchQuery = spokenText
                                        onSearchChanged(spokenText)
                                    },
                                    tagPrefix = "tourism"
                                )
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tourism_search_text_field")
                    )

                    val categories = listOf("All", "Temples", "Beaches", "Picnic Spots", "Heritage", "Wildlife")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { cat ->
                            val catLabel = if (isOdia) {
                                when (cat) {
                                    "All" -> "ସମସ୍ତ"
                                    "Temples" -> "ମନ୍ଦିର"
                                    "Beaches" -> "ବେଳାଭୂମି"
                                    "Picnic Spots" -> "ପିକନିକ୍"
                                    "Heritage" -> "ଐତିହ୍ୟ"
                                    "Wildlife" -> "ବନ୍ୟପ୍ରାଣୀ"
                                    else -> cat
                                }
                            } else {
                                cat
                            }
                            val isCatSelected = selectedCategory.equals(cat, ignoreCase = true) ||
                                (cat == "All" && selectedCategory.isBlank()) ||
                                (cat == "Temples" && selectedCategory.equals("Temple", ignoreCase = true)) ||
                                (cat == "Beaches" && selectedCategory.equals("Beach", ignoreCase = true)) ||
                                (cat == "Picnic Spots" && selectedCategory.contains("Picnic", ignoreCase = true)) ||
                                (cat == "Wildlife" && selectedCategory.equals("Eco-Tourism", ignoreCase = true))
                            val chipInteraction = remember(cat) { MutableInteractionSource() }
                            FilterChip(
                                selected = isCatSelected,
                                onClick = {
                                    BalasoreHapticHelper.vibrateToggle(context)
                                    onCategorySelected(cat)
                                },
                                interactionSource = chipInteraction,
                                label = {
                                    Text(
                                        text = catLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isCatSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier
                                    .dashboardPressFeedback(chipInteraction, pressedScale = 0.92f)
                                    .testTag("tourism_category_chip_${cat.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                }
            }

            // Friendly Empty State if search/filter yields 0 hotspots
            if (filteredHotspots.isEmpty()) {
                item {
                    HotspotsEmptyStateCard(
                        isOdia = isOdia,
                        searchQuery = localSearchQuery,
                        selectedCategory = selectedCategory,
                        onResetFilters = {
                            localSearchQuery = ""
                            onSearchChanged("")
                            onCategorySelected("All")
                        }
                    )
                }
            }

            // Scannable Hotspot Cards with Progressive Disclosure ("Map, History & Reviews")
            items(filteredHotspots, key = { it.id }) { spot ->
                val isVisited = visitedSpotIds.contains(spot.id)
                val isFavorite = favoriteIds.contains(spot.id)
                val spotReviews = remember(allStoredReviews, spot.id) {
                    allStoredReviews.filter { it.targetType == "HOTSPOT" && it.targetId == spot.id }
                }
                val displayRating = remember(spotReviews, spot.rating) {
                    if (spotReviews.isNotEmpty()) {
                        val avg = spotReviews.map { it.rating }.average()
                        String.format(Locale.US, "%.1f (%d)", avg, spotReviews.size)
                    } else {
                        String.format(Locale.US, "%.1f", spot.rating)
                    }
                }

                val mappedLocation = remember(spot.id, spot.name) {
                    BALASORE_TOURIST_LOCATIONS.firstOrNull {
                        it.id == spot.id || it.nameEn.contains(spot.name.take(8), ignoreCase = true)
                    }
                }
                val spotLat = if (spot.latitude != 21.4934 || spot.id == "fakir_mohan_smruti") spot.latitude else (mappedLocation?.latitude ?: 21.4934)
                val spotLng = if (spot.longitude != 86.9135 || spot.id == "fakir_mohan_smruti") spot.longitude else (mappedLocation?.longitude ?: 86.9135)
                var isExpandedCard by remember(spot.id) { mutableStateOf(false) }
                val spotCardInteraction = remember(spot.id) { MutableInteractionSource() }
                val cardBorderColor by animateColorAsState(
                    targetValue = if (isVisited) {
                        EmeraldGreen.copy(alpha = 0.55f)
                    } else if (isExpandedCard) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                    },
                    animationSpec = tween(durationMillis = 220),
                    label = "hotspot_card_border_${spot.id}"
                )

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .animateContentSize(animationSpec = DashboardSpringSpecs.cardExpandSizeSpring())
                        .dashboardPressFeedback(spotCardInteraction, pressedScale = 0.985f, pressedAlpha = 0.96f)
                        .clickable(
                            interactionSource = spotCardInteraction,
                            indication = androidx.compose.foundation.LocalIndication.current
                        ) { selectedDetailHotspot = spot }
                        .testTag("tourism_hotspot_${spot.id}"),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (isExpandedCard) 4.dp else 2.dp),
                    border = BorderStroke(width = 1.dp, color = cardBorderColor)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        HotspotSwipeablePhotoGallery(
                            spot = spot,
                            isOdia = isOdia,
                            modifier = Modifier.padding(bottom = 12.dp),
                            onPhotoClick = { page -> lightboxHotspotState = spot to page }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (isOdia) spot.odiaName else spot.name,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isVisited) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = EmeraldGreen.copy(alpha = 0.14f)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = "Visited",
                                                    tint = EmeraldGreen,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = if (isOdia) "ଭ୍ରମଣ ହୋଇଛି" else "Visited",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EmeraldGreen
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = AmberGold.copy(alpha = 0.18f)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Star,
                                                contentDescription = "Rating",
                                                tint = AmberGold,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "$displayRating (${spot.reviewCount + spotReviews.size})",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${spot.category} • ${spot.distanceKm} km",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Schedule,
                                            contentDescription = "Operating Hours",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "${if (isOdia) "ଖୋଲିବା ସମୟ" else "Hours"}: ${spot.effectiveOperatingHours}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Row {
                                val favInteraction = remember(spot.id) { MutableInteractionSource() }
                                val favIconScale by animateFloatAsState(
                                    targetValue = if (isFavorite) 1.18f else 1f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    ),
                                    label = "favorite_pop_${spot.id}"
                                )
                                val shareInteraction = remember(spot.id) { MutableInteractionSource() }
                                IconButton(
                                    onClick = {
                                        BalasoreHapticHelper.vibrateToggle(context)
                                        onToggleFavorite(spot.id)
                                        if (!isFavorite && activeUid != null) {
                                            coroutineScope.launch {
                                                firestoreService.saveCloudBookmark(
                                                    userId = activeUid,
                                                    item = TourismBookmarkCloudItem(
                                                        spotId = spot.id,
                                                        userId = activeUid,
                                                        spotName = spot.name,
                                                        category = spot.category,
                                                        location = spot.location,
                                                        rating = spot.rating.toDouble()
                                                    )
                                                )
                                            }
                                        }
                                    },
                                    interactionSource = favInteraction,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .dashboardPressFeedback(favInteraction, pressedScale = 0.86f)
                                        .testTag("favorite_hotspot_btn_${spot.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = "Favorite Hotspot",
                                        tint = if (isFavorite) Color(0xFFE11D48) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = favIconScale
                                            scaleY = favIconScale
                                        }
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        BalasoreHapticHelper.vibrateButtonClick(context)
                                        val shareText = buildString {
                                            append("📍 ${spot.name} (${spot.category}) — ⭐ $displayRating\n")
                                            append("${spot.effectiveDetailedDescription}\n")
                                            if (spot.historicalSignificance.isNotBlank()) {
                                                append("🏛️ History: ${spot.historicalSignificance}\n")
                                            }
                                            append("🕒 Hours: ${spot.effectiveOperatingHours}\n")
                                            append("🗺️ Navigate: https://maps.google.com/?q=$spotLat,$spotLng")
                                        }
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "Visit ${spot.name} in Baleshwar")
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        runCatching {
                                            context.startActivity(
                                                Intent.createChooser(sendIntent, "Share ${spot.name}")
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    },
                                    interactionSource = shareInteraction,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .dashboardPressFeedback(shareInteraction, pressedScale = 0.86f)
                                        .testTag("share_hotspot_btn_${spot.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Share Hotspot",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = spot.effectiveDetailedDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (isExpandedCard) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 18.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Clean Primary Action Row with Location Pin + Get Directions Mapping API CTA
                        val directionsInteraction = remember(spot.id) { MutableInteractionSource() }
                        val detailsInteraction = remember(spot.id) { MutableInteractionSource() }
                        val rateInteraction = remember(spot.id) { MutableInteractionSource() }
                        val expandInteraction = remember(spot.id) { MutableInteractionSource() }
                        val expandChevronRotation by animateFloatAsState(
                            targetValue = if (isExpandedCard) 180f else 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "hotspot_expand_chevron_${spot.id}"
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    BalasoreHapticHelper.vibrateButtonClick(context)
                                    com.example.data.model.BalasoreMappingDirectionsHelper.launchGetDirections(
                                        context = context,
                                        name = spot.name,
                                        latitude = spotLat,
                                        longitude = spotLng
                                    )
                                },
                                interactionSource = directionsInteraction,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .dashboardPressFeedback(directionsInteraction, pressedScale = 0.94f)
                                    .testTag("navigate_hotspot_btn_${spot.id}")
                            ) {
                                Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isOdia) "ଦିଗନିର୍ଦ୍ଦେଶ" else "Get Directions", style = MaterialTheme.typography.labelLarge)
                            }

                            OutlinedButton(
                                onClick = {
                                    BalasoreHapticHelper.vibrateButtonClick(context)
                                    selectedDetailHotspot = spot
                                },
                                interactionSource = detailsInteraction,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .dashboardPressFeedback(detailsInteraction, pressedScale = 0.93f)
                                    .testTag("view_hotspot_details_btn_${spot.id}")
                            ) {
                                Icon(Icons.Default.Info, contentDescription = "View Hotspot Details", modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isOdia) "ବିବରଣୀ" else "Details", style = MaterialTheme.typography.labelMedium)
                            }

                            OutlinedButton(
                                onClick = {
                                    BalasoreHapticHelper.vibrateButtonClick(context)
                                    ratingDialogSpot = spot
                                },
                                interactionSource = rateInteraction,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .dashboardPressFeedback(rateInteraction, pressedScale = 0.93f)
                                    .testTag("rate_hotspot_btn_${spot.id}")
                            ) {
                                Icon(Icons.Default.Star, contentDescription = null, tint = AmberGold, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("${spotReviews.size}", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        // Expandable Progressive Disclosure Drawer (Map, History, Reviews & Offline Actions)
                        Surface(
                            onClick = {
                                BalasoreHapticHelper.vibrateToggle(context)
                                isExpandedCard = !isExpandedCard
                            },
                            interactionSource = expandInteraction,
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                                .dashboardPressFeedback(expandInteraction, pressedScale = 0.97f)
                                .testTag("hotspot_expand_toggle_${spot.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isExpandedCard) {
                                        if (isOdia) "ମ୍ୟାପ୍ ଓ ଇତିହାସ ଲୁଚାନ୍ତୁ" else "Hide map, history & offline tools"
                                    } else {
                                        if (isOdia) "ମ୍ୟାପ୍, ଇତିହାସ, ଅଫଲାଇନ୍ ଓ ମତାମତ ଦେଖନ୍ତୁ" else "Map preview, history, offline & check-in"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Icon(
                                    imageVector = if (isExpandedCard) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (isExpandedCard) "Collapse hotspot tools" else "Expand hotspot tools",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .rotate(expandChevronRotation)
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = isExpandedCard,
                            enter = fadeIn(tween(200)) + expandVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ),
                            exit = fadeOut(tween(150)) + shrinkVertically(tween(170))
                        ) {
                            Column(
                                modifier = Modifier.padding(top = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    modifier = Modifier.testTag("hotspot_coords_${spot.id}")
                                ) {
                                    Text(
                                        text = String.format(java.util.Locale.US, "📍 GPS: %.4f°N, %.4f°E", spotLat, spotLng),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        maxLines = 1
                                    )
                                }

                                if (spot.historicalSignificance.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = if (isOdia) "🏛️ ଐତିହାସିକ ମହତ୍ତ୍ୱ (Historical Significance)" else "🏛️ Historical & Cultural Significance",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = spot.historicalSignificance,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.9f),
                                                lineHeight = 17.sp
                                            )
                                        }
                                    }
                                }

                                HotspotEmbeddedMap(
                                    latitude = spotLat,
                                    longitude = spotLng,
                                    spotName = spot.name,
                                    spotCategory = spot.category,
                                    distanceKm = spot.distanceKm,
                                    language = language,
                                    onOpenFullDistrictMap = {
                                        onOpenFeatureSheet(UniqueFeatureSheetType.TOURISM_INTERACTIVE_MAP)
                                    }
                                )

                                val visibleSpotReviews = spotReviews.filterNot {
                                    ContentModerationRepository.isContentRejected("HOTSPOT", spot.id, it.comment)
                                }
                                if (visibleSpotReviews.isNotEmpty()) {
                                    val latest = visibleSpotReviews.first()
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(text = "★".repeat(latest.rating), color = AmberGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "\"${latest.comment}\" — ${latest.userName}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                            ReviewModerationBadgeAndFlagButton(
                                                targetType = "HOTSPOT",
                                                targetId = spot.id,
                                                targetTitle = spot.name,
                                                authorName = latest.userName,
                                                rating = latest.rating,
                                                commentText = latest.comment,
                                                isOdia = isOdia,
                                                tagSuffix = "spot_${spot.id}"
                                            )
                                        }
                                    }
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    val visitedChipInteraction = remember(spot.id) { MutableInteractionSource() }
                                    val offlineChipInteraction = remember(spot.id) { MutableInteractionSource() }
                                    val socialShareInteraction = remember(spot.id) { MutableInteractionSource() }
                                    FilterChip(
                                        selected = isVisited,
                                        onClick = {
                                            BalasoreHapticHelper.vibrateToggle(context)
                                            coroutineScope.launch {
                                                visitedSpotIds = firestoreService.toggleVisitedSpot(
                                                    userId = activeUid,
                                                    spotId = spot.id,
                                                    spotName = spot.name,
                                                    category = spot.category,
                                                    location = spot.location
                                                )
                                                val msg = if (visitedSpotIds.contains(spot.id)) {
                                                    "Marked ${spot.name} as Visited!"
                                                } else {
                                                    "Removed ${spot.name} from Visited list"
                                                }
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        interactionSource = visitedChipInteraction,
                                        label = {
                                            Text(
                                                text = if (isVisited) (if (isOdia) "✓ ଭ୍ରମଣ ହୋଇଛି" else "✓ Visited") else (if (isOdia) "ଭ୍ରମଣ ଚିହ୍ନଟ" else "Mark Visited"),
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        modifier = Modifier
                                            .dashboardPressFeedback(visitedChipInteraction, pressedScale = 0.92f)
                                            .testTag("mark_visited_hotspot_btn_${spot.id}")
                                    )

                                    val isSpotDownloaded = downloadedHotspotIds.contains(spot.id)
                                    FilterChip(
                                        selected = isSpotDownloaded,
                                        onClick = {
                                            BalasoreHapticHelper.vibrateToggle(context)
                                            coroutineScope.launch {
                                                val savedNow = com.example.ui.components.BalasoreOfflineAccessManager.toggleDownloadHotspot(
                                                    context = context,
                                                    hotspot = spot
                                                )
                                                val msg = if (savedNow) {
                                                    "Downloaded ${spot.name} to Room DB for offline viewing!"
                                                } else {
                                                    "Removed ${spot.name} from offline downloads"
                                                }
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        interactionSource = offlineChipInteraction,
                                        label = {
                                            Text(
                                                text = if (isSpotDownloaded) {
                                                    if (isOdia) "✓ ଅଫଲାଇନ୍ ସେଭ୍" else "✓ Offline Saved"
                                                } else {
                                                    if (isOdia) "⬇ ଅଫଲାଇନ୍ ଡାଉନଲୋଡ୍" else "⬇ Download Offline"
                                                },
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        modifier = Modifier
                                            .dashboardPressFeedback(offlineChipInteraction, pressedScale = 0.92f)
                                            .testTag("hotspot_offline_download_btn_${spot.id}")
                                    )

                                    OutlinedButton(
                                        onClick = {
                                            BalasoreHapticHelper.vibrateButtonClick(context)
                                            socialShareHotspot = spot
                                        },
                                        interactionSource = socialShareInteraction,
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .dashboardPressFeedback(socialShareInteraction, pressedScale = 0.93f)
                                            .testTag("share_hotspot_social_btn_${spot.id}")
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = "Share ${spot.name} on social media", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (isOdia) "ସେୟାର୍" else "Social Share", fontSize = 11.5.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (activeSectionMode == TourismSectionMode.LIVE_PULSE) {
            item {
                DashboardAnimatedCardContainer(delayMillis = 20) {
                    BalasoreLiveAqiDashboardWidget(
                        language = language,
                        refreshKey = liveAqiRefreshTrigger,
                        onOpenFullWeather = onNavigateToWeather,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .testTag("live_pulse_aqi_dashboard_widget")
                    )
                }
            }
            item {
                DashboardAnimatedCardContainer(delayMillis = 32) {
                    BalasoreAqiTrendAndParticulateSection(
                        language = language,
                        refreshKey = liveAqiRefreshTrigger,
                        chartTestTag = "live_pulse_aqi_24h_recharts_card",
                        breakdownTestTag = "live_pulse_particulate_breakdown_card",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
            item {
                DashboardAnimatedCardContainer(delayMillis = 40) {
                    com.example.ui.components.BalasoreHourlyWeatherCardsSection(
                        language = language,
                        onOpenFullWeather = onNavigateToWeather
                    )
                }
            }
            item {
                DashboardAnimatedCardContainer(delayMillis = 60) {
                    com.example.ui.components.BalasoreDailyNewsWeatherDashboardCard(
                        language = language,
                        onOpenFullWeather = onNavigateToWeather,
                        onOpenNewsArticleFallback = {
                            onOpenFeatureSheet(UniqueFeatureSheetType.BALASORE_AUTO_UPDATE_CENTER)
                        }
                    )
                }
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BalasoreOpenWeatherSummaryWidget(
                        currentWeather = openWeatherCurrent,
                        isLoading = isOpenWeatherLoading,
                        language = language,
                        isFahrenheit = isFahrenheit,
                        onToggleTempUnit = onToggleTempUnit,
                        onRefresh = onRefreshOpenWeather,
                        onOpenDetails = onNavigateToWeather,
                        modifier = Modifier.testTag("home_mini_weather_warning_card")
                    )
                    BalasoreFiveDayForecastWeatherWidget(
                        openWeatherForecast = openWeatherSevenDayForecast,
                        fallbackForecastDays = forecastDays,
                        currentWeather = weather,
                        language = language,
                        isFahrenheit = isFahrenheit,
                        onToggleTempUnit = onToggleTempUnit,
                        onRefresh = {
                            onRefreshOpenWeather()
                            onRefreshWeather()
                        },
                        onOpenFullWeather = onNavigateToWeather,
                        modifier = Modifier.testTag("home_five_day_forecast_chart_widget")
                    )
                    com.example.ui.components.OdishaCoastalSeismicAlertsCard(language = language)
                    com.example.ui.components.BalasoreLocalFestivalCalendarComponent(language = language)
                }
            }
            item {
                SafeWalkTideCountdownAndProactiveAlertCard(
                    weather = weather,
                    dailyIdiom = dailyIdiom,
                    language = language,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            item {
                BaleshwarEventCalendarCard(
                    language = language,
                    onOpenFullCalendar = { onOpenFeatureSheet(UniqueFeatureSheetType.ODIA_FESTIVALS) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else if (activeSectionMode == TourismSectionMode.TRANSIT_MAP) {
            item {
                com.example.ui.components.BaleshwarRoadMapEntryCard(
                    language = language,
                    onOpenRoadMap = {
                        BalasoreHapticHelper.vibrateButtonClick(context)
                        onOpenFeatureSheet(UniqueFeatureSheetType.BALESHWAR_ROAD_MAP)
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            item {
                BalasoreExploreMapSection(
                    language = language,
                    onOpenFullScreenMap = { onOpenFeatureSheet(UniqueFeatureSheetType.OSM_OFFLINE_TOURISM_MAP) }
                )
            }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("home_realtime_bus_tracker_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isOdia) "🚌 ଲାଇଭ୍ ବସ୍ ଟ୍ରାକିଂ (ବାଲେଶ୍ୱର ବସ୍ ଷ୍ଟାଣ୍ଡ ↔ ରେମୁଣା)" else "🚌 Real-Time Bus ETA (Bus Stand ↔ Remuna)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (isOdia) "ପ୍ରମୁଖ ରୁଟ୍ ଏବଂ ଆନୁମାନିକ ପହଞ୍ଚିବା ସମୟ (ETA)" else "Live public transport routes & estimated arrival times",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val fullBusBtnInteraction = remember { MutableInteractionSource() }
                            OutlinedButton(
                                onClick = {
                                    BalasoreHapticHelper.vibrateButtonClick(context)
                                    onOpenFeatureSheet(UniqueFeatureSheetType.LOCAL_TRANSPORT)
                                },
                                interactionSource = fullBusBtnInteraction,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .dashboardPressFeedback(fullBusBtnInteraction, pressedScale = 0.93f)
                                    .testTag("open_full_bus_tracker_screen_btn")
                            ) {
                                Text(
                                    text = if (isOdia) "ସମ୍ପୂର୍ଣ୍ଣ ତାଲିକା" else "Full Screen",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        SAMPLE_BALASORE_BUS_ARRIVALS.take(4).forEach { bus ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bouncyDashboardClickable(pressedScale = 0.97f) {
                                        BalasoreHapticHelper.vibrateButtonClick(context)
                                        onOpenFeatureSheet(UniqueFeatureSheetType.LOCAL_TRANSPORT)
                                    }
                                    .testTag("home_bus_eta_row_${bus.busId}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${bus.routeNumber} • ${if (isOdia) bus.routeNameOd else bus.routeNameEn}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${bus.origin} ➔ ${bus.destination} • Next: ${bus.nextStop}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = EmeraldGreen.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "ETA ${bus.arrivalMinutes} min",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 11.sp,
                                            color = EmeraldGreen,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                com.example.ui.components.BalasoreLocalBusTrackerBannerCard(
                    language = language,
                    onOpenFullTracker = { onOpenFeatureSheet(UniqueFeatureSheetType.LOCAL_BUS_TRACKER) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            item {
                PersonalizedDragDropItineraryCard(
                    allHotspots = hotspots,
                    bookmarkedHotspotIds = favoriteIds,
                    language = language,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            item {
                CulturalInsightsRoomCard(
                    language = language,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            item {
                OfflineModeStorageDashboardCard(
                    hotspots = hotspots,
                    language = language,
                    onOpenOfflineManagerSheet = { onOpenFeatureSheet(UniqueFeatureSheetType.OFFLINE_MODE_MANAGER) },
                    onOpenOfflineMapTilesSheet = { onOpenFeatureSheet(UniqueFeatureSheetType.BALASORE_OFFLINE_MAP_TILES) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            item {
                com.example.ui.components.BalasoreOfflineDownloadBannerCard(
                    mode = "TOURISM",
                    language = language,
                    hotspots = hotspots,
                    weather = weather,
                    forecastDays = forecastDays,
                    onOnlineRefreshCallback = triggerDashboardPullRefresh,
                    onOpenOfflineManager = {
                        onOpenFeatureSheet(UniqueFeatureSheetType.OFFLINE_MODE_MANAGER)
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            // Community & AI Mode
            item {
                var briefSummary by remember {
                    mutableStateOf<String>(com.example.data.notification.DailyNewsDigestManager.getLastDigestSummary(context))
                }
                var isGeneratingBrief by remember { mutableStateOf(false) }

                LaunchedEffect(Unit) {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        val refreshed = com.example.data.notification.DailyNewsDigestManager.generateAndDispatchDigest(
                            context = context,
                            candidateArticles = BalasoreRepository.newsArticles,
                            postNotification = false
                        )
                        briefSummary = "${refreshed.summaryEnglish}\n\n🇮🇳 ଓଡ଼ିଆ ସାରାଂଶ:\n${refreshed.summaryOdia}"
                    }
                }

                DashboardAnimatedCardContainer(delayMillis = 20) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .animateContentSize(animationSpec = DashboardSpringSpecs.cardExpandSizeSpring())
                        .testTag("home_daily_news_brief_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isOdia) "✨ ଦૈନିକ ଖବର ସଂକ୍ଷିପ୍ତ (Daily News Brief)" else "✨ Daily News Brief • 3-Bullet Highlight",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (isOdia) "ବାଲେଶ୍ୱରର ଶୀର୍ଷ ୩ଟି ଟ୍ରେଣ୍ଡିଂ ଖବରର ସାରାଂଶ" else "Summary of top trending news from Baleshwar",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val briefRefreshInteraction = remember { MutableInteractionSource() }
                            OutlinedButton(
                                onClick = {
                                    if (!isGeneratingBrief) {
                                        BalasoreHapticHelper.vibrateButtonClick(context)
                                        isGeneratingBrief = true
                                        coroutineScope.launch {
                                            val fresh = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                com.example.data.notification.DailyNewsDigestManager.generateAndDispatchDigest(
                                                    context = context,
                                                    candidateArticles = BalasoreRepository.newsArticles,
                                                    postNotification = false
                                                )
                                            }
                                            briefSummary = "${fresh.summaryEnglish}\n\n🇮🇳 ଓଡ଼ିଆ ସାରାଂଶ:\n${fresh.summaryOdia}"
                                            isGeneratingBrief = false
                                        }
                                    }
                                },
                                interactionSource = briefRefreshInteraction,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                                modifier = Modifier
                                    .dashboardPressFeedback(briefRefreshInteraction, pressedScale = 0.92f)
                                    .testTag("home_daily_news_brief_refresh_btn")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh Daily News Brief", modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isGeneratingBrief) "..." else (if (isOdia) "ରିଫ୍ରେସ୍" else "Refresh"),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_daily_news_brief_bullets_box")
                        ) {
                            Text(
                                text = briefSummary,
                                style = MaterialTheme.typography.bodySmall,
                                lineHeight = 18.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
                }
            }
            item {
                com.example.ui.components.CommunityQrScannerBannerCard(
                    language = language,
                    onOpenScanner = {
                        BalasoreHapticHelper.vibrateButtonClick(context)
                        onOpenFeatureSheet(UniqueFeatureSheetType.OFFICIAL_TOURISM_EVENT_POSTER_SCANNER)
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            item {
                PersonalizedRecommendationsCard(
                    language = language,
                    externalSavedSpotIds = favoriteIds,
                    externalVisitedSpotIds = visitedSpotIds,
                    onOpenHotspot = { spot ->
                        BalasoreRecommendationEngine.recordLocationViewed(context, spot)
                        selectedDetailHotspot = spot
                    },
                    onToggleSaveHotspot = { spot -> onToggleFavorite(spot.id) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            item {
                EmergencySosDashboardBanner(
                    language = language,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            item {
                CityEssentialsRechartsWidget(
                    weather = weather,
                    language = language,
                    lastKnownTide = null,
                    onOpenBusSchedule = { onOpenFeatureSheet(UniqueFeatureSheetType.LOCAL_TRANSPORT) },
                    onOpenRiverMonitor = onNavigateToWeather,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            item {
                DailyCoastalCleanupTrackerCard(
                    language = language,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            item {
                CoastalWellnessAndCommunityPulseCard(
                    language = language,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            item {
                com.example.ui.components.BalasoreCommunityForumCard(
                    language = language,
                    initialCategory = "All",
                    onOpenFullForumSheet = { onOpenFeatureSheet(UniqueFeatureSheetType.COMMUNITY_FORUM) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        // Traveler Photos, Reviews & Insider Tips UGC Hub + Moderation Queue
        item {
            com.example.ui.components.TourismCommunityUgcHubCard(
                language = language,
                activeUserId = activeUid,
                activeUserName = activeUserName,
                onOpenFullModeratorSheet = {
                    onOpenFeatureSheet(UniqueFeatureSheetType.ADMIN_MODERATOR_PANEL)
                },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // 6. Stored Feedback & Ratings Analytics Summary Card
        item {
            FeedbackAnalyticsSummaryCard(
                allReviews = allStoredReviews,
                isOdia = isOdia,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // 7. Rate Us on Google Play Store Card
        item {
            com.example.ui.components.PlayStoreRateUsCard(
                language = language,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // 8. General App Feedback & Rating Form Card (persisted to Room & Cloud Firestore for analysis)
        item {
            FeedbackFormCard(
                language = language,
                modifier = Modifier.padding(horizontal = 16.dp),
                onSubmittedSuccessfully = { report ->
                    coroutineScope.launch {
                        // Store in Room ReviewDao for local analytics alongside Firestore 'feedback' collection
                        reviewDao.insertReview(
                            ReviewEntity(
                                targetType = "APP_FEEDBACK",
                                targetId = "balasore_app_general",
                                targetTitle = report.title.ifBlank { "Baleshwar 360 App Feedback" },
                                userId = activeUid ?: "citizen_user",
                                userName = report.userName.ifBlank { activeUserName },
                                rating = report.rating,
                                comment = report.description.ifBlank { "Rated ${report.rating} stars" },
                                timestamp = System.currentTimeMillis()
                            )
                        )
                    }
                }
            )
        }

        // 8. Sponsored Tourism Banner Ad
        item {
            com.example.ui.components.AdMobBannerCard(
                adUnitId = com.example.data.admob.AdMobManager.AD_UNIT_BANNER_TOURISM
            )
        }
    }
    }

    // Hotspot Rating & Review Modal Dialog
    if (ratingDialogSpot != null) {
        val spot = ratingDialogSpot!!
        val spotReviews = allStoredReviews.filter {
            it.targetType == "HOTSPOT" &&
                it.targetId == spot.id &&
                !ContentModerationRepository.isContentRejected("HOTSPOT", spot.id, it.comment)
        }
        HotspotRatingDialog(
            spot = spot,
            existingReviews = spotReviews,
            defaultUserName = activeUserName,
            isOdia = isOdia,
            onDismiss = { ratingDialogSpot = null },
            onSubmit = { stars, comment, reviewerName, travelTip, tipCategory, photoUris ->
                coroutineScope.launch {
                    val finalName = reviewerName.ifBlank { activeUserName }
                    val combinedComment = if (travelTip.isNotBlank()) {
                        "$comment | Tip ($tipCategory): $travelTip"
                    } else {
                        comment
                    }
                    val ugcCreated = com.example.ui.components.TourismUgcModerationRepository.submitUgc(
                        spotId = spot.id,
                        spotName = spot.name,
                        userId = activeUid ?: "local_explorer",
                        authorName = finalName,
                        rating = stars,
                        reviewText = comment,
                        travelTip = travelTip,
                        tipCategory = tipCategory,
                        photoUris = photoUris
                    )
                    val insertedId = reviewDao.insertReview(
                        ReviewEntity(
                            targetType = "HOTSPOT",
                            targetId = spot.id,
                            targetTitle = spot.name,
                            userId = activeUid ?: "local_explorer",
                            userName = finalName,
                            rating = stars,
                            comment = combinedComment,
                            timestamp = System.currentTimeMillis()
                        )
                    )
                    ContentModerationRepository.registerSubmittedReview(
                        context = context,
                        reviewDbId = insertedId,
                        targetType = "HOTSPOT",
                        targetId = spot.id,
                        targetTitle = spot.name,
                        userId = activeUid ?: "local_explorer",
                        userName = finalName,
                        rating = stars,
                        comment = combinedComment
                    )
                    firestoreService.submitTourismReview(
                        TourismReviewCloudEntity(
                            reviewId = ugcCreated.id,
                            spotId = spot.id,
                            spotName = spot.name,
                            userId = activeUid ?: "local_explorer",
                            userDisplayName = finalName,
                            rating = stars,
                            reviewText = comment,
                            travelTip = travelTip,
                            tipCategory = tipCategory,
                            photoUris = photoUris,
                            moderationStatus = ugcCreated.moderationStatus.name
                        )
                    )
                    Toast.makeText(context, "Thank you for rating ${spot.name} ($stars★)! Submitted for moderation.", Toast.LENGTH_SHORT).show()
                    ratingDialogSpot = null
                }
            }
        )
    }

    // Tourism Hotspot Details View Dialog with Intent.ACTION_SEND 'Share' Icon Button
    if (selectedDetailHotspot != null) {
        val detailSpot = selectedDetailHotspot!!
        LaunchedEffect(detailSpot.id) {
            BalasoreRecommendationEngine.recordLocationViewed(context, detailSpot)
        }
        AlertDialog(
            onDismissRequest = { selectedDetailHotspot = null },
            modifier = Modifier.testTag("tourism_hotspot_details_dialog"),
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isOdia) detailSpot.odiaName else detailSpot.name,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp
                        )
                        Text(
                            text = "${detailSpot.category} • ⭐ ${detailSpot.rating} (${detailSpot.reviewCount} reviews) • ${detailSpot.distanceKm} km",
                            fontSize = 12.sp,
                            color = OceanBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(
                        onClick = { socialShareHotspot = detailSpot },
                        modifier = Modifier.testTag("hotspot_details_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share Hotspot Details",
                            tint = OceanBlue
                        )
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Quick Social Media Share Row (WhatsApp, Facebook, X/Twitter)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = {
                                ShareHelper.shareTourismHotspotToPlatform(
                                    context = context,
                                    spotId = detailSpot.id,
                                    name = detailSpot.name,
                                    odiaName = detailSpot.odiaName,
                                    category = detailSpot.category,
                                    location = detailSpot.location,
                                    rating = detailSpot.rating,
                                    description = detailSpot.effectiveDetailedDescription,
                                    operatingHours = detailSpot.effectiveOperatingHours,
                                    platform = com.example.util.SocialPlatform.WHATSAPP
                                )
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFDCFCE7),
                            border = BorderStroke(1.dp, Color(0xFF22C55E)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hotspot_detail_whatsapp_share_btn")
                        ) {
                            Text(
                                text = "💬 WhatsApp",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF15803D),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                        Surface(
                            onClick = {
                                ShareHelper.shareTourismHotspotToPlatform(
                                    context = context,
                                    spotId = detailSpot.id,
                                    name = detailSpot.name,
                                    odiaName = detailSpot.odiaName,
                                    category = detailSpot.category,
                                    location = detailSpot.location,
                                    rating = detailSpot.rating,
                                    description = detailSpot.effectiveDetailedDescription,
                                    operatingHours = detailSpot.effectiveOperatingHours,
                                    platform = com.example.util.SocialPlatform.FACEBOOK
                                )
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFDBEAFE),
                            border = BorderStroke(1.dp, Color(0xFF1877F2)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hotspot_detail_facebook_share_btn")
                        ) {
                            Text(
                                text = "📘 Facebook",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1877F2),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                        Surface(
                            onClick = {
                                ShareHelper.shareTourismHotspotToPlatform(
                                    context = context,
                                    spotId = detailSpot.id,
                                    name = detailSpot.name,
                                    odiaName = detailSpot.odiaName,
                                    category = detailSpot.category,
                                    location = detailSpot.location,
                                    rating = detailSpot.rating,
                                    description = detailSpot.effectiveDetailedDescription,
                                    operatingHours = detailSpot.effectiveOperatingHours,
                                    platform = com.example.util.SocialPlatform.TWITTER
                                )
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFF1F5F9),
                            border = BorderStroke(1.dp, Color(0xFF334155)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hotspot_detail_twitter_share_btn")
                        ) {
                            Text(
                                text = "𝕏 Twitter",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                    HotspotOfflineHighResGalleryCarousel(
                        spotName = detailSpot.name,
                        spotCategory = detailSpot.category,
                        isOdia = isOdia
                    )
                    val detailPalette = LocalBentoPalette.current
                    Text(
                        text = detailSpot.effectiveDetailedDescription,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )
                    if (detailSpot.historicalSignificance.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = detailPalette.warningBg,
                            border = BorderStroke(1.dp, detailPalette.warningBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "🏛️ Historical Significance",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = detailPalette.warningText
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = detailSpot.historicalSignificance,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = detailPalette.infoBg,
                        border = BorderStroke(1.dp, detailPalette.infoBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "📍 Location: ${detailSpot.location}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "🕒 Operating Hours: ${detailSpot.effectiveOperatingHours}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HotspotEmbeddedMap(
                        latitude = detailSpot.latitude,
                        longitude = detailSpot.longitude,
                        spotName = detailSpot.name,
                        spotCategory = detailSpot.category,
                        distanceKm = detailSpot.distanceKm,
                        language = language
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val shareText = "${detailSpot.name}\n\n${detailSpot.description}\n📍 ${detailSpot.location} (${detailSpot.timing})"
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, detailSpot.name)
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        runCatching {
                            context.startActivity(
                                Intent.createChooser(sendIntent, "Share ${detailSpot.name}")
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OceanBlue),
                    modifier = Modifier.testTag("hotspot_details_share_action_btn")
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Share Hotspot", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isOdia) "ସେୟାର୍ କରନ୍ତୁ" else "Share Hotspot")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { selectedDetailHotspot = null },
                    modifier = Modifier.testTag("close_hotspot_details_dialog_btn")
                ) {
                    Text(if (isOdia) "ବନ୍ଦ କରନ୍ତୁ" else "Close")
                }
            }
        )
    }

    lightboxHotspotState?.let { (spot, initialPage) ->
        TourismPhotoLightboxDialog(
            spot = spot,
            initialPage = initialPage,
            isOdia = isOdia,
            onDismiss = { lightboxHotspotState = null },
            onGetDirections = {
                TourismDashboardViewModel.launchDirectionsToSpot(context, spot)
            }
        )
    }

    if (socialShareHotspot != null) {
        val shareSpot = socialShareHotspot!!
        AlertDialog(
            onDismissRequest = { socialShareHotspot = null },
            modifier = Modifier.testTag("tourism_hotspot_social_share_dialog"),
            title = {
                Text(
                    text = if (isOdia) "${shareSpot.odiaName} ସେୟାର୍ କରନ୍ତୁ" else "Share ${shareSpot.name}",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isOdia) {
                            "ବାଲେଶ୍ୱରର ଏହି ପର୍ଯ୍ୟଟନ ସ୍ଥଳକୁ ସୋସିଆଲ୍ ମିଡିଆରେ ସେୟାର୍ କରନ୍ତୁ:"
                        } else {
                            "Share this Baleshwar tourism hotspot on social media:"
                        },
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            socialShareHotspot = null
                            ShareHelper.shareTourismHotspotToPlatform(
                                context = context,
                                spotId = shareSpot.id,
                                name = shareSpot.name,
                                odiaName = shareSpot.odiaName,
                                category = shareSpot.category,
                                location = shareSpot.location,
                                rating = shareSpot.rating,
                                description = shareSpot.effectiveDetailedDescription,
                                operatingHours = shareSpot.effectiveOperatingHours,
                                platform = com.example.util.SocialPlatform.WHATSAPP
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("hotspot_dialog_share_whatsapp_btn")
                    ) {
                        Text("💬 Share on WhatsApp", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            socialShareHotspot = null
                            ShareHelper.shareTourismHotspotToPlatform(
                                context = context,
                                spotId = shareSpot.id,
                                name = shareSpot.name,
                                odiaName = shareSpot.odiaName,
                                category = shareSpot.category,
                                location = shareSpot.location,
                                rating = shareSpot.rating,
                                description = shareSpot.effectiveDetailedDescription,
                                operatingHours = shareSpot.effectiveOperatingHours,
                                platform = com.example.util.SocialPlatform.FACEBOOK
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1877F2)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("hotspot_dialog_share_facebook_btn")
                    ) {
                        Text("📘 Share on Facebook", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            socialShareHotspot = null
                            ShareHelper.shareTourismHotspotToPlatform(
                                context = context,
                                spotId = shareSpot.id,
                                name = shareSpot.name,
                                odiaName = shareSpot.odiaName,
                                category = shareSpot.category,
                                location = shareSpot.location,
                                rating = shareSpot.rating,
                                description = shareSpot.effectiveDetailedDescription,
                                operatingHours = shareSpot.effectiveOperatingHours,
                                platform = com.example.util.SocialPlatform.TWITTER
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F172A)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("hotspot_dialog_share_twitter_btn")
                    ) {
                        Text("𝕏 Share on X (Twitter)", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            socialShareHotspot = null
                            ShareHelper.shareTourismHotspotToPlatform(
                                context = context,
                                spotId = shareSpot.id,
                                name = shareSpot.name,
                                odiaName = shareSpot.odiaName,
                                category = shareSpot.category,
                                location = shareSpot.location,
                                rating = shareSpot.rating,
                                description = shareSpot.effectiveDetailedDescription,
                                operatingHours = shareSpot.effectiveOperatingHours,
                                platform = com.example.util.SocialPlatform.SYSTEM_SHARE
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("hotspot_dialog_share_more_btn")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "More share options", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isOdia) "ଅନ୍ୟାନ୍ୟ ଆପ୍" else "More Apps")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { socialShareHotspot = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (isOdia) "ବନ୍ଦ କରନ୍ତୁ" else "Close")
                }
            }
        )
    }
}

@Composable
private fun FeedbackAnalyticsSummaryCard(
    allReviews: List<ReviewEntity>,
    isOdia: Boolean,
    modifier: Modifier = Modifier
) {
    val hotspotReviews = remember(allReviews) { allReviews.filter { it.targetType == "HOTSPOT" } }
    val newsReviews = remember(allReviews) { allReviews.filter { it.targetType == "NEWS" } }
    val appFeedbacks = remember(allReviews) { allReviews.filter { it.targetType == "APP_FEEDBACK" } }

    val overallAvg = remember(allReviews) {
        if (allReviews.isNotEmpty()) allReviews.map { it.rating }.average() else 4.8
    }

    val colorScheme = MaterialTheme.colorScheme
    val bentoPalette = LocalBentoPalette.current

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("feedback_analytics_summary_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, bentoPalette.cardBorder)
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Analytics, contentDescription = null, tint = colorScheme.primary, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (isOdia) "ରେଟିଂ ଓ ମତାମତ ବିଶ୍ଳେଷଣ (Analytics)" else "Ratings & Feedback Analytics Hub",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = if (isOdia) "ପର୍ଯ୍ୟଟନ ସ୍ଥଳୀ, ଖବର ଓ ଆପ୍ ମତାମତ ତଥ୍ୟ" else "Stored ratings across Hotspots, News & General App Feedback",
                            fontSize = 11.sp,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = bentoPalette.warningBg,
                    border = BorderStroke(1.dp, bentoPalette.warningBorder)
                ) {
                    Text(
                        text = String.format(Locale.US, "★ %.1f Avg (%d)", overallAvg, allReviews.size),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp,
                        color = bentoPalette.warningText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnalyticsMetricPill(
                    title = if (isOdia) "ପର୍ଯ୍ୟଟନ ରେଟିଂ" else "Hotspot Ratings",
                    count = hotspotReviews.size,
                    avg = if (hotspotReviews.isNotEmpty()) hotspotReviews.map { it.rating }.average() else 4.8,
                    modifier = Modifier.weight(1f)
                )
                AnalyticsMetricPill(
                    title = if (isOdia) "ଖବର ରେଟିଂ" else "News Ratings",
                    count = newsReviews.size,
                    avg = if (newsReviews.isNotEmpty()) newsReviews.map { it.rating }.average() else 4.7,
                    modifier = Modifier.weight(1f)
                )
                AnalyticsMetricPill(
                    title = if (isOdia) "ଆପ୍ ମତାମତ" else "App Feedback",
                    count = appFeedbacks.size,
                    avg = if (appFeedbacks.isNotEmpty()) appFeedbacks.map { it.rating }.average() else 4.9,
                    modifier = Modifier.weight(1f)
                )
            }

            if (allReviews.isNotEmpty()) {
                HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.6f))
                Text(
                    text = if (isOdia) "ସାମ୍ପ୍ରତିକ ସଂରକ୍ଷିତ ମତାମତ:" else "Recent Stored Ratings & Feedback:",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface
                )
                allReviews
                    .filterNot { ContentModerationRepository.isContentRejected(it.targetType, it.targetId, it.comment) }
                    .take(3)
                    .forEachIndexed { idx, rev ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colorScheme.surfaceContainerHigh)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "[${rev.targetType}] ${rev.targetTitle}",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    color = colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = "\"${rev.comment}\" — ${rev.userName}",
                                    fontSize = 11.sp,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            ReviewModerationBadgeAndFlagButton(
                                targetType = rev.targetType,
                                targetId = rev.targetId,
                                targetTitle = rev.targetTitle,
                                authorName = rev.userName,
                                rating = rev.rating,
                                commentText = rev.comment,
                                isOdia = isOdia,
                                tagSuffix = "analytics_$idx"
                            )
                        }
                    }
            }
        }
    }
}

@Composable
private fun AnalyticsMetricPill(
    title: String,
    count: Int,
    avg: Double,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = colorScheme.surfaceContainerHigh,
        border = BorderStroke(0.8.dp, colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                fontSize = 10.5.sp,
                color = colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = String.format(Locale.US, "%.1f★ (%d)", avg, count),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                color = colorScheme.primary
            )
        }
    }
}

@Composable
private fun HotspotRatingDialog(
    spot: Hotspot,
    existingReviews: List<ReviewEntity>,
    defaultUserName: String,
    isOdia: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (stars: Int, comment: String, reviewerName: String, travelTip: String, tipCategory: String, photoUris: List<String>) -> Unit
) {
    var selectedStars by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }
    var travelTip by remember { mutableStateOf("") }
    var tipCategory by remember { mutableStateOf("Best Time to Visit") }
    var attachedPhotos by remember { mutableStateOf<List<String>>(emptyList()) }
    var reviewerName by remember { mutableStateOf(defaultUserName) }

    val dialogPhotoLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            attachedPhotos = (attachedPhotos + uri.toString()).distinct()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = if (isOdia) "${spot.odiaName} କୁ ରେଟିଂ ଓ ଫଟୋ ଦିଅନ୍ତୁ" else "Rate, Review & Share Tip: ${spot.name}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = "${spot.category} • ${spot.location}",
                    fontSize = 12.sp,
                    color = OceanBlue
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    for (s in 1..5) {
                        IconButton(
                            onClick = { selectedStars = s },
                            modifier = Modifier.testTag("hotspot_dialog_star_$s")
                        ) {
                            Icon(
                                imageVector = if (s <= selectedStars) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = "$s Stars",
                                tint = if (s <= selectedStars) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = reviewerName,
                    onValueChange = { reviewerName = it },
                    label = { Text(if (isOdia) "ଆପଣଙ୍କ ନାମ" else "Your Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hotspot_review_name_input")
                )

                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text(if (isOdia) "ଆପଣଙ୍କ ଅନୁଭୂତି (Review)" else "Write your attraction review...") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hotspot_review_comment_input")
                )

                OutlinedTextField(
                    value = travelTip,
                    onValueChange = { travelTip = it },
                    label = { Text(if (isOdia) "ଭ୍ରମଣ ଟିପ୍ସ (Optional Travel Tip)" else "Share an Insider Tip (e.g., tide, parking, prasad)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hotspot_review_tip_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            dialogPhotoLauncher.launch(
                                androidx.activity.result.PickVisualMediaRequest(
                                    androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hotspot_dialog_upload_photo_btn")
                    ) {
                        Icon(Icons.Default.RateReview, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (attachedPhotos.isEmpty()) "📷 Upload Photo" else "✓ ${attachedPhotos.size} Photo(s)",
                            fontSize = 11.sp
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            attachedPhotos = (attachedPhotos + "content://balasore360/tourism_photos/${spot.id}_snap.jpg").distinct()
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("hotspot_dialog_sample_photo_btn")
                    ) {
                        Text("+ Snap", fontSize = 11.sp)
                    }
                }

                if (existingReviews.isNotEmpty()) {
                    Text(
                        text = "Recent Reviews (${existingReviews.size}):",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    existingReviews.take(3).forEachIndexed { idx, r ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "★${r.rating} ${r.userName}: ${r.comment}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            ReviewModerationBadgeAndFlagButton(
                                targetType = "HOTSPOT",
                                targetId = spot.id,
                                targetTitle = spot.name,
                                authorName = r.userName,
                                rating = r.rating,
                                commentText = r.comment,
                                isOdia = isOdia,
                                tagSuffix = "dialog_${spot.id}_$idx"
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        selectedStars,
                        comment.ifBlank { "Great visit to ${spot.name}!" },
                        reviewerName,
                        travelTip,
                        tipCategory,
                        attachedPhotos
                    )
                },
                modifier = Modifier.testTag("submit_hotspot_review_btn")
            ) {
                Text(if (isOdia) "ସବମିଟ୍ କରନ୍ତୁ" else "Submit for Moderation")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isOdia) "ବାତିଲ୍" else "Cancel")
            }
        }
    )
}

@Composable
fun WeatherScreen(
    weather: WeatherInfo = BalasoreRepository.weather,
    forecastDays: List<BalasoreForecastDay> = BalasoreRepository.forecast3Days,
    hourlyForecast: List<BalasoreForecastHour> = emptyList(),
    isWeatherLoading: Boolean = false,
    isFahrenheit: Boolean = false,
    onRefreshWeather: () -> Unit = {},
    onToggleUnit: () -> Unit = {},
    tidalClock: TidalClockData = BalasoreRepository.tidalClock,
    drdoAdvisories: List<DrdoAdvisory> = BalasoreRepository.drdoAdvisories,
    language: AppLanguage = com.example.ui.components.LocalAppLanguage.current.currentLanguage,
    lastKnownTide: ChandipurTideEntity? = null,
    openWeatherSevenDayForecast: List<OpenWeatherDailyForecast> = emptyList(),
    openWeatherCurrent: OpenWeatherCurrentResponse? = null,
    isOpenWeatherLoading: Boolean = false,
    weatherAlerts: List<BalasoreWeatherAlert> = emptyList(),
    onRefreshOpenWeather: () -> Unit = {},
    onOpenFeatureSheet: (UniqueFeatureSheetType) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val firestoreService = remember { FirestoreService(context) }
    val authManager = remember { FirebaseAuthManager(context) }
    val activeSessionUser by authManager.activeSessionUser.collectAsStateWithLifecycle()
    val currentUser by authManager.currentUser.collectAsStateWithLifecycle()
    val activeUid = currentUser?.uid ?: activeSessionUser?.id ?: "local_weather_user"

    val openWeatherRepo = remember(context) { com.example.data.repository.OpenWeatherRepository(context) }
    var airPollution by remember { mutableStateOf(openWeatherRepo.createBaselineAirPollution()) }
    var aqiRefreshTrigger by remember { mutableIntStateOf(0) }

    var weatherPrefs by remember { mutableStateOf(UserWeatherPreferences(userId = activeUid)) }
    val isOdia = language == AppLanguage.ODIA || com.example.ui.components.LocalAppLanguage.current.isOdia

    LaunchedEffect(activeUid) {
        val fetched = firestoreService.fetchWeatherPreferences(activeUid).getOrNull()
        if (fetched != null) {
            weatherPrefs = fetched
        }
    }

    LaunchedEffect(aqiRefreshTrigger) {
        val result = openWeatherRepo.fetchAirPollution()
        result.getOrNull()?.let { airPollution = it }
    }

    var weatherSectionIndex by remember { mutableIntStateOf(0) }
    val weatherSections = remember(isOdia) {
        if (isOdia) listOf("ପାଣିପାଗ ପୂର୍ବାନୁମାନ", "ଚାନ୍ଦିପୁର ଜୁଆର", "ସତର୍କତା ଓ ଅଫଲାଇନ୍")
        else listOf("Forecast", "Tides & Safe Walk", "Alerts & Offline")
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentPadding = PaddingValues(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Editorial Coastal Weather & Tide Atmosphere Header
        item {
            WeatherAtmosphereHeaderCard(
                weather = weather,
                isFahrenheit = isFahrenheit,
                isOdia = isOdia,
                onOpenTideAlerts = {
                    onOpenFeatureSheet(UniqueFeatureSheetType.CHANDIPUR_TIDE_REMINDER_SETTINGS)
                }
            )
        }

        // Interactive IMD / OpenWeatherMap Severe Advisory Banner (#weatherAlert)
        item {
            com.example.ui.components.BalasoreWeatherAlertBanner(
                weather = weather,
                weatherAlerts = weatherAlerts,
                isOdia = isOdia
            )
        }

        // Clean 3-Segment Weather Switcher to eliminate duplicate stacked weather cards
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weather_section_switcher")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    weatherSections.forEachIndexed { idx, label ->
                        val active = idx == weatherSectionIndex
                        Surface(
                            onClick = { weatherSectionIndex = idx },
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("weather_section_tab_$idx")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold
                                    ),
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        when (weatherSectionIndex) {
            0 -> {
                if (weatherAlerts.isNotEmpty()) {
                    item {
                        com.example.ui.components.BalasoreLocationWeatherAlertCard(
                            alerts = weatherAlerts,
                            isOdia = isOdia,
                            onTestNotification = { alert ->
                                com.example.data.notification.TideAndWeatherNotificationManager.showLocationWeatherAlertNotification(context, alert)
                            },
                            modifier = Modifier.testTag("weather_tab_realtime_alerts_card")
                        )
                    }
                }
                item {
                    com.example.ui.components.BalasoreOpenWeatherSummaryWidget(
                        currentWeather = openWeatherCurrent,
                        isLoading = isOpenWeatherLoading,
                        language = language,
                        isFahrenheit = isFahrenheit,
                        onToggleTempUnit = { onToggleUnit() },
                        onRefresh = { onRefreshOpenWeather() },
                        onOpenDetails = { onOpenFeatureSheet(UniqueFeatureSheetType.OPEN_WEATHER_MAP) },
                        modifier = Modifier.padding(horizontal = 0.dp)
                    )
                }
                item {
                    com.example.ui.components.WeatherDetailsCard(
                        weather = weather,
                        openWeatherCurrent = openWeatherCurrent,
                        sevenDayForecast = openWeatherSevenDayForecast,
                        fallbackForecastDays = forecastDays,
                        language = language,
                        isFahrenheit = isFahrenheit,
                        onToggleTempUnit = { onToggleUnit() },
                        onRefresh = {
                            onRefreshWeather()
                            onRefreshOpenWeather()
                            aqiRefreshTrigger++
                        },
                        modifier = Modifier.testTag("weather_tab_weather_details_card")
                    )
                }
                item {
                    val currentAqi = airPollution.list.firstOrNull()?.main?.aqi ?: 2
                    val safeWindows = remember(currentAqi) {
                        openWeatherRepo.getOutdoorSafeHealthWindows(currentAqi)
                    }
                    com.example.ui.components.BalasoreAirQualityCard(
                        airPollution = airPollution,
                        safeHealthWindows = safeWindows,
                        language = language,
                        onRefresh = {
                            aqiRefreshTrigger++
                            onRefreshOpenWeather()
                        },
                        modifier = Modifier.testTag("weather_tab_aqi_telemetry_card")
                    )
                }
                item {
                    val liveComponents = airPollution.list.firstOrNull()?.components
                    val pm25 = liveComponents?.pm2_5 ?: 18.4
                    val pm10 = liveComponents?.pm10 ?: 36.2
                    val cpcbAqi = BalasoreLiveAqiEstimator.computeIndiaCpcbAqi(pm25 = pm25, pm10 = pm10)
                    BalasoreAqiThresholdAlertCard(
                        currentAqi = cpcbAqi,
                        pm25 = pm25,
                        pm10 = pm10,
                        isLiveReading = liveComponents != null,
                        language = language,
                        modifier = Modifier.testTag("weather_tab_aqi_threshold_alert_card")
                    )
                }
                item {
                    BalasoreAqiTrendAndParticulateSection(
                        language = language,
                        refreshKey = aqiRefreshTrigger,
                        chartTestTag = "weather_tab_aqi_24h_recharts_card",
                        breakdownTestTag = "weather_tab_particulate_breakdown_card"
                    )
                }
                item {
                    BalasoreFiveDayForecastWeatherWidget(
                        openWeatherForecast = openWeatherSevenDayForecast,
                        fallbackForecastDays = forecastDays,
                        currentWeather = weather,
                        language = language,
                        isFahrenheit = isFahrenheit,
                        onToggleTempUnit = { onToggleUnit() },
                        onRefresh = {
                            onRefreshOpenWeather()
                            onRefreshWeather()
                        },
                        onOpenFullWeather = { onOpenFeatureSheet(UniqueFeatureSheetType.OPEN_WEATHER_MAP) },
                        modifier = Modifier.testTag("weather_tab_five_day_forecast_chart_widget")
                    )
                }
                item {
                    BalasoreSevenDayWeatherTrendsRechartsCard(
                        language = language,
                        isFahrenheit = isFahrenheit
                    )
                }
                items(forecastDays, key = { it.id }) { day ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("${day.weatherIcon} ${day.dayLabel}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                Text(day.condition, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("${day.highTempC}° / ${day.lowTempC}°C", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            1 -> {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isOdia) "ଚାନ୍ଦିପୁର ଜୁଆର ଓ ପାଣିପାଗ" else "Baleshwar Weather & Chandipur Tide",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                IconButton(onClick = {
                                    onRefreshWeather()
                                    onRefreshOpenWeather()
                                }) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Weather")
                                }
                            }
                            Text(
                                text = "${weather.tempCelsius}°C • ${weather.condition} • Humidity ${weather.humidity}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (isOdia) {
                                    "ଜୁଆର ସ୍ଥିତି: ${tidalClock.currentPhase} (${tidalClock.distanceRecededKm} କି.ମି. ଭଟ୍ଟା)"
                                } else {
                                    "Tide Phase: ${tidalClock.currentPhase} (Receded ${tidalClock.distanceRecededKm} km)"
                                },
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onOpenFeatureSheet(UniqueFeatureSheetType.OFFLINE_TIDE_DASHBOARD) }) {
                                    Text(if (isOdia) "୩୦-ଦିନିଆ ଅଫଲାଇନ୍ ଜୁଆର ସାରଣୀ" else "30-Day Offline Tide Dashboard")
                                }
                                OutlinedButton(onClick = onToggleUnit) {
                                    Text(if (isFahrenheit) "°F" else "°C")
                                }
                            }
                        }
                    }
                }
                item {
                    com.example.ui.components.Chandipur48HourTidalChartCard(language = language)
                }
                item {
                    ChandipurTidalAnalyticsDashboard(language = language)
                }
                item {
                    ChandipurTideScheduleCard(language = language, maxVisibleEvents = 6)
                }
                item {
                    UpcomingTideAlertsListView(language = language)
                }
            }
            else -> {
                item {
                    com.example.ui.components.LocalWeatherDashboard(
                        language = language,
                        initialFahrenheit = isFahrenheit,
                        onToggleTempUnit = { onToggleUnit() },
                        onOpenFullForecast = { onOpenFeatureSheet(UniqueFeatureSheetType.OPEN_WEATHER_MAP) }
                    )
                }
                item {
                    com.example.ui.components.OdishaCoastalSeismicAlertsCard(language = language)
                }
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("weather_alert_preferences_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isOdia) "କଷ୍ଟମ୍ ପାଣିପାଗ ସତର୍କତା ପସନ୍ଦ" else "Customize Weather Alert Preferences",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            WeatherPrefToggleRow(
                                label = if (isOdia) "ବାତ୍ୟା ଓ ଝଡ଼ ସତର୍କତା (IMD Cyclone)" else "Bay of Bengal Cyclone & Gale Alerts",
                                checked = weatherPrefs.notifyCyclone,
                                onCheckedChange = {
                                    weatherPrefs = weatherPrefs.copy(notifyCyclone = it)
                                    coroutineScope.launch { firestoreService.saveWeatherPreferences(activeUid, weatherPrefs) }
                                },
                                testTag = "weather_screen_pref_cyclone"
                            )
                            WeatherPrefToggleRow(
                                label = if (isOdia) "ଚାନ୍ଦିପୁର ଉଚ୍ଚ ଜୁଆର ସତର୍କତା" else "Chandipur High Tide Inflow Warnings",
                                checked = weatherPrefs.notifyHighTide,
                                onCheckedChange = {
                                    weatherPrefs = weatherPrefs.copy(notifyHighTide = it)
                                    coroutineScope.launch { firestoreService.saveWeatherPreferences(activeUid, weatherPrefs) }
                                },
                                testTag = "weather_screen_pref_tide"
                            )
                            WeatherPrefToggleRow(
                                label = if (isOdia) "ଭାରୀ ବର୍ଷା ଓ ସୁବର୍ଣ୍ଣରେଖା ବନ୍ୟା" else "Heavy Rainfall & Subarnarekha Flood Alerts",
                                checked = weatherPrefs.notifyRainfall,
                                onCheckedChange = {
                                    weatherPrefs = weatherPrefs.copy(notifyRainfall = it)
                                    coroutineScope.launch { firestoreService.saveWeatherPreferences(activeUid, weatherPrefs) }
                                },
                                testTag = "weather_screen_pref_rainfall"
                            )
                        }
                    }
                }
                item {
                    com.example.ui.components.BalasoreOfflineDownloadBannerCard(
                        mode = "WEATHER",
                        language = language,
                        weather = weather,
                        forecastDays = forecastDays,
                        onOnlineRefreshCallback = {
                            onRefreshWeather()
                            onRefreshOpenWeather()
                        },
                        onOpenOfflineManager = {
                            onOpenFeatureSheet(UniqueFeatureSheetType.OFFLINE_MODE_MANAGER)
                        }
                    )
                }
            }
        }

        // Sponsored Weather Banner Ad
        item {
            com.example.ui.components.AdMobBannerCard(
                adUnitId = com.example.data.admob.AdMobManager.AD_UNIT_BANNER_WEATHER
            )
        }
    }
}

@Composable
private fun WeatherPrefToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsDetailScreen(
    article: NewsArticle,
    onNavigateBack: () -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleNightMode: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val firestoreService = remember { FirestoreService(context) }
    val authManager = remember { FirebaseAuthManager(context) }
    val reviewDao = remember { AppDatabase.getInstance(context).reviewDao() }

    val activeSessionUser by authManager.activeSessionUser.collectAsStateWithLifecycle()
    val currentUser by authManager.currentUser.collectAsStateWithLifecycle()
    val activeUid = currentUser?.uid ?: activeSessionUser?.id ?: "local_reader"
    val activeUserName = activeSessionUser?.fullName ?: currentUser?.displayName ?: "Baleshwar Reader"

    val articleReviews by reviewDao.getReviewsForTarget("NEWS", article.id)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedStars by remember { mutableIntStateOf(5) }
    var readerComment by remember { mutableStateOf("") }
    var isSavedFavorite by remember(article.isBookmarked) { mutableStateOf(article.isBookmarked) }

    var viewCount by remember { mutableIntStateOf(firestoreService.getArticleViewCountSync(article.id)) }

    LaunchedEffect(article.id) {
        BalasoreRecommendationEngine.recordArticleViewed(context, article)
        viewCount = firestoreService.incrementArticleViewCount(
            articleId = article.id,
            title = article.title,
            category = article.category
        )
    }

    val scrollState = rememberScrollState()
    val rawProgress = if (scrollState.maxValue > 0) {
        (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f)
    } else {
        1f
    }
    val animatedProgress by animateFloatAsState(targetValue = rawProgress, label = "reading_progress")

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(article.category, maxLines = 1, fontSize = 15.sp) },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("news_detail_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                val previousBookmarked = isSavedFavorite
                                isSavedFavorite = !isSavedFavorite
                                onToggleBookmark()
                                coroutineScope.launch {
                                    try {
                                        val localDb = com.example.data.local.AppDatabase.getInstance(context)
                                        val articleLongId = article.id.toLongOrNull()
                                        if (articleLongId != null) {
                                            localDb.newsDao().updateBookmark(articleLongId, isSavedFavorite)
                                        }
                                        com.example.data.repository.SavedBookmarkRepository(localDb.savedBookmarkDao())
                                            .toggleNewsArticle(article, previousBookmarked)
                                    } catch (_: Throwable) {}
                                    if (isSavedFavorite) {
                                        firestoreService.saveFavoriteNews(
                                            userId = activeUid,
                                            item = FavoriteNewsCloudItem(
                                                newsId = article.id,
                                                userId = activeUid,
                                                title = article.title,
                                                category = article.category,
                                                source = article.source,
                                                publishedAt = article.timeAgo
                                            )
                                        )
                                        Toast.makeText(context, "Article saved to local database for offline access!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        firestoreService.removeFavoriteNews(activeUid, article.id)
                                        Toast.makeText(context, "Removed from saved bookmarks", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.testTag("news_detail_bookmark_button")
                        ) {
                            Icon(
                                imageVector = if (isSavedFavorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "Bookmark Article",
                                tint = if (isSavedFavorite) OceanBlue else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = {
                                val articleLink = "https://baleshwar360.in/news/${article.id}"
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, article.title)
                                    putExtra(Intent.EXTRA_TEXT, "📰 ${article.title}\n${article.snippet}\n🔗 Read more: $articleLink\n— Shared via Baleshwar 360")
                                }
                                runCatching {
                                    context.startActivity(
                                        Intent.createChooser(sendIntent, "Share News Article")
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            },
                            modifier = Modifier.testTag("news_detail_share_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share Article")
                        }
                        IconButton(onClick = onToggleNightMode) {
                            Icon(Icons.Default.DarkMode, contentDescription = "Toggle Reading Mode")
                        }
                    }
                )
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .testTag("news_reading_progress_bar"),
                    color = OceanBlue
                )
            }
        },
        modifier = modifier
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val isOdia = com.example.ui.components.LocalAppLanguage.current.isOdia
            Text(
                text = if (isOdia && article.odiaTitle.isNotBlank()) article.odiaTitle else article.title,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
            if (!isOdia && article.odiaTitle.isNotBlank()) {
                Text(text = article.odiaTitle, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = OceanBlue)
            } else if (isOdia && article.title.isNotBlank()) {
                Text(text = article.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = OceanBlue)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "${article.source} • ${article.timeAgo}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = OceanBlue.copy(alpha = 0.1f)
                ) {
                    Text(
                        text = if (isOdia) "🔥 $viewCount ପାଠକ (Trending)" else "🔥 $viewCount Views",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = OceanBlue,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Prominent Share Button in News Article Detail View
            Button(
                onClick = {
                    val articleLink = "https://baleshwar360.in/news/${article.id}"
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, article.title)
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "📰 ${article.title}\n${article.snippet}\n🔗 Link: $articleLink\n— Shared via Baleshwar 360"
                        )
                    }
                    runCatching {
                        context.startActivity(
                            Intent.createChooser(sendIntent, "Share Article Headline & Link")
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = OceanBlue),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("news_detail_share_headline_btn")
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isOdia) "ଖବର ଶିରୋନାମା ଓ ଲିଙ୍କ୍ ସେୟାର୍ କରନ୍ତୁ (Share)" else "Share Article Headline & Link",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }

            Text(
                text = if (isOdia && article.odiaContent.isNotBlank()) {
                    article.odiaContent
                } else {
                    article.content.ifBlank { article.snippet }
                },
                fontSize = 15.sp,
                lineHeight = 22.sp
            )
            if (!isOdia && article.odiaContent.isNotBlank()) {
                Text(
                    text = article.odiaContent,
                    fontSize = 14.5.sp,
                    lineHeight = 22.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            // News Article Rating & Reader Feedback Card (Stored in Room & Firestore for Analysis)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("news_article_rating_card"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.25f))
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.RateReview, contentDescription = null, tint = OceanBlue)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Rate & Review this News Article",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                        if (articleReviews.isNotEmpty()) {
                            val avg = articleReviews.map { it.rating }.average()
                            Text(
                                text = String.format(Locale.US, "★ %.1f (%d)", avg, articleReviews.size),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = AmberGold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        for (s in 1..5) {
                            IconButton(
                                onClick = { selectedStars = s },
                                modifier = Modifier.testTag("news_rating_star_$s")
                            ) {
                                Icon(
                                    imageVector = if (s <= selectedStars) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                    contentDescription = "$s Stars",
                                    tint = if (s <= selectedStars) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = readerComment,
                        onValueChange = { readerComment = it },
                        label = { Text("Add your feedback on this news report...") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("news_rating_comment_input"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Button(
                        onClick = {
                            val finalComment = readerComment.ifBlank { "Rated this news report $selectedStars stars." }
                            coroutineScope.launch {
                                val revId = reviewDao.insertReview(
                                    ReviewEntity(
                                        targetType = "NEWS",
                                        targetId = article.id,
                                        targetTitle = article.title,
                                        userId = activeUid,
                                        userName = activeUserName,
                                        rating = selectedStars,
                                        comment = finalComment,
                                        timestamp = System.currentTimeMillis()
                                    )
                                )
                                ContentModerationRepository.registerSubmittedReview(
                                    context = context,
                                    reviewDbId = revId,
                                    targetType = "NEWS",
                                    targetId = article.id,
                                    targetTitle = article.title,
                                    userId = activeUid,
                                    userName = activeUserName,
                                    rating = selectedStars,
                                    comment = finalComment
                                )
                                firestoreService.submitFeedback(
                                    FeedbackReport(
                                        userName = activeUserName,
                                        locality = "Baleshwar",
                                        category = "News Article Rating",
                                        title = "News [${article.id}]: ${article.title.take(45)}",
                                        description = finalComment,
                                        rating = selectedStars
                                    )
                                )
                                readerComment = ""
                                Toast.makeText(context, "News rating ($selectedStars★) submitted for moderation & analysis!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("submit_news_rating_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Submit News Rating ($selectedStars★)", fontWeight = FontWeight.Bold)
                    }

                    val visibleArticleReviews = articleReviews.filterNot {
                        ContentModerationRepository.isContentRejected("NEWS", article.id, it.comment)
                    }
                    if (visibleArticleReviews.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Reader Ratings & Comments (${visibleArticleReviews.size}):",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        visibleArticleReviews.forEachIndexed { idx, rev ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${rev.userName} (${rev.rating}★)", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                    Text(rev.comment, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                ReviewModerationBadgeAndFlagButton(
                                    targetType = "NEWS",
                                    targetId = article.id,
                                    targetTitle = article.title,
                                    authorName = rev.userName,
                                    rating = rev.rating,
                                    commentText = rev.comment,
                                    isOdia = false,
                                    tagSuffix = "news_${article.id}_$idx"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NewsDetailScreen(
    article: NewsArticleEntity,
    currentUser: UserEntity? = null,
    reviewsFlow: Flow<List<ReviewEntity>> = emptyFlow(),
    onBack: () -> Unit = {},
    onSubmitReview: (Int, String, String) -> Unit = { _, _, _ -> },
    onLoginPrompt: () -> Unit = {},
    onToggleBookmark: () -> Unit = {},
    onShare: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    NewsDetailScreen(
        article = NewsArticle(
            id = article.id.toString(),
            title = article.title,
            odiaTitle = "",
            snippet = article.summary,
            odiaSnippet = "",
            category = article.category,
            timeAgo = article.publishedAt,
            source = article.source,
            isBookmarked = article.isBookmarked,
            content = article.content
        ),
        onNavigateBack = onBack,
        onToggleBookmark = onToggleBookmark,
        modifier = modifier
    )
}

@Composable
fun HotspotsMapView(
    hotspots: List<HotspotEntity> = emptyList(),
    selectedHotspot: HotspotEntity? = null,
    onHotspotSelected: (HotspotEntity) -> Unit = {},
    onNavigateToDetail: (String) -> Unit = {},
    language: AppLanguage = AppLanguage.ENGLISH,
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (language == AppLanguage.ODIA) "ବାଲେଶ୍ୱର ପର୍ଯ୍ୟଟନ ମାନଚିତ୍ର" else "Baleshwar Tourism Hotspots Map",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Close")
            }
        }
        BALASORE_TOURIST_LOCATIONS.forEach { spot ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateToDetail(spot.id) },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${spot.highlightEmoji} ${if (language == AppLanguage.ODIA) spot.nameOr else spot.nameEn}", fontWeight = FontWeight.Bold)
                    Text("${spot.categoryEn} • ${spot.baseDistanceKm} km • ⭐ ${spot.rating}", fontSize = 12.sp, color = OceanBlue)
                    Text(spot.shortDescEn, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun BalasoreBusStandScheduleScreen(
    language: AppLanguage = AppLanguage.ENGLISH,
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    com.example.ui.features.transit.BalasoreHubBusScheduleFullScreen(
        language = language,
        onClose = onClose,
        modifier = modifier
    )
}

