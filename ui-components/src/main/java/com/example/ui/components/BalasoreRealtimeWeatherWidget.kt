package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.R
import com.example.data.model.AppLanguage
import com.example.data.model.WeatherInfo
import com.example.data.service.BalasorePublicNewsWeatherService
import com.example.data.service.DailyNewsWeatherFeed
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class HumidityComfortTone {
    DRY,
    COMFORTABLE,
    HUMID,
    MUGGY
}

data class HumidityComfortBadge(
    val label: String,
    val tone: HumidityComfortTone
)

data class BalasoreRealtimeWeatherSnapshot(
    val temperatureC: Double,
    val feelsLikeC: Double,
    val highTempC: Int,
    val lowTempC: Int,
    val humidityPct: Int,
    val windKmh: Int,
    val precipitationMm: Double,
    val condition: String,
    val sourceLabel: String,
    val updatedLabel: String,
    val isLive: Boolean
)

/**
 * Pure telemetry mapping and formatting helpers for [BalasoreRealtimeWeatherWidget].
 */
object BalasoreRealtimeWeatherTelemetryHelper {

    fun parseHumidityPercent(humidityStr: String): Int {
        val digits = humidityStr.filter { it.isDigit() }
        return digits.toIntOrNull()?.coerceIn(0, 100) ?: 72
    }

    fun parseWindKmh(windStr: String): Int {
        val digits = windStr.filter { it.isDigit() }
        return digits.toIntOrNull()?.coerceIn(0, 250) ?: 14
    }

    fun parseHighLow(highLowStr: String, fallbackTempC: Int): Pair<Int, Int> {
        val nums = Regex("-?\\d+").findAll(highLowStr).mapNotNull { it.value.toIntOrNull() }.toList()
        return if (nums.size >= 2) {
            maxOf(nums[0], nums[1]) to minOf(nums[0], nums[1])
        } else {
            (fallbackTempC + 3) to (fallbackTempC - 4)
        }
    }

    fun formatTemperature(tempC: Double, isFahrenheit: Boolean): String {
        return if (isFahrenheit) {
            val f = (tempC * 1.8 + 32.0).roundToInt()
            "$f°F"
        } else {
            val roundedTenth = (tempC * 10.0).roundToInt() / 10.0
            if (abs(roundedTenth - roundedTenth.roundToInt()) < 0.05) {
                "${roundedTenth.roundToInt()}°C"
            } else {
                String.format(Locale.US, "%.1f°C", roundedTenth)
            }
        }
    }

    fun formatCompactDegree(tempC: Int, isFahrenheit: Boolean): String {
        return if (isFahrenheit) {
            "${(tempC * 1.8 + 32.0).roundToInt()}°F"
        } else {
            "$tempC°C"
        }
    }

    fun classifyHumidityComfort(humidityPct: Int, isOdia: Boolean): HumidityComfortBadge {
        return when {
            humidityPct < 40 -> HumidityComfortBadge(
                label = if (isOdia) "ଶୁଷ୍କ ବାୟୁ" else "Dry Air",
                tone = HumidityComfortTone.DRY
            )
            humidityPct <= 65 -> HumidityComfortBadge(
                label = if (isOdia) "ଆରାମଦାୟକ" else "Comfortable",
                tone = HumidityComfortTone.COMFORTABLE
            )
            humidityPct <= 80 -> HumidityComfortBadge(
                label = if (isOdia) "ଉପକୂଳ ଆର୍ଦ୍ର" else "Coastal Humid",
                tone = HumidityComfortTone.HUMID
            )
            else -> HumidityComfortBadge(
                label = if (isOdia) "ଅଧିକ ଆର୍ଦ୍ରତା" else "Tropical Muggy",
                tone = HumidityComfortTone.MUGGY
            )
        }
    }

