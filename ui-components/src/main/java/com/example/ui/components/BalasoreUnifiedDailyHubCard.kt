package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsPaused
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.R
import com.example.data.local.AppDatabase
import com.example.data.local.HotspotEntity
import com.example.data.local.SevereWeatherAlertEntity
import com.example.data.model.AppLanguage
import com.example.data.service.BalasorePublicNewsWeatherService
import com.example.data.service.BalasorePublicTourismApiService
import com.example.data.service.DailyNewsWeatherFeed
import com.example.data.service.DailyPublicNewsItem
import com.example.data.sync.SyncManager
import com.example.ui.theme.AmberGold
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.OceanBlueDark
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Cohesive frontend dashboard layout unifying the three core Balasore live feeds:
 * 1. Real-Time Weather & Severe Alerts (Open-Meteo / OWM + Room `severe_weather_alerts`)
 * 2. Daily Local News Headlines (Google News Balasore RSS, Sambad, Odisha Bytes, Pragativadi, NewsAPI)
 * 3. Tourism Hotspots (Wikipedia GeoSearch + OpenStreetMap Overpass API + Curated Offline Catalog)
 *
 * Wired directly to WorkManager's scheduled 06:00 AM IST daily automatic sync.
 */
@Composable
fun BalasoreUnifiedDailyHubCard(
    language: AppLanguage,
    onOpenFullWeather: () -> Unit,
    onOpenAllNews: () -> Unit,
    onOpenTourismHub: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOdia = language == AppLanguage.ODIA
    val isInspection = LocalInspectionMode.current

    val db = remember(context) { AppDatabase.getInstance(context.applicationContext) }
    val newsWeatherService = remember(context) { BalasorePublicNewsWeatherService.fromContext(context) }
    val tourismApiService = remember(context) { BalasorePublicTourismApiService.fromContext(context) }

    val latestFeed by newsWeatherService.observeLatestDailyFeed()
        .collectAsStateWithLifecycle(initialValue = null)
    val recentAlerts by db.severeWeatherAlertDao().getLast5Alerts()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val liveHotspots by tourismApiService.observeHotspots()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedCategory by remember { mutableStateOf("All") }
    var isSyncing by remember { mutableStateOf(false) }
    var isAutoUpdateEnabled by remember { mutableStateOf(SyncManager.isMasterSyncEnabled(context)) }
    var syncSummaryLabel by remember { mutableStateOf<String?>(null) }

    val runUnifiedSync: (Boolean) -> Unit = { forceRefresh ->
        scope.launch {
            isSyncing = true
            if (forceRefresh) {
                SyncManager.triggerImmediateDailyNewsWeatherSync(context)
            }
            val (newsWeatherRes, tourismRes) = kotlinx.coroutines.coroutineScope {
                val nwDeferred = async { newsWeatherService.fetchAndSyncDailyUpdates(forceRefresh = forceRefresh) }
                val tourDeferred = async { tourismApiService.fetchAndSyncPublicTourism(forceRefresh = forceRefresh) }
                nwDeferred.await() to tourDeferred.await()
            }
            val nwOffline = newsWeatherRes.getOrNull()?.isFromOfflineCache == true
            val tourSummary = tourismRes.getOrNull()
            syncSummaryLabel = when {
                nwOffline && (tourSummary == null || tourSummary.isFromOfflineCache) ->
                    if (isOdia) "ଅଫଲାଇନ୍ କ୍ୟାସ୍ ସକ୍ରିୟ" else "Offline Cache Active"
                tourSummary != null && tourSummary.liveApiSpotsAdded > 0 ->
                    if (isOdia) "ଲାଇଭ୍ (+${tourSummary.liveApiSpotsAdded} ନୂଆ ସ୍ଥଳ)" else "Live APIs (+${tourSummary.liveApiSpotsAdded} new spots)"
                else ->
                    if (isOdia) "ସର୍ବଶେଷ ତଥ୍ୟ ସିଙ୍କ୍ ହୋଇଛି" else "All 3 Feeds Synced"
            }
            isSyncing = false
        }
    }

    LaunchedEffect(Unit) {
        if (isAutoUpdateEnabled) {
            SyncManager.scheduleDailyNewsWeatherUpdates(context)
        }
        runUnifiedSync(false)
    }

    val pulse = rememberInfiniteTransition(label = "unified_hub_live_pulse")
    val dotScale by pulse.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "unified_hub_dot_scale"
    )

    val alertLevel = latestFeed?.weatherAlertLevel?.uppercase(Locale.US) ?: "NORMAL"
    val alertAccent = when (alertLevel) {
        "CYCLONE_ALERT", "CRITICAL", "EMERGENCY" -> Color(0xFFDC2626)
        "WARNING", "SEVERE" -> Color(0xFFEA580C)
        "ADVISORY" -> Color(0xFFD97706)
        else -> EmeraldGreen
    }

    val colorScheme = MaterialTheme.colorScheme

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("unified_balasore_daily_hub_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Header & Live Sync Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .scale(dotScale)
                                .clip(CircleShape)
                                .background(alertAccent)
                        )
                        Text(
                            text = syncSummaryLabel
                                ?: if (isOdia) "ଦୈନିକ ଲାଇଭ୍ ଅପଡେଟ୍" else "PUBLIC APIS • LIVE HUB",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp
                            ),
                            color = colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (isOdia) "ଆଜିର ବାଲେଶ୍ୱର" else "Today in Balasore",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isOdia) {
                            "ପାଣିପାଗ ସତର୍କତା • ସ୍ଥାନୀୟ ଖବର • ପର୍ଯ୍ୟଟନ ସ୍ଥଳ"
                        } else {
                            "Weather Alerts • Local News • Tourism Hotspots"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = { runUnifiedSync(true) },
                    enabled = !isSyncing,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("unified_hub_refresh_btn")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = if (isOdia) "ସମସ୍ତ ତଥ୍ୟ ରିଫ୍ରେସ୍ କରନ୍ତୁ" else "Refresh news, weather alerts and tourism data",
                            tint = colorScheme.primary
                        )
                    }
                }
            }

            // Daily 06:00 AM IST Schedule Toggle Pill
            Surface(
                onClick = {
                    val next = !isAutoUpdateEnabled
                    isAutoUpdateEnabled = next
                    SyncManager.setMasterSyncEnabled(context, next)
                    if (next) {
                        SyncManager.scheduleDailyNewsWeatherUpdates(context)
                        Toast.makeText(
                            context,
                            if (isOdia) "ଦୈନିକ ସକାଳ ୬:୦୦ ଅଟୋ-ଅପଡେଟ୍ ଚାଲୁ ହୋଇଛି"
                            else "Daily 6:00 AM IST auto-updates enabled for news, weather & tourism",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        Toast.makeText(
                            context,
                            if (isOdia) "ଦୈନିକ ଅଟୋ-ଅପଡେଟ୍ ବିରତି ହୋଇଛି" else "Daily auto-updates paused",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                shape = RoundedCornerShape(14.dp),
                color = if (isAutoUpdateEnabled) colorScheme.primaryContainer.copy(alpha = 0.5f) else colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    1.dp,
                    if (isAutoUpdateEnabled) colorScheme.primary.copy(alpha = 0.3f) else colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("unified_hub_auto_sync_toggle")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isAutoUpdateEnabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsPaused,
                            contentDescription = null,
                            tint = if (isAutoUpdateEnabled) colorScheme.primary else colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isAutoUpdateEnabled) {
                                if (isOdia) "ଦୈନିକ ୬:୦୦ AM IST ସ୍ୱୟଂଚାଳିତ ସିଙ୍କ୍ ସକ୍ରିୟ" else "Auto-Sync Daily at 6:00 AM IST"
                            } else {
                                if (isOdia) "ସ୍ୱୟଂଚାଳିତ ସିଙ୍କ୍ ବନ୍ଦ ଅଛି • ଚାଲୁ କରିବାକୁ ଟ୍ୟାପ୍ କରନ୍ତୁ" else "Auto-Sync Paused • Tap to Enable"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isAutoUpdateEnabled) "ON" else "OFF",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (isAutoUpdateEnabled) colorScheme.primary else colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // === SECTION 1: REAL-TIME WEATHER & ALERTS ===
            WeatherAlertsSection(
                feed = latestFeed,
                recentAlerts = recentAlerts,
                alertAccent = alertAccent,
                isOdia = isOdia,
                onOpenFullWeather = onOpenFullWeather
            )

            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.55f))

            // === SECTION 2: LOCAL NEWS HEADLINES ===
            LocalNewsSection(
                newsItems = latestFeed?.newsItems.orEmpty(),
                selectedCategory = selectedCategory,
                isOdia = isOdia,
                isLoading = isSyncing && latestFeed == null,
                onSelectCategory = { selectedCategory = it },
                onOpenAllNews = onOpenAllNews,
                onOpenArticle = { item ->
                    if (item.url.startsWith("https://", ignoreCase = true) ||
                        item.url.startsWith("http://", ignoreCase = true)
                    ) {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url)))
                        }.onFailure {
                            Toast.makeText(context, item.title, Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        onOpenAllNews()
                    }
                }
            )

            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.55f))

            // === SECTION 3: FEATURED TOURISM HOTSPOTS (LIVE API + ROOM) ===
            TourismHotspotsPreviewSection(
                hotspots = liveHotspots,
                isOdia = isOdia,
                isInspection = isInspection,
                onOpenTourismHub = onOpenTourismHub
            )
        }
    }
}