    fun resolveTelemetry(
        weather: WeatherInfo,
        dailyFeed: DailyNewsWeatherFeed?
    ): BalasoreRealtimeWeatherSnapshot {
        val activeFeed = dailyFeed?.takeIf { !weather.isLiveApi || it.fetchedAtMs > 0L }

        val tempC = activeFeed?.temperatureC ?: weather.tempCelsius.toDouble()
        val feelsLikeC = activeFeed?.feelsLikeC ?: weather.feelsLikeCelsius.toDouble()

        val (parsedHigh, parsedLow) = parseHighLow(weather.highLow, tempC.roundToInt())
        val highC = activeFeed?.maxTempC?.roundToInt() ?: parsedHigh
        val lowC = activeFeed?.minTempC?.roundToInt() ?: parsedLow

        val humidityPct = activeFeed?.humidityPct?.takeIf { it in 1..100 }
            ?: parseHumidityPercent(weather.humidity)

        val windKmh = activeFeed?.windSpeedKmh?.takeIf { it > 0.0 }?.roundToInt()
            ?: parseWindKmh(weather.windSpeedKmh)

        val precipMm = activeFeed?.precipitationMm ?: weather.precipitationMm

        val condition = activeFeed?.weatherSummary?.takeIf { it.isNotBlank() }
            ?: weather.condition

        val sourceLabel = when {
            weather.isLiveApi && weather.dataSource.isNotBlank() -> weather.dataSource
            dailyFeed != null && dailyFeed.weatherSource.isNotBlank() -> dailyFeed.weatherSource
            else -> "Open-Meteo Balasore"
        }

        val updatedLabel = if (dailyFeed != null && dailyFeed.fetchedAtMs > 0L) {
            SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(dailyFeed.fetchedAtMs))
        } else {
            weather.lastUpdatedTime.ifBlank { "Live" }
        }

        val isLive = weather.isLiveApi || (dailyFeed != null && !dailyFeed.isFromOfflineCache)

        return BalasoreRealtimeWeatherSnapshot(
            temperatureC = tempC,
            feelsLikeC = feelsLikeC,
            highTempC = highC,
            lowTempC = lowC,
            humidityPct = humidityPct,
            windKmh = windKmh,
            precipitationMm = precipMm,
            condition = condition,
            sourceLabel = sourceLabel,
            updatedLabel = updatedLabel,
            isLive = isLive
        )
    }
}

/**
 * Real-Time Balasore Weather Widget Component for the Main Dashboard.
 *
 * Displays live temperature (°C/°F) and relative humidity (%) with coastal comfort gauge,
 * wind/precipitation telemetry, pulsing live telemetry badge, and automatic background sync
 * via [BalasorePublicNewsWeatherService] + ViewModel [WeatherInfo].
 */