@Composable
private fun WeatherAlertsSection(
    feed: DailyNewsWeatherFeed?,
    recentAlerts: List<SevereWeatherAlertEntity>,
    alertAccent: Color,
    isOdia: Boolean,
    onOpenFullWeather: () -> Unit
) {
    val activeAlert = recentAlerts.firstOrNull {
        it.validUntilMillis >= System.currentTimeMillis() - (6 * 60 * 60 * 1000L)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = if (isOdia) "ପାଣିପାଗ ଓ ସତର୍କତା" else "Real-Time Weather & Alerts",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(OceanBlueDark, OceanBlue)
                    )
                )
                .clickable(onClick = onOpenFullWeather)
                .padding(14.dp)
                .testTag("unified_hub_weather_banner")
        ) {
            if (feed == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Text(
                        text = if (isOdia) "ଲାଇଭ୍ ପାଣିପାଗ ତଥ୍ୟ ଅଣାଯାଉଛି..." else "Loading live Balasore weather telemetry...",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (feed.weatherCode <= 2) Icons.Default.WbSunny else Icons.Default.Cloud,
                                contentDescription = feed.weatherSummary,
                                tint = Color(0xFFFDE047),
                                modifier = Modifier.size(30.dp)
                            )
                            Column {
                                Text(
                                    text = "${feed.temperatureC.roundToInt()}°C • ${feed.weatherSummary}",
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                                )
                                Text(
                                    text = "H: ${feed.maxTempC.roundToInt()}°  L: ${feed.minTempC.roundToInt()}° • ${feed.weatherSource}",
                                    color = Color.White.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = alertAccent
                        ) {
                            Text(
                                text = feed.weatherAlertLevel.replace("_", " "),
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.WaterDrop, contentDescription = null, tint = Color(0xFFBAE6FD), modifier = Modifier.size(14.dp))
                            Text("${feed.humidityPct}% RH", color = Color.White.copy(alpha = 0.92f), style = MaterialTheme.typography.labelSmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.Air, contentDescription = null, tint = Color(0xFFBAE6FD), modifier = Modifier.size(14.dp))
                            Text("${feed.windSpeedKmh.roundToInt()} km/h", color = Color.White.copy(alpha = 0.92f), style = MaterialTheme.typography.labelSmall)
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = formatUnifiedTimestamp(feed.fetchedAtMs),
                            color = Color.White.copy(alpha = 0.82f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    Text(
                        text = feed.weatherAlertMessage,
                        color = Color.White.copy(alpha = 0.92f),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Persisted Severe Weather Alert Strip when an active warning/advisory exists in Room
        AnimatedVisibility(visible = activeAlert != null, enter = fadeIn()) {
            activeAlert?.let { alert ->
                Surface(
                    onClick = onOpenFullWeather,
                    shape = RoundedCornerShape(14.dp),
                    color = alertAccent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, alertAccent.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("unified_hub_active_weather_alert")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Active weather alert",
                            tint = alertAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isOdia) alert.odiaTitle else alert.title,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${alert.summary} (${alert.issuingAuthority})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalNewsSection(
    newsItems: List<DailyPublicNewsItem>,
    selectedCategory: String,
    isOdia: Boolean,
    isLoading: Boolean,
    onSelectCategory: (String) -> Unit,
    onOpenAllNews: () -> Unit,
    onOpenArticle: (DailyPublicNewsItem) -> Unit
) {
    val categories = remember(newsItems) {
        listOf("All") + newsItems.map { it.category }.distinct()
    }
    val activeCategory = if (selectedCategory in categories) selectedCategory else "All"
    val filteredNews = remember(newsItems, activeCategory) {
        if (activeCategory == "All") newsItems else newsItems.filter { it.category == activeCategory }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Newspaper, contentDescription = null, tint = OceanBlue, modifier = Modifier.size(18.dp))
                Text(
                    text = if (isOdia) "ସ୍ଥାନୀୟ ଖବର (${filteredNews.size})" else "Local News (${filteredNews.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            TextButton(
                onClick = onOpenAllNews,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("unified_hub_all_news_btn")
            ) {
                Text(
                    text = if (isOdia) "ସମସ୍ତ ଦେଖନ୍ତୁ" else "See All",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }

        if (categories.size > 2) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(categories, key = { it }) { cat ->
                    val selected = cat == activeCategory
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(cat) },
                        label = {
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = OceanBlue,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("unified_hub_news_chip_${cat.lowercase(Locale.US)}")
                    )
                }
            }
        }

        when {
            isLoading -> {
                Row(
                    modifier = Modifier.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(
                        text = if (isOdia) "ଖବର ଅଣାଯାଉଛି..." else "Fetching Balasore headlines...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            filteredNews.isEmpty() -> {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isOdia) {
                            "ବର୍ତ୍ତମାନ କୌଣସି ଖବର ନାହିଁ। ତାଜା ଖବର ପାଇଁ ରିଫ୍ରେସ୍ ବଟନ୍ ଦବାନ୍ତୁ।"
                        } else {
                            "No headlines cached yet. Tap refresh to pull live Balasore RSS & NewsAPI feeds."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            else -> {
                filteredNews.take(3).forEachIndexed { idx, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenArticle(item) }
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                            .testTag("unified_hub_news_row_$idx"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = OceanBlue.copy(alpha = 0.12f)
                                ) {
                                    Text(
                                        text = item.category,
                                        color = OceanBlue,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = "${item.source} • ${item.publishedAt}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (item.url.isNotBlank()) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Open article",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (idx < minOf(2, filteredNews.lastIndex)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    }
                }
            }
        }
    }
}

@Composable
private fun TourismHotspotsPreviewSection(
    hotspots: List<HotspotEntity>,
    isOdia: Boolean,
    isInspection: Boolean,
    onOpenTourismHub: () -> Unit
) {
    val displayedSpots = remember(hotspots) {
        hotspots.sortedWith(
            compareByDescending<HotspotEntity> { it.imageUrl.startsWith("http") }
                .thenBy { it.distanceKmFromBls }
        ).take(8)
    }
    val liveApiCount = remember(hotspots) {
        hotspots.count { it.id.startsWith("wiki_") || it.id.startsWith("osm_") }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Explore, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                Text(
                    text = if (isOdia) {
                        "ପର୍ଯ୍ୟଟନ ସ୍ଥଳ (${hotspots.size})"
                    } else {
                        "Tourism Hotspots (${hotspots.size})"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (liveApiCount > 0) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = EmeraldGreen.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = if (isOdia) "+$liveApiCount ଲାଇଭ୍" else "+$liveApiCount Live API",
                        color = EmeraldGreen,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        if (displayedSpots.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isOdia) {
                        "ପର୍ଯ୍ୟଟନ ସ୍ଥଳ ତାଲିକା ସିଙ୍କ୍ ହେଉଛି..."
                    } else {
                        "Syncing Balasore beaches, temples & heritage sites from Wikipedia & OpenStreetMap..."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(displayedSpots, key = { it.id }) { spot ->
                    val isLiveApiSpot = spot.id.startsWith("wiki_") || spot.id.startsWith("osm_")
                    val fallbackRes = resolveHotspotFallbackDrawable(spot.category, spot.name)
                    Surface(
                        onClick = onOpenTourismHub,
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .width(196.dp)
                            .testTag("unified_hub_spot_card_${spot.id}")
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(104.dp)
                            ) {
                                AsyncImage(
                                    model = spot.imageUrl.takeIf { it.startsWith("http") } ?: fallbackRes,
                                    contentDescription = if (isOdia) spot.odiaName else spot.name,
                                    placeholder = if (isInspection) painterResource(fallbackRes) else null,
                                    error = painterResource(fallbackRes),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                                            )
                                        )
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isLiveApiSpot) EmeraldGreen else OceanBlueDark.copy(alpha = 0.85f),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        text = if (isLiveApiSpot) "LIVE API" else spot.category.uppercase(Locale.US),
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = if (isOdia && spot.odiaName.isNotBlank()) spot.odiaName else spot.name,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "${spot.distanceKmFromBls} km from BLS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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

        Button(
            onClick = onOpenTourismHub,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = OceanBlueDark,
                contentColor = Color.White
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("unified_hub_open_tourism_btn")
        ) {
            Icon(Icons.Default.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isOdia) "ଇଣ୍ଟରାକ୍ଟିଭ୍ ମ୍ୟାପ୍ ଓ ପର୍ଯ୍ୟଟନ ହବ୍" else "Explore Interactive Map & Hotspots",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

private fun resolveHotspotFallbackDrawable(category: String, name: String): Int {
    val key = "$category $name".lowercase(Locale.US)
    return when {
        key.contains("talasari") || key.contains("udaipur") || key.contains("dagara") -> R.drawable.img_talasari_beach
        key.contains("beach") || key.contains("chandipur") -> R.drawable.img_chandipur_beach
        key.contains("panchalingeswar") || key.contains("waterfall") -> R.drawable.img_panchalingeswar_shrine
        key.contains("wildlife") || key.contains("kuldiha") || key.contains("forest") -> R.drawable.img_kuldiha_wildlife
        key.contains("temple") || key.contains("gopinath") || key.contains("mandir") -> R.drawable.img_temple_balasore
        key.contains("palace") || key.contains("fort") || key.contains("heritage") || key.contains("memorial") -> R.drawable.img_nilagiri_palace
        else -> R.drawable.img_balasore_hero_coastal
    }
}

private fun formatUnifiedTimestamp(timestampMs: Long): String {
    return runCatching {
        SimpleDateFormat("hh:mm a", Locale.US).format(Date(timestampMs))
    }.getOrDefault("Synced")
}