@Composable
fun BalasoreRealtimeWeatherWidget(
    weather: WeatherInfo,
    language: AppLanguage,
    isFahrenheit: Boolean,
    isRefreshingExternal: Boolean = false,
    onToggleTempUnit: () -> Unit,
    onRefreshWeather: () -> Unit,
    onOpenFullWeather: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOdia = language == AppLanguage.ODIA
    val colorScheme = MaterialTheme.colorScheme

    val service = remember(context) {
        BalasorePublicNewsWeatherService.fromContext(context)
    }
    val liveDailyFeed by service.observeLatestDailyFeed().collectAsState(initial = null)
    var isSyncingLocal by remember { mutableStateOf(false) }
    val isBusy = isRefreshingExternal || isSyncingLocal

    // Auto-sync live Balasore weather telemetry on mount and every 15 minutes
    LaunchedEffect(service) {
        isSyncingLocal = true
        runCatching { service.fetchAndSyncDailyUpdates(forceRefresh = false) }
        isSyncingLocal = false
        while (true) {
            delay(15L * 60L * 1000L)
            runCatching { service.fetchAndSyncDailyUpdates(forceRefresh = true) }
        }
    }

    val snapshot = remember(weather, liveDailyFeed) {
        BalasoreRealtimeWeatherTelemetryHelper.resolveTelemetry(weather, liveDailyFeed)
    }
    val comfortBadge = remember(snapshot.humidityPct, isOdia) {
        BalasoreRealtimeWeatherTelemetryHelper.classifyHumidityComfort(snapshot.humidityPct, isOdia)
    }

    // Smooth card entrance animation
    var hasEntered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { hasEntered = true }

    val cardAlpha by animateFloatAsState(
        targetValue = if (hasEntered) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "realtime_weather_alpha"
    )
    val cardScale by animateFloatAsState(
        targetValue = if (hasEntered) 1f else 0.96f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "realtime_weather_scale"
    )
    val cardSlideY by animateDpAsState(
        targetValue = if (hasEntered) 0.dp else 18.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "realtime_weather_slide_y"
    )

    // Animated humidity bar progress (0.0 .. 1.0)
    val animatedHumidityProgress by animateFloatAsState(
        targetValue = if (hasEntered) (snapshot.humidityPct / 100f).coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
        label = "realtime_humidity_progress"
    )

    // Pulsing live dot
    val pulseTransition = rememberInfiniteTransition(label = "realtime_weather_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "realtime_pulse_scale"
    )
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "realtime_pulse_alpha"
    )

    val titleText = if (isOdia) {
        stringResource(R.string.realtime_weather_title_odia)
    } else {
        stringResource(R.string.realtime_weather_title)
    }
    val unitCd = stringResource(R.string.realtime_weather_unit_toggle_cd)
    val refreshCd = stringResource(R.string.realtime_weather_refresh_cd)
    val openRadarCd = stringResource(R.string.realtime_weather_open_radar_cd)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = cardAlpha
                scaleX = cardScale
                scaleY = cardScale
                translationY = cardSlideY.toPx()
            }
            .testTag("balasore_realtime_weather_widget"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colorScheme.primaryContainer.copy(alpha = 0.28f),
                            colorScheme.surfaceContainerLow
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header: Live Balasore Location + Telemetry Badge + Unit Toggle + Refresh
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colorScheme.primaryContainer,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = stringResource(R.string.realtime_weather_location_cd),
                                tint = colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (snapshot.isLive) {
                                    colorScheme.tertiaryContainer
                                } else {
                                    colorScheme.secondaryContainer
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.size(10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .graphicsLayer {
                                                    scaleX = pulseScale
                                                    scaleY = pulseScale
                                                    alpha = pulseAlpha
                                                }
                                                .clip(CircleShape)
                                                .background(
                                                    if (snapshot.isLive) colorScheme.tertiary else colorScheme.secondary
                                                )
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (snapshot.isLive) colorScheme.tertiary else colorScheme.secondary
                                                )
                                        )
                                    }
                                    Text(
                                        text = if (snapshot.isLive) "LIVE" else "CACHED",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 9.sp,
                                        color = if (snapshot.isLive) {
                                            colorScheme.onTertiaryContainer
                                        } else {
                                            colorScheme.onSecondaryContainer
                                        }
                                    )
                                }
                            }
                        }

                        Text(
                            text = "${snapshot.sourceLabel} • ${snapshot.updatedLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        onClick = onToggleTempUnit,
                        shape = RoundedCornerShape(10.dp),
                        color = colorScheme.surface,
                        border = BorderStroke(1.dp, colorScheme.outlineVariant),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .semantics { contentDescription = unitCd }
                            .testTag("realtime_weather_unit_toggle")
                    ) {
                        Text(
                            text = if (isFahrenheit) "°F" else "°C",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            onRefreshWeather()
                            scope.launch {
                                isSyncingLocal = true
                                runCatching { service.fetchAndSyncDailyUpdates(forceRefresh = true) }
                                isSyncingLocal = false
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("realtime_weather_refresh_btn")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = refreshCd,
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            // 2. Dual Hero Metrics: Live Temperature & Relative Humidity
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Temperature Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colorScheme.surface,
                    border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .weight(1f)
                        .bouncyDashboardClickable(pressedScale = 0.96f, onClick = onOpenFullWeather)
                        .testTag("realtime_weather_temperature_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PulsingConditionVectorIcon(
                                imageVector = conditionToIcon(snapshot.condition),
                                contentDescription = snapshot.condition,
                                tint = colorScheme.primary,
                                iconSize = 19.dp,
                                floatAmplitudeDp = 2.4f,
                                cycleDurationMs = 2000
                            )
                            Text(
                                text = if (isOdia) {
                                    stringResource(R.string.realtime_weather_temp_label_odia)
                                } else {
                                    stringResource(R.string.realtime_weather_temp_label)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurfaceVariant
                            )
                        }

                        val displayTempNumeric = if (isFahrenheit) {
                            (snapshot.temperatureC * 9.0 / 5.0) + 32.0
                        } else {
                            snapshot.temperatureC
                        }
                        AnimatedLiveTemperatureText(
                            formattedTemperature = BalasoreRealtimeWeatherTelemetryHelper.formatTemperature(
                                tempC = snapshot.temperatureC,
                                isFahrenheit = isFahrenheit
                            ),
                            numericTemperature = displayTempNumeric,
                            style = MaterialTheme.typography.headlineMedium,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = colorScheme.onSurface,
                            modifier = Modifier.testTag("realtime_weather_temp_value")
                        )

                        Text(
                            text = snapshot.condition,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = (if (isOdia) "ଅନୁଭବ " else "Feels ") +
                                BalasoreRealtimeWeatherTelemetryHelper.formatCompactDegree(
                                    snapshot.feelsLikeC.roundToInt(),
                                    isFahrenheit
                                ) +
                                " • ${snapshot.highTempC}°/${snapshot.lowTempC}°",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Humidity Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colorScheme.surface,
                    border = BorderStroke(1.dp, colorScheme.tertiary.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .weight(1f)
                        .bouncyDashboardClickable(pressedScale = 0.96f, onClick = onOpenFullWeather)
                        .testTag("realtime_weather_humidity_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PulsingConditionVectorIcon(
                                imageVector = Icons.Default.WaterDrop,
                                contentDescription = stringResource(R.string.realtime_weather_humidity_label),
                                tint = colorScheme.tertiary,
                                iconSize = 18.dp,
                                floatAmplitudeDp = 2.6f,
                                pulseScaleMax = 1.11f,
                                cycleDurationMs = 2350
                            )
                            Text(
                                text = if (isOdia) {
                                    stringResource(R.string.realtime_weather_humidity_label_odia)
                                } else {
                                    stringResource(R.string.realtime_weather_humidity_label)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurfaceVariant
                            )
                        }

                        AnimatedContent(
                            targetState = "${snapshot.humidityPct}%",
                            transitionSpec = {
                                fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                            },
                            label = "realtime_humidity_anim"
                        ) { humidityLabel ->
                            Text(
                                text = humidityLabel,
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = colorScheme.onSurface,
                                modifier = Modifier.testTag("realtime_weather_humidity_value")
                            )
                        }

                        LinearProgressIndicator(
                            progress = { animatedHumidityProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = colorScheme.tertiary,
                            trackColor = colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                            strokeCap = StrokeCap.Round
                        )

                        val badgeColors = when (comfortBadge.tone) {
                            HumidityComfortTone.COMFORTABLE -> colorScheme.tertiaryContainer to colorScheme.onTertiaryContainer
                            HumidityComfortTone.HUMID -> colorScheme.primaryContainer to colorScheme.onPrimaryContainer
                            HumidityComfortTone.MUGGY -> colorScheme.errorContainer to colorScheme.onErrorContainer
                            HumidityComfortTone.DRY -> colorScheme.secondaryContainer to colorScheme.onSecondaryContainer
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = badgeColors.first
                        ) {
                            Text(
                                text = comfortBadge.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = badgeColors.second,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // 3. Coastal Micro-Strip: Wind + Precipitation + Full Radar Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PulsingConditionVectorIcon(
                                imageVector = Icons.Default.Air,
                                contentDescription = stringResource(R.string.compact_forecast_wind),
                                tint = colorScheme.primary,
                                iconSize = 14.dp,
                                floatAmplitudeDp = 1.6f,
                                pulseScaleMax = 1.10f,
                                cycleDurationMs = 1850
                            )
                            Text(
                                text = "${snapshot.windKmh} km/h",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PulsingConditionVectorIcon(
                                imageVector = Icons.Default.DeviceThermostat,
                                contentDescription = stringResource(R.string.compact_forecast_rain),
                                tint = colorScheme.secondary,
                                iconSize = 14.dp,
                                floatAmplitudeDp = 1.6f,
                                pulseScaleMax = 1.10f,
                                cycleDurationMs = 2500
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f mm", snapshot.precipitationMm),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface
                            )
                        }
                    }
                }

                TextButton(
                    onClick = onOpenFullWeather,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .semantics { contentDescription = openRadarCd }
                        .testTag("realtime_weather_details_btn")
                ) {
                    Text(
                        text = if (isOdia) "ସମ୍ପୂର୍ଣ୍ଣ ରାଡାର" else stringResource(R.string.realtime_weather_full_cta),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

private fun conditionToIcon(condition: String): ImageVector {
    val lower = condition.lowercase(Locale.ROOT)
    return when {
        "thunder" in lower || "storm" in lower -> Icons.Default.Thunderstorm
        "rain" in lower || "drizzle" in lower || "shower" in lower -> Icons.Default.WaterDrop
        "cloud" in lower || "overcast" in lower || "fog" in lower || "mist" in lower -> Icons.Default.Cloud
        else -> Icons.Default.WbSunny
    }
}
